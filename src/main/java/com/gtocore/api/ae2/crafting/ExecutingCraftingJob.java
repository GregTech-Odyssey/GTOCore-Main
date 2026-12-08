package com.gtocore.api.ae2.crafting;

import com.gtocore.common.data.GTOItems;

import com.gtolib.api.ae2.pattern.IParallelPatternDetails;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.*;
import appeng.crafting.CraftingLink;
import appeng.crafting.CraftingPlan;
import appeng.crafting.execution.ElapsedTimeTracker;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.me.service.CraftingService;

import com.gto.ae.crafting.tree.CraftingTreePlan;
import com.gto.datasynclib.util.holder.LongHolder;
import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.*;
import org.jetbrains.annotations.Nullable;

class ExecutingCraftingJob {

    private static final String NBT_LINK = "link";
    private static final String NBT_PLAYER_ID = "playerId";
    private static final String NBT_FINAL_OUTPUT = "finalOutput";
    private static final String NBT_WAITING_FOR = "waitingFor";
    private static final String NBT_TIME_TRACKER = "timeTracker";
    private static final String NBT_REMAINING_AMOUNT = "remainingAmount";
    private static final String NBT_TASKS = "tasks";
    private static final String NBT_CRAFTING_PROGRESS = "#craftingProgress";
    private static final String NBT_PAUSED = "paused";
    private static final String NBT_FOLLOW_JOB = "followJob";
    private static final String NBT_STARTED_AT = "startedAt";
    private static final String NBT_USED_BYTES = "usedBytes";
    private static final String NBT_TREE = "tree";
    private static final String NBT_TREE_LEGACY = "legacy";
    private static final int[] EMPTY_INTS = new int[0];

    final CraftingLink link;
    final ListCraftingInventory waitingFor;
    final Object2ObjectOpenHashMap<IPatternDetails, LongHolder> tasks = new O2OOpenCacheHashMap<>();
    @Nullable
    Reference2ObjectOpenHashMap<ICraftingProvider, Object2LongOpenHashMap<IPatternDetails>> submitted;
    final ElapsedTimeTracker timeTracker;
    final IElapsedTimeTracker tt;
    GenericStack finalOutput;
    boolean isOrder;
    long remainingAmount;
    Integer playerId;
    boolean paused = false;
    boolean followJob;
    final long startedAt;
    final long usedBytes;
    @Nullable
    CraftingTreePlan treePlan;
    boolean legacyTreeIncomplete;

    final KeyCounter expectedOutputs = new KeyCounter();
    final AEKeySet<AEKey> defsToPurge = new AEKeySet<>();
    final AEKeyLongMap<AEKey> totalConsumed = new AEKeyLongMap<>();
    final AEKeyLongMap<AEKey> currentConsumed = new AEKeyLongMap<>();

    void recordSubmission(ICraftingProvider provider, IPatternDetails pattern, long executions) {
        if (submitted == null) submitted = new Reference2ObjectOpenHashMap<>(1);
        submitted.computeIfAbsent(provider, ignored -> new Object2LongOpenHashMap<>(1)).addTo(pattern, executions);
    }

    final AEKeySet<AEKey> purgeDefsLocal = new AEKeySet<>();

    final AEKeyObjectMap<AEKey, Object2LongOpenHashMap<IPatternDetails>> allocations = new AEKeyObjectMap<>();

    ExecutingCraftingJob(ICraftingPlan plan, ListCraftingInventory.ChangeListener changeListener, CraftingLink link, @Nullable Integer playerId, KeyCounter missingIng) {
        this(plan, changeListener, link, playerId);
        for (var what : missingIng.keySet()) {
            long amount = missingIng.get(what);
            waitingFor.insert(what, amount, Actionable.MODULATE);
            tt.gtolib$addMaxItems(amount, what.getType());
        }
    }

    private ExecutingCraftingJob(ICraftingPlan plan, ListCraftingInventory.ChangeListener changeListener, CraftingLink link, @Nullable Integer playerId) {
        this.startedAt = System.currentTimeMillis();
        this.usedBytes = plan.bytes();
        this.finalOutput = plan.finalOutput();
        this.isOrder = isOrder(this.finalOutput);
        this.remainingAmount = this.finalOutput.amount();
        this.waitingFor = new ListCraftingInventory(changeListener);

        if (plan instanceof CraftingPlan accessor) {
            var src = accessor.getGtocore$allocations();
            if (src != null && !src.isEmpty()) {
                src.reference2ObjectEntrySet().fastForEach(e -> {
                    var map = new Object2LongOpenHashMap<IPatternDetails>();
                    var inner = e.getValue();
                    if (inner != null && !inner.isEmpty()) {
                        map.putAll(inner);
                    }
                    this.allocations.put(e.getKey(), map);
                });
            }
        }

        // Fill waiting for and tasks
        this.timeTracker = new ElapsedTimeTracker();
        this.tt = (IElapsedTimeTracker) timeTracker;
        for (var entry : plan.emittedItems()) {
            waitingFor.insert(entry.getKey(), entry.getLongValue(), Actionable.MODULATE);
            tt.gtolib$addMaxItems(entry.getLongValue(), entry.getKey().getType());
        }
        ((Object2LongOpenHashMap<IPatternDetails>) plan.patternTimes()).object2LongEntrySet().fastForEach(entry -> {
            var key = entry.getKey();
            long value = entry.getLongValue();
            tasks.computeIfAbsent(key, p -> new LongHolder(0)).value += value;
            for (var output : key.getOutputs()) {
                var amount = output.amount() * value * output.what().getAmountPerUnit();
                tt.gtolib$addMaxItems(amount, output.what().getType());
            }
        });
        this.link = link;
        this.playerId = playerId;

        if (plan instanceof CraftingPlan cp && cp.getGtocore$treePlan() != null) {
            this.treePlan = cp.getGtocore$treePlan();
        } else {
            this.treePlan = buildFallbackTreePlan(this.tasks, this.finalOutput);
        }
    }

    ExecutingCraftingJob(CompoundTag data, ListCraftingInventory.ChangeListener changeListener, OptimizedCraftingCpuLogic cpu) {
        this.startedAt = data.getLong(NBT_STARTED_AT);
        this.usedBytes = data.contains(NBT_USED_BYTES) ? data.getLong(NBT_USED_BYTES) : -1;
        this.link = new CraftingLink(data.getCompound(NBT_LINK), cpu.cluster);
        IGrid grid = cpu.cluster.getGrid();
        if (grid != null) {
            ((CraftingService) grid.getCraftingService()).addLink(link);
        }

        this.finalOutput = GenericStack.readTag(data.getCompound(NBT_FINAL_OUTPUT));
        this.isOrder = isOrder(this.finalOutput);
        this.remainingAmount = data.getLong(NBT_REMAINING_AMOUNT);
        this.waitingFor = new ListCraftingInventory(changeListener);
        this.waitingFor.readFromNBT(data.getList(NBT_WAITING_FOR, Tag.TAG_COMPOUND));
        this.timeTracker = new ElapsedTimeTracker(data.getCompound(NBT_TIME_TRACKER));
        this.tt = (IElapsedTimeTracker) timeTracker;
        if (data.contains(NBT_PLAYER_ID, Tag.TAG_INT)) {
            this.playerId = data.getInt(NBT_PLAYER_ID);
        } else {
            this.playerId = null;
        }
        this.paused = data.getBoolean(NBT_PAUSED);
        this.followJob = data.getBoolean(NBT_FOLLOW_JOB);

        ListTag tasksTag = data.getList(NBT_TASKS, Tag.TAG_COMPOUND);
        for (int i = 0; i < tasksTag.size(); ++i) {
            final CompoundTag item = tasksTag.getCompound(i);
            var pattern = AEItemKey.fromTag(item);
            var details = PatternDetailsHelper.decodePattern(pattern, cpu.cluster.getLevel());
            if (details != null) {
                long parallel = item.getLong("parallel");
                if (parallel > 0) {
                    details = IParallelPatternDetails.of(details, cpu.cluster.getLevel(), parallel);
                }
                final LongHolder tp = new LongHolder(item.getLong(NBT_CRAFTING_PROGRESS));
                this.tasks.put(details, tp);
            }
        }

        if (data.contains("allocations", Tag.TAG_LIST)) {
            ListTag allocs = data.getList("allocations", Tag.TAG_COMPOUND);
            for (int i = 0; i < allocs.size(); i++) {
                CompoundTag alloc = allocs.getCompound(i);
                AEKey itemKey = AEKey.fromTagGeneric(alloc.getCompound("item"));
                if (itemKey == null) continue;
                Object2LongOpenHashMap<IPatternDetails> patMap = new Object2LongOpenHashMap<>();
                ListTag pats = alloc.getList("patterns", Tag.TAG_COMPOUND);
                for (int j = 0; j < pats.size(); j++) {
                    CompoundTag p = pats.getCompound(j);
                    long quota = p.getLong("quota");
                    var pdKey = AEItemKey.fromTag(p);
                    var det = PatternDetailsHelper.decodePattern(pdKey, cpu.cluster.getLevel());
                    if (det != null) {
                        patMap.put(det, quota);
                    }
                }
                if (!patMap.isEmpty()) {
                    this.allocations.put(itemKey, patMap);
                }
            }
        }

        if (data.contains(NBT_TREE, Tag.TAG_COMPOUND)) {
            CompoundTag treeTag = data.getCompound(NBT_TREE);
            this.treePlan = readTreePlan(treeTag, cpu.cluster.getLevel());
            this.legacyTreeIncomplete = treeTag.getBoolean(NBT_TREE_LEGACY);
        } else {
            this.treePlan = buildFallbackTreePlan(this.tasks, this.finalOutput);
            this.legacyTreeIncomplete = true;
        }
    }

    CompoundTag writeToNBT() {
        CompoundTag data = new CompoundTag();

        CompoundTag linkData = new CompoundTag();
        link.writeToNBT(linkData);
        data.put(NBT_LINK, linkData);

        data.put(NBT_FINAL_OUTPUT, GenericStack.writeTag(finalOutput));

        data.put(NBT_WAITING_FOR, waitingFor.writeToNBT());
        data.put(NBT_TIME_TRACKER, timeTracker.writeToNBT());

        final ListTag list = new ListTag();
        this.tasks.object2ObjectEntrySet().fastForEach(e -> {
            var details = e.getKey();
            var item = details.getDefinition().toTag();
            item.putLong(NBT_CRAFTING_PROGRESS, e.getValue().value);
            if (details instanceof IParallelPatternDetails parallelPatternDetails) {
                item.putLong("parallel", parallelPatternDetails.getParallel());
            }
            list.add(item);
        });
        data.put(NBT_TASKS, list);

        ListTag allocs = new ListTag();
        this.allocations.reference2ObjectEntrySet().fastForEach(e -> {
            CompoundTag alloc = new CompoundTag();
            alloc.put("item", e.getKey().toTagGeneric());
            ListTag pats = new ListTag();
            var map = e.getValue();
            map.object2LongEntrySet().fastForEach(pe -> {
                var details = pe.getKey();
                var ptag = details.getDefinition().toTag();
                ptag.putLong("quota", pe.getLongValue());
                pats.add(ptag);
            });
            alloc.put("patterns", pats);
            allocs.add(alloc);
        });
        data.put("allocations", allocs);

        data.putLong(NBT_REMAINING_AMOUNT, remainingAmount);
        if (this.playerId != null) {
            data.putInt(NBT_PLAYER_ID, this.playerId);
        }

        data.putBoolean(NBT_PAUSED, this.paused);
        if (startedAt != 0) data.putLong(NBT_STARTED_AT, startedAt);
        if (usedBytes >= 0) data.putLong(NBT_USED_BYTES, usedBytes);
        if (this.followJob) {
            data.putBoolean(NBT_FOLLOW_JOB, true);
        }
        if (this.treePlan != null && this.treePlan.nodeCount() > 0) {
            CompoundTag treeTag = writeTreePlan(this.treePlan);
            if (this.legacyTreeIncomplete) {
                treeTag.putBoolean(NBT_TREE_LEGACY, true);
            }
            data.put(NBT_TREE, treeTag);
        }

        return data;
    }

    private static CompoundTag writeTreePlan(CraftingTreePlan tree) {
        CompoundTag tag = new CompoundTag();
        tag.put("roots", new IntArrayTag(tree.rootNodeIds));
        ListTag nodes = new ListTag();
        for (int i = 0, n = tree.nodeCount(); i < n; i++) {
            var details = tree.patterns[i];
            CompoundTag nodeTag = details.getDefinition().toTag();
            if (details instanceof IParallelPatternDetails parallelDetails) {
                nodeTag.putLong("parallel", parallelDetails.getParallel());
            }
            nodeTag.putLong("planned", tree.plannedExecutions[i]);
            if (tree.childNodeIds[i].length > 0) {
                nodeTag.put("children", new IntArrayTag(tree.childNodeIds[i]));
            }
            nodes.add(nodeTag);
        }
        tag.put("nodes", nodes);
        return tag;
    }

    @Nullable
    private static CraftingTreePlan readTreePlan(CompoundTag tag, net.minecraft.world.level.Level level) {
        ListTag nodesTag = tag.getList("nodes", Tag.TAG_COMPOUND);
        int rawCount = nodesTag.size();
        if (rawCount == 0) return null;

        int[] remap = new int[rawCount];
        var patterns = new ObjectArrayList<IPatternDetails>(rawCount);
        var planned = new it.unimi.dsi.fastutil.longs.LongArrayList(rawCount);
        var rawChildren = new ObjectArrayList<int[]>(rawCount);

        for (int i = 0; i < rawCount; i++) {
            CompoundTag nodeTag = nodesTag.getCompound(i);
            var def = AEItemKey.fromTag(nodeTag);
            var details = PatternDetailsHelper.decodePattern(def, level);
            if (details == null) {
                remap[i] = -1;
                continue;
            }
            long parallel = nodeTag.getLong("parallel");
            if (parallel > 0) {
                details = IParallelPatternDetails.of(details, level, parallel);
            }
            remap[i] = patterns.size();
            patterns.add(details);
            planned.add(nodeTag.getLong("planned"));
            rawChildren.add(nodeTag.contains("children", Tag.TAG_INT_ARRAY) ? nodeTag.getIntArray("children") : EMPTY_INTS);
        }

        int n = patterns.size();
        if (n == 0) return null;

        int[][] children = new int[n][];
        var tmp = new IntArrayList(4);
        for (int i = 0; i < n; i++) {
            tmp.clear();
            for (int oldChild : rawChildren.get(i)) {
                if (oldChild >= 0 && oldChild < rawCount && remap[oldChild] >= 0) {
                    tmp.add(remap[oldChild]);
                }
            }
            children[i] = tmp.isEmpty() ? EMPTY_INTS : tmp.toIntArray();
        }

        tmp.clear();
        for (int oldRoot : tag.getIntArray("roots")) {
            if (oldRoot >= 0 && oldRoot < rawCount && remap[oldRoot] >= 0) {
                tmp.add(remap[oldRoot]);
            }
        }

        return new CraftingTreePlan(patterns.toArray(new IPatternDetails[0]), planned.toLongArray(), children, tmp.isEmpty() ? EMPTY_INTS : tmp.toIntArray());
    }

    @Nullable
    private static CraftingTreePlan buildFallbackTreePlan(Object2ObjectOpenHashMap<IPatternDetails, LongHolder> tasks, @Nullable GenericStack finalOutput) {
        int n = tasks.size();
        if (n == 0) return null;

        var patterns = new IPatternDetails[n];
        var planned = new long[n];
        var producersByKey = new AEKeyObjectMap<AEKey, IntArrayList>();
        int idx = 0;
        for (var it = tasks.object2ObjectEntrySet().fastIterator(); it.hasNext();) {
            var e = it.next();
            var pat = e.getKey();
            patterns[idx] = pat;
            planned[idx] = e.getValue().value;
            for (var out : pat.getOutputs()) {
                var list = producersByKey.computeIfAbsent(out.what(), k -> new IntArrayList(1));
                list.add(idx);
            }
            idx++;
        }

        var children = new int[n][];
        var inDegree = new int[n];
        var tmp = new IntArrayList(4);
        for (int i = 0; i < n; i++) {
            tmp.clear();
            for (var input : patterns[i].getInputs()) {
                for (var stack : input.getPossibleInputs()) {
                    var producers = producersByKey.get(stack.what());
                    if (producers == null) continue;
                    for (int p = 0, pn = producers.size(); p < pn; p++) {
                        int childId = producers.getInt(p);
                        if (childId != i && !tmp.contains(childId)) {
                            tmp.add(childId);
                            inDegree[childId]++;
                        }
                    }
                }
            }
            children[i] = tmp.isEmpty() ? new int[0] : tmp.toIntArray();
        }

        tmp.clear();
        if (finalOutput != null) {
            var rootList = producersByKey.get(finalOutput.what());
            if (rootList != null) {
                for (int i = 0, rn = rootList.size(); i < rn; i++) tmp.add(rootList.getInt(i));
            }
        }
        if (tmp.isEmpty()) {
            for (int i = 0; i < n; i++) {
                if (inDegree[i] == 0) tmp.add(i);
            }
            if (tmp.isEmpty()) tmp.add(0);
        }

        return new CraftingTreePlan(patterns, planned, children, tmp.toIntArray());
    }

    private static boolean isOrder(GenericStack finalOutput) {
        if (finalOutput == null) {
            return false;
        }
        return finalOutput.what() instanceof AEItemKey itemKey && (itemKey.getItem() == GTOItems.ORDER.get() || itemKey.getItem() == GTOItems.TEMP_ORDER.get());
    }
}

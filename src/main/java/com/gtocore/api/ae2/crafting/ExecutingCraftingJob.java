package com.gtocore.api.ae2.crafting;

import com.gtocore.common.data.GTOItems;

import com.gtolib.ae2.crafting2.model.PlannedTasks;
import com.gtolib.api.ae2.pattern.IParallelPatternDetails;

import net.minecraft.nbt.CompoundTag;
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

import com.gto.datasynclib.util.holder.LongHolder;
import com.gto.fastcollection.fastutil.O2LOpenCacheHashMap;
import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import com.google.common.math.LongMath;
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

    final O2OOpenCacheHashMap<IPatternDetails, TaskInputs> slotInputs = new O2OOpenCacheHashMap<>();
    final KeyCounter expectedOutputs = new KeyCounter();
    final AEKeyLongMap<AEKey> totalConsumed = new AEKeyLongMap<>();
    final AEKeyLongMap<AEKey> currentConsumed = new AEKeyLongMap<>();
    AEKeySet<AEKey> seenCandidates;

    void recordSubmission(ICraftingProvider provider, IPatternDetails pattern, long executions) {
        if (submitted == null) submitted = new Reference2ObjectOpenHashMap<>(1);
        submitted.computeIfAbsent(provider, ignored -> new Object2LongOpenHashMap<>(1)).addTo(pattern, executions);
    }

    final AEKeyObjectMap<AEKey, AEKeyLongMap<AEItemKey>> allocations = new AEKeyObjectMap<>();
    final O2OOpenCacheHashMap<IPatternDetails, AEKey> blockedBy = new O2OOpenCacheHashMap<>();
    final O2LOpenCacheHashMap<IPatternDetails> blockedVersion = new O2LOpenCacheHashMap<>();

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
                    var inner = e.getValue();
                    if (inner == null || inner.isEmpty()) return;
                    var map = new AEKeyLongMap<AEItemKey>(inner.size());
                    inner.object2LongEntrySet().fastForEach(pe -> map.insert(pe.getKey().getDefinition(), pe.getLongValue()));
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
            if (plan.patternTimes() instanceof PlannedTasks planned) {
                var slots = planned.copyInputs(key);
                if (slots != null) slotInputs.put(key, new TaskInputs(slots));
            }
            for (var output : key.getOutputs()) {
                var amount = LongMath.saturatedMultiply(output.amount(), value);
                tt.gtolib$addMaxItems(amount, output.what().getType());
            }
        });
        this.link = link;
        this.playerId = playerId;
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
                var slots = TaskInputs.read(item, details);
                if (slots != null) slotInputs.put(details, slots);
            }
        }

        if (data.contains("allocations", Tag.TAG_LIST)) {
            ListTag allocs = data.getList("allocations", Tag.TAG_COMPOUND);
            if (allocs.isEmpty()) return;
            var taskDefinitions = new AEKeySet<AEItemKey>(tasks.size());
            for (var task : tasks.keySet()) taskDefinitions.add(task.getDefinition());
            for (int i = 0; i < allocs.size(); i++) {
                CompoundTag alloc = allocs.getCompound(i);
                AEKey itemKey = AEKey.fromTagGeneric(alloc.getCompound("item"));
                if (itemKey == null) continue;
                ListTag pats = alloc.getList("patterns", Tag.TAG_COMPOUND);
                var patMap = new AEKeyLongMap<AEItemKey>(pats.size());
                for (int j = 0; j < pats.size(); j++) {
                    CompoundTag p = pats.getCompound(j);
                    long quota = p.getLong("quota");
                    var pdKey = AEItemKey.fromTag(p);
                    if (pdKey != null && taskDefinitions.contains(pdKey)) {
                        patMap.set(pdKey, quota);
                    }
                }
                if (!patMap.isEmpty()) {
                    this.allocations.put(itemKey, patMap);
                }
            }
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
            var slots = slotInputs.get(details);
            if (slots != null) slots.write(item);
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
            map.fastForEach((def, quota) -> {
                var ptag = def.toTag();
                ptag.putLong("quota", quota);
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

        return data;
    }

    private static boolean isOrder(GenericStack finalOutput) {
        if (finalOutput == null) {
            return false;
        }
        return finalOutput.what() instanceof AEItemKey itemKey && (itemKey.getItem() == GTOItems.ORDER.get() || itemKey.getItem() == GTOItems.TEMP_ORDER.get());
    }
}

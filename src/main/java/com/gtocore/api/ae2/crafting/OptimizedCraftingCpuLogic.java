package com.gtocore.api.ae2.crafting;

import com.gtocore.common.data.GTOItems;
import com.gtocore.integration.ae.CraftingCpuHelperExtended;
import com.gtocore.integration.ae.hooks.ICraftingWaitingIndex;

import com.gtolib.ae2.crafting2.logic.CraftingGraphCache;
import com.gtolib.ae2.pattern.ParallelAEProcessingPattern;
import com.gtolib.api.ae2.BlockingType;
import com.gtolib.api.ae2.IPatternProviderLogic;
import com.gtolib.api.ae2.PushBatch;
import com.gtolib.api.ae2.machine.PatternTargetSource;
import com.gtolib.api.ae2.pattern.IDetails;
import com.gtolib.api.ae2.pattern.IParallelPatternDetails;
import com.gtolib.api.wireless.energy.equipment.MachineMapCrafting;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;

import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.crafting.IPatternDetails;
import appeng.api.features.IPlayerRegistry;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.crafting.*;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.IPart;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.*;
import appeng.core.AEConfig;
import appeng.core.sync.network.NetworkHandler;
import appeng.core.sync.packets.CraftingJobStatusPacket;
import appeng.crafting.CraftingLink;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.crafting.execution.CraftingSubmitResult;
import appeng.crafting.execution.ElapsedTimeTracker;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.helpers.InterfaceLogicHost;
import appeng.helpers.patternprovider.MEStorageTarget;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.hooks.ticking.TickHandler;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.helpers.CraftingJobSource;
import appeng.me.service.CraftingService;
import appeng.me.storage.NetworkStorage;

import com.gto.datasynclib.util.holder.LongHolder;
import com.gto.fastcollection.fastutil.OpenCacheHashSet;

import com.google.common.collect.Multimaps;
import com.google.common.collect.SetMultimap;
import com.google.common.math.LongMath;
import com.suried.gtoutils.level.LoadedChunks;
import it.unimi.dsi.fastutil.objects.*;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.ObjLongConsumer;

public class OptimizedCraftingCpuLogic extends CraftingCpuLogic {

    private ExecutingCraftingJob job = null;

    private Consumer<AEKey> listener = null;
    private boolean mapCpuActive;

    private final TaskBatch batch = new TaskBatch();
    private final ObjLongConsumer<AEKey> storageReceipt = this::confirmDelivery;
    private final ReferenceOpenHashSet<ICraftingProvider> busyProviders = new ReferenceOpenHashSet<>();
    private final AEKeyLongMap<AEKey> stockVersions = new AEKeyLongMap<>();
    private long allocVersion;

    private final SetMultimap<AEKey, GlobalPos> pendingRequests = Multimaps.newSetMultimap(new AEKeyObjectMap<>(), OpenCacheHashSet::new);
    @Getter
    private final SetMultimap<AEKey, IPatternProviderLogic.PushResult> craftingResults = Multimaps.newSetMultimap(new AEKeyObjectMap<>(), ReferenceOpenHashSet::new);

    public OptimizedCraftingCpuLogic(CraftingCPUCluster cluster) {
        super(cluster);
    }

    @Override
    protected void postChange(AEKey what) {
        lastModifiedOnTick = TickHandler.instance().getCurrentTick();
        if (job != null && what != null) {
            stockVersions.addTo(what, 1);
        }
        if (listener != null) {
            listener.accept(what);
        }
    }

    @Override
    public ICraftingSubmitResult trySubmitJob(IGrid grid, ICraftingPlan plan, IActionSource src, ICraftingRequester requester) {
        if (this.job != null || !inventory.list.isEmpty()) return CraftingSubmitResult.CPU_BUSY;
        if (!cluster.isActive()) return CraftingSubmitResult.CPU_OFFLINE;
        if (cluster.getAvailableStorage() < plan.bytes()) return CraftingSubmitResult.CPU_TOO_SMALL;
        // 直接向集群提交的订单也必须在扣料前核对样板版本。
        if ((plan.patternTimes().isEmpty() && plan.emittedItems().isEmpty()) || !CraftingGraphCache.isCurrent(plan, grid.getCraftingService())) {
            return CraftingSubmitResult.INCOMPLETE_PLAN;
        }

        KeyCounter missingIng;
        try {
            if (AEConfig.instance().isAllowMissingCraftingJobs() && src.player().isPresent()) {
                missingIng = CraftingCpuHelperExtended.tryExtractInitialItemsIgnoreMissing(plan, grid, inventory, src);
            } else {
                var missingIngredient = CraftingCpuHelper.tryExtractInitialItems(plan, grid, inventory, src);
                if (missingIngredient != null) {
                    if (!inventory.list.isEmpty()) cluster.markDirty();
                    return CraftingSubmitResult.missingIngredient(missingIngredient);
                }
                missingIng = new KeyCounter();
            }
        } catch (Throwable t) {
            // 退料被网络拒收时，空闲 CPU 要在下次重试前保存余量。
            if (!inventory.list.isEmpty()) cluster.markDirty();
            throw t;
        }

        var playerId = src.player()
                .map(p -> p instanceof ServerPlayer serverPlayer ? IPlayerRegistry.getPlayerId(serverPlayer) : null)
                .orElse(null);
        var craftId = UUID.randomUUID();
        var linkCpu = new CraftingLink(CraftingCpuHelper.generateLinkData(craftId, requester == null, false), cluster);
        this.job = new ExecutingCraftingJob(plan, this::postChange, linkCpu, playerId, missingIng);
        this.stockVersions.clear();
        this.allocVersion++;
        registerAllWaiting(grid);
        MachineMapCrafting.markChanged(grid);
        this.job.followJob = src instanceof CraftingJobSource craftingSource && craftingSource.isFollowing();
        cluster.updateOutput(plan.finalOutput());
        cluster.markDirty();
        notifyJobOwner(job, CraftingJobStatusPacket.Status.STARTED);
        if (requester != null) {
            var linkReq = new CraftingLink(CraftingCpuHelper.generateLinkData(craftId, false, true), requester);

            var craftingService = (CraftingService) grid.getCraftingService();
            craftingService.addLink(linkCpu);
            craftingService.addLink(linkReq);

            return CraftingSubmitResult.successful(linkReq);
        } else {
            return CraftingSubmitResult.successful(null);
        }
    }

    @Override
    public void tickCraftingLogic(IEnergyService eg, CraftingService cc) {
        boolean active = cluster.isActive();
        if (this.job != null && mapCpuActive != active) {
            mapCpuActive = active;
            ((MachineMapCrafting.Updates) cc).gto$markMapCraftingChanged();
        }
        if (!active) return;
        cantStoreItems = false;
        if (this.job == null) {
            this.storeItems();
            if (!this.inventory.list.isEmpty()) {
                cantStoreItems = true;
            }
            return;
        }
        if (job.link.isCanceled()) {
            cancel();
            return;
        }

        if (executeCrafting(cluster.getCoProcessors(), cc, eg, cluster.getLevel()) != 0) {
            ((MachineMapCrafting.Updates) cc).gto$markMapCraftingChanged();
        } else {
            GenericStack stack = getFinalJobOutput();
            if (job != null && job.isOrder && stack != null) {
                // the job is crafting an order and is waiting for an order, which means its dependencies have been
                // crafted
                job.waitingFor.list.removeZeros();
                final var waitingFor = getWaitingFor(stack.what());
                if (waitingFor > 0) {
                    final var remainingAmount = job.remainingAmount - waitingFor;
                    // Simulate inserting final result with the same logic as CraftingCpuLogic.insert
                    if (remainingAmount <= 0) {
                        finishJob(true);
                        cluster.updateOutput(null);
                    } else {
                        cluster.updateOutput(new GenericStack(stack.what(), remainingAmount));
                    }
                } else if (job.waitingFor.list.isEmpty() && job.tasks.size() == 1 && stack.what() instanceof AEItemKey item && item.getItem() == GTOItems.TEMP_ORDER.asItem()) {
                    // Temp order item has no real pattern details, so if it's the only task left, and we're not waiting
                    // for anything, we can assume the job is done
                    finishJob(true);
                    cluster.updateOutput(null);
                }
            }
        }
    }

    private static void purgePatternEverywhere(AEKeyObjectMap<AEKey, AEKeyLongMap<AEItemKey>> allocations, AEItemKey patternDefinition) {
        if (allocations == null || allocations.isEmpty() || patternDefinition == null) return;
        for (var outIt = allocations.reference2ObjectEntrySet().fastIterator(); outIt.hasNext();) {
            var out = outIt.next();
            var inner = out.getValue();
            if (inner == null || inner.isEmpty()) {
                outIt.remove();
                continue;
            }
            inner.remove(patternDefinition);
            if (inner.isEmpty()) {
                outIt.remove();
            }
        }
    }

    private int executeCrafting(int maxPatterns, CraftingService craftingService, IEnergyService energyService, Level level) {
        var job = this.job;
        if (job == null || job.paused) return 0;

        var batch = this.batch;
        batch.start(job, energyService, maxPatterns);
        var it = job.tasks.object2ObjectEntrySet().fastIterator();

        taskLoop:
        while (it.hasNext()) {
            var task = it.next();
            var progress = task.getValue();
            if (progress.value <= 0) {
                var finishedPattern = task.getKey();
                job.slotInputs.remove(finishedPattern);
                job.blockedBy.remove(finishedPattern);
                job.blockedVersion.removeLong(finishedPattern);
                it.remove();
                continue;
            }

            var pattern = task.getKey();
            var blocker = job.blockedBy.get(pattern);
            if (blocker != null) {
                if (job.blockedVersion.getLong(pattern) == stockVersions.getLong(blocker) + allocVersion) continue;
                job.blockedBy.remove(pattern);
                job.blockedVersion.removeLong(pattern);
            }

            batch.slots = job.slotInputs.get(pattern);
            boolean canDownscale = pattern instanceof IParallelPatternDetails;
            long maxParallel = pattern instanceof ParallelAEProcessingPattern processing ? batch.limitProcessingParallel(processing, progress.value) :
                    canDownscale && progress.value > 1 ? (batch.slots == null ? getMaxParallel(progress.value, pattern, inventory.list.getMap()) :
                            batch.slots.limit(pattern, inventory.list, progress.value, level)) : 1;
            if (maxParallel == 0) continue;
            var targetOutputKey = pattern.getPrimaryOutput().what();
            batch.begin(it, progress);
            long preparedParallel = 0;
            for (ICraftingProvider iCraftingProvider : craftingService.getProviders(pattern)) {
                if (busyProviders.contains(iCraftingProvider)) continue;
                if (iCraftingProvider.isBusy()) {
                    busyProviders.add(iCraftingProvider);
                    continue;
                }

                long parallel = maxParallel;
                if (canDownscale && iCraftingProvider instanceof PatternProviderLogic ppLogic && iCraftingProvider instanceof IPatternProviderLogic logic) {
                    parallel = limitPatternProviderParallel(ppLogic, logic, pattern, parallel, level);
                    if (parallel == 0) {
                        this.craftingResults.put(targetOutputKey, IPatternProviderLogic.PushResult.NOWHERE_TO_PUSH);
                        continue;
                    }
                }

                IPatternProviderLogic.PushResult lastFailure = null;
                boolean outOfPower = false;
                while (parallel >= 1) {
                    if (parallel != preparedParallel) {
                        batch.returnInputs();
                        preparedParallel = parallel;
                        batch.prepare(pattern, parallel);
                    }
                    if (batch.inputs() == null) {
                        preparedParallel = 0;
                        break;
                    }
                    if (!batch.fitPower(pattern)) {
                        outOfPower = true;
                        break;
                    }
                    preparedParallel = batch.parallel;
                    var inputs = batch.inputs();
                    var details = batch.details();
                    long activeParallel = batch.parallel;

                    long remainingBeforePush = progress.value;
                    if (iCraftingProvider instanceof IPatternProviderLogic logic) {
                        var result = logic.gtolib$pushPattern(batch);
                        if (this.job != job) {
                            batch.halt(TaskBatch.STOP_ALL);
                            break taskLoop;
                        }
                        if (result != IPatternProviderLogic.PushResult.PATTERN_DOES_NOT_EXIST) {
                            this.pendingRequests.put(targetOutputKey, logic.gto$getPos());
                        }
                        if (!result.success()) {
                            lastFailure = result;
                            if (canDownscale && activeParallel > 1 && canRetrySmaller(result)) {
                                parallel = activeParallel >>> 1;
                                continue;
                            }
                            break;
                        }
                        this.craftingResults.removeAll(targetOutputKey);
                        this.craftingResults.put(targetOutputKey, result);
                        cluster.markDirty();
                    } else if (iCraftingProvider.pushPattern(details, inputs)) {
                        if (this.job != job) {
                            batch.halt(TaskBatch.STOP_ALL);
                            break taskLoop;
                        }
                        while (batch.next(!iCraftingProvider.isBusy())) {
                            if (!iCraftingProvider.pushPattern(batch.details(), batch.inputs())) break;
                            if (this.job != job) {
                                batch.halt(TaskBatch.STOP_ALL);
                                break taskLoop;
                            }
                        }
                        if (this.job != job) {
                            batch.halt(TaskBatch.STOP_ALL);
                            break taskLoop;
                        }
                        this.craftingResults.removeAll(targetOutputKey);
                        this.craftingResults.put(targetOutputKey, IPatternProviderLogic.PushResult.SUCCESS);
                        cluster.markDirty();
                        if (iCraftingProvider instanceof BlockEntity be) {
                            this.pendingRequests.put(targetOutputKey, GlobalPos.of(be.getLevel().dimension(), be.getBlockPos()));
                        } else if (iCraftingProvider instanceof MetaMachine mm) {
                            this.pendingRequests.put(targetOutputKey, GlobalPos.of(mm.getLevel().dimension(), mm.getPos()));
                        }
                    } else {
                        if (canDownscale && activeParallel > 1) {
                            parallel = activeParallel >>> 1;
                            continue;
                        }
                        break;
                    }
                    lastFailure = null;
                    job.recordSubmission(iCraftingProvider, pattern, remainingBeforePush - progress.value);
                    if (batch.slots != null && progress.value <= 0) job.slotInputs.remove(pattern);
                    if (batch.stop == TaskBatch.STOP_ALL) break taskLoop;
                    if (batch.stop == TaskBatch.STOP_TASK) continue taskLoop;
                    break;
                }

                if (outOfPower) break;
                if (lastFailure != null) {
                    this.craftingResults.put(targetOutputKey, lastFailure);
                }
                if (batch.stop == TaskBatch.NEXT_PROVIDER) {
                    batch.stop = TaskBatch.GO;
                    preparedParallel = 0;
                    continue;
                }
                if (batch.inputs() == null) break;
                if (batch.slots != null) preparedParallel = 0;
            }

            batch.returnInputs();
        }

        busyProviders.clear();
        return batch.finish();
    }

    private static boolean canRetrySmaller(IPatternProviderLogic.PushResult result) {
        return result == IPatternProviderLogic.PushResult.NOWHERE_TO_PUSH || result == IPatternProviderLogic.PushResult.REJECTED;
    }

    private long limitPatternProviderParallel(PatternProviderLogic ppLogic, IPatternProviderLogic logic, IPatternDetails pattern, long parallel, Level level) {
        if (!pattern.supportsPushInputsToExternalInventory()) return parallel;
        var host = findProviderHost(ppLogic, logic, level);
        if (host == null) return parallel;
        var blocking = logic.gtolib$getBlocking();
        var grid = ppLogic.getGrid();
        long minFit = Long.MAX_VALUE;
        boolean sawTarget = false;
        for (Direction dir : host.getTargets()) {
            var node = host instanceof IPart part ? part.getGridNode() : host instanceof IInWorldGridNodeHost nodeHost ? nodeHost.getGridNode(dir) : null;
            if (node != null) {
                var conn = node.getInWorldConnections().get(dir);
                if (conn != null) {
                    var other = conn.getOtherSide(node).getOwner();
                    if (other instanceof PatternProviderLogicHost || (other instanceof InterfaceLogicHost && grid != null && grid.equals(conn.getOtherSide(node).getGrid()))) {
                        continue;
                    }
                }
            }
            var cache = ppLogic.getTargetCache(dir);
            var target = cache.find();
            var adjBe = cache.targetBlockEntity();
            if (adjBe instanceof MetaMachineBlockEntity mbe && mbe.metaMachine instanceof PatternTargetSource source) {
                var targets = source.patternTargets(dir.getOpposite(), cluster.getSrc());
                if (targets != null) {
                    for (var pt : targets) {
                        if (pt == null) continue;
                        var storage = pt.storage();
                        if (blocking == BlockingType.ALL && storage.containsAny(null)) continue;
                        sawTarget = true;
                        long fit = targetFitParallel(storage, pattern, parallel);
                        if (fit > 0 && fit < minFit) minFit = fit;
                    }
                    continue;
                }
            }
            if (target == null) continue;
            if (blocking == BlockingType.ALL && target.containsAny(null)) continue;
            sawTarget = true;
            long fit = targetFitParallel(target, pattern, parallel);
            if (fit > 0 && fit < minFit) minFit = fit;
        }
        if (!sawTarget) return parallel;
        return minFit == Long.MAX_VALUE ? 0 : minFit;
    }

    @Nullable
    private static PatternProviderLogicHost findProviderHost(PatternProviderLogic ppLogic, IPatternProviderLogic logic, Level level) {
        var gpos = logic.gto$getPos();
        Level targetLevel = level.dimension() == gpos.dimension() ? level : level.getServer() != null ? level.getServer().getLevel(gpos.dimension()) : null;
        if (targetLevel == null) return null;
        var be = LoadedChunks.blockEntity(targetLevel, gpos.pos());
        if (be instanceof PatternProviderLogicHost host && host.getLogic() == ppLogic) return host;
        if (be instanceof IPartHost partHost) {
            for (Direction dir : Direction.values()) {
                if (partHost.getPart(dir) instanceof PatternProviderLogicHost host && host.getLogic() == ppLogic) {
                    return host;
                }
            }
        }
        return null;
    }

    private static long targetFitParallel(MEStorageTarget target, IPatternDetails pattern, long parallel) {
        long fit = parallel;
        for (var input : pattern.getInputs()) {
            var possible = input.getPossibleInputs();
            if (possible.length == 0) continue;
            long perCraft = input.getMultiplier();
            if (perCraft <= 0) continue;
            long bestByInput = 0;
            long bestAccepted = 0;
            for (var candidate : possible) {
                long unit = candidate.amount() * perCraft;
                if (unit <= 0) continue;
                long want = fit > Long.MAX_VALUE / unit ? Long.MAX_VALUE : fit * unit;
                long ins = target.insert(candidate.what(), want, Actionable.SIMULATE);
                if (ins > bestAccepted) bestAccepted = ins;
                long byCand = ins / unit;
                if (byCand > bestByInput) bestByInput = byCand;
                if (bestByInput >= fit) break;
            }
            if (bestByInput == 0) {
                if (bestAccepted == 0 || target.containsAny(null)) return 0;
                fit = 1;
            } else if (bestByInput < fit) {
                fit = bestByInput;
            }
        }
        return fit;
    }

    private final class TaskBatch extends PushBatch {

        private static final byte GO = 0;
        private static final byte STOP_TASK = 1;
        private static final byte STOP_ALL = 2;
        private static final byte NEXT_PROVIDER = 3;

        private ExecutingCraftingJob job;
        private IEnergyService energy;
        private Iterator<?> tasks;
        private LongHolder progress;
        private TaskInputs slots;
        private long parallel;
        private boolean oneShot;
        private double power;
        private int maxPatterns;
        private int pushed;
        private byte stop;

        private void start(ExecutingCraftingJob job, IEnergyService energy, int maxPatterns) {
            this.job = job;
            this.energy = energy;
            this.maxPatterns = maxPatterns;
            this.pushed = 0;
        }

        private void begin(Iterator<?> tasks, LongHolder progress) {
            this.tasks = tasks;
            this.progress = progress;
            this.stop = GO;
        }

        private long limitProcessingParallel(ParallelAEProcessingPattern pattern, long parallel) {
            var stock = inventory.list.getMap();
            var definition = pattern.getDefinition();
            boolean allocate = !job.allocations.isEmpty();
            for (var input : pattern.getInputs()) {
                var key = input.getPossibleInputs()[0].what();
                long perCraft = input.getMultiplier();
                if (perCraft <= 0) return 0;
                long inStock = stock.getAmount(key);
                var allocations = allocate ? job.allocations.get(key) : null;
                long available = allocations == null ? inStock : Math.min(inStock, getAllocationQuota(allocations, definition, inStock));
                parallel = Math.min(parallel, available / perCraft);
                if (parallel == 0) {
                    if (inStock >= perCraft) {
                        craftingResults.put(pattern.getPrimaryOutput().what(), IPatternProviderLogic.PushResult.INSUFFICIENT_PRIORITY);
                    }
                    job.blockedBy.put(pattern, key);
                    job.blockedVersion.put(pattern, stockVersions.getLong(key) + allocVersion);
                    return 0;
                }
            }
            return parallel;
        }

        private void prepare(IPatternDetails pattern, long requestedParallel) {
            this.oneShot = pattern instanceof IParallelPatternDetails;
            var details = pattern;
            if (pattern instanceof IParallelPatternDetails parallelPattern &&
                    (requestedParallel > 1 || parallelPattern.getParallel() != requestedParallel)) {
                var scaled = parallelPattern.getCopy();
                scaled.parallel(requestedParallel);
                details = scaled;
            }
            job.expectedOutputs.clear();
            var inputs = extractPatternInputs(details, inventory, job.expectedOutputs, slots, cluster.getLevel());
            // 多个可替代槽可能共用同一份库存。提取失败已退回原料，缩小副本的批量重试。
            if (inputs == null && details instanceof IParallelPatternDetails scaled && !(pattern instanceof ParallelAEProcessingPattern)) {
                while (inputs == null && requestedParallel > 1) {
                    requestedParallel >>>= 1;
                    scaled.parallel(requestedParallel);
                    inputs = extractPatternInputs(details, inventory, job.expectedOutputs, slots, cluster.getLevel());
                }
            }
            if (inputs == null) return;

            while (!job.allocations.isEmpty()) {
                long allowed = limitByAllocation(details, inputs, requestedParallel);
                if (allowed == requestedParallel) break;
                CraftingCpuHelper.reinjectPatternInputs(inventory, inputs);
                job.expectedOutputs.clear();
                if (allowed <= 0 || !(details instanceof IParallelPatternDetails scaled) || scaled.getParallel() <= 1) {
                    craftingResults.put(pattern.getPrimaryOutput().what(), IPatternProviderLogic.PushResult.INSUFFICIENT_PRIORITY);
                    return;
                }
                requestedParallel = allowed;
                scaled.parallel(allowed);
                inputs = extractPatternInputs(details, inventory, job.expectedOutputs, slots, cluster.getLevel());
                if (inputs == null) return;
            }
            this.details = details;
            this.inputs = inputs;
            this.parallel = requestedParallel;
            if (slots != null) slots.prepare(inputs);
        }

        private long limitByAllocation(IPatternDetails pattern, KeyCounter[] inputs, long parallel) {
            job.currentConsumed.clear();
            for (var input : inputs) {
                for (var entry : input) {
                    job.currentConsumed.insert(entry.getKey(), entry.getLongValue());
                }
            }
            if (pattern instanceof ParallelAEProcessingPattern) return parallel;
            long allowed = parallel;
            var definition = pattern.getDefinition();
            for (var consumed : job.currentConsumed) {
                var allocations = job.allocations.get(consumed.getKey());
                if (allocations == null || allocations.isEmpty()) continue;
                long quota = getAllocationQuota(allocations, definition, inventory.list.get(consumed.getKey()) + consumed.getLongValue());
                if (quota <= 0) return 0;
                this.oneShot = true;
                if (consumed.getLongValue() <= quota) continue;
                // 替代料不一定均分到每次合成，缩批后按重新取出的实际总量复查。
                long perCraft = Math.max(1, consumed.getLongValue() / parallel);
                allowed = Math.min(allowed, Math.min(parallel - 1, quota / perCraft));
            }
            return allowed;
        }

        private static long getAllocationQuota(AEKeyLongMap<AEItemKey> allocations, AEItemKey definition, long stock) {
            long own = allocations.getAmount(definition);
            if (own > 0) return own;
            for (var entry : allocations) {
                if (entry.getLongValue() >= stock) return 0;
                stock -= entry.getLongValue();
            }
            return stock;
        }

        private void returnInputs() {
            if (inputs == null) return;
            if (slots == null) CraftingCpuHelper.reinjectPatternInputs(inventory, inputs);
            else slots.rollback(inventory);
            inputs = null;
            job.expectedOutputs.clear();
        }

        private boolean fitPower(IPatternDetails pattern) {
            while (inputs != null) {
                power = CraftingCpuHelper.calculatePatternPower(inputs);
                if (power <= 0) return true;
                double available = energy.extractAEPower(power, Actionable.SIMULATE, PowerMultiplier.CONFIG);
                if (available >= power - 0.01) return true;
                long reduced = Math.min(parallel - 1, (long) (available * parallel / power));
                if (reduced <= 0) return false;
                // 缩批后替代原料可能变化，按实际取料重新核算能耗。
                returnInputs();
                prepare(pattern, reduced);
            }
            return false;
        }

        private int finish() {
            job = null;
            energy = null;
            tasks = null;
            progress = null;
            slots = null;
            details = null;
            inputs = null;
            return pushed;
        }

        private boolean halt(byte reason) {
            stop = reason;
            inputs = null;
            return false;
        }

        @Override
        public boolean next() {
            return next(true);
        }

        private boolean next(boolean prepareNext) {
            var job = this.job;
            if (power > 0) {
                energy.extractAEPower(power, Actionable.MODULATE, PowerMultiplier.CONFIG);
            }
            pushed++;
            if (OptimizedCraftingCpuLogic.this.job != job) return halt(STOP_ALL);

            var waitingIndex = getWaitingIndex(cluster.getGrid());
            for (var expectedOutput : job.expectedOutputs) {
                var key = expectedOutput.getKey();
                job.waitingFor.insert(key, expectedOutput.getLongValue(), Actionable.MODULATE);
                if (waitingIndex != null) waitingIndex.gto$addWaiting(key, cluster);
            }

            if (!job.allocations.isEmpty()) {
                var detailsDef = details.getDefinition();
                boolean purge = false;
                for (var ce : job.currentConsumed) {
                    var map = job.allocations.get(ce.getKey());
                    if (map == null || map.isEmpty()) continue;
                    long q = map.getAmount(detailsDef);
                    if (q > 0) {
                        long newQ = q - ce.getLongValue();
                        if (newQ <= 0) {
                            purge = true;
                        } else {
                            map.set(detailsDef, newQ);
                        }
                        allocVersion++;
                    }
                }
                if (purge) {
                    purgePatternEverywhere(job.allocations, detailsDef);
                    allocVersion++;
                }
            }

            if (slots != null) slots.commit();
            progress.value -= parallel;
            boolean done = progress.value <= 0;
            if (done) tasks.remove();
            if (pushed > maxPatterns) return halt(STOP_ALL);
            if (done || oneShot) return halt(STOP_TASK);
            if (!prepareNext) return halt(NEXT_PROVIDER);

            // 上一批已交付，下一批可能换料，必须按新输入重新核对配额。
            inputs = null;
            prepare(details, 1);
            if (inputs == null) return halt(STOP_TASK);
            if (!fitPower(details)) {
                returnInputs();
                return halt(STOP_TASK);
            }
            return true;
        }
    }

    @Override
    public long insert(AEKey what, long amount, Actionable type) {
        if (what == null || job == null)
            return 0;

        amount = job.waitingFor.extract(what, amount, Actionable.SIMULATE);
        if (amount <= 0) return 0;
        long inserted = what.matches(job.finalOutput) ? job.link.insert(what, amount, type) : amount;
        // 模拟与实收均为本网络预留份额，子网只能分配剩余部分。
        if (inserted < amount) {
            var grid = cluster.getGrid();
            if (grid != null && grid.getStorageService().getInventory() instanceof NetworkStorage storage) {
                storage.confirmCraftingOnStorage(amount - inserted, storageReceipt, type);
            }
        }
        if (type == Actionable.MODULATE && inserted > 0) confirmDelivery(what, inserted);
        return inserted;
    }

    private void confirmDelivery(AEKey what, long amount) {
        if (job == null) return;
        amount = job.waitingFor.extract(what, amount, Actionable.MODULATE);
        if (amount <= 0) return;
        if (job.waitingFor.list.get(what) <= 0) {
            this.pendingRequests.removeAll(what);
            var waitingIndex = getWaitingIndex(cluster.getGrid());
            if (waitingIndex != null) waitingIndex.gto$removeWaiting(what, cluster);
        }
        job.tt.gtolib$decrementItems(amount, what.getType());
        cluster.markDirty();
        MachineMapCrafting.markChanged(cluster.getGrid());
        if (!what.matches(job.finalOutput)) {
            inventory.insert(what, amount, Actionable.MODULATE);
            return;
        }
        job.remainingAmount = Math.max(0, job.remainingAmount - amount);
        if (job.remainingAmount == 0) {
            finishJob(true);
            cluster.updateOutput(null);
        } else {
            cluster.updateOutput(new GenericStack(job.finalOutput.what(), job.remainingAmount));
        }
    }

    @Override
    public void cancel() {
        if (job == null) return;
        cluster.updateOutput(null);
        finishJob(false);
    }

    public void setPaused(boolean paused) {
        if (this.job != null && this.job.paused != paused) {
            this.job.paused = paused;
            cluster.markDirty();
            MachineMapCrafting.markChanged(cluster.getGrid());
        }
    }

    private void storeItems() {
        if (this.inventory.list.isEmpty()) return;

        var g = cluster.getGrid();
        if (g == null) return;

        var storage = g.getStorageService().getInventory();

        for (var entry : this.inventory.list) {
            postChange(entry.getKey());
            var inserted = storage.insert(entry.getKey(), entry.getLongValue(), Actionable.MODULATE, cluster.getSrc());

            entry.setValue(entry.getLongValue() - inserted);
        }
        this.inventory.list.removeZeros();

        cluster.markDirty();
    }

    @Override
    public boolean hasJob() {
        return this.job != null;
    }

    public long getJobStartedAt() {
        return job == null ? 0 : job.startedAt;
    }

    public long getJobUsedBytes() {
        return job == null ? -1 : job.usedBytes;
    }

    @Override
    public GenericStack getFinalJobOutput() {
        return this.job != null ? this.job.finalOutput : null;
    }

    @Override
    public ElapsedTimeTracker getElapsedTimeTracker() {
        if (this.job != null) {
            return this.job.timeTracker;
        } else {
            return new ElapsedTimeTracker();
        }
    }

    @Override
    public void readFromNBT(CompoundTag data) {
        unregisterAllWaiting(cluster.getGrid());
        this.job = null;
        this.pendingRequests.clear();
        this.craftingResults.clear();
        this.stockVersions.clear();
        this.allocVersion++;
        this.inventory.readFromNBT(data.getList("inventory", 10));
        if (data.contains("job")) {
            this.job = new ExecutingCraftingJob(data.getCompound("job"), this::postChange, this);
            if (job.finalOutput == null) {
                this.job = null;
            } else {
                registerAllWaiting(cluster.getGrid());
                cluster.updateOutput(new GenericStack(job.finalOutput.what(), job.remainingAmount));
                return;
            }
        }
        cluster.updateOutput(null);
    }

    @Override
    public void writeToNBT(CompoundTag data) {
        data.put("inventory", this.inventory.writeToNBT());
        if (this.job != null) {
            data.put("job", this.job.writeToNBT());
        }
    }

    @Override
    public ICraftingLink getLastLink() {
        if (this.job != null) {
            return this.job.link;
        }
        return null;
    }

    @Override
    public void addListener(Consumer<AEKey> listener) {
        this.listener = listener;
    }

    @Override
    public void removeListener(Consumer<AEKey> listener) {
        this.listener = null;
    }

    @Override
    public long getWaitingFor(AEKey template) {
        if (this.job != null) {
            return this.job.waitingFor.extract(template, Long.MAX_VALUE, Actionable.SIMULATE);
        }
        return 0;
    }

    @Override
    public void getAllWaitingFor(Set<AEKey> waitingFor) {
        if (this.job != null) {
            for (var entry : this.job.waitingFor.list) {
                waitingFor.add(entry.getKey());
            }
        }
    }

    @Override
    public long getPendingOutputs(AEKey template) {
        long count = 0;
        if (this.job != null) {
            for (ObjectIterator<Object2ObjectMap.Entry<IPatternDetails, LongHolder>> it = job.tasks.object2ObjectEntrySet().fastIterator(); it.hasNext();) {
                var entry = it.next();
                for (var output : entry.getKey().getOutputs()) {
                    if (template.matches(output)) {
                        count = LongMath.saturatedAdd(count, LongMath.saturatedMultiply(output.amount(), entry.getValue().value));
                    }
                }
            }
        }
        return count;
    }

    public Set<GlobalPos> getPendingRequests(AEKey template) {
        return this.pendingRequests.get(template);
    }

    @FunctionalInterface
    public interface ProviderTaskConsumer {

        void accept(IPatternDetails pattern, long remaining, long submitted);
    }

    public void forEachProviderTask(ICraftingProvider provider, OpenCacheHashSet<IPatternDetails> mountedPatterns, ProviderTaskConsumer consumer) {
        var currentJob = job;
        if (currentJob == null) return;
        var submitted = currentJob.submitted == null ? null : currentJob.submitted.get(provider);
        for (var pattern : mountedPatterns) {
            var task = currentJob.tasks.get(pattern);
            if (task != null && task.value > 0) {
                consumer.accept(pattern, task.value, submitted == null ? 0 : submitted.getLong(pattern));
            }
        }
        if (submitted == null) return;
        for (var it = submitted.object2LongEntrySet().fastIterator(); it.hasNext();) {
            var entry = it.next();
            var pattern = entry.getKey();
            var task = currentJob.tasks.get(pattern);
            if (task == null || task.value <= 0 || !mountedPatterns.contains(pattern)) {
                consumer.accept(pattern, 0, entry.getLongValue());
            }
        }
    }

    @Override
    public void getAllItems(KeyCounter out) {
        out.addAll(this.inventory.list);
        if (this.job != null) {
            out.addAll(job.waitingFor.list);
            for (ObjectIterator<Object2ObjectMap.Entry<IPatternDetails, LongHolder>> it = job.tasks.object2ObjectEntrySet().fastIterator(); it.hasNext();) {
                var entry = it.next();
                for (var output : entry.getKey().getOutputs()) {
                    out.add(output.what(), LongMath.saturatedMultiply(output.amount(), entry.getValue().value));
                }
            }
        }
    }

    private void finishJob(boolean success) {
        if (success) {
            job.link.markDone();
        } else {
            job.link.cancel();
        }

        unregisterAllWaiting(cluster.getGrid());
        job.waitingFor.clear();
        for (ObjectIterator<Object2ObjectMap.Entry<IPatternDetails, LongHolder>> it = job.tasks.object2ObjectEntrySet().fastIterator(); it.hasNext();) {
            for (var output : it.next().getKey().getOutputs()) {
                postChange(output.what());
            }
        }

        notifyJobOwner(job, success ? CraftingJobStatusPacket.Status.FINISHED : CraftingJobStatusPacket.Status.CANCELLED);

        this.job = null;
        MachineMapCrafting.markChanged(cluster.getGrid());

        this.pendingRequests.clear();
        this.craftingResults.clear();
        this.stockVersions.clear();
        this.allocVersion++;

        this.storeItems();
    }

    private void notifyJobOwner(ExecutingCraftingJob job, CraftingJobStatusPacket.Status status) {
        this.lastModifiedOnTick = TickHandler.instance().getCurrentTick();

        var playerId = job.playerId;
        if (playerId == null) {
            return;
        }

        var server = cluster.getLevel().getServer();
        var connectedPlayer = IPlayerRegistry.getConnected(server, playerId);
        if (connectedPlayer != null) {
            var jobId = job.link.getCraftingID();
            NetworkHandler.instance().sendTo(
                    new CraftingJobStatusPacket(
                            jobId,
                            job.finalOutput.what(),
                            job.finalOutput.amount(),
                            job.remainingAmount,
                            status,
                            job.timeTracker.getElapsedTime(),
                            job.followJob),
                    connectedPlayer);
        }
    }

    static KeyCounter[] extractPatternInputs(IPatternDetails details, ListCraftingInventory sourceInv, KeyCounter expectedOutputs, TaskInputs slots, Level level) {
        var inputs = details.getInputs();
        KeyCounter[] inputHolder = getInputHolder((IDetails) details);
        boolean found = true;

        var counter = sourceInv.list;
        for (int x = 0; x < inputs.length; x++) {
            var list = inputHolder[x];
            var input = inputs[x];
            var possibleInputs = input.getPossibleInputs();
            if (slots != null) {
                if (!slots.extract(x, possibleInputs[0].amount() * input.getMultiplier(), input, level, sourceInv, list)) {
                    found = false;
                    break;
                }
                continue;
            }
            boolean combineSubstitutes = possibleInputs.length > 1 && hasSameTemplateAmount(possibleInputs);
            long remaining = input.getMultiplier();
            if (combineSubstitutes) {
                remaining *= possibleInputs[0].amount();
            }
            for (var stack : possibleInputs) {
                if (!counter.contains(stack.what())) continue;
                long amount = combineSubstitutes ? 1 : stack.amount();
                long toExtract = amount * remaining;
                if (amount > 1) {
                    long sim = sourceInv.extract(stack.what(), toExtract, Actionable.SIMULATE);
                    toExtract = (sim / amount) * amount;
                    if (toExtract == 0) continue;
                }
                var extracted = sourceInv.extract(stack.what(), toExtract, Actionable.MODULATE);
                if (extracted == 0) continue;
                list.add(stack.what(), extracted);
                remaining -= (extracted / amount);
                if (remaining == 0) break;
            }

            if (remaining > 0) {
                found = false;
                break;
            }
        }

        if (!found) {
            CraftingCpuHelper.reinjectPatternInputs(sourceInv, inputHolder);
            return null;
        }

        for (var output : details.getOutputs()) {
            expectedOutputs.add(output.what(), output.amount());
        }

        return inputHolder;
    }

    private long getMaxParallel(long maxParallel, IPatternDetails details, AEKeyLongMap<AEKey> sourceInv) {
        if (sourceInv.isEmpty()) return 0;
        var inputs = details.getInputs();
        var singleRequired = job.totalConsumed;
        singleRequired.clear();
        for (IPatternDetails.IInput input : inputs) {
            var possible = input.getPossibleInputs();
            if (possible.length == 1) {
                var stack = possible[0];
                long perCraft = stack.amount() * input.getMultiplier();
                if (inputs.length == 1) {
                    return Math.min(maxParallel, sourceInv.getAmount(stack.what()) / perCraft);
                }
                singleRequired.insert(stack.what(), perCraft);
                continue;
            }
            long extracted = 0;
            var seen = job.seenCandidates;
            if (seen == null) job.seenCandidates = seen = new AEKeySet<>(possible.length);
            else seen.clear();
            for (var stack : possible) {
                if (seen.add(stack.what())) {
                    extracted = LongMath.saturatedAdd(extracted, sourceInv.getAmount(stack.what()) / stack.amount());
                }
            }
            maxParallel = Math.min(maxParallel, extracted / input.getMultiplier());
            if (maxParallel < 1) {
                return 0;
            }
        }
        for (var entry : singleRequired) {
            maxParallel = Math.min(maxParallel, sourceInv.getAmount(entry.getKey()) / entry.getLongValue());
            if (maxParallel < 1) return 0;
        }
        return maxParallel;
    }

    private static boolean hasSameTemplateAmount(GenericStack[] inputs) {
        long amount = inputs[0].amount();
        for (int i = 1; i < inputs.length; i++) {
            if (inputs[i].amount() != amount) return false;
        }
        return true;
    }

    private static KeyCounter[] getInputHolder(IDetails details) {
        int length = details.getInputs().length;
        var inputHolder = new KeyCounter[length];
        var ih = details.gtolib$getInputHolder();
        for (int x = 0; x < length; x++) {
            var kc = ih[x];
            kc.clear();
            inputHolder[x] = kc;
        }
        return inputHolder;
    }

    public boolean isPaused() {
        if (this.job != null) {
            return this.job.paused;
        }
        return false;
    }

    private static ICraftingWaitingIndex getWaitingIndex(IGrid grid) {
        return grid != null && grid.getCraftingService() instanceof ICraftingWaitingIndex index ? index : null;
    }

    private void registerAllWaiting(IGrid grid) {
        var index = getWaitingIndex(grid);
        if (index == null || this.job == null) return;
        for (var entry : this.job.waitingFor.list) {
            if (entry.getLongValue() > 0) {
                index.gto$addWaiting(entry.getKey(), cluster);
            }
        }
    }

    private void unregisterAllWaiting(IGrid grid) {
        var index = getWaitingIndex(grid);
        if (index == null || this.job == null) return;
        for (var entry : this.job.waitingFor.list) {
            index.gto$removeWaiting(entry.getKey(), cluster);
        }
    }
}

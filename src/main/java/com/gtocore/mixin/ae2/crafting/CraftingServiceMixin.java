package com.gtocore.mixin.ae2.crafting;

import com.gtocore.integration.ae.hooks.ICraftingWaitingIndex;
import com.gtocore.integration.ae.hooks.ITemporaryCraftableService;

import com.gtolib.ae2.crafting2.logic.CraftingGraphCache;
import com.gtolib.api.ae2.crafting.OptimizedCalculation;
import com.gtolib.api.machine.impl.part.CraftingInterfacePartMachine;
import com.gtolib.api.wireless.energy.equipment.MachineMapCrafting;
import com.gtolib.utils.GTOUtils;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyObjectMap;
import appeng.api.stacks.AEKeySet;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.crafting.CraftingLink;
import appeng.crafting.CraftingLinkNexus;
import appeng.crafting.execution.CraftingSubmitResult;
import appeng.hooks.ticking.TickHandler;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.service.CraftingService;
import appeng.me.service.helpers.NetworkCraftingProviders;

import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;
import java.util.concurrent.Future;

@Mixin(CraftingService.class)
public abstract class CraftingServiceMixin implements ICraftingWaitingIndex, MachineMapCrafting.Updates {

    @Shadow(remap = false)
    @Final
    private IGrid grid;

    @Mutable
    @Shadow(remap = false)
    @Final
    public ReferenceOpenHashSet<CraftingCPUCluster> craftingCPUClusters;

    @Mutable
    @Shadow(remap = false)
    @Final
    private O2OOpenCacheHashMap<UUID, CraftingLinkNexus> craftingLinks;

    @Shadow(remap = false)
    private boolean updateList;

    @Shadow(remap = false)
    @Final
    private NetworkCraftingProviders craftingProviders;

    @Unique
    private long gto$mapCraftingRevision;
    @Unique
    private CraftingGraphCache gto$graphCache;
    @Unique
    private final AEKeyObjectMap<AEKey, ReferenceArrayList<CraftingCPUCluster>> gto$waitingCpus = new AEKeyObjectMap<>();

    @Override
    public long gto$getMapCraftingRevision() {
        return gto$mapCraftingRevision;
    }

    @Override
    public void gto$markMapCraftingChanged() {
        gto$mapCraftingRevision++;
    }

    @Override
    public void gto$addWaiting(AEKey what, CraftingCPUCluster cpu) {
        var list = gto$waitingCpus.get(what);
        if (list == null) {
            list = new ReferenceArrayList<>(2);
            list.add(cpu);
            gto$waitingCpus.put(what, list);
            return;
        }
        for (int i = 0, n = list.size(); i < n; i++) {
            if (list.get(i) == cpu) return;
        }
        list.add(cpu);
    }

    @Override
    public void gto$removeWaiting(AEKey what, CraftingCPUCluster cpu) {
        var list = gto$waitingCpus.get(what);
        if (list == null) return;
        for (int i = 0, n = list.size(); i < n; i++) {
            if (list.get(i) == cpu) {
                int last = n - 1;
                if (i != last) list.set(i, list.get(last));
                list.remove(last);
                if (last == 0) gto$waitingCpus.remove(what);
                return;
            }
        }
    }

    @Override
    public void gto$rebuildWaitingIndex() {
        gto$waitingCpus.clear();
        var keys = new AEKeySet<AEKey>();
        for (var cpu : this.craftingCPUClusters) {
            if (!cpu.craftingLogic.hasJob()) continue;
            keys.clear();
            cpu.craftingLogic.getAllWaitingFor(keys);
            for (var key : keys) {
                if (cpu.craftingLogic.getWaitingFor(key) > 0) {
                    gto$addWaiting(key, cpu);
                }
            }
        }
    }

    @Inject(method = "onServerEndTick", at = @At(value = "INVOKE", target = "Lcom/gto/fastcollection/fastutil/O2OOpenCacheHashMap;values()Lit/unimi/dsi/fastutil/objects/ObjectCollection;"), remap = false, cancellable = true)
    private void onServerEndTick(CallbackInfo ci) {
        if ((TickHandler.instance().getCurrentTick() & 1) == 0) {
            ci.cancel();
        }
    }

    @Inject(method = "addNode", at = @At("TAIL"), remap = false)
    private void addNode(IGridNode gridNode, CompoundTag savedData, CallbackInfo ci) {
        if (gridNode.getService(ICraftingProvider.class) != null) gto$invalidateGraph();
        if (gridNode.getOwner() instanceof CraftingInterfacePartMachine) {
            updateList = true;
        }
    }

    @Inject(method = "removeNode", at = @At("TAIL"), remap = false)
    private void gto$removeNode(IGridNode gridNode, CallbackInfo ci) {
        if (gridNode.getService(ICraftingProvider.class) != null) gto$invalidateGraph();
        if (gridNode.getOwner() instanceof CraftingInterfacePartMachine) {
            updateList = true;
        }
    }

    @Inject(method = "refreshNodeCraftingProvider", at = @At("TAIL"), remap = false)
    private void gto$refreshNodeCraftingProvider(IGridNode node, CallbackInfo ci) {
        gto$invalidateGraph();
    }

    @Unique
    private void gto$invalidateGraph() {
        if (gto$graphCache == null) return;
        gto$graphCache.invalidate();
        gto$graphCache = null;
    }

    /**
     * @author GTO
     * @reason Include CraftingInterfacePartMachine clusters and rebuild waiting CPU index
     */
    @Overwrite(remap = false)
    private void updateCPUClusters() {
        this.craftingCPUClusters.clear();
        for (var machine : this.grid.getMachines(CraftingInterfacePartMachine.class)) {
            for (var cluster : machine.getClusters()) {
                this.craftingCPUClusters.add(cluster);
                ICraftingLink maybeLink = cluster.craftingLogic.getLastLink();
                if (maybeLink != null) {
                    this.addLink((CraftingLink) maybeLink);
                }
            }
        }
        for (var blockEntity : this.grid.getMachines(CraftingBlockEntity.class)) {
            final CraftingCPUCluster cluster = blockEntity.getCluster();
            if (cluster != null) {
                this.craftingCPUClusters.add(cluster);
                ICraftingLink maybeLink = cluster.craftingLogic.getLastLink();
                if (maybeLink != null) {
                    this.addLink((CraftingLink) maybeLink);
                }
            }
        }
        gto$rebuildWaitingIndex();
        gto$markMapCraftingChanged();
    }

    @Shadow(remap = false)
    public abstract void addLink(CraftingLink link);

    /**
     * @author GTO
     * @reason O(1) waiting CPU index lookup and early exit when amount is satisfied
     */
    @Overwrite(remap = false)
    public long insertIntoCpus(AEKey what, long amount, Actionable type) {
        if (amount <= 0) return 0;
        var cpus = gto$waitingCpus.get(what);
        if (cpus == null || cpus.isEmpty()) return 0;
        int size = cpus.size();
        if (size == 1) {
            var cpu = cpus.get(0);
            return cpu.isDestroyed() || cpu.getGrid() != this.grid ? 0 : cpu.craftingLogic.insert(what, amount, type);
        }
        var snapshot = type == Actionable.MODULATE ? cpus.toArray(new CraftingCPUCluster[size]) : null;
        // 先交付中间原料。成品可能只能等网络入库回执，不能让它在满盘时挡住其他 CPU。
        int firstOutput = size;
        long remainingCredit = amount;
        for (int i = 0; i < size; i++) {
            var cpu = snapshot == null ? cpus.get(i) : snapshot[i];
            if (cpu.isDestroyed() || cpu.getGrid() != this.grid) continue;
            var logic = cpu.craftingLogic;
            if (what.matches(logic.getFinalJobOutput())) {
                if (firstOutput == size) firstOutput = i;
                continue;
            }
            remainingCredit -= logic.insert(what, remainingCredit, type);
            if (remainingCredit == 0) return amount;
        }
        long intercepted = amount - remainingCredit;
        for (int i = firstOutput; i < size && remainingCredit > 0; i++) {
            var cpu = snapshot == null ? cpus.get(i) : snapshot[i];
            if (cpu.isDestroyed() || cpu.getGrid() != this.grid) continue;
            var logic = cpu.craftingLogic;
            if (!what.matches(logic.getFinalJobOutput())) continue;
            long credited = Math.min(remainingCredit, logic.getWaitingFor(what));
            if (credited <= 0) continue;
            // 独立订单预留本次分配的份额，实际入库后再扣减等待量。
            intercepted += logic.insert(what, credited, type);
            remainingCredit -= credited;
        }
        return intercepted;
    }

    /**
     * @author GTO
     * @reason O(1) waiting CPU index lookup instead of scanning all CPUs
     */
    @Overwrite(remap = false)
    public long getRequestedAmount(AEKey what) {
        var cpus = gto$waitingCpus.get(what);
        if (cpus == null || cpus.isEmpty()) return 0;
        long requested = 0;
        for (int i = 0, n = cpus.size(); i < n; i++) {
            var cpu = cpus.get(i);
            if (cpu.isDestroyed() || cpu.getGrid() != this.grid) continue;
            long waiting = cpu.craftingLogic.getWaitingFor(what);
            if (waiting >= Long.MAX_VALUE - requested) return Long.MAX_VALUE;
            requested += waiting;
        }
        return requested;
    }

    /**
     * @author GTO
     * @reason Reuse per-grid CraftingGraphCache and extract touched inventory subset for async crafting2 calculation
     */
    @Overwrite(remap = false)
    public Future<ICraftingPlan> beginCraftingCalculation(Level level, ICraftingSimulationRequester simRequester,
                                                          AEKey what, long amount, CalculationStrategy strategy) {
        if (level == null || simRequester == null) {
            throw new IllegalArgumentException("Invalid Crafting Job Request");
        }
        var tempPattern = ITemporaryCraftableService.peekPending();
        if (gto$graphCache == null) gto$graphCache = new CraftingGraphCache(craftingProviders);
        var cache = gto$graphCache;
        var cachedTopology = tempPattern == null ? cache.get(what) : null;
        var inventory = CraftingGraphCache.extractInventoryFor(grid.getStorageService().getCachedInventory(), cachedTopology);
        return GTOUtils.ASYNC_SINGLE_THREAD_EXECUTOR.submit(() -> OptimizedCalculation.executeV2(level, inventory, simRequester, what, amount, strategy,
                tempPattern, cache, cachedTopology));
    }

    @Inject(method = "findSuitableCraftingCPU", at = @At("RETURN"), remap = false, cancellable = true)
    private void findSuitableCraftingCPU(ICraftingPlan job, boolean prioritizePower, IActionSource src, MutableObject<UnsuitableCpus> unsuitableCpus, CallbackInfoReturnable<CraftingCPUCluster> cir) {
        if (cir.getReturnValue() == null) {
            CraftingCPUCluster best = null;
            boolean bestPreferred = false;
            for (var machine : this.grid.getMachines(CraftingInterfacePartMachine.class)) {
                var cpu = machine.findSuitableCraftingCPU(job, src);
                if (cpu == null) continue;
                boolean preferred = cpu.isPreferredFor(src);
                if (best == null || gto$isBetterCpu(cpu, preferred, best, bestPreferred, prioritizePower)) {
                    best = cpu;
                    bestPreferred = preferred;
                }
            }
            if (best != null) {
                cir.setReturnValue(best);
            }
        }
    }

    @Inject(method = "submitJob", at = @At("HEAD"), remap = false, cancellable = true)
    private void gto$beforeSubmitJob(ICraftingPlan job, ICraftingRequester requestingMachine, ICraftingCPU target,
                                     boolean prioritizePower, IActionSource src,
                                     CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        if (!CraftingGraphCache.isCurrent(job, (ICraftingService) this)) {
            cir.setReturnValue(CraftingSubmitResult.INCOMPLETE_PLAN);
        }
    }

    @Inject(method = "submitJob", at = @At("RETURN"), remap = false)
    private void gto$afterSubmitJob(ICraftingPlan job, ICraftingRequester requestingMachine, ICraftingCPU target,
                                    boolean prioritizePower, IActionSource src,
                                    CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        if (!cir.getReturnValue().successful()) return;
        boolean changed = false;
        for (var machine : this.grid.getMachines(CraftingInterfacePartMachine.class)) {
            if (machine.refreshExposedClusters()) {
                changed = true;
            }
        }
        if (changed) {
            updateCPUClusters();
        }
    }

    @Unique
    private static boolean gto$isBetterCpu(CraftingCPUCluster candidate, boolean candidatePreferred,
                                           CraftingCPUCluster current, boolean currentPreferred,
                                           boolean prioritizePower) {
        if (candidatePreferred != currentPreferred) {
            return candidatePreferred;
        }
        int coCmp = Integer.compare(candidate.getCoProcessors(), current.getCoProcessors());
        if (coCmp != 0) {
            return prioritizePower ? coCmp > 0 : coCmp < 0;
        }
        return candidate.getAvailableStorage() < current.getAvailableStorage();
    }
}

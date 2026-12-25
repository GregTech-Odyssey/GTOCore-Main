package com.gtocore.mixin.ae2.crafting;

import com.gtocore.integration.ae.hooks.ITemporaryCraftableService;

import com.gtolib.api.ae2.crafting.OptimizedCalculation;
import com.gtolib.api.machine.impl.part.CraftingInterfacePartMachine;
import com.gtolib.api.wireless.energy.equipment.MachineMapCrafting;
import com.gtolib.utils.GTOUtils;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.crafting.CraftingLink;
import appeng.crafting.CraftingLinkNexus;
import appeng.hooks.ticking.TickHandler;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.service.CraftingService;
import appeng.me.service.helpers.NetworkCraftingProviders;

import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Future;

@Mixin(CraftingService.class)
public abstract class CraftingServiceMixin implements ITemporaryCraftableService, MachineMapCrafting.Updates {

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
    private IPatternDetails gto$tempPatternDetails = null;
    @Unique
    private long gto$mapCraftingRevision;

    @Override
    public long gto$getMapCraftingRevision() {
        return gto$mapCraftingRevision;
    }

    @Override
    public void gto$markMapCraftingChanged() {
        gto$mapCraftingRevision++;
    }

    @Inject(method = "onServerEndTick", at = @At(value = "INVOKE", target = "Lcom/gto/fastcollection/fastutil/O2OOpenCacheHashMap;values()Lit/unimi/dsi/fastutil/objects/ObjectCollection;"), remap = false, cancellable = true)
    private void onServerEndTick(CallbackInfo ci) {
        if ((TickHandler.instance().getCurrentTick() & 1) == 0) {
            ci.cancel();
        }
    }

    @Inject(method = "addNode", at = @At("TAIL"), remap = false)
    private void addNode(IGridNode gridNode, CompoundTag savedData, CallbackInfo ci) {
        if (gridNode.getOwner() instanceof CraftingInterfacePartMachine) {
            updateList = true;
        }
    }

    @Inject(method = "removeNode", at = @At("TAIL"), remap = false)
    private void gto$removeNode(IGridNode gridNode, CallbackInfo ci) {
        if (gridNode.getOwner() instanceof CraftingInterfacePartMachine) {
            updateList = true;
        }
    }

    /**
     * @author .
     * @reason .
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
        gto$markMapCraftingChanged();
    }

    @Shadow(remap = false)
    public abstract void addLink(CraftingLink link);

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public Future<ICraftingPlan> beginCraftingCalculation(Level level, ICraftingSimulationRequester simRequester,
                                                          AEKey what, long amount, CalculationStrategy strategy) {
        if (level == null || simRequester == null) {
            throw new IllegalArgumentException("Invalid Crafting Job Request");
        }
        var inventory = grid.getStorageService().getCachedInventory().copy();
        return GTOUtils.ASYNC_SINGLE_THREAD_EXECUTOR.submit(() -> OptimizedCalculation.executeV2(grid, inventory, simRequester, what, amount, strategy));
    }

    /**
     * @author ,
     * @reason ,
     */
    @Overwrite(remap = false)
    public Collection<IPatternDetails> getCraftingFor(AEKey whatToCraft) {
        var i = this.craftingProviders.getCraftingFor(whatToCraft);
        if (i.isEmpty() && this.gto$tempPatternDetails != null && this.gto$tempPatternDetails.getPrimaryOutput().what() == whatToCraft) {
            return Set.of(this.gto$tempPatternDetails);
        }
        return i;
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

    @Override
    public IPatternDetails gto$getTempPatternDetails() {
        return this.gto$tempPatternDetails;
    }

    @Override
    public void gto$setTempPatternDetails(IPatternDetails patternDetails) {
        this.gto$tempPatternDetails = patternDetails;
    }
}

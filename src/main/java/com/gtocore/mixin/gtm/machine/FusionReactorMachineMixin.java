package com.gtocore.mixin.gtm.machine;

import com.gtocore.common.machine.multiblock.electric.AdvancedFusionReactorMachine;

import com.gtolib.api.recipe.IdleReason;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.common.data.GTRecipeDataKeys;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.FusionReactorMachine;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import com.gto.datasynclib.annotations.SyncToClient;

import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FusionReactorMachine.class)
public abstract class FusionReactorMachineMixin extends WorkableElectricMultiblockMachine implements AdvancedFusionReactorMachine.PlasmaState {

    @Shadow(remap = false)
    protected long heat;

    @Shadow(remap = false)
    @Final
    protected NotifiableEnergyContainer energyContainer;

    @Shadow(remap = false)
    @Nullable
    private GTRecipe colorRecipe;

    @Unique
    @SyncToClient
    private Fluid gtocore$plasmaFluid;

    @Shadow(remap = false)
    protected abstract void updatePreHeatSubscription();

    protected FusionReactorMachineMixin(MetaMachineBlockEntity holder, Object... args) {
        super(holder, args);
    }

    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void gtocore$initPlasmaFluid(MetaMachineBlockEntity holder, int tier, CallbackInfo ci) {
        gtocore$plasmaFluid = Fluids.EMPTY;
    }

    @Override
    public Fluid gtocore$getPlasmaFluid() {
        return gtocore$plasmaFluid == null ? Fluids.EMPTY : gtocore$plasmaFluid;
    }

    @Unique
    private void gtocore$setPlasmaFluid(Fluid fluid) {
        if (gtocore$plasmaFluid != fluid) {
            gtocore$plasmaFluid = fluid;
            requestSync();
        }
    }

    @Override
    public void gtocore$clearPlasmaFluid() {
        colorRecipe = null;
        gtocore$setPlasmaFluid(Fluids.EMPTY);
    }

    @Override
    public boolean gtocore$ensureStartupHeat(GTRecipe recipe) {
        if (!recipe.data.containsKey(GTRecipeDataKeys.EU_TO_START)) return true;
        long heatDiff = recipe.data.getLong(GTRecipeDataKeys.EU_TO_START) - this.heat;
        if (heatDiff <= 0) return true;
        long stored = this.energyContainer.getEnergyStored();
        if (stored < heatDiff) {
            recipeLogic.setWaiting(IdleReason.START_ENERGY_SHORT.reason(ElectricText.energyExact(heatDiff), ElectricText.energyExact(stored)));
            return false;
        }
        this.energyContainer.removeEnergy(heatDiff);
        this.heat += heatDiff;
        this.updatePreHeatSubscription();
        return true;
    }

    @Inject(method = "onWorking", at = @At(value = "FIELD", target = "Lcom/gregtechceu/gtceu/common/machine/multiblock/electric/FusionReactorMachine;colorRecipe:Lcom/gregtechceu/gtceu/api/recipe/GTRecipe;", opcode = Opcodes.GETFIELD, remap = false), cancellable = true, remap = false)
    private void gtocore$updatePlasmaFluidOnWorking(CallbackInfo ci) {
        GTRecipe recipe = recipeLogic.getLastRecipe();
        if (recipe != colorRecipe) {
            colorRecipe = recipe;
            gtocore$setPlasmaFluid(AdvancedFusionReactorMachine.extractPlasmaFluid(recipe));
        }
        ci.cancel();
    }

    @Inject(method = "onStructureInvalid", at = @At("TAIL"), remap = false)
    private void gtocore$resetPlasmaOnInvalid(CallbackInfo ci) {
        gtocore$clearPlasmaFluid();
    }
}

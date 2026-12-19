package com.gtocore.mixin.gtm.machine;

import com.gtocore.common.machine.multiblock.electric.AdvancedFusionReactorMachine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RecipeLogic.class)
public abstract class RecipeLogicFusionMixin {

    @Shadow(remap = false)
    @Final
    public IRecipeLogicMachine machine;

    @Shadow(remap = false)
    @Nullable
    protected GTRecipe lastRecipe;

    @Inject(method = "handleRecipeWorking", at = @At("HEAD"), cancellable = true, remap = false)
    private void gtocore$checkFusionStartupHeat(CallbackInfo ci) {
        if (lastRecipe == null) return;
        if (machine instanceof AdvancedFusionReactorMachine.PlasmaState state) {
            if (!state.gtocore$ensureStartupHeat(lastRecipe)) {
                ci.cancel();
            }
        } else if (machine instanceof AdvancedFusionReactorMachine advancedFusion) {
            if (!advancedFusion.ensureStartupHeat(lastRecipe)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "setStatus", at = @At("TAIL"), remap = false)
    private void gtocore$clearPlasmaOnStop(int status, CallbackInfo ci) {
        if (status == RecipeLogic.IDLE || status == RecipeLogic.SUSPEND) {
            if (machine instanceof AdvancedFusionReactorMachine.PlasmaState state) {
                state.gtocore$clearPlasmaFluid();
            } else if (machine instanceof AdvancedFusionReactorMachine advancedFusion) {
                advancedFusion.clearPlasmaFluid();
            }
        }
    }
}

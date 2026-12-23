package com.gtocore.mixin.gtm.machine;

import com.gtolib.api.recipe.extension.RunLimitRecipeExtension;

import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.AssemblyLineMachine;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AssemblyLineMachine.class)
public abstract class AssemblyLineMachineMixin {

    // 有序装配线自行提交输入，不调用普通配方的输入扩展。
    @Inject(method = "handleRecipeInput", at = @At("RETURN"), remap = false)
    private void gto$commitRunLimit(RecipeHandlerUnit unit, GTRecipe recipe, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) RunLimitRecipeExtension.commitIfLimited((AssemblyLineMachine) (Object) this, recipe.definition);
    }
}

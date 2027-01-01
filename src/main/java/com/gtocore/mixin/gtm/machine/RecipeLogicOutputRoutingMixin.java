package com.gtocore.mixin.gtm.machine;

import com.gtolib.gtm.RecipeLogicExt;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IDistillationTower;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.machine.trait.VeinDrillLogic;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = { RecipeLogic.class, VeinDrillLogic.class }, remap = false)
public abstract class RecipeLogicOutputRoutingMixin {

    // 旧版普通机器和钻机在各自的完工入口直接调用 afterWorking。新版已移入共用方法，无需再次模拟。
    @Inject(method = "onRecipeFinish", at = @At(value = "INVOKE", target = "Lcom/gregtechceu/gtceu/api/machine/feature/IRecipeLogicMachine;afterWorking()V"), cancellable = true, require = 0)
    private void gto$waitForOutput(CallbackInfoReturnable<Boolean> cir) {
        var logic = (RecipeLogic) (Object) this;
        var recipe = logic.getLastRecipe();
        if (recipe == null) return;
        // 蒸馏塔按实际楼层模拟流体，不走普通流体仓的合并容量。
        if (logic.machine instanceof IDistillationTower tower ? tower.matchRecipeOutput(recipe) : RecipeLogicExt.fitsOutputs(logic.machine, recipe)) return;
        RecipeLogicExt.waitForOutput(logic);
        cir.setReturnValue(true);
    }
}

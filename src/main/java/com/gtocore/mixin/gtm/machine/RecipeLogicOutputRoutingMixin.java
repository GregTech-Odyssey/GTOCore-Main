package com.gtocore.mixin.gtm.machine;

import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.ActionResult;
import com.gregtechceu.gtceu.api.recipe.info.FluidRecipeInfo;
import com.gregtechceu.gtceu.api.recipe.info.ItemRecipeInfo;

import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RecipeLogic.class, remap = false)
public abstract class RecipeLogicOutputRoutingMixin {

    @Shadow
    @Final
    public IRecipeLogicMachine machine;

    @Shadow
    @Nullable
    protected GTRecipe lastRecipe;

    @Shadow
    @Nullable
    protected Component idleReason;

    @Shadow
    public abstract void interruptRecipe(@Nullable Component reason);

    /**
     * 在 GTM 升级前兼容保护：配方运行中途输出仓改色导致无可用同色/无色输出组时，
     * 在扣产前暂停等待输出恢复，避免静默丢失在途产物。
     */
    @Inject(method = "onRecipeFinish", at = @At("HEAD"), cancellable = true)
    private void gto$waitForMissingOutputUnits(CallbackInfoReturnable<Boolean> cir) {
        if (lastRecipe == null) return;
        boolean needItems = !lastRecipe.itemOutputs.isEmpty() && !machine.canVoidRecipeOutputs(ItemRecipeInfo.INSTANCE);
        boolean needFluids = !lastRecipe.fluidOutputs.isEmpty() && !machine.canVoidRecipeOutputs(FluidRecipeInfo.INSTANCE);
        if ((needItems || needFluids) && machine.getOutputUnits(lastRecipe).isEmpty()) {
            if (idleReason == null) idleReason = ActionResult.FAIL_INSUFFICIENT_OUT.reason();
            interruptRecipe(ActionResult.FAIL_INSUFFICIENT_OUT.reason());
            cir.setReturnValue(true);
        }
    }
}

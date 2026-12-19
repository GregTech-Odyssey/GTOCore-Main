package com.gtocore.mixin.gtm.renderer;

import com.gtocore.client.renderer.machine.AdvancedFusionReactorRenderer;
import com.gtocore.common.machine.multiblock.electric.AdvancedFusionReactorMachine;

import com.gregtechceu.gtceu.client.renderer.machine.FusionReactorRenderer;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.FusionReactorMachine;

import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@OnlyIn(Dist.CLIENT)
@Mixin(FusionReactorRenderer.class)
public abstract class FusionReactorRendererMixin {

    @Shadow(remap = false)
    @Final
    private static int FALLBACK_COLOR;

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lcom/gregtechceu/gtceu/common/machine/multiblock/electric/FusionReactorMachine;getColor()I", remap = false), remap = false)
    private int gtocore$getPlasmaColor(FusionReactorMachine machine) {
        Fluid fluid = machine instanceof AdvancedFusionReactorMachine.PlasmaState state ? state.gtocore$getPlasmaFluid() : null;
        return AdvancedFusionReactorRenderer.resolveFluidTint(machine.recipeLogic.isWorking(), fluid, FALLBACK_COLOR);
    }
}

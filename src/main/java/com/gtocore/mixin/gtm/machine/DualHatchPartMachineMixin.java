package com.gtocore.mixin.gtm.machine;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DualHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DualHatchPartMachine.class, remap = false)
public abstract class DualHatchPartMachineMixin extends ItemBusPartMachine {

    protected DualHatchPartMachineMixin(MetaMachineBlockEntity holder, int tier, IO io, Object... args) {
        super(holder, tier, io, args);
    }

    @Inject(method = "swapIO", at = @At("RETURN"), remap = false)
    private void gto$preservePaintingColor(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && getLevel() != null &&
                getLevel().getBlockEntity(getHolder().pos()) instanceof MetaMachineBlockEntity newHolder &&
                newHolder.getMetaMachine() instanceof DualHatchPartMachine newMachine) {
            int color = this.getPaintingColor();
            if (newMachine.getPaintingColor() != color) {
                newMachine.setPaintingColor(color);
            }
        }
    }
}

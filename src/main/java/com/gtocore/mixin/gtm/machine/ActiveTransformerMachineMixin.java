package com.gtocore.mixin.gtm.machine;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.GTCapability;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiModule;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IWorkableMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.common.machine.multiblock.electric.ActiveTransformerMachine;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ActiveTransformerMachine.class)
public abstract class ActiveTransformerMachineMixin extends WorkableElectricMultiblockMachine {

    protected ActiveTransformerMachineMixin(MetaMachineBlockEntity holder, Object... args) {
        super(holder, args);
    }

    @Override
    public boolean checkPattern() {
        if (!super.checkPattern()) return false;
        if (gto$hasPowerInputAndOutput()) return true;
        getMultiblockState().removeShared();
        return false;
    }

    @Unique
    private boolean gto$hasPowerInputAndOutput() {
        var assembly = getMultiblockState().getAssembly();
        if (assembly == null) return false;
        boolean hasInput = false;
        boolean hasOutput = false;
        for (var part : assembly.getParts()) {
            if (!(part instanceof IWorkableMultiPart workablePart) || part instanceof IMultiModule<?> || !shouldAddPartToController(part)) continue;
            for (var handlerList : workablePart.getRecipeHandlers()) {
                if (handlerList.getCapabilities(GTCapability.ENERGY_CONTAINER).length == 0) continue;
                if (handlerList.handlerIO == IO.IN) {
                    hasInput = true;
                } else if (handlerList.handlerIO == IO.OUT) {
                    hasOutput = true;
                }
                if (hasInput && hasOutput) return true;
            }
        }
        return false;
    }
}

package com.gtocore.mixin.gtm.machine;

import com.gtolib.api.scope.MachineScopeTrait;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.pattern.MultiblockState;
import com.gregtechceu.gtceu.api.pattern.MultiblockWorldData;

import net.minecraft.server.level.ServerLevel;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiblockControllerMachine.class)
public abstract class MultiblockControllerMachineMixin {

    @Shadow(remap = false)
    protected IMultiPart[] parts;

    @Shadow(remap = false)
    protected boolean isFormed;

    @Shadow(remap = false)
    protected volatile boolean checking;

    @Inject(method = "onStructureFormed", at = @At("TAIL"), remap = false)
    private void gto$formed(CallbackInfo ci) {
        MachineScopeTrait.changed((MultiblockControllerMachine) (Object) this);
    }

    @Inject(method = "onStructureInvalid", at = @At("TAIL"), remap = false)
    private void gto$invalid(CallbackInfo ci) {
        MachineScopeTrait.changed((MultiblockControllerMachine) (Object) this);
    }

    @Inject(method = "onUnload", at = @At("TAIL"), remap = false)
    private void gto$partsLostController(CallbackInfo ci) {
        for (var part : parts) MachineScopeTrait.changed(part.self());
    }

    @WrapWithCondition(method = "lambda$asyncCheckPattern$4", at = @At(value = "INVOKE", target = "Lcom/gregtechceu/gtceu/api/pattern/MultiblockWorldData;addMapping(Lcom/gregtechceu/gtceu/api/pattern/MultiblockState;)V"), remap = false)
    private boolean gto$skipUnformedMapping(MultiblockWorldData instance, MultiblockState state) {
        return isFormed;
    }

    @WrapWithCondition(method = "lambda$asyncCheckPattern$4", at = @At(value = "INVOKE", target = "Lcom/gregtechceu/gtceu/api/pattern/MultiblockWorldData;removeAsyncLogic(Lcom/gregtechceu/gtceu/api/machine/feature/multiblock/IMultiController;)V"), remap = false)
    private boolean gto$keepUnformedAsyncLogic(MultiblockWorldData instance, IMultiController controller) {
        return isFormed;
    }

    @Inject(method = "setWaitingTime", at = @At("TAIL"), remap = false)
    private void gto$rearmAsyncCheck(int time, CallbackInfo ci) {
        var self = (MultiblockControllerMachine) (Object) this;
        if (time == 0 && !isFormed && !checking && !self.isRemoved() && self.getLevel() instanceof ServerLevel serverLevel) {
            var mwsd = MultiblockWorldData.getOrCreate(serverLevel);
            mwsd.addAsyncLogic(self);
            MultiblockWorldData.execute(() -> {
                if (!self.isRemoved() && !self.isFormed()) {
                    self.asyncCheckPattern(mwsd);
                }
            });
        }
    }
}

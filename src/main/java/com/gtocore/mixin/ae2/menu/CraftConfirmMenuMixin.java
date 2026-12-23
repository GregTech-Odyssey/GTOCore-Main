package com.gtocore.mixin.ae2.menu;

import com.gtocore.integration.ae.hooks.ITemporaryCraftableService;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEKey;
import appeng.menu.me.crafting.CraftConfirmMenu;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.Future;

@Mixin(CraftConfirmMenu.class)
public abstract class CraftConfirmMenuMixin implements ITemporaryCraftableService.ConfirmMenu {

    @Unique
    @Nullable
    private IPatternDetails gto$tempPattern;

    @Override
    public void gto$setTempPattern(@Nullable IPatternDetails pattern) {
        gto$tempPattern = pattern;
    }

    @WrapOperation(method = "planJob",
                   at = @At(value = "INVOKE",
                            target = "Lappeng/api/networking/crafting/ICraftingService;beginCraftingCalculation(Lnet/minecraft/world/level/Level;Lappeng/api/networking/crafting/ICraftingSimulationRequester;Lappeng/api/stacks/AEKey;JLappeng/api/networking/crafting/CalculationStrategy;)Ljava/util/concurrent/Future;",
                            remap = false),
                   remap = false)
    private Future<ICraftingPlan> gto$planWithTempPattern(ICraftingService service, Level level, ICraftingSimulationRequester requester,
                                                          AEKey what, long amount, CalculationStrategy strategy, Operation<Future<ICraftingPlan>> original) {
        if (gto$tempPattern != null && gto$tempPattern.getPrimaryOutput().what() != what) {
            gto$tempPattern = null;
        }
        var previous = ITemporaryCraftableService.peekPending();
        if (previous == gto$tempPattern) {
            return original.call(service, level, requester, what, amount, strategy);
        }
        ITemporaryCraftableService.setPending(gto$tempPattern);
        try {
            return original.call(service, level, requester, what, amount, strategy);
        } finally {
            ITemporaryCraftableService.setPending(previous);
        }
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void gto$clearTempPattern(Player player, CallbackInfo ci) {
        gto$tempPattern = null;
    }

    /**
     * {@code getGrid()} 无条件把 target 转型成 {@link IActionHost}，但便携式存储元件一类的 target
     * （{@code PortableCellMenuHost}）并未实现该接口；转型抛出的 ClassCastException 会从
     * {@code broadcastChanges()} 一路冒泡进 ServerPlayer tick，直接崩服。
     * 这里改为返回 null，复用 AE2 自身「取不到网络」的分支：置菜单无效并关闭。
     */
    @Inject(method = "getGrid", at = @At("HEAD"), cancellable = true, remap = false)
    private void gto$guardNonActionHostTarget(CallbackInfoReturnable<IGrid> cir) {
        if (!(((CraftConfirmMenu) (Object) this).getTarget() instanceof IActionHost)) {
            cir.setReturnValue(null);
        }
    }
}

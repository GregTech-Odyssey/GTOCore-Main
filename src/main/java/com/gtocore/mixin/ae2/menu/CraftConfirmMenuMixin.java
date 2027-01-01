package com.gtocore.mixin.ae2.menu;

import com.gtocore.integration.ae.hooks.ICraftAmountMenu;
import com.gtocore.integration.ae.hooks.ITemporaryCraftableService;
import com.gtocore.integration.ae.hooks.ITemporaryCraftableService.TemporaryOrder;

import com.gtolib.ae2.crafting2.logic.CraftingGraphCache;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocator;
import appeng.menu.me.crafting.CraftConfirmMenu;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.concurrent.Future;

@Mixin(CraftConfirmMenu.class)
public abstract class CraftConfirmMenuMixin implements ITemporaryCraftableService.ConfirmMenu {

    @Shadow(remap = false)
    private ICraftingPlan result;
    @Shadow(remap = false)
    private AEKey whatToCraft;
    @Shadow(remap = false)
    private long amount;
    @Shadow(remap = false)
    @Nullable
    private List<GenericStack> autoCraftingQueue;

    @Shadow(remap = false)
    @Nullable
    private IGrid getGrid() {
        throw new AssertionError();
    }

    @Shadow(remap = false)
    public abstract boolean planJob(AEKey what, long amount, CalculationStrategy strategy);

    @Shadow(remap = false)
    public abstract void goBack();

    @Unique
    private CalculationStrategy gto$strategy;

    @Unique
    @Nullable
    private TemporaryOrder gto$tempOrder;

    @Override
    public void gto$setTempOrder(TemporaryOrder order) {
        gto$tempOrder = order;
    }

    @WrapOperation(method = "goBack",
                   at = @At(value = "INVOKE",
                            target = "Lappeng/menu/me/crafting/CraftAmountMenu;open(Lnet/minecraft/server/level/ServerPlayer;Lappeng/menu/locator/MenuLocator;Lappeng/api/stacks/AEKey;J)V"),
                   remap = false)
    private void gto$returnToAmount(ServerPlayer player, MenuLocator locator, AEKey what, long amount, Operation<Void> original) {
        if (gto$tempOrder == null) {
            original.call(player, locator, what, amount);
        } else {
            ICraftAmountMenu.open(player, locator, gto$tempOrder.ingredients(), amount);
        }
    }

    @WrapOperation(method = "planJob",
                   at = @At(value = "INVOKE",
                            target = "Lappeng/api/networking/crafting/ICraftingService;beginCraftingCalculation(Lnet/minecraft/world/level/Level;Lappeng/api/networking/crafting/ICraftingSimulationRequester;Lappeng/api/stacks/AEKey;JLappeng/api/networking/crafting/CalculationStrategy;)Ljava/util/concurrent/Future;",
                            remap = false),
                   remap = false)
    private Future<ICraftingPlan> gto$planWithTempPattern(ICraftingService service, Level level, ICraftingSimulationRequester requester,
                                                          AEKey what, long amount, CalculationStrategy strategy, Operation<Future<ICraftingPlan>> original) {
        gto$strategy = strategy;
        var pattern = gto$tempOrder == null ? null : gto$tempOrder.pattern();
        if (pattern != null && pattern.getPrimaryOutput().what() != what) {
            gto$tempOrder = null;
            pattern = null;
        }
        var previous = ITemporaryCraftableService.peekPending();
        if (previous == pattern) {
            return original.call(service, level, requester, what, amount, strategy);
        }
        ITemporaryCraftableService.setPending(pattern);
        try {
            return original.call(service, level, requester, what, amount, strategy);
        } finally {
            ITemporaryCraftableService.setPending(previous);
        }
    }

    @Inject(method = "broadcastChanges",
            at = @At(value = "INVOKE", target = "Lappeng/api/networking/crafting/ICraftingPlan;simulation()Z", remap = false),
            cancellable = true)
    private void gto$checkCompletedPlan(CallbackInfo ci) {
        gto$replanIfStale(ci, false);
    }

    @Inject(method = "startJob(Z)V",
            at = @At(value = "INVOKE", target = "Lappeng/menu/me/crafting/CraftConfirmMenu;getGrid()Lappeng/api/networking/IGrid;"),
            remap = false,
            cancellable = true)
    private void gto$checkConfirmedPlan(boolean followJob, CallbackInfo ci) {
        gto$replanIfStale(ci, true);
    }

    // 排队期间和玩家看完预览后都可能换样板。沿用原请求，少量合成的旧结果可能已缩量。
    @Unique
    private void gto$replanIfStale(CallbackInfo ci, boolean confirmed) {
        var grid = getGrid();
        if (grid != null && CraftingGraphCache.isCurrent(result, grid.getCraftingService())) return;
        ci.cancel();
        var menu = (CraftConfirmMenu) (Object) this;
        if (!confirmed && menu.getPlan() == null) {
            if (!planJob(whatToCraft, amount, gto$strategy)) goBack();
            return;
        }

        // AE2 按菜单 ID 分发开始请求。重开空白确认页，让旧预览的连点无法提交新计划。
        var player = menu.getPlayer();
        var locator = menu.getLocator();
        var order = gto$tempOrder; // open 会同步关闭旧菜单并清空临时订单
        result = null;
        if (grid == null || locator == null || !MenuOpener.open(CraftConfirmMenu.TYPE, player, locator) ||
                !(player.containerMenu instanceof CraftConfirmMenu next) || next.containerId == menu.containerId) {
            menu.setValidMenu(false);
            return;
        }
        var target = (CraftConfirmMenuMixin) (Object) next;
        target.gto$tempOrder = order;
        target.autoCraftingQueue = autoCraftingQueue;
        if (!next.planJob(whatToCraft, amount, gto$strategy)) next.goBack();
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void gto$clearTempOrder(Player player, CallbackInfo ci) {
        gto$tempOrder = null;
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

package com.gtocore.integration.ae.hooks;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;

import org.jetbrains.annotations.Nullable;

/**
 * 服务端确认菜单持有临时订单样板，首次规划与重新规划时仅在同步调用 beginCraftingCalculation 期间
 * 通过当前线程传给合成服务，避免多人覆盖或取消残留。
 */
public interface ITemporaryCraftableService {

    record TemporaryOrder(@Nullable IPatternDetails pattern, KeyCounter ingredients) {}

    interface ConfirmMenu {

        void gto$setTempOrder(TemporaryOrder order);
    }

    ThreadLocal<IPatternDetails> PENDING_TEMP_PATTERN = new ThreadLocal<>();

    static @Nullable IPatternDetails peekPending() {
        return PENDING_TEMP_PATTERN.get();
    }

    static void setPending(@Nullable IPatternDetails patternDetails) {
        if (patternDetails == null) {
            PENDING_TEMP_PATTERN.remove();
        } else {
            PENDING_TEMP_PATTERN.set(patternDetails);
        }
    }
}

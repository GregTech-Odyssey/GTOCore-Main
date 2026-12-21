package com.gtocore.integration.ae.hooks;

import appeng.api.crafting.IPatternDetails;

import org.jetbrains.annotations.Nullable;

/**
 * 临时订单样板的请求级作用域传递：仅在同步调用 planJob → beginCraftingCalculation 期间挂在当前线程，
 * 避免挂载在全网共享的 CraftingService 字段上导致多人覆盖或取消残留。
 */
public interface ITemporaryCraftableService {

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

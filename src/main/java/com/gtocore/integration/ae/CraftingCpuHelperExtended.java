package com.gtocore.integration.ae;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyLongMap;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.inv.ListCraftingInventory;

import org.jetbrains.annotations.NotNull;

public class CraftingCpuHelperExtended {

    public static @NotNull KeyCounter tryExtractInitialItemsIgnoreMissing(ICraftingPlan plan, @NotNull IGrid grid,
                                                                          ListCraftingInventory cpuInventory, IActionSource src) {
        var storage = grid.getStorageService().getInventory();
        KeyCounter missings = new KeyCounter();
        var extractedLog = new AEKeyLongMap<AEKey>();
        try {
            for (var entry : plan.usedItems()) {
                var what = entry.getKey();
                var toExtract = entry.getLongValue();
                if (toExtract <= 0) continue;
                var extracted = storage.extract(what, toExtract, Actionable.MODULATE, src);
                if (extracted > 0) {
                    cpuInventory.insert(what, extracted, Actionable.MODULATE);
                    extractedLog.addTo(what, extracted);
                }
                if (extracted < toExtract) {
                    missings.add(what, toExtract - extracted);
                }
            }
            // 确认期间入网的原料可补采，缺失的成品必须等待回流才能扣减订单剩余量。
            var finalOutput = plan.finalOutput();
            for (var entry : plan.missingItems()) {
                var what = entry.getKey();
                var needed = entry.getLongValue();
                if (needed <= 0) continue;
                var extracted = what.matches(finalOutput) ? 0 : storage.extract(what, needed, Actionable.MODULATE, src);
                if (extracted > 0) {
                    cpuInventory.insert(what, extracted, Actionable.MODULATE);
                    extractedLog.addTo(what, extracted);
                }
                if (extracted < needed) {
                    missings.add(what, needed - extracted);
                }
            }
            return missings;
        } catch (Throwable t) {
            for (var it = extractedLog.reference2LongEntrySet().fastIterator(); it.hasNext();) {
                var entry = it.next();
                var what = entry.getKey();
                long amount = entry.getLongValue();
                // 网络拒收的余量留在 CPU，空闲时由 storeItems 重试。
                long returned = storage.insert(what, amount, Actionable.MODULATE, src);
                if (returned > 0) cpuInventory.extract(what, returned, Actionable.MODULATE);
            }
            throw t;
        }
    }
}

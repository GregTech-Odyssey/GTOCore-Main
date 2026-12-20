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
            // 启动时补采确认期间已新入网的缺料，仅把仍未提足的差额记入 waitingFor。
            for (var entry : plan.missingItems()) {
                var what = entry.getKey();
                var needed = entry.getLongValue();
                if (needed <= 0) continue;
                var extracted = storage.extract(what, needed, Actionable.MODULATE, src);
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
                long removed = cpuInventory.extract(what, amount, Actionable.MODULATE);
                if (removed > 0) {
                    storage.insert(what, removed, Actionable.MODULATE, src);
                }
            }
            throw t;
        }
    }
}

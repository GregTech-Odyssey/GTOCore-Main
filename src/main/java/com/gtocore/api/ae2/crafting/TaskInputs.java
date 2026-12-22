package com.gtocore.api.ae2.crafting;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;

import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.inv.ListCraftingInventory;

/** 每个任务独占逐槽余量。供应器可能清空输入表，所以确认接单前单独保存实际预取量。 */
final class TaskInputs {

    private static final String TAG = "slotInputs";
    private final KeyCounter[] remaining;
    private final KeyCounter[] prepared;

    TaskInputs(KeyCounter[] remaining) {
        this.remaining = remaining;
        prepared = new KeyCounter[remaining.length];
        for (int i = 0; i < remaining.length; i++) prepared[i] = new KeyCounter();
    }

    long limit(IPatternDetails pattern, KeyCounter stock, long parallel, Level level) {
        var inputs = pattern.getInputs();
        for (int i = 0; i < inputs.length; i++) {
            var input = inputs[i];
            var possibleInputs = input.getPossibleInputs();
            long amount = possibleInputs[0].amount();
            long multiplier = input.getMultiplier();
            if (amount <= 0 || multiplier <= 0 || amount > Long.MAX_VALUE / multiplier) return 0;
            long unit = amount * multiplier;

            long available = 0;
            long quota = 0;
            boolean hasItemShortfall = false;
            for (var entry : remaining[i]) {
                long planned = entry.getLongValue();
                if (planned <= 0) continue;
                var key = entry.getKey();
                long matched = Math.min(planned, stock.get(key));
                available = saturatingAdd(available, matched);
                quota = saturatingAdd(quota, planned);
                if (matched < planned && key instanceof AEItemKey) {
                    hasItemShortfall = true;
                }
            }
            if (available / unit < parallel && hasItemShortfall) {
                // 仅允许同一物品且带容器或工具余量的动态变体补足本槽缺口，禁止跨物品抢占其他任务库存。
                int seenIndex = 0;
                for (var entry : remaining[i]) {
                    int currentIndex = seenIndex++;
                    long planned = entry.getLongValue();
                    if (planned <= 0 || !(entry.getKey() instanceof AEItemKey sampleItem)) continue;
                    if (stock.get(sampleItem) >= planned) continue;
                    if (seenSameItemShortfall(remaining[i], sampleItem, currentIndex, stock)) continue;

                    long shortfallWithRem = 0;
                    long shortfallNoRem = 0;
                    for (var other : remaining[i]) {
                        long p = other.getLongValue();
                        if (p <= 0 || !(other.getKey() instanceof AEItemKey otherItem) || otherItem.getItem() != sampleItem.getItem()) continue;
                        long m = Math.min(p, stock.get(otherItem));
                        if (m >= p) continue;
                        if (input.getRemainingKey(otherItem) != null) {
                            shortfallWithRem = saturatingAdd(shortfallWithRem, p - m);
                        } else {
                            shortfallNoRem = saturatingAdd(shortfallNoRem, p - m);
                        }
                    }
                    long extraAny = 0;
                    long extraNeedPlannedRem = 0;
                    for (var candidate : stock.findFuzzyKey(sampleItem, FuzzyMode.IGNORE_ALL)) {
                        if (!(candidate instanceof AEItemKey candidateItem) || candidateItem.getItem() != sampleItem.getItem()) continue;
                        if (remaining[i].get(candidateItem) > 0 || !input.isValid(candidateItem, level)) continue;
                        long candStock = stock.get(candidateItem);
                        if (candStock <= 0) continue;
                        if (input.getRemainingKey(candidateItem) != null) {
                            extraAny = saturatingAdd(extraAny, candStock);
                        } else if (shortfallWithRem > 0) {
                            extraNeedPlannedRem = saturatingAdd(extraNeedPlannedRem, candStock);
                        }
                    }
                    long usedPlannedRem = Math.min(shortfallWithRem, extraNeedPlannedRem);
                    long remShortfall = saturatingAdd(shortfallWithRem - usedPlannedRem, shortfallNoRem);
                    long usedAny = Math.min(remShortfall, extraAny);
                    available = saturatingAdd(available, saturatingAdd(usedPlannedRem, usedAny));
                }
            }
            available = Math.min(available, quota);
            parallel = Math.min(parallel, available / unit);
            if (parallel == 0) break;
        }
        return parallel;
    }

    private static boolean seenSameItemShortfall(KeyCounter slotRemaining, AEItemKey target, int limitIndex, KeyCounter stock) {
        int idx = 0;
        for (var prev : slotRemaining) {
            if (idx++ >= limitIndex) break;
            long planned = prev.getLongValue();
            if (planned > 0 && prev.getKey() instanceof AEItemKey prevItem && prevItem.getItem() == target.getItem() && stock.get(prevItem) < planned) {
                return true;
            }
        }
        return false;
    }

    private static boolean allowsDynamicRemainder(IPatternDetails.IInput input, AEItemKey planned, AEItemKey candidate, Level level) {
        return candidate != planned && candidate.getItem() == planned.getItem() &&
                (input.getRemainingKey(planned) != null || input.getRemainingKey(candidate) != null) &&
                input.isValid(candidate, level);
    }

    private static long saturatingAdd(long a, long b) {
        return b > Long.MAX_VALUE - a ? Long.MAX_VALUE : a + b;
    }

    boolean extract(int slot, long needed, IPatternDetails.IInput input, Level level, ListCraftingInventory inventory, KeyCounter taken) {
        boolean hasItemShortfall = false;
        for (var entry : remaining[slot]) {
            long planned = entry.getLongValue();
            if (planned <= 0) continue;
            var key = entry.getKey();
            long amount = Math.min(needed, planned);
            long used = amount > 0 ? inventory.extract(key, amount, Actionable.MODULATE) : 0;
            if (used > 0) {
                taken.add(key, used);
                needed -= used;
                if (needed == 0) return true;
            }
            if (used < planned && key instanceof AEItemKey) {
                hasItemShortfall = true;
            }
        }
        if (needed > 0 && hasItemShortfall) {
            for (var entry : remaining[slot]) {
                if (!(entry.getKey() instanceof AEItemKey plannedItem)) continue;
                long quotaLeft = entry.getLongValue() - taken.get(plannedItem);
                if (quotaLeft <= 0) continue;
                for (var candidate : inventory.list.findFuzzyKey(plannedItem, FuzzyMode.IGNORE_ALL)) {
                    if (!(candidate instanceof AEItemKey candidateItem) || remaining[slot].get(candidateItem) > 0) continue;
                    if (!allowsDynamicRemainder(input, plannedItem, candidateItem, level)) continue;
                    long used = inventory.extract(candidateItem, Math.min(needed, quotaLeft), Actionable.MODULATE);
                    if (used == 0) continue;
                    taken.add(candidateItem, used);
                    needed -= used;
                    quotaLeft -= used;
                    if (needed == 0) return true;
                    if (quotaLeft == 0) break;
                }
            }
        }
        return needed == 0;
    }

    void prepare(KeyCounter[] inputs) {
        for (int i = 0; i < inputs.length; i++) {
            prepared[i].clear();
            prepared[i].addAll(inputs[i]);
        }
    }

    void rollback(ListCraftingInventory inventory) {
        CraftingCpuHelper.reinjectPatternInputs(inventory, prepared);
    }

    void commit() {
        for (int i = 0; i < prepared.length; i++) {
            boolean hasFallback = false;
            for (var entry : prepared[i]) {
                var key = entry.getKey();
                long amount = entry.getLongValue();
                long expected = Math.min(amount, remaining[i].get(key));
                if (expected > 0) remaining[i].remove(key, expected);
                if (amount > expected) hasFallback = true;
            }
            if (hasFallback) {
                for (var entry : prepared[i]) {
                    var key = entry.getKey();
                    long amount = entry.getLongValue();
                    if (!(key instanceof AEItemKey usedItem) || remaining[i].contains(key)) continue;
                    long fallback = amount;
                    for (var remEntry : remaining[i]) {
                        long remVal = remEntry.getLongValue();
                        if (remVal <= 0 || !(remEntry.getKey() instanceof AEItemKey plannedItem) || plannedItem.getItem() != usedItem.getItem()) continue;
                        long deducted = Math.min(fallback, remVal);
                        remEntry.setValue(remVal - deducted);
                        fallback -= deducted;
                        if (fallback == 0) break;
                    }
                    if (fallback > 0) {
                        for (var remEntry : remaining[i]) {
                            long remVal = remEntry.getLongValue();
                            if (remVal <= 0) continue;
                            long deducted = Math.min(fallback, remVal);
                            remEntry.setValue(remVal - deducted);
                            fallback -= deducted;
                            if (fallback == 0) break;
                        }
                    }
                }
            }
            remaining[i].removeZeros();
        }
    }

    void write(CompoundTag task) {
        var slots = new ListTag();
        for (var slot : remaining) {
            var entries = new ListTag();
            for (var entry : slot) entries.add(GenericStack.writeTag(new GenericStack(entry.getKey(), entry.getLongValue())));
            slots.add(entries);
        }
        task.put(TAG, slots);
    }

    static TaskInputs read(CompoundTag task, IPatternDetails pattern) {
        var slots = task.getList(TAG, Tag.TAG_LIST);
        var inputs = pattern.getInputs();
        if (slots.size() != inputs.length) return null;
        var remaining = new KeyCounter[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            var entries = slots.getList(i);
            var slot = remaining[i] = new KeyCounter();
            for (int j = 0; j < entries.size(); j++) {
                var stack = GenericStack.readTag(entries.getCompound(j));
                if (stack == null || stack.amount() <= 0) return null;
                slot.add(stack.what(), stack.amount());
            }
        }
        return new TaskInputs(remaining);
    }
}

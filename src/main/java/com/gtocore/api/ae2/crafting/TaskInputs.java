package com.gtocore.api.ae2.crafting;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.inv.ListCraftingInventory;

/** 每个任务独占逐槽余量。供应器可能清空输入表，所以确认接单前单独保存实际预取量。 */
final class TaskInputs {

    private static final String TAG = "slotInputs";
    private final KeyCounter[] remaining;
    private final KeyCounter[] prepared;
    private final KeyCounter candidates = new KeyCounter();

    TaskInputs(KeyCounter[] remaining) {
        this.remaining = remaining;
        prepared = new KeyCounter[remaining.length];
        for (int i = 0; i < remaining.length; i++) prepared[i] = new KeyCounter();
    }

    long limit(IPatternDetails pattern, KeyCounter stock, long parallel, Level level) {
        var inputs = pattern.getInputs();
        for (int i = 0; i < inputs.length; i++) {
            var input = inputs[i];
            long available = 0;
            long quota = 0;
            var possibleInputs = input.getPossibleInputs();
            for (var entry : remaining[i]) {
                long amount = Math.min(entry.getLongValue(), stock.get(entry.getKey()));
                available = amount > Long.MAX_VALUE - available ? Long.MAX_VALUE : available + amount;
                quota = entry.getLongValue() > Long.MAX_VALUE - quota ? Long.MAX_VALUE : quota + entry.getLongValue();
            }
            long amount = possibleInputs[0].amount();
            long multiplier = input.getMultiplier();
            if (amount <= 0 || multiplier <= 0 || amount > Long.MAX_VALUE / multiplier) return 0;
            long unit = amount * multiplier;
            if (available / unit < parallel) {
                long validStock = 0;
                for (var entry : stock) {
                    if (!input.isValid(entry.getKey(), level)) continue;
                    validStock = entry.getLongValue() > Long.MAX_VALUE - validStock ? Long.MAX_VALUE : validStock + entry.getLongValue();
                }
                available = Math.max(available, Math.min(quota, validStock));
            }
            available = Math.min(available, quota);
            parallel = Math.min(parallel, available / unit);
            if (parallel == 0) break;
        }
        return parallel;
    }

    boolean extract(int slot, long needed, IPatternDetails.IInput input, Level level, ListCraftingInventory inventory, KeyCounter taken) {
        long quota = 0;
        for (var entry : remaining[slot]) {
            quota = entry.getLongValue() > Long.MAX_VALUE - quota ? Long.MAX_VALUE : quota + entry.getLongValue();
            long amount = Math.min(needed, entry.getLongValue());
            if (amount <= 0) continue;
            var key = entry.getKey();
            long used = inventory.extract(key, amount, Actionable.MODULATE);
            if (used == 0) continue;
            taken.add(key, used);
            needed -= used;
            quota -= used;
            if (needed == 0) return true;
        }
        if (needed > 0 && quota > 0) {
            candidates.clear();
            candidates.addAll(inventory.list.getMap());
            for (var entry : candidates) {
                var key = entry.getKey();
                if (!input.isValid(key, level)) continue;
                long used = inventory.extract(key, Math.min(needed, quota), Actionable.MODULATE);
                if (used == 0) continue;
                taken.add(key, used);
                needed -= used;
                quota -= used;
                if (needed == 0) return true;
                if (quota == 0) break;
            }
        }
        return false;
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
            long fallback = 0;
            for (var entry : prepared[i]) {
                long amount = entry.getLongValue();
                long expected = Math.min(amount, remaining[i].get(entry.getKey()));
                remaining[i].remove(entry.getKey(), expected);
                fallback += amount - expected;
            }
            if (fallback > 0) {
                for (var entry : remaining[i]) {
                    long amount = Math.min(fallback, entry.getLongValue());
                    remaining[i].remove(entry.getKey(), amount);
                    fallback -= amount;
                    if (fallback == 0) break;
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

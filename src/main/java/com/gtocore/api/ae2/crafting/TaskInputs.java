package com.gtocore.api.ae2.crafting;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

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

    TaskInputs(KeyCounter[] remaining) {
        this.remaining = remaining;
        prepared = new KeyCounter[remaining.length];
        for (int i = 0; i < remaining.length; i++) prepared[i] = new KeyCounter();
    }

    long limit(IPatternDetails pattern, KeyCounter stock, long parallel) {
        var inputs = pattern.getInputs();
        for (int i = 0; i < inputs.length; i++) {
            long available = 0;
            for (var entry : remaining[i]) {
                long amount = Math.min(entry.getLongValue(), stock.get(entry.getKey()));
                available = amount > Long.MAX_VALUE - available ? Long.MAX_VALUE : available + amount;
            }
            long amount = inputs[i].getPossibleInputs()[0].amount();
            long multiplier = inputs[i].getMultiplier();
            if (amount <= 0 || multiplier <= 0 || amount > Long.MAX_VALUE / multiplier) return 0;
            long unit = amount * multiplier;
            parallel = Math.min(parallel, available / unit);
            if (parallel == 0) break;
        }
        return parallel;
    }

    boolean extract(int slot, long needed, ListCraftingInventory inventory, KeyCounter taken) {
        for (var entry : remaining[slot]) {
            long amount = Math.min(needed, entry.getLongValue());
            if (amount <= 0) continue;
            var key = entry.getKey();
            long used = inventory.extract(key, amount, Actionable.MODULATE);
            if (used == 0) continue;
            taken.add(key, used);
            needed -= used;
            if (needed == 0) return true;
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
            for (var entry : prepared[i]) remaining[i].remove(entry.getKey(), entry.getLongValue());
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

package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.common.machine.noenergy.VirtualIngredientProviderMachine;

import appeng.api.networking.IStackWatcher;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;

import java.util.Arrays;

final class MEVirtualInputAvailability {

    private static final AEItemKey[] EMPTY_PROVIDERS = new AEItemKey[0];
    private static final long[] EMPTY_AMOUNTS = new long[0];
    private static final boolean[] EMPTY_FLAGS = new boolean[0];

    private AEItemKey[] providers = EMPTY_PROVIDERS;
    private long[] requiredAmounts = EMPTY_AMOUNTS;
    private boolean[] missingFlags = EMPTY_FLAGS;
    private int size;
    private int missingItemSlots;
    private int missingFluidSlots;
    private boolean stale;

    void clear() {
        if (size > 0) Arrays.fill(providers, 0, size, null);
        size = 0;
        missingItemSlots = 0;
        missingFluidSlots = 0;
        stale = false;
    }

    void add(AEItemKey provider, long requiredAmount, boolean fluid, int slot, boolean missing) {
        if (missing && slot >= 0) {
            if (fluid) missingFluidSlots |= 1 << slot;
            else missingItemSlots |= 1 << slot;
        }
        for (int i = 0; i < size; i++) {
            if (providers[i] == provider && requiredAmounts[i] == requiredAmount) {
                if (missing) missingFlags[i] = true;
                return;
            }
        }
        if (size == providers.length) {
            int next = Math.max(4, size << 1);
            providers = Arrays.copyOf(providers, next);
            requiredAmounts = Arrays.copyOf(requiredAmounts, next);
            missingFlags = Arrays.copyOf(missingFlags, next);
        }
        providers[size] = provider;
        requiredAmounts[size] = requiredAmount;
        missingFlags[size] = missing;
        size++;
    }

    void watch(IStackWatcher watcher) {
        for (int i = 0; i < size; i++) watcher.add(providers[i]);
    }

    boolean markStale(AEKey what, long aeAmount) {
        for (int i = 0; i < size; i++) {
            if (providers[i] != what) continue;
            boolean available = VirtualIngredientProviderMachine.realSupply(providers[i], aeAmount) >= requiredAmounts[i];
            if (missingFlags[i] == available) {
                stale = true;
                return true;
            }
        }
        return false;
    }

    boolean consumeStale() {
        boolean result = stale;
        stale = false;
        return result;
    }

    boolean markStaleIfWatched() {
        if (size == 0) return false;
        stale = true;
        return true;
    }

    boolean isItemMissing(int slot) {
        return (missingItemSlots & (1 << slot)) != 0;
    }

    boolean isFluidMissing(int slot) {
        return (missingFluidSlots & (1 << slot)) != 0;
    }
}

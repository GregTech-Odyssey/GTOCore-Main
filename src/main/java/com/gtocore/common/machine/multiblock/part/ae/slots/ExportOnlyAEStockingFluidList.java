package com.gtocore.common.machine.multiblock.part.ae.slots;

import com.gtocore.common.machine.multiblock.part.ae.MEStockingHatchPartMachineV2;

import com.gtolib.api.ae2.MEStockingRecovery;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyLongMap;
import appeng.api.stacks.GenericStack;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ExportOnlyAEStockingFluidList extends ExportOnlyAEFluidList {

    private final MEStockingHatchPartMachineV2 machine;

    public ExportOnlyAEStockingFluidList(MEStockingHatchPartMachineV2 holder, int slots) {
        super(holder, slots, () -> new ExportOnlyAEStockingFluidSlot(holder));
        this.machine = holder;
    }

    @Override
    boolean prepare(boolean invalidateSearch) {
        if (!machine.isWorkingEnabled() || !machine.isOnline()) return false;
        var grid = machine.getMainNode().getGrid();
        if (grid == null) return false;
        AEKeyLongMap<AEKey> map = null;
        int time = machine.getOffsetTimer();
        boolean changed = false;
        for (var i : inventory) {
            if (i.config == null) continue;
            var stock = i.stock;
            if (stock == null) continue;
            if (map == null) {
                map = grid.getStorageService().getCachedInventory().getMap();
            }
            if (((ExportOnlyAEStockingFluidSlot) i).refresh(map, stock.amount(), stock.what(), time)) {
                changed = true;
            }
        }
        if (changed) {
            emptyChanged = true;
            if (invalidateSearch) searchMapChanged = true;
        }
        return true;
    }

    // only consumable (chance > 0) contents are handled here (preventing phantom counts).
    @Override
    boolean accepts(boolean consume) {
        return consume;
    }

    @Override
    public boolean isAutoPull() {
        return machine.isAutoPull();
    }

    @Override
    public boolean isStocking() {
        return true;
    }

    @Override
    public boolean hasStackInConfig(GenericStack stack, boolean checkExternal) {
        boolean inThisHatch = super.hasStackInConfig(stack, false);
        if (inThisHatch) return true;
        if (checkExternal) {
            return machine.testConfiguredInOtherPart(stack);
        }
        return false;
    }

    private static final class ExportOnlyAEStockingFluidSlot extends ExportOnlyAEFluidSlot {

        private final MEStockingHatchPartMachineV2 machine;
        private long refreshTime;

        private ExportOnlyAEStockingFluidSlot(MEStockingHatchPartMachineV2 machine) {
            super();
            this.machine = machine;
        }

        private ExportOnlyAEStockingFluidSlot(MEStockingHatchPartMachineV2 machine, @Nullable GenericStack config, @Nullable GenericStack stock) {
            super(config, stock);
            this.machine = machine;
        }

        @Override
        public void setStock(@Nullable GenericStack stack) {
            if (stack != null) {
                long capacity = getCapacity();
                if (stack.amount() > capacity) stack = new GenericStack(stack.what(), capacity);
            }
            super.setStock(stack);
        }

        private boolean refresh(AEKeyLongMap<AEKey> map, long amount, AEKey request, int time) {
            // An empty network invalidates the slot even if it was refreshed this tick.
            if (refreshTime != time || map.isEmpty()) {
                refreshTime = time;
                var storage = Math.min(map.getAmount(request), getCapacity());
                if (storage > 0) {
                    if (amount != storage) {
                        this.stock = new GenericStack(request, storage);
                        return true;
                    }
                    return false;
                }
                this.stock = null;
                return true;
            }
            long capped = Math.min(amount, getCapacity());
            if (capped != amount) {
                this.stock = new GenericStack(request, capped);
                return true;
            }
            return false;
        }

        @Override
        public long extract(long amount, boolean simulate, boolean notify) {
            var current = stock;
            if (current == null || config == null || !machine.isOnline()) return 0;
            long request = Math.min(amount, Math.min(current.amount(), getCapacity()));
            if (request <= 0) return 0;
            var grid = machine.getMainNode().getGrid();
            if (grid == null) return 0;
            var key = current.what();
            // A failed recipe can leave this key waiting for space in the network.
            if (machine.getPendingStockReturns().get(key) > 0) return 0;
            long extracted = grid.getStorageService().getInventory().extract(key, request,
                    simulate ? Actionable.SIMULATE : Actionable.MODULATE, machine.getActionSource());
            if (!simulate) {
                machine.getThroughputCounter().remove(key, extracted);
                long remaining = current.amount() - extracted;
                stock = extracted < request || remaining == 0 ? null : new GenericStack(key, remaining);
                if (notify) onContentsChanged();
            }
            return extracted;
        }

        @Override
        void restore(AEFluidKey key, long amount) {
            var grid = machine.getMainNode().getGrid();
            var network = grid == null ? null : grid.getStorageService().getInventory();
            long inserted = MEStockingRecovery.restore(machine.getPendingStockReturns(), network,
                    machine.getActionSource(), machine.getThroughputCounter(), key, amount);
            if (inserted > 0) super.restore(key, inserted);
        }

        @Override
        public @NotNull ExportOnlyAEStockingFluidSlot copy() {
            return new ExportOnlyAEStockingFluidSlot(machine, this.config == null ? null : copy(this.config), this.stock == null ? null : copy(this.stock));
        }
    }
}

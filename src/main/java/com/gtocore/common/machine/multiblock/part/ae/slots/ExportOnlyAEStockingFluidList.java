package com.gtocore.common.machine.multiblock.part.ae.slots;

import com.gtocore.common.machine.multiblock.part.ae.MEStockingHatchPartMachineV2;

import com.gtolib.api.ae2.MEStockingRecovery;

import appeng.api.config.Actionable;
import appeng.api.networking.storage.IStorageService;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyLongMap;
import appeng.api.stacks.GenericStack;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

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
        var storageService = grid.getStorageService();
        AEKeyLongMap<AEKey> map = null;
        int time = machine.getOffsetTimer();
        boolean changed = false;
        for (var i : inventory) {
            var config = i.config;
            if (config == null) continue;
            var slot = (ExportOnlyAEStockingFluidSlot) i;
            if (map == null && slot.needsRefresh(time)) {
                map = storageService.getCachedInventory().getMap();
            }
            if (slot.refresh(storageService, map, config.what(), time)) {
                changed = true;
            }
        }
        if (changed) {
            emptyChanged = true;
            if (invalidateSearch) searchMapChanged = true;
        }
        return true;
    }

    public void syncSlot(ExportOnlyAEFluidSlot slot, @Nullable AEKey key, long amount, int time) {
        if (!(slot instanceof ExportOnlyAEStockingFluidSlot stockingSlot)) {
            slot.setStock(key != null && amount > 0 ? new GenericStack(key, amount) : null);
            return;
        }
        stockingSlot.sync(key, amount, time);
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
        private long refreshTime = -1;

        private ExportOnlyAEStockingFluidSlot(MEStockingHatchPartMachineV2 machine) {
            super();
            this.machine = machine;
        }

        private ExportOnlyAEStockingFluidSlot(MEStockingHatchPartMachineV2 machine, @Nullable GenericStack config, @Nullable GenericStack stock) {
            super(config, stock);
            this.machine = machine;
        }

        @Override
        public void setConfig(@Nullable GenericStack config) {
            if (Objects.equals(this.config, config)) return;
            super.setConfig(config);
            this.refreshTime = -1;
            if (config == null) {
                this.stock = null;
                onContentsChanged();
                return;
            }
            var key = config.what();
            if (this.stock != null && !key.matches(this.stock)) {
                this.stock = null;
            }
            if (!machine.isAutoPull() && !machine.isRemote() && machine.isWorkingEnabled() && machine.isOnline()) {
                var grid = machine.getMainNode().getGrid();
                if (grid != null) {
                    long capacity = getCapacity();
                    long live = grid.getStorageService().getInventory().extract(key, capacity, Actionable.SIMULATE, machine.getActionSource());
                    this.refreshTime = machine.getOffsetTimer();
                    long clamped = Math.min(live, capacity);
                    this.stock = clamped > 0 ? new GenericStack(key, clamped) : null;
                }
            }
            onContentsChanged();
        }

        @Override
        public void setStock(@Nullable GenericStack stack) {
            this.refreshTime = machine.getOffsetTimer();
            if (stack != null) {
                long clamped = Math.min(stack.amount(), getCapacity());
                stack = clamped > 0 ? (clamped == stack.amount() ? stack : new GenericStack(stack.what(), clamped)) : null;
            }
            super.setStock(stack);
        }

        private void sync(@Nullable AEKey key, long amount, int time) {
            this.refreshTime = time;
            if (key == null || amount <= 0) {
                if (this.stock != null) {
                    this.stock = null;
                    onContentsChanged();
                }
                return;
            }
            long clamped = Math.min(amount, getCapacity());
            if (clamped <= 0) {
                if (this.stock != null) {
                    this.stock = null;
                    onContentsChanged();
                }
                return;
            }
            var current = this.stock;
            if (current != null && current.amount() == clamped && key.matches(current)) return;
            this.stock = new GenericStack(key, clamped);
            onContentsChanged();
        }

        private boolean needsRefresh(int time) {
            return refreshTime != time;
        }

        private boolean refresh(IStorageService storageService, @Nullable AEKeyLongMap<AEKey> map, AEKey request, int time) {
            var current = this.stock;
            boolean sameKey = current != null && current.amount() > 0 && request.matches(current);
            long currentAmount = sameKey ? current.amount() : 0;
            long capacity = getCapacity();
            if (refreshTime != time && map != null) {
                refreshTime = time;
                long available = map.getAmount(request);
                if (sameKey && available < Math.max(1L, currentAmount)) {
                    available = storageService.getInventory().extract(request, capacity, Actionable.SIMULATE, machine.getActionSource());
                }
                long storage = Math.min(available, capacity);
                if (storage > 0) {
                    if (!sameKey || currentAmount != storage) {
                        this.stock = new GenericStack(request, storage);
                        return true;
                    }
                    return false;
                }
                if (current != null) {
                    this.stock = null;
                    return true;
                }
                return false;
            }
            if (current != null) {
                if (!sameKey) {
                    this.stock = null;
                    return true;
                }
                long capped = Math.min(currentAmount, capacity);
                if (capped != currentAmount) {
                    this.stock = capped > 0 ? new GenericStack(request, capped) : null;
                    return true;
                }
            }
            return false;
        }

        @Override
        public long extract(long amount, boolean simulate, boolean notify) {
            var current = stock;
            if (current == null || current.amount() <= 0 || config == null || !machine.isOnline()) return 0;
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
                stock = extracted < request || remaining <= 0 ? null : new GenericStack(key, remaining);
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

package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEItemSlot;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEStockingItemList;

import com.gtolib.GTOCore;
import com.gtolib.api.ae2.MEStockingRecovery;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.machine.annotation.SaveToDataStick;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.multiblock.IMEStockingPart;
import com.gregtechceu.gtceu.integration.ae2.slot.IConfigurableSlotList;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.blockentity.SaveToItem;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.function.Predicate;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class MEStockingBusPartMachine extends MEInputBusPartMachine implements IMEStockingPart {

    @SaveToDataStick(setter = "setAutoPull", order = -1)
    @SaveToDisk(defaultValue = "false")
    private boolean autoPull;

    @Getter
    @SaveToDisk(key = "pendingStockReturns")
    @SaveToItem(saveOnClone = false)
    private KeyCounter pendingStockReturns = new KeyCounter();

    public MEStockingBusPartMachine(MetaMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    public void addedToController(IMultiController controller) {
        super.addedToController(controller);
        IMEStockingPart.super.addedToController(controller);
    }

    @Override
    public void removedFromController(IMultiController controller) {
        IMEStockingPart.super.removedFromController(controller);
        super.removedFromController(controller);
    }

    @Override
    boolean isCapacityLimited() {
        return false;
    }

    @Override
    protected ExportOnlyAEStockingItemList createInventory() {
        return new ExportOnlyAEStockingItemList(this, CONFIG_SIZE);
    }

    @Override
    public void setWorkingEnabled(boolean workingEnabled) {
        boolean wasReady = !isRemote() && isWorkingEnabled() && isOnline();
        super.setWorkingEnabled(workingEnabled);
        if (!isRemote() && wasReady != (isWorkingEnabled() && isOnline())) {
            aeItemHandler.onContentsChanged();
        }
    }

    @Override
    public void setOnline(boolean isOnline) {
        boolean wasReady = !isRemote() && isWorkingEnabled() && isOnline();
        super.setOnline(isOnline);
        if (!isRemote() && wasReady != (isWorkingEnabled() && isOnline())) {
            aeItemHandler.onContentsChanged();
        }
    }

    /////////////////////////////////
    // ********** Sync ME *********//
    /////////////////////////////////

    @Override
    void syncME() {
        IGrid grid = getMainNode().getGrid();
        if (grid == null) return;
        MEStorage networkInv = grid.getStorageService().getInventory();
        if (MEStockingRecovery.flush(pendingStockReturns, networkInv, getActionSourceField(), throughputCounter)) {
            onChanged();
        }
        if (autoPull) {
            refreshList();
        } else {
            int time = getOffsetTimer();
            var list = (ExportOnlyAEStockingItemList) this.aeItemHandler;
            for (ExportOnlyAEItemSlot slot : list.getInventory()) {
                var config = slot.getConfig();
                if (config != null) {
                    var key = config.what();
                    long extracted = networkInv.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, getActionSourceField());
                    if (extracted > 0) {
                        list.syncSlot(slot, key, extracted, time);
                        continue;
                    }
                }
                list.syncSlot(slot, null, 0, time);
            }
        }
    }

    @Override
    protected void flushInventory() {
        // no-op, nothing to send back to the network
    }

    @Override
    public void setDistinct(boolean isDistinct) {
        super.setDistinct(isDistinct);
        if (!isRemote() && !isDistinct) {
            // Ensure that our configured items won't match any other buses in the multiblock.
            // Needed since we allow duplicates in distinct mode on, but not off
            validateConfig();
        }
    }

    @Override
    public IConfigurableSlotList getSlotList() {
        return aeItemHandler;
    }

    @Override
    public void onPaintingColorChanged(int color) {
        super.onPaintingColorChanged(color);
        if (!isRemote() && !isDistinct()) {
            validateConfig();
        }
    }

    @Override
    public boolean testConfiguredInOtherPart(@Nullable GenericStack config) {
        if (config == null || !isFormed() || isDistinct()) return false;
        int color = getPaintingColor();
        for (var controller : getControllers()) {
            for (var part : controller.getParts(MEStockingBusPartMachine.class)) {
                if (part == this || part.isDistinct() || part.getPaintingColor() != color) continue;
                if (part.aeItemHandler.hasStackInConfig(config, false)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void setAutoPull(boolean autoPull) {
        this.autoPull = autoPull;
        if (!isRemote()) {
            if (!this.autoPull) {
                this.aeItemHandler.clearInventory(0);
            } else if (updateMEStatus()) {
                this.refreshList();
                updateInventorySubscription();
            }
        }
    }

    boolean test(AEKey what) {
        return true;
    }

    private void refreshList() {
        IGrid grid = this.getMainNode().getGrid();
        if (grid == null) {
            aeItemHandler.clearInventory(0);
            return;
        }
        var counter = grid.getStorageService().getCachedInventory();
        if (counter.isEmpty()) {
            aeItemHandler.clearInventory(0);
            return;
        }
        MEStorage networkStorage = grid.getStorageService().getInventory();

        var queue = new PriorityQueue<>(CONFIG_SIZE, Comparator.comparingLong(GenericStack::amount));

        try {
            for (var entry : counter) {
                long amount = entry.getLongValue();
                if (amount <= 0) continue;
                var what = entry.getKey();
                if (!(what instanceof AEItemKey)) continue;
                boolean free = queue.size() < CONFIG_SIZE;
                if (!free && queue.peek().amount() >= amount) continue;
                if (!test(what)) continue;
                var stack = new GenericStack(what, amount);
                if (testConfiguredInOtherPart(stack)) continue;
                if (free) {
                    queue.offer(stack);
                } else {
                    queue.poll();
                    queue.offer(stack);
                }
            }
        } catch (NullPointerException e) {
            GTOCore.LOGGER.error("exception in MEStockingBusPartMachine.refreshList");
        }

        int size = queue.size();
        if (size == 0) {
            aeItemHandler.clearInventory(0);
            return;
        }

        var valid = new GenericStack[size];
        int count = 0;
        while (!queue.isEmpty()) {
            var stack = queue.poll();
            var what = stack.what();
            long request = networkStorage.extract(what, stack.amount(), Actionable.SIMULATE, getActionSourceField());
            if (request > 0) {
                valid[count++] = new GenericStack(what, request);
            }
        }

        aeItemHandler.clearInventory(count);
        var inv = this.aeItemHandler.getInventory();
        for (int i = 0; i < count; i++) {
            inv[i].setConfig(new GenericStack(valid[count - 1 - i].what(), 1));
        }
        for (int i = 0; i < count; i++) {
            inv[i].setStock(valid[count - 1 - i]);
        }
    }

    ///////////////////////////////
    // ********** GUI ***********//
    ///////////////////////////////
    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        IMEStockingPart.super.attachConfigurators(configuratorPanel);
        super.attachConfigurators(configuratorPanel);
    }

    @Override
    protected InteractionResult onScrewdriverClick(Player playerIn, InteractionHand hand, Direction gridSide, BlockHitResult hitResult) {
        if (!isRemote()) {
            setAutoPull(!autoPull);
            if (autoPull) {
                playerIn.sendSystemMessage(Component.translatable("gtceu.machine.me.stocking_auto_pull_enabled"));
            } else {
                playerIn.sendSystemMessage(Component.translatable("gtceu.machine.me.stocking_auto_pull_disabled"));
            }
        }
        return InteractionResult.sidedSuccess(isRemote());
    }

    @Override
    public boolean isAutoPull() {
        return this.autoPull;
    }

    @Override
    public void setAutoPullTest(final Predicate<GenericStack> autoPullTest) {}
}

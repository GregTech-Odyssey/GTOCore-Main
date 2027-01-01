package com.gtocore.common.machine.multiblock.part.ae.slots;

import com.gregtechceu.gtceu.api.machine.trait.NotifiableContentHandler;
import com.gregtechceu.gtceu.datasynclib.GTDataFixer;
import com.gregtechceu.gtceu.integration.ae2.slot.IConfigurableSlot;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import appeng.api.stacks.GenericStack;

import com.gto.datasynclib.AbstractDataSerializable;
import com.gto.datasynclib.LogicalSide;
import com.gto.datasynclib.datastream.codec.ValueOps;
import com.gto.datasynclib.util.ValueCodecs;

import lombok.Setter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.LongSupplier;

public abstract class ExportOnlyAESlot extends AbstractDataSerializable implements IConfigurableSlot {

    private LongSupplier capacity = () -> Long.MAX_VALUE;

    public void setCapacity(LongSupplier capacity) {
        this.capacity = capacity;
    }

    public long getCapacity() {
        return capacity.getAsLong();
    }

    private static final String CONFIG_TAG = "config";
    private static final String STOCK_TAG = "stock";
    @Nullable
    @Setter
    private NotifiableContentHandler handler;
    @Nullable
    GenericStack config;
    /** 槽位的当前库存，可为空。 */
    @Nullable
    GenericStack stock;

    ExportOnlyAESlot(@Nullable GenericStack config, @Nullable GenericStack stock) {
        this.config = config;
        this.stock = stock;
    }

    ExportOnlyAESlot() {
        this(null, null);
    }

    @Nullable
    public GenericStack requestStack() {
        if (this.stock != null && this.stock.amount() <= 0) {
            this.stock = null;
        }
        if (this.config == null || (this.stock != null && !this.config.what().matches(this.stock))) {
            return null;
        }
        long target = Math.min(this.config.amount(), getCapacity());
        if (this.stock == null) {
            return target > 0 ? copy(this.config, target) : null;
        }
        if (this.stock.amount() < target) {
            return copy(this.config, target - this.stock.amount());
        }
        return null;
    }

    @Nullable
    public GenericStack exceedStack() {
        if (this.stock != null && this.stock.amount() <= 0) {
            this.stock = null;
        }
        if (this.config == null && this.stock != null) {
            return copy(this.stock);
        }
        if (this.config != null && this.stock != null) {
            long target = Math.min(this.config.amount(), getCapacity());
            if (this.config.what().matches(this.stock) && target < this.stock.amount()) {
                return copy(this.stock, this.stock.amount() - target);
            }
            if (!this.config.what().matches(this.stock)) {
                return copy(this.stock);
            }
        }
        return null;
    }

    final void onContentsChanged() {
        markAsChanged();
        if (handler != null) handler.onContentsChanged();
    }

    protected abstract void addStack(GenericStack stack);

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        if (this.config != null) {
            CompoundTag configTag = GenericStack.writeTag(this.config);
            tag.put(CONFIG_TAG, configTag);
        }
        if (this.stock != null) {
            CompoundTag stockTag = GenericStack.writeTag(this.stock);
            tag.put(STOCK_TAG, stockTag);
        }
        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        if (tag.contains(CONFIG_TAG)) {
            this.config = GenericStack.readTag(tag.getCompound(CONFIG_TAG));
        }
        if (tag.contains(STOCK_TAG)) {
            this.stock = GenericStack.readTag(tag.getCompound(STOCK_TAG));
        }
    }

    static GenericStack copy(GenericStack stack) {
        return new GenericStack(stack.what(), stack.amount());
    }

    public static GenericStack copy(GenericStack stack, long amount) {
        return new GenericStack(stack.what(), amount);
    }

    @Override
    @Nullable
    public GenericStack getConfig() {
        return this.config;
    }

    @Override
    public void setConfig(@Nullable final GenericStack config) {
        if (this.config == config) return;
        boolean wasVisible = this.config != null && this.config.what().matches(stock);
        this.config = config;
        if (wasVisible != (config != null && config.what().matches(stock))) onContentsChanged();
        else markAsChanged();
    }

    @Override
    @Nullable
    public GenericStack getStock() {
        return this.stock;
    }

    @Override
    public void writeBuffer(LogicalSide side, @NotNull FriendlyByteBuf data) {
        GenericStack.writeBuffer(this.config, data);
        GenericStack.writeBuffer(this.stock, data);
    }

    @Override
    public void readBuffer(LogicalSide side, @NotNull FriendlyByteBuf data) {
        this.config = GenericStack.readBuffer(data);
        this.stock = GenericStack.readBuffer(data);
    }

    @Override
    public @NotNull Object writeValue(@NotNull ValueOps ops) {
        return ValueCodecs.COMPOUND_TAG.encode(ops, serializeNBT());
    }

    @Override
    public void readValue(@NotNull Object data, @NotNull ValueOps ops) {
        deserializeNBT(GTDataFixer.COMPOUND_TAG.decode(ops, data));
    }
}

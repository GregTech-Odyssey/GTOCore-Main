package com.gtocore.common.machine.mana;

import com.gtocore.utils.ManaUnification;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.capability.IManaContainer;
import com.gtolib.api.machine.mana.feature.IManaMachine;
import com.gtolib.api.machine.mana.trait.NotifiableManaContainer;
import com.gtolib.utils.MathUtil;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IFancyUIMachine;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.uipro.elements.Form;
import com.gregtechceu.gtceu.uipro.elements.StatusPanel;
import com.gregtechceu.gtceu.uipro.elements.Switch;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.blockentity.SaveToItem;

import com.hollingsworth.arsnouveau.api.source.ISourceTile;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.mojang.blaze3d.MethodsReturnNonnullByDefault;
import com.suried.gtoutils.schedule.Task;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import vazkii.botania.api.mana.ManaEndpoint;
import vazkii.botania.api.mana.ManaPool;
import vazkii.botania.api.mana.ManaReceiver;
import vazkii.botania.common.block.block_entity.mana.ManaSplitterBlockEntity;
import vazkii.botania.xplat.XplatAbstractions;

import java.util.Optional;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * 超级魔力缸：单个方块存下 long 上限的魔力，并自动把存量输出给相邻的魔力接收方（魔力池、魔力机器、魔力管道）与魔源容器。
 * <p>
 * 本身实现 {@link ManaPool}，所以魔力管道会把它当魔力池直接抽取；两个方向都按 {@link ManaUnification} 的
 * 4 魔源 = 1 魔力折算，输出魔源时只送 4 的整数倍，扣掉的魔力与送出的魔源严格等价。
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@DataGeneratorScanned
public final class SuperManaTankMachine extends MetaMachine implements IManaMachine, ManaPool, ISourceTile, IControllable, IFancyUIMachine {

    /** 内部缓存上限：long 最大值。 */
    public static final long MAX_MANA = Long.MAX_VALUE;
    private static final int OUTPUT_INTERVAL = 20;

    @RegisterLanguage(cn = "魔力存量", en = "Stored Mana")
    private static final Component LINE_MANA = Component.translatable("gtocore.machine.super_mana_tank.mana");
    @RegisterLanguage(cn = "可折魔源", en = "Convertible Source")
    private static final Component LINE_SOURCE = Component.translatable("gtocore.machine.super_mana_tank.source");
    @RegisterLanguage(cn = "自动输出", en = "Auto Output")
    private static final Component ROW_OUTPUT = Component.translatable("gtocore.machine.super_mana_tank.output");

    @SaveToItem
    @SaveToDisk
    private final NotifiableManaContainer manaContainer;
    private final ManaEndpoint manaEndpoint;
    @SaveToDisk(defaultValue = "true")
    private boolean autoOutput = true;
    @Nullable
    private Task outputSubs;

    public SuperManaTankMachine(MetaMachineBlockEntity holder) {
        super(holder);
        // 上限给 long 最大值，但每秒 IO 上限只给 int 上限：容器算 rateMultiplier * maxIORate 时会溢出
        manaContainer = new NotifiableManaContainer(this, IO.BOTH, MAX_MANA, Integer.MAX_VALUE);
        manaEndpoint = ManaUnification.of(manaContainer, 0);
    }

    @Override
    public @NotNull IManaContainer getManaContainer() {
        return manaContainer;
    }

    @Override
    public boolean canReceiveManaFromBursts() {
        return true;
    }

    @Override
    public boolean isOutputtingPower() {
        return autoOutput;
    }

    @Override
    public int getMaxMana() {
        return MathUtil.saturatedCast(MAX_MANA);
    }

    @Override
    public long getMaxManaLong() {
        return MAX_MANA;
    }

    @Override
    public long getCurrentManaLong() {
        return manaContainer.getCurrentMana();
    }

    @Override
    public void receiveManaLong(long mana) {
        if (mana > 0) {
            manaContainer.addManaUnrestricted(mana, false);
        } else if (mana < 0) {
            manaContainer.removeManaUnrestricted(mana == Long.MIN_VALUE ? Long.MAX_VALUE : -mana, false);
        }
    }

    @Override
    public long addMana(long amount, boolean simulate) {
        return manaEndpoint.addMana(amount, simulate);
    }

    @Override
    public long removeMana(long amount, boolean simulate) {
        return manaEndpoint.removeMana(amount, simulate);
    }

    @Override
    public Optional<DyeColor> getColor() {
        return Optional.empty();
    }

    @Override
    public void setColor(Optional<DyeColor> color) {}

    //////////////////////////////////////
    // ********** 自动输出 **********//
    //////////////////////////////////////

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) {
            outputSubs = subscribeServerTick(outputSubs, this::tickOutput, OUTPUT_INTERVAL);
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        if (outputSubs != null) {
            outputSubs.cancel();
            outputSubs = null;
        }
    }

    private void tickOutput() {
        if (!autoOutput || manaContainer.getCurrentMana() <= 0) return;
        Level level = getLevel();
        if (level == null) return;
        for (var facing : GTUtil.DIRECTIONS) {
            if (manaContainer.getCurrentMana() <= 0) return;
            // 邻居缓存：方块状态与方块实体都直接取缓存，不再按坐标查找
            var be = holder.getNeighborBlockEntity(facing);
            if (be == null) continue;
            var receiver = XplatAbstractions.INSTANCE.findManaReceiver(level, getPos().relative(facing),
                    holder.getNeighborBlockState(facing), be, facing.getOpposite());
            if (receiver != null) {
                outputMana(receiver);
            } else if (be instanceof ISourceTile sourceTile) {
                outputSource(sourceTile);
            }
        }
    }

    private void outputMana(ManaReceiver receiver) {
        if (receiver == this || receiver instanceof ManaSplitterBlockEntity || receiver.isFull() || !receiver.canReceiveManaFromBursts()) return;
        ManaEndpoint.transfer(manaEndpoint, receiver, manaContainer.getCurrentMana());
    }

    private void outputSource(ISourceTile sourceTile) {
        if (sourceTile == this || !sourceTile.canAcceptSource()) return;
        ManaEndpoint.transfer(manaEndpoint, ManaUnification.of(sourceTile), manaContainer.getCurrentMana());
    }

    //////////////////////////////////////
    // ********** 魔源容纳 **********//
    //////////////////////////////////////

    @Override
    public int getTransferRate() {
        return Integer.MAX_VALUE;
    }

    @Override
    public long getTransferRateLong() {
        return Long.MAX_VALUE;
    }

    @Override
    public boolean canAcceptSource() {
        return manaContainer.getCurrentMana() < MAX_MANA;
    }

    @Override
    public int getSource() {
        return ISourceTile.clampToInt(getSourceLong());
    }

    @Override
    public long getSourceLong() {
        return ManaUnification.manaToSource(manaContainer.getCurrentMana());
    }

    @Override
    public int getMaxSource() {
        return Integer.MAX_VALUE;
    }

    @Override
    public long getMaxSourceLong() {
        return ManaUnification.manaToSource(MAX_MANA);
    }

    @Override
    public void setMaxSource(int maxSource) {}

    @Override
    public int setSource(int source) {
        return ISourceTile.clampToInt(setSourceLong(source));
    }

    @Override
    public long setSourceLong(long source) {
        manaContainer.setCurrentMana(ManaUnification.sourceToMana(source));
        return getSourceLong();
    }

    @Override
    public int addSource(int source) {
        return ISourceTile.clampToInt(addSourceLong(source));
    }

    @Override
    public long addSource(long amount, boolean simulate) {
        long mana = ManaUnification.sourceToMana(amount);
        if (mana <= 0) return 0;
        return ManaUnification.manaToSource(manaContainer.addManaUnrestricted(mana, simulate));
    }

    @Override
    public long addSourceLong(long source) {
        addSource(source, false);
        return getSourceLong();
    }

    @Override
    public int removeSource(int amount) {
        return ISourceTile.clampToInt(removeSourceLong(amount));
    }

    @Override
    public long removeSource(long amount, boolean simulate) {
        if (amount <= 0) return 0;
        long mana = amount / ManaUnification.SOURCE_PER_MANA + (amount % ManaUnification.SOURCE_PER_MANA == 0 ? 0 : 1);
        long removed = manaContainer.removeManaUnrestricted(mana, simulate);
        return Math.min(amount, ManaUnification.manaToSource(removed));
    }

    /** 向上取整扣魔力：手出去的魔源绝不会比扣掉的魔力更值钱，不会被套利。 */
    @Override
    public long removeSourceLong(long amount) {
        removeSource(amount, false);
        return getSourceLong();
    }

    //////////////////////////////////////
    // ********** 控制与界面 **********//
    //////////////////////////////////////

    @Override
    public boolean isWorkingEnabled() {
        return autoOutput;
    }

    @Override
    public void setWorkingEnabled(boolean isWorkingAllowed) {
        autoOutput = isWorkingAllowed;
    }

    private Component manaText() {
        return Component.literal(FormattingUtil.formatNumbers(manaContainer.getCurrentMana()) + " / ∞");
    }

    private Component sourceText() {
        return Component.literal(FormattingUtil.formatNumbers(ManaUnification.manaToSource(manaContainer.getCurrentMana())));
    }

    @Override
    public Widget createUIWidget() {
        var status = new StatusPanel();
        status.addLine(LINE_MANA, this::manaText);
        status.addLine(LINE_SOURCE, this::sourceText);
        var outputSwitch = Switch.of(this::isWorkingEnabled, this::setWorkingEnabled);
        return Form.page().addChildren(status, Form.controlRow(ROW_OUTPUT, outputSwitch));
    }
}

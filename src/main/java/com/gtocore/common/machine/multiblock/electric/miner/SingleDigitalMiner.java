package com.gtocore.common.machine.multiblock.electric.miner;

import com.gtocore.client.forge.ForgeClientEvent;

import com.gtolib.api.machine.feature.IDigitalMiner;
import com.gtolib.api.machine.impl.DigitalMinerLogic;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.cover.filter.ItemFilter;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfiguratorButton;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.feature.IDataInfoProvider;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.transfer.key.StackInventory;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;
import com.gregtechceu.gtceu.common.item.PortableScannerBehavior;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.elements.Form;
import com.gregtechceu.gtceu.uipro.elements.ItemSlot;
import com.gregtechceu.gtceu.uipro.elements.RichText;
import com.gregtechceu.gtceu.uipro.elements.ScrollerView;
import com.gregtechceu.gtceu.uipro.elements.SlotGrid;
import com.gregtechceu.gtceu.uipro.elements.StatusPanel;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uiwidgets.icon.WidgetIcons;
import com.gregtechceu.gtceu.uiwidgets.multiblock.ControlPanel;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.util.ClickData;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.mojang.blaze3d.MethodsReturnNonnullByDefault;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class SingleDigitalMiner extends SimpleTieredMachine implements IDigitalMiner, IDataInfoProvider {

    private static final List<Component> RANGE_TOOLTIPS = Collections.singletonList(SHOW_RANGE_TOOLTIP);
    // modify from gtmt

    @SaveToDisk
    protected final StackInventory filterInventory;
    private final int maximumRadius;
    @Getter
    protected ItemFilter itemFilter;
    private final long energyPerTick;
    // miner property
    @Getter
    @SaveToDisk(defaultValue = "0")
    @SyncToClient
    private int minerRadius;
    @Getter
    @SaveToDisk(defaultValue = "0")
    @SyncToClient
    private int minHeight;
    @Getter
    @SaveToDisk(defaultValue = "0")
    @SyncToClient
    private int maxHeight;
    @SaveToDisk(defaultValue = "0")
    private int silkLevel;

    //////////////////////////////////////
    // ***** Initialization ******//

    public SingleDigitalMiner(MetaMachineBlockEntity holder, int tier, Object... args) {
        super(holder, tier, GTMachineUtils.defaultTankSizeFunction, args);
        this.energyPerTick = GTValues.VEX[tier - 1];
        this.filterInventory = createFilterItemHandler();
        this.silkLevel = 0;
        this.minHeight = 0;
        this.maxHeight = 64;
        this.maximumRadius = (int) (8 * Math.pow(2, tier));
        this.minerRadius = maximumRadius;
    }

    /// ///////////////////////////////////

    protected StackInventory createFilterItemHandler() {
        var transfer = new StackInventory();
        transfer.setFilter(
                item -> item.is(GTItems.ITEM_FILTER.asItem()) || item.is(GTItems.TAG_FILTER.asItem()));
        transfer.setOnContentsChanged(() -> {
            if (getLevel() != null && !isRemote()) filterChange();
        });
        return transfer;
    }

    @Override
    public RecipeLogic createRecipeLogic(Object... args) {
        return new DigitalMinerLogic(this);
    }

    @Override
    public void onMachineRemoved() {
        clearInventory(exportItems.storage);
        clearInventory(filterInventory);
    }

    public AABB getMinerArea() {
        var pos = this.getPos();
        return new AABB(pos.getX() - minerRadius, maxHeight, pos.getZ() - minerRadius, pos.getX() + minerRadius, minHeight, pos.getZ() + minerRadius);
    }

    @Override
    public IDigitalMiner.MinerConfig getMinerConfig() {
        return new MinerConfig(getMinerArea(), silkLevel > 0 ? energyPerTick * 4 : energyPerTick, 20, (int) Math.pow(2, tier - 1), silkLevel, itemFilter, null, FluidMode.Ignore);
    }

    @Override
    public DigitalMinerLogic getRecipeLogic() {
        return (DigitalMinerLogic) super.getRecipeLogic();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) filterChange();
    }

    @Override
    public void onUnload() {
        if (getLevel() != null && isRemote()) ForgeClientEvent.setMinerRangeVisible(this, false);
        super.onUnload();
    }

    @Override
    public boolean drainInput(boolean simulate) {
        long cost = silkLevel > 0 ? energyPerTick * 4 : energyPerTick;
        long resultEnergy = energyContainer.getEnergyStored() - cost;
        if (resultEnergy >= 0L && resultEnergy <= energyContainer.getEnergyCapacity()) {
            if (!simulate)
                energyContainer.removeEnergy(cost);
            return true;
        }
        return false;
    }

    @Override
    public Widget createUIWidget() {
        var text = new RichText().darkBackground();
        text.textSupplier(isRemote() ? null : this::addDisplayText);
        var display = new StatusPanel(UISizes.CONTENT_WIDTH);
        display.setBackground(UITheme.DISPLAY_SCREEN);
        display.addChild(text);
        var controls = ControlPanel.of(this);
        addControls(controls);

        // 输出槽始终可见，屏幕较小时只滚动状态和设置。
        int slots = exportItems.storage.size();
        int rows = Math.ceilDiv(slots, UISizes.SLOTS_PER_ROW);
        var settings = ScrollerView.page("digital_miner.settings", UISizes.CONTENT_WIDTH).adaptiveWidth()
                .reservePageHeight(rows * UISizes.SLOT_SIZE + UISizes.SECTION_GAP);
        settings.addScrollViewChild(UIElement.column(UISizes.CONTENT_WIDTH).layout(l -> l.gapAll(UISizes.SECTION_GAP))
                .addChildren(display, controls.build()));
        return Form.page().addChildren(settings, SlotGrid.of(UISizes.SLOTS_PER_ROW, slots, i -> ItemSlot.of(exportItems.storage, i, true, false)));
    }

    private void addControls(ControlPanel controls) {
        controls.add(MinerControls.filterAndSilk(this, filterInventory, () -> silkLevel != 0, this::setSilk));
        controls.addInt(MinerControls.RADIUS, this::getMinerRadius, this::setMinerRadius, 1, maximumRadius);
        controls.add(MinerControls.pair(MinerControls.cell(this, MIN_HEIGHT, this::getMinHeight, this::setMinHeight, this::minBuildHeight, this::maxBuildHeight),
                MinerControls.cell(this, MAX_HEIGHT, this::getMaxHeight, this::setMaxHeight, this::minBuildHeight, this::maxBuildHeight)));
        var reset = MinerControls.resetButton(this, this::resetRecipe);
        controls.add(UIElement.row(UISizes.CONTROL_HEIGHT).addChild(reset));
    }

    public void setMinerRadius(int radius) {
        minerRadius = radius;
        resetMiningArea();
    }

    public void setMinHeight(int height) {
        minHeight = height;
        resetMiningArea();
    }

    public void setMaxHeight(int height) {
        maxHeight = height;
        resetMiningArea();
    }

    private void resetMiningArea() {
        if (isRemote()) return;
        var logic = getRecipeLogic();
        // 立即丢弃旧范围，等工作刻检查启用状态和供电后再扫描。
        logic.resetArea(false);
        logic.updateTickSubscription();
    }

    private int minBuildHeight() {
        var level = getLevel();
        return level == null ? -64 : level.getMinBuildHeight();
    }

    private int maxBuildHeight() {
        var level = getLevel();
        return level == null ? 320 : level.getMaxBuildHeight();
    }

    private void resetRecipe() {
        setWorkingEnabled(false);
        getRecipeLogic().resetRecipeLogic();
    }

    private void filterChange() {
        this.itemFilter = null;
        if (!filterInventory.getStackInSlot(0).isEmpty())
            this.itemFilter = ItemFilter.loadFilter(filterInventory.getStackInSlot(0));
        resetRecipe();
    }

    private void setSilk(boolean silk) {
        silkLevel = silk ? 1 : 0;
        resetRecipe();
    }

    private void addDisplayText(List<Component> textList) {
        textList.add(Component.translatable("gtocore.digital_miner.to_be_mined").append(String.valueOf(getRecipeLogic().getOreAmount())));
        if (getRecipeLogic().isDone())
            textList.add(Component.translatable("gtceu.multiblock.large_miner.done").withStyle(ChatFormatting.GREEN));
        else if (getRecipeLogic().isWorking())
            textList.add(Component.translatable("gtceu.multiblock.large_miner.working").withStyle(ChatFormatting.GOLD));
        else if (!this.isWorkingEnabled())
            textList.add(Component.translatable("gtceu.multiblock.work_paused"));
        if (getRecipeLogic().isInventoryFull())
            textList.add(Component.translatable("gtceu.multiblock.large_miner.invfull").withStyle(ChatFormatting.RED));
        if (!drainInput(true))
            textList.add(Component.translatable("gtceu.multiblock.large_miner.needspower").withStyle(ChatFormatting.RED));
    }

    //////////////////////////////////////
    // ******* Interaction *******//

    /// ///////////////////////////////////
    @Override
    protected InteractionResult onScrewdriverClick(Player playerIn, InteractionHand hand, Direction gridSide,
                                                   BlockHitResult hitResult) {
        if (isRemote()) return InteractionResult.SUCCESS;

        if (!this.isActive()) {
            if (minerRadius == 1) setMinerRadius(maximumRadius);
            else if (playerIn.isShiftKeyDown()) setMinerRadius(Math.round(minerRadius / 2.0f));
            else setMinerRadius(minerRadius - 1);
            onChanged();

            int workingArea = minerRadius;
            playerIn.sendSystemMessage(
                    Component.translatable("gtceu.universal.tooltip.working_area", workingArea, workingArea));
        } else {
            playerIn.sendSystemMessage(Component.translatable("gtceu.multiblock.large_miner.errorradius"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public List<Component> getDataInfo(PortableScannerBehavior.DisplayMode mode) {
        if (mode == PortableScannerBehavior.DisplayMode.SHOW_ALL ||
                mode == PortableScannerBehavior.DisplayMode.SHOW_MACHINE_INFO) {
            int workingArea = minerRadius;
            return Collections.singletonList(
                    Component.translatable("gtceu.universal.tooltip.working_area", workingArea, workingArea));
        }
        return new ArrayList<>();
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        super.attachConfigurators(configuratorPanel);
        configuratorPanel.attachConfigurators(new IFancyConfiguratorButton() {

            @Override
            public IGuiTexture getIcon() {
                return WidgetIcons.HIGHLIGHT;
            }

            @Override
            public List<Component> getTooltips() {
                return RANGE_TOOLTIPS;
            }

            @Override
            public boolean isPersistent() {
                return true;
            }

            @Override
            public boolean isLatched() {
                return isRemote() && ForgeClientEvent.isMinerRangeVisible(SingleDigitalMiner.this);
            }

            @Override
            public void onClick(ClickData clickData) {
                if (clickData.isRemote) ForgeClientEvent.setMinerRangeVisible(SingleDigitalMiner.this, !isLatched());
            }
        });
    }
}

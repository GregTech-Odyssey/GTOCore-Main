package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.config.GTORules;

import com.gtolib.api.machine.trait.MELimitedOutputItemHandler;
import com.gtolib.api.machine.trait.MEStorageCapacity;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.gui.fancy.TabsWidget;
import com.gregtechceu.gtceu.api.recipe.handler.IFilteredHandler;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.integration.ae2.utils.KeyStorage;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.elements.Form;

import net.minecraft.MethodsReturnNonnullByDefault;

import appeng.api.networking.IGridNodeListener;

import com.gto.datasynclib.annotations.AdditionalHolder;
import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.blockentity.SaveToItem;

import com.lowdragmc.lowdraglib.gui.widget.Widget;
import lombok.Getter;

import javax.annotation.ParametersAreNonnullByDefault;

@MethodsReturnNonnullByDefault
@ParametersAreNonnullByDefault
public class MEOutputBusPartMachineV2 extends StatusTrackedMEPartMachine {

    @AdditionalHolder
    private final MEStorageCapacity capacity = MEStorageCapacity.forMEHatch(this, this::isCapacityLimited);

    protected boolean isCapacityLimited() {
        return GTORules.ME_CAPACITY_LIMIT.get();
    }

    @SaveToItem(saveOnClone = false)
    @SaveToDisk
    private final KeyStorage internalBuffer;
    private final MELimitedOutputItemHandler handler;

    @Getter
    @SaveToItem(saveOnClone = false)
    @SaveToDisk(defaultValue = "10000")
    private int priority = 10000;

    public MEOutputBusPartMachineV2(MetaMachineBlockEntity holder) {
        super(holder, IO.OUT);
        internalBuffer = new KeyStorage();
        handler = new MELimitedOutputItemHandler(this, internalBuffer, capacity::items);
    }

    private void setPriority(int priority) {
        if (priority == Integer.MIN_VALUE) return;
        this.priority = priority;
        handler.setPriority(priority);
        RecipeHandlerUnit.notify(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        handler.setPriority(priority);
    }

    @Override
    public void attachSideTabs(TabsWidget sideTabs) {
        super.attachSideTabs(sideTabs);
        sideTabs.attachSubTab(IFilteredHandler.createOutputPriorityConfigurator(this::getPriority, this::setPriority));
    }

    @Override
    public void setWorkingEnabled(boolean workingEnabled) {
        super.setWorkingEnabled(workingEnabled);
        handler.updateAutoOutputSubscription();
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        super.onMainNodeStateChanged(reason);
        handler.updateAutoOutputSubscription();
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        super.superAttachConfigurators(configuratorPanel);
    }

    @Override
    public Widget createMainPage(FancyMachineUIWidget widget) {
        return MEPartUI.mainPage(this, widget, buildPage());
    }

    @Override
    public Widget createUIWidget() {
        return buildPage();
    }

    /** 页面："等待输出"网格（每行 9 格，只读）。 */
    private UIElement buildPage() {
        return Form.page().addChild(MEPartUI.waitingList("me.output_bus.waiting", this.internalBuffer, false));
    }
}

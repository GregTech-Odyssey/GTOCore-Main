package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.api.machine.ITagFilterMachine;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEFluidList;
import com.gtocore.utils.Caches;

import com.gtolib.api.ae2.MEHatchCapacity;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.machine.annotation.SaveToDataStick;
import com.gregtechceu.gtceu.uipro.elements.Form;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.CompoundTag;

import appeng.api.stacks.AEFluidKey;

import com.gto.datasynclib.annotations.SaveToDisk;

import com.glodblock.github.extendedae.common.me.taglist.TagPriorityList;
import com.glodblock.github.extendedae.xmod.gregtech.TagEditor;
import com.lowdragmc.lowdraglib.gui.widget.Widget;

import javax.annotation.ParametersAreNonnullByDefault;

@MethodsReturnNonnullByDefault
@ParametersAreNonnullByDefault
public class METagFilterInputHatchPartMachine extends MEInputHatchPartMachine implements ITagFilterMachine {

    private static final long MAX_KEEP_AMOUNT = Long.MAX_VALUE;

    @SaveToDataStick(setter = "setTagWhite")
    @SaveToDisk(defaultValue = "")
    private String tagWhite = "";
    @SaveToDataStick(setter = "setTagBlack")
    @SaveToDisk(defaultValue = "")
    private String tagBlack = "";
    @SaveToDataStick(setter = "setKeepAmount")
    @SaveToDisk(defaultValue = "64000")
    private long keepAmount = 64000;

    private TagPriorityList filter;

    public METagFilterInputHatchPartMachine(MetaMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    ExportOnlyAEFluidList createTank() {
        return new ExportOnlyAEFluidList(this, CONFIG_SIZE) {

            @Override
            public boolean isAutoPull() {
                return true;
            }
        };
    }

    @Override
    public Widget createMainPage(FancyMachineUIWidget widget) {
        return MEPartUI.mainPage(this, widget, Form.page().addChildren(
                MEHatchCapacity.statusPanel(capacityTracker, false, true),
                TagFilterUI.create(this),
                METagFilterInput.keepAmountSection(this::getKeepAmount, this::setKeepAmount, MAX_KEEP_AMOUNT, true), createUIWidget()));
    }

    @Override
    void syncME() {
        var grid = getMainNode().getGrid();
        if (grid == null) return;
        if (filter == null) filter = Caches.getTagPriorityList(tagWhite, tagBlack);
        METagFilterInput.refreshConfigs(aeFluidHandler.getInventory(), AEFluidKey.class, filter, keepAmount, grid.getStorageService(), getActionSourceField());
        super.syncME();
    }

    @Override
    public void saveToItem(CompoundTag tag) {
        ITagFilterMachine.super.saveToItem(tag);
        tag.putLong("KeepAmount", keepAmount);
    }

    @Override
    public void loadFromItem(CompoundTag tag) {
        ITagFilterMachine.super.loadFromItem(tag);
        if (tag.contains("KeepAmount")) {
            setKeepAmount(tag.getLong("KeepAmount"));
        }
    }

    @Override
    public TagEditor.Mode filterMode() {
        return TagEditor.Mode.INPUT;
    }

    public void setTagWhite(String white) {
        setTagFilters(white, tagBlack);
    }

    public void setTagBlack(String black) {
        setTagFilters(tagWhite, black);
    }

    @Override
    public void setTagFilters(String white, String black) {
        if (white.equals(tagWhite) && black.equals(tagBlack)) return;
        tagWhite = white;
        tagBlack = black;
        filter = Caches.getTagPriorityList(white, black);
        onChanged();
    }

    private long getKeepAmount() {
        return keepAmount;
    }

    private void setKeepAmount(long keepAmount) {
        this.keepAmount = Math.clamp(keepAmount, 1, MAX_KEEP_AMOUNT);
        onChanged();
    }

    @Override
    public boolean isItemFilter() {
        return false;
    }

    @Override
    public String getTagWhite() {
        return this.tagWhite;
    }

    @Override
    public String getTagBlack() {
        return this.tagBlack;
    }
}

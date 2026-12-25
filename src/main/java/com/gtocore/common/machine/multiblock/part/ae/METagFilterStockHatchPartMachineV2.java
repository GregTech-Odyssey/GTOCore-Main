package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.api.machine.ITagFilterMachine;
import com.gtocore.utils.Caches;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.machine.annotation.SaveToDataStick;
import com.gregtechceu.gtceu.uipro.elements.Form;

import net.minecraft.MethodsReturnNonnullByDefault;

import appeng.api.stacks.AEKey;
import appeng.util.prioritylist.IPartitionList;

import com.gto.datasynclib.annotations.SaveToDisk;

import com.glodblock.github.extendedae.xmod.gregtech.TagEditor;
import com.lowdragmc.lowdraglib.gui.widget.Widget;

import javax.annotation.ParametersAreNonnullByDefault;

@MethodsReturnNonnullByDefault
@ParametersAreNonnullByDefault
public class METagFilterStockHatchPartMachineV2 extends MEStockingHatchPartMachineV2 implements ITagFilterMachine {

    @SaveToDataStick(setter = "setTagWhite")
    @SaveToDisk(defaultValue = "")
    private String tagWhite = "";
    @SaveToDataStick(setter = "setTagBlack")
    @SaveToDisk(defaultValue = "")
    private String tagBlack = "";

    private IPartitionList filter;

    public METagFilterStockHatchPartMachineV2(MetaMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    public Widget createMainPage(FancyMachineUIWidget widget) {
        return MEPartUI.mainPage(this, widget, Form.page().addChildren(TagFilterUI.create(this), createUIWidget()));
    }

    @Override
    boolean test(AEKey what) {
        if (filter == null) filter = Caches.getTagPriorityList(tagWhite, tagBlack);
        return filter.isListed(what);
    }

    @Override
    public TagEditor.Mode filterMode() {
        return TagEditor.Mode.STOCK;
    }

    @Override
    public boolean filterPulling() {
        return isAutoPull();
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

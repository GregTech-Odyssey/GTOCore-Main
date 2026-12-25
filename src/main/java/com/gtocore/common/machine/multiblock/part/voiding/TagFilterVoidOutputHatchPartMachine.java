package com.gtocore.common.machine.multiblock.part.voiding;

import com.gtocore.api.machine.ITagFilterMachine;
import com.gtocore.utils.Caches;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.AEKeyFilter;
import appeng.util.prioritylist.IPartitionList;

import com.gto.datasynclib.annotations.SaveToDisk;

import com.glodblock.github.extendedae.xmod.gregtech.TagEditor;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import lombok.Getter;

public final class TagFilterVoidOutputHatchPartMachine extends VoidOutputHatchPartMachine implements ITagFilterMachine, AEKeyFilter {

    @Getter
    @SaveToDisk(defaultValue = "")
    private String tagWhite = "";
    @Getter
    @SaveToDisk(defaultValue = "")
    private String tagBlack = "";

    private IPartitionList filter;

    public TagFilterVoidOutputHatchPartMachine(MetaMachineBlockEntity holder) {
        super(holder, GTValues.HV);
    }

    @Override
    public boolean matches(AEKey key) {
        if (!(key instanceof AEFluidKey fluidKey)) return false;
        if (filter == null) filter = Caches.getTagPriorityList(tagWhite, tagBlack);
        return filter.isListed(AEFluidKey.of(fluidKey.getFluid()));
    }

    private void onSlotChanged() {
        filter = null;
        if (tagWhite.isBlank() && tagBlack.isBlank()) {
            handler.setFilter(null);
        } else {
            handler.setFilter(this);
        }
        RecipeHandlerUnit.notify(this);
    }

    @Override
    public TagEditor.Mode filterMode() {
        return TagEditor.Mode.VOID;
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
        onSlotChanged();
        onChanged();
    }

    @Override
    public boolean isItemFilter() {
        return false;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        onSlotChanged();
    }

    @Override
    public Widget createUIWidget() {
        return TagFilterUI.create(this);
    }
}

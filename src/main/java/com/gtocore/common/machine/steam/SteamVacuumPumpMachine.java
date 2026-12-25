package com.gtocore.common.machine.steam;

import com.gtolib.api.machine.feature.IVacuumMachine;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyTooltip;
import com.gregtechceu.gtceu.api.gui.fancy.TooltipsPanel;
import com.gregtechceu.gtceu.api.machine.steam.SimpleSteamMachine;
import com.gregtechceu.gtceu.uiwidgets.icon.WidgetIcons;

import net.minecraft.network.chat.Component;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import com.suried.gtoutils.schedule.Task;
import lombok.Getter;

import java.util.Collections;

public final class SteamVacuumPumpMachine extends SimpleSteamMachine implements IVacuumMachine {

    @SaveToDisk(defaultValue = "0")
    @SyncToClient
    private int vacuumTier;
    @SaveToDisk(defaultValue = "0")
    private int totalTime;
    @Getter
    private Task tickSubs;

    public SteamVacuumPumpMachine(MetaMachineBlockEntity holder, boolean isHighPressure, Object... args) {
        super(holder, isHighPressure, args);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) {
            tickSubs = subscribeServerTick(tickSubs, this::tick, 20);
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        if (tickSubs != null) {
            tickSubs.cancel();
            tickSubs = null;
        }
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        update();
    }

    private void tick() {
        int previousTime = totalTime;
        if (getRecipeLogic().isWorking()) {
            if (totalTime < 2400) totalTime = Math.min(2400, totalTime + 20);
        } else if (totalTime > 0) {
            totalTime = Math.max(0, totalTime - 40);
        }
        int newTier;
        if (isHighPressure() && totalTime >= 1200) {
            newTier = 2;
        } else if (totalTime >= (isHighPressure() ? 600 : 1200)) {
            newTier = 1;
        } else {
            newTier = 0;
        }
        if (newTier != vacuumTier) {
            vacuumTier = newTier;
            requestSync();
            onChanged();
            update();
        } else if (totalTime != previousTime) {
            onChanged();
        }
    }

    @Override
    public void attachTooltips(TooltipsPanel tooltipsPanel) {
        super.attachTooltips(tooltipsPanel);
        tooltipsPanel.attachTooltips(new IFancyTooltip.Basic(() -> WidgetIcons.STATUS_INFO, () -> Collections.singletonList(Component.translatable("gtocore.recipe.vacuum.tier", vacuumTier)), () -> true, () -> null));
    }

    @Override
    public int getVacuumTier() {
        return this.vacuumTier;
    }
}

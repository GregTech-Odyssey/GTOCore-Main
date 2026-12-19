package com.gtocore.common.machine.electric;

import com.gtocore.common.data.GTORecipeTypes;
import com.gtocore.data.IdleReason;

import com.gtolib.api.capability.IHeatContainer;
import com.gtolib.api.capability.IWirelessChargerInteraction;
import com.gtolib.api.machine.heat.HeatHandler;
import com.gtolib.api.machine.heat.feature.IHeatContainerMachine;
import com.gtolib.api.machine.impl.WirelessChargerMachine;
import com.gtolib.api.machine.trait.NotifiableSafeEnergyContainer;
import com.gtolib.api.recipe.RecipeBuilder;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.GTCapability;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableInventory;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.handler.ICustomRecipeLogicHolder;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.transfer.key.IKeyHandler;

import net.minecraft.core.Direction;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import com.suried.gtoutils.schedule.Task;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class ElectricHeaterMachine extends WorkableTieredMachine implements IHeatContainerMachine, ICustomRecipeLogicHolder, IWirelessChargerInteraction {

    public static final int MaxTemperature = 1200;

    @Getter
    @SaveToDisk
    @SyncToClient
    private final HeatHandler heatContainer;
    private NetCache<WirelessChargerMachine> netCache;
    private Task tickSubs;

    public ElectricHeaterMachine(MetaMachineBlockEntity holder) {
        super(holder, 1, t -> 8000);
        heatContainer = new HeatHandler(holder, MaxTemperature, 2, 0.4, 0.01);
        heatContainer.setSideIOCondition(s -> s == Direction.UP);
        heatContainer.setAllowExplosion(false);
        heatContainer.addChangedListener(getRecipeLogic()::updateTickSubscription);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        heatContainer.onLoad();
        if (!isRemote()) {
            tickSubs = subscribeServerTick(tickSubs, () -> charge(tickSubs), 20);
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        heatContainer.onUnLoad();
        if (tickSubs != null) {
            tickSubs.cancel();
            tickSubs = null;
        }
        removeNetMachineCache();
    }

    @Override
    @Nullable
    public UUID getUUID() {
        return getOwnerUUID();
    }

    @Override
    public NetCache<WirelessChargerMachine> getNetCache() {
        var cache = netCache;
        if (cache == null) netCache = cache = new NetCache<>();
        return cache;
    }

    @Override
    public @Nullable <T> Object getGTCapability(@NotNull Class<T> cap, @Nullable Direction side) {
        if (cap == IHeatContainer.class) {
            if (testHeatCapability(side)) return heatContainer;
            return GTCapability.EMPTY;
        }
        return super.getGTCapability(cap, side);
    }

    @Override
    protected @NotNull NotifiableEnergyContainer createEnergyContainer(Object @NotNull... args) {
        long tierVoltage = GTValues.V[tier];
        return new NotifiableSafeEnergyContainer(this, tierVoltage << 6, tierVoltage, getMaxInputOutputAmperage());
    }

    @Override
    protected @NotNull NotifiableInventory<AEFluidKey> createImportFluidHandler(Object @NotNull... args) {
        return NotifiableInventory.fluids(this, 0, 0, IO.NONE).setAvailable(false);
    }

    @Override
    @Nullable
    public IKeyHandler<AEItemKey> getItemHandlerCap(@Nullable Direction side, boolean useCoverCapability) {
        return null;
    }

    @Override
    @Nullable
    public IKeyHandler<AEFluidKey> getFluidHandlerCap(@Nullable Direction side, boolean useCoverCapability) {
        return null;
    }

    @Override
    @NotNull
    public GTRecipeType getRecipeType() {
        return GTORecipeTypes.MANA_HEATER_RECIPES;
    }

    @Override
    public GTRecipe fullModifyRecipe(RecipeHandlerUnit unit, GTRecipeDefinition definition) {
        return definition.toRuntime();
    }

    @Override
    public void onWorking() {
        super.onWorking();
        if (getOffsetTimer() % 10 == 0) {
            if (heatContainer.currentHeat + 16 < heatContainer.maxHeat) {
                heatContainer.addHeatUnrestricted(16, false);
            } else {
                getRecipeLogic().markLastRecipeDirty();
            }
        }
    }

    @Override
    public GTRecipeDefinition createCustomRecipe(RecipeHandlerUnit unit) {
        if (heatContainer.currentHeat + 16 >= heatContainer.maxHeat) {
            IdleReason.HEAT_FULL.setReason(this, heatContainer.currentHeat, heatContainer.maxHeat);
            return null;
        }
        return RecipeBuilder.ofRaw().duration(20).EUt(30).build();
    }
}

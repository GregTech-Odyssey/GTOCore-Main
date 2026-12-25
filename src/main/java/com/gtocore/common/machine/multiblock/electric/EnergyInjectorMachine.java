package com.gtocore.common.machine.multiblock.electric;

import com.gtocore.common.data.GTORecipeDataKeys;
import com.gtocore.common.wireless.energy.WirelessIdle;
import com.gtocore.data.IdleReason;

import com.gtolib.api.machine.impl.part.WirelessEnergyInterfacePartMachine;
import com.gtolib.api.machine.multiblock.ElectricMultiblockMachine;
import com.gtolib.api.recipe.RecipeBuilder;
import com.gtolib.api.wireless.energy.endpoint.EnergyEndpoint;
import com.gtolib.api.wireless.energy.quantity.U126;
import com.gtolib.api.wireless.energy.transfer.SettlementResult;
import com.gtolib.utils.MathUtil;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.item.capability.ElectricItem;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.ICustomRecipeLogicHolder;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.energy.IEnergyStorage;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyTypes;

import com.gto.datasynclib.util.holder.ObjHolder;

import org.jetbrains.annotations.NotNull;

import java.math.BigInteger;

public final class EnergyInjectorMachine extends ElectricMultiblockMachine implements ICustomRecipeLogicHolder {

    private static final int[] SETTLE_SPANS = { 0, 20, 200, 1200, 6000 };

    private WirelessEnergyInterfacePartMachine energyInterfacePartMachine;

    public EnergyInjectorMachine(MetaMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    public boolean hasOverclockConfig() {
        return false;
    }

    @Override
    public boolean hasBatchConfig() {
        return false;
    }

    @Override
    public void onPartScan(@NotNull IMultiPart part) {
        super.onPartScan(part);
        if (energyInterfacePartMachine == null && part instanceof WirelessEnergyInterfacePartMachine hatchPartMachine) {
            energyInterfacePartMachine = hatchPartMachine;
        }
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        energyInterfacePartMachine = null;
    }

    @Override
    public boolean alwaysSearchRecipe() {
        return true;
    }

    @Override
    public GTRecipeDefinition createCustomRecipe(RecipeHandlerUnit unit) {
        EnergyEndpoint port = energyInterfacePartMachine == null ? null : energyInterfacePartMachine.getPort();
        if (port != null && !port.isOpen(getTier())) {
            WirelessIdle.report(this, port.account().isNone() ? SettlementResult.NO_ACCOUNT : SettlementResult.NO_COVERAGE, port, getTier(), 0);
            return null;
        }
        ObjHolder<BigInteger> eu = new ObjHolder<>(BigInteger.ZERO);
        RecipeBuilder builder = getRecipeBuilder();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            int count = MathUtil.saturatedCast(amount);
            ItemStack output = itemKey.toStack(count);
            boolean processed = false;

            if (GTCapabilityHelper.getElectricItem(output) instanceof ElectricItem electricItem && electricItem.getTier() <= getTier()) {
                long chargeNeeded = electricItem.getMaxCharge() - electricItem.getCharge();
                if (chargeNeeded > 0) {
                    // 需要充电
                    var change = BigInteger.valueOf(chargeNeeded).multiply(BigInteger.valueOf(count));
                    eu.value = eu.value.add(change);
                    electricItem.setCharge(electricItem.getMaxCharge());
                    processed = true;
                }
            }

            if (output.getDamageValue() > 0) {
                eu.value = eu.value.add(BigInteger.valueOf((long) output.getDamageValue() << 7).multiply(BigInteger.valueOf(count)));
                output.setDamageValue(0);
                processed = true;
            }

            if (!processed) {
                IEnergyStorage energyStorage = GTCapabilityHelper.getForgeEnergyItem(output);
                if (energyStorage != null) {
                    int change = (energyStorage.getMaxEnergyStored() - energyStorage.getEnergyStored()) * count;
                    if (change > 0) {
                        eu.value = eu.value.add(BigInteger.valueOf((long) Math.ceil((double) change / 64)));
                        energyStorage.receiveEnergy(change, false);
                        processed = true;
                    }
                }
            }

            if (processed) {
                builder.outputItems(output);
                builder.inputItems(KeyIngredient.exact(itemKey), (long) count);
            }
            return false;
        });
        if (eu.value.compareTo(BigInteger.ZERO) > 0) {

            if (port != null) {
                long hi = U126.hi(eu.value);
                long lo = U126.lo(eu.value);
                var result = SettlementResult.NO_TRANSFER;
                for (int span : SETTLE_SPANS) {
                    result = port.checkSettle(hi, lo, getTier(), span);
                    if (result.ok()) return builder.duration(Math.max(1, span)).addData(GTORecipeDataKeys.WIRELESS_EU_HI, hi).addData(GTORecipeDataKeys.WIRELESS_EU_LO, lo).addData(GTORecipeDataKeys.WIRELESS_SETTLE_TICKS, span).build();
                    if (result != SettlementResult.NO_TRANSFER) break;
                }
                WirelessIdle.report(this, result, port, getTier(), eu.value.doubleValue());
                return null;
            } else {
                var voltage = getOverclockVoltage();
                if (voltage <= 0) {
                    IdleReason.NO_ENERGY_HATCH.setReason(this);
                    return null;
                }
                return builder.EUt(voltage).duration(Math.max(1, eu.value.divide(BigInteger.valueOf(voltage)).intValue())).build();
            }
        }
        return null;
    }

    @Override
    public boolean handleRecipeInput(RecipeHandlerUnit unit, GTRecipe recipe) {
        long hi = recipe.data.getLong(GTORecipeDataKeys.WIRELESS_EU_HI);
        long lo = recipe.data.getLong(GTORecipeDataKeys.WIRELESS_EU_LO);
        if (hi == 0 && lo == 0) return super.handleRecipeInput(unit, recipe);
        var port = energyInterfacePartMachine == null ? null : energyInterfacePartMachine.getPort();
        return port != null && port.settleThen(hi, lo, getTier(), recipe.data.getInt(GTORecipeDataKeys.WIRELESS_SETTLE_TICKS), () -> super.handleRecipeInput(unit, recipe));
    }
}

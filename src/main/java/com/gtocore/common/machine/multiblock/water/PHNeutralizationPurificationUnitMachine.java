package com.gtocore.common.machine.multiblock.water;

import com.gtocore.common.machine.multiblock.part.SensorPartMachine;

import com.gtolib.api.recipe.IdleReason;
import com.gtolib.utils.MathUtil;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.IRecipeHandler;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.integration.ae2.slot.IConfigurableSlotList;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

import com.gto.datasynclib.annotations.SaveToDisk;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PHNeutralizationPurificationUnitMachine extends WaterPurificationUnitMachine {

    private static final ItemStack SodiumHydroxide = ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumHydroxide);
    private static final Fluid HydrochloricAcid = GTMaterials.HydrochloricAcid.getFluid();

    private static final GenericStack BASE_INPUT = new GenericStack(AEItemKey.of(SodiumHydroxide), 1);
    private static final GenericStack ACID_INPUT = new GenericStack(AEFluidKey.of(HydrochloricAcid), 1);

    @SaveToDisk(defaultValue = "7")
    private float ph = 7;

    @SaveToDisk(defaultValue = "0")
    private long inputCount;

    private final List<SensorPartMachine> sensorPartMachines = new ArrayList<>(2);

    public PHNeutralizationPurificationUnitMachine(MetaMachineBlockEntity holder) {
        super(holder, 8);
    }

    @Override
    public void onPartScan(IMultiPart part) {
        super.onPartScan(part);
        if (part instanceof SensorPartMachine sensorPartMachine) {
            sensorPartMachines.add(sensorPartMachine);
        }
    }

    @Override
    public void onStructureFormed() {
        sensorPartMachines.clear();
        super.onStructureFormed();
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        sensorPartMachines.clear();
    }

    @Override
    void addWorkingText(List<Component> textList) {
        textList.add(Component.literal("pH: " + ph));
        super.addWorkingText(textList);
    }

    private boolean isNeutral() {
        return ph >= 6.95 && ph <= 7.05;
    }

    @Override
    double getSuccessChance() {
        return isNeutral() ? 100 : 0;
    }

    @Override
    public void onWorking() {
        super.onWorking();
        if (getOffsetTimer() % 20 == 0) {
            int sh = MathUtil.saturatedCast(getItemAmount(true, SodiumHydroxide.getItem())[0]);
            if (inputItem(SodiumHydroxide.getItem(), sh)) {
                ph = Math.min(14, ph + sh * 0.01F);
            }
            int hc = MathUtil.saturatedCast(getFluidAmount(true, HydrochloricAcid)[0]);
            if (inputFluid(HydrochloricAcid, hc)) {
                ph = Math.max(0.01F, ph - hc * 0.001F);
            }
            sensorPartMachines.forEach(s -> s.update(ph));
        }
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        if (isNeutral()) finishFluid(WaterPurificationPlantMachine.GradePurifiedWater4, inputCount * 9 / 10);
    }

    // 酸碱在工作中按 pH 投加，开工只检查能否供料。三级水尚未扣除，单槽水仓不能再接收盐酸。
    private static boolean canSupply(IRecipeHandler[] handlers, GenericStack reagent) {
        var key = reagent.what();
        for (var handler : handlers) {
            if (!handler.isActive() || handler.isNotConsumable()) continue;
            var storage = handler.storage(key.getType());
            if (storage != null) {
                if (storage.indexOf(key) >= 0 || storage.insertKey(key, 1, Actionable.SIMULATE) > 0) return true;
            } else if (handler instanceof IConfigurableSlotList slots) {
                if (slots.hasStackInConfig(reagent, false)) return true;
            } else if (handler.available(key.getType(), KeyIngredient.exact(key)) > 0) return true;
        }
        return false;
    }

    @Override
    long prepareRecipe(RecipeHandlerUnit unit) {
        eut = 0;
        inputCount = Math.min(parallel(), unit.getFluidAmount(true, WaterPurificationPlantMachine.GradePurifiedWater3)[0]);
        if (inputCount <= 0) return 0;
        if (!canSupply(unit.itemHandlers, BASE_INPUT) || !canSupply(unit.fluidHandlers, ACID_INPUT)) {
            IdleReason.INVALID_INPUT.setReason(this);
            return 0;
        }
        if (!simulateOutputFluid(WaterPurificationPlantMachine.GradePurifiedWater4, inputCount * 9 / 10)) return 0;
        recipe = getRecipeBuilder().duration(WaterPurificationPlantMachine.DURATION).inputFluids(WaterPurificationPlantMachine.GradePurifiedWater3, inputCount).buildRawRecipe();
        if (matchRecipe(unit, recipe)) {
            ph = ((float) Math.random() * 5) + 4.5F;
            calculateVoltage(inputCount);
        }
        return eut;
    }
}

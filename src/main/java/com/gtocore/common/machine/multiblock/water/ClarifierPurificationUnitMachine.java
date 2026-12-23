package com.gtocore.common.machine.multiblock.water;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.machine.multiblock.FluidRenderUtils;

import com.gtolib.api.machine.feature.multiblock.IFluidRendererMachine;
import com.gtolib.api.recipe.IdleReason;
import com.gtolib.api.recipe.RecipeBuilder;
import com.gtolib.utils.NumberUtils;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.ActionResult;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.recipe.info.FluidRecipeInfo;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import appeng.api.stacks.AEItemKey;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;
import com.gto.datasynclib.blockentity.SaveToItem;

import lombok.Getter;

import java.util.List;
import java.util.Set;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class ClarifierPurificationUnitMachine extends WaterPurificationUnitMachine implements IFluidRendererMachine {

    private static final Fluid AIR = GTMaterials.Air.getFluid();

    @SaveToDisk(defaultValue = "0")
    private int count;
    @SaveToDisk(defaultValue = "0")
    private int backwashWater;
    @SaveToDisk(defaultValue = "0")
    @SaveToItem(saveOnClone = false)
    private int pendingScrap;
    @SaveToDisk(defaultValue = "0")
    private int chance;
    @Getter
    @SyncToClient(scheduleUpdate = true, autoDetect = false)
    private final Set<BlockPos> fluidBlockOffsets = FluidRenderUtils.emptyFluidBlockOffsets();
    @Getter
    @SyncToClient
    private Fluid cachedFluid;

    public ClarifierPurificationUnitMachine(MetaMachineBlockEntity holder) {
        super(holder, 1);
    }

    @Override
    public void beforeWorking(RecipeHandlerUnit unit, GTRecipe recipe) {
        cachedFluid = IFluidRendererMachine.getFluid(recipe);
        super.beforeWorking(unit, recipe);
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        FluidRenderUtils.loadFluidBlockOffsets(this);
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        FluidRenderUtils.clearFluidBlockOffsets(this);
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        super.addDisplayText(textList);
        if (count > 100) {
            textList.add(Component.translatable("gtceu.top.maintenance_broken").withStyle(ChatFormatting.YELLOW));
        }
    }

    @Override
    long prepareRecipe(RecipeHandlerUnit unit) {
        eut = 0;
        if (count > 100) {
            int scrap = count / 20;
            if (!simulateOutputItem(GTOItems.SCRAP.asItem(), scrap)) {
                IdleReason.INSUFFICIENT_OUT.setReason(this);
                return 0;
            }
            if (backwashWater == 0) {
                backwashWater = (200 + GTValues.RNG.nextInt(100)) * 1000;
                onChanged();
            }
            GTRecipe backwash = getRecipeBuilder()
                    .inputFluids(AIR, count * 10000L)
                    .inputFluids(Fluids.WATER, backwashWater)
                    .outputItems(GTOItems.SCRAP.asItem(), scrap)
                    .buildRawRecipe();
            if (!handleRecipeInput(unit, backwash)) {
                setIdleReason(ActionResult.failInsufficientIn(FluidRecipeInfo.INSTANCE.getName()));
                return 0;
            }
            count = 0;
            backwashWater = 0;
            pendingScrap = scrap;
        }
        if (pendingScrap > 0) {
            pendingScrap -= (int) outputUpTo(AEItemKey.of(GTOItems.SCRAP.asItem()), pendingScrap);
            onChanged();
            if (pendingScrap > 0) {
                IdleReason.INSUFFICIENT_OUT.setReason(this);
                return 0;
            }
        }
        long inputCount = Math.min(parallel(), unit.getFluidAmount(true, Fluids.WATER)[0]);
        if (inputCount > 0) {
            long outputCount = inputCount * 9 / 10;
            RecipeBuilder builder = getRecipeBuilder();
            builder.duration(WaterPurificationPlantMachine.DURATION).inputFluids(Fluids.WATER, inputCount);
            long bonusWater = outputCount / 10;
            if (tryAddBonusWater(unit, builder, WaterPurificationPlantMachine.GradePurifiedWater4, bonusWater / 16)) chance = 100;
            else if (tryAddBonusWater(unit, builder, WaterPurificationPlantMachine.GradePurifiedWater3, bonusWater / 4)) chance = 95;
            else if (tryAddBonusWater(unit, builder, WaterPurificationPlantMachine.GradePurifiedWater2, bonusWater / 2)) chance = 90;
            else if (tryAddBonusWater(unit, builder, WaterPurificationPlantMachine.GradePurifiedWater1, bonusWater)) chance = 85;
            else chance = 70;
            if (GTValues.RNG.nextInt(100) < chance) {
                builder.outputFluids(WaterPurificationPlantMachine.GradePurifiedWater1, outputCount);
            } else {
                builder.outputFluids(Fluids.WATER, outputCount);
            }
            recipe = builder.buildRawRecipe();
            if (matchRecipe(unit, recipe)) {
                count += NumberUtils.chanceOccurrences((int) Math.min(10000, inputCount / 1000), 3, 800);
                calculateVoltage(inputCount);
            }
        }
        return eut;
    }

    @Override
    double getSuccessChance() {
        return chance;
    }

    static boolean tryAddBonusWater(RecipeHandlerUnit unit, RecipeBuilder builder, Fluid water, long amount) {
        if (amount <= 0) return false;
        var ingredient = KeyIngredient.fluid(water);
        if (unit.count(ingredient, true) < amount) return false;
        builder.inputFluids(ingredient, amount);
        return true;
    }
}

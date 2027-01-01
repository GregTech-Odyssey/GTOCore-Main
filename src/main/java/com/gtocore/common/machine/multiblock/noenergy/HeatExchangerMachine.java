package com.gtocore.common.machine.multiblock.noenergy;

import com.gtocore.common.data.GTOMaterials;
import com.gtocore.common.data.GTORecipeDataKeys;
import com.gtocore.data.IdleReason;

import com.gtolib.api.machine.multiblock.NoEnergyMultiblockMachine;
import com.gtolib.api.recipe.extension.RunLimitRecipeExtension;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.IExplosionMachine;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.ContentList;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.world.level.material.Fluids;

import appeng.api.stacks.AEFluidKey;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class HeatExchangerMachine extends NoEnergyMultiblockMachine implements IExplosionMachine, RunLimitRecipeExtension.DeferredCommit {

    private static final int DURATION = 200;
    private static final int WARMUP_TIME = 800;

    private ContentList lastInputs = ContentList.EMPTY;
    private ContentList cachedHotInput = ContentList.EMPTY;

    public HeatExchangerMachine(MetaMachineBlockEntity holder) {
        super(holder);
    }

    @Nullable
    @Override
    public GTRecipe getRealRecipe(@NotNull RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
        if (isRemoved() || recipe.fluidInputs.size() != 2 || recipe.fluidOutputs.isEmpty()) return null;
        boolean warmedUp = getRecipeLogic().getTotalContinuousRunningTime() + DURATION > WARMUP_TIME;
        recipe.fluidOutputs = selectOutputs(recipe, warmedUp);
        recipe.duration = DURATION;
        // 冷却液不足不能降低并行，也不能让机器跳过缺水惩罚。
        var inputs = recipe.fluidInputs;
        recipe.fluidInputs = hotInput(inputs);
        try {
            return ParallelLogic.accurateParallel(this, unit, recipe, Integer.MAX_VALUE);
        } finally {
            recipe.fluidInputs = inputs;
        }
    }

    // ContentList 不可变，同一份输入在计算并行、匹配和缺水扣料时共用热流体项。
    private ContentList hotInput(ContentList inputs) {
        if (inputs != lastInputs) {
            cachedHotInput = inputs.trimFirst(1);
            lastInputs = inputs;
        }
        return cachedHotInput;
    }

    private static ContentList selectOutputs(GTRecipe recipe, boolean warmedUp) {
        var outputs = recipe.fluidOutputs;
        if (!warmedUp && outputs.size() >= 2) return outputs.trimFirst(2);
        if (outputs.size() == 3) return outputs.toBuilder().remove(1).build();

        // 旧自定义配方未登记当前档蒸汽时，沿用原来的单份热量换算。
        var result = new ContentList.Builder(2).add(outputs.ingredient(0), outputs.amount(0), outputs.chance(0), outputs.boost(0), outputs.rollUnit(0));
        long eu = recipe.data.getLong(GTORecipeDataKeys.EU);
        if (usesWater(recipe.fluidInputs)) {
            if (warmedUp) result.add(KeyIngredient.fluid(GTOMaterials.HighPressureSteam.getFluid()), eu / 2);
            else result.add(KeyIngredient.fluid(GTMaterials.Steam.getFluid()), eu * 2);
        } else {
            if (warmedUp) result.add(KeyIngredient.fluid(GTOMaterials.SupercriticalSteam.getFluid()), eu / 8);
            else result.add(KeyIngredient.fluid(GTOMaterials.HighPressureSteam.getFluid()), eu / 2);
        }
        return result.build();
    }

    private static boolean usesWater(ContentList inputs) {
        return inputs.ingredient(1).displayKey() instanceof AEFluidKey key && key.getFluid() == Fluids.WATER;
    }

    @Override
    public boolean matchRecipeInput(@NotNull RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
        var inputs = recipe.fluidInputs;
        recipe.fluidInputs = hotInput(inputs);
        try {
            return super.matchRecipeInput(unit, recipe);
        } finally {
            recipe.fluidInputs = inputs;
        }
    }

    @Override
    public boolean handleRecipeInput(@NotNull RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
        // 爆炸移除控制器后，本轮搜索还可能继续检查下一个输入组。
        if (isRemoved()) return false;
        if (unit.matchInputs(recipe)) {
            // 完整配方一次扣料，允许使用当前 ME 样板槽。
            if (!super.handleRecipeInput(unit, recipe)) return false;
            RunLimitRecipeExtension.commitIfLimited(this, recipe.definition);
            return true;
        }

        var inputs = recipe.fluidInputs;
        recipe.fluidInputs = hotInput(inputs);
        try {
            if (!super.handleRecipeInput(unit, recipe)) return false;
        } finally {
            recipe.fluidInputs = inputs;
        }
        (usesWater(inputs) ? IdleReason.WATER_SHORT : IdleReason.DISTILLED_WATER_SHORT).setReason(this, inputs.effective(1, recipe.scale), -1);
        long hs = recipe.scale * recipe.data.getLong(GTORecipeDataKeys.EU) / 2;
        doExplosion(Math.min(10, hs / 10000));
        return false;
    }
}

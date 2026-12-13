package com.gtocore.common.machine.mana;

import com.gtolib.api.gui.OverclockConfigurator;
import com.gtolib.api.machine.feature.IOverclockConfigMachine;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.machine.fancyconfigurator.OverclockCountConfigurator;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;

import com.gto.datasynclib.annotations.SaveToDisk;

import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/// 只吃魔力的单方块站点机器：不接电力，带 EU 的配方（输入或输出）一律不可运行；MANAt 配方按档位魔力超频。
public class SimpleManaStationMachine extends SimpleManaMachine implements IOverclockConfigMachine {

    @SaveToDisk
    private int overclockLimit = 5;
    @SaveToDisk
    private int overclockCountLimit = MAX_OVERCLOCK_COUNT;

    public SimpleManaStationMachine(MetaMachineBlockEntity holder, int tier, Int2IntFunction tankScalingFunction, Object... args) {
        super(holder, tier, tankScalingFunction, args);
    }

    @Nullable
    @Override
    public GTRecipe doModifyRecipe(RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
        if (recipe.eut != 0) return null;
        return super.doModifyRecipe(unit, recipe);
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        super.attachConfigurators(panel);
        panel.attachConfigurators(new OverclockConfigurator(this));
        panel.attachConfigurators(new OverclockCountConfigurator(this));
    }

    @Override
    public int getOverclockLimit() {
        return overclockLimit;
    }

    @Override
    public void setOverclockLimit(int limit) {
        overclockLimit = Math.clamp(limit, 1, 200);
    }

    @Override
    public int getOverclockCountLimit() {
        return overclockCountLimit;
    }

    @Override
    public void setOverclockCountLimit(int limit) {
        overclockCountLimit = Math.clamp(limit, 0, MAX_OVERCLOCK_COUNT);
    }

    @Override
    public int getOverclockTier() {
        return getTier();
    }

    @Override
    public void setOverclockTier(int tier) {
        // 站点按固定档位供魔，仅允许调整超频次数和最短耗时。
    }

    @Override
    public int getMinOverclockTier() {
        return getTier();
    }

    @Override
    public int getMaxOverclockTier() {
        return getTier();
    }
}

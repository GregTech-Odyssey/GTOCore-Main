package com.gtocore.common.machine.multiblock.electric.processing;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.multiblock.CrossRecipeMultiblockMachine;
import com.gtolib.utils.MachineUtils;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblockpro.composition.StructureParameterKey;
import com.gregtechceu.gtceu.uiwidgets.multiblock.ControlPanel;

import net.minecraft.network.chat.Component;

import com.gto.datasynclib.annotations.SaveToDisk;

@DataGeneratorScanned
public final class IndustrialFlotationCellMachine extends CrossRecipeMultiblockMachine {

    @RegisterLanguage(cn = "扩展浮选模块", en = "Flotation Extension")
    private static final String EXT_NAME = "gtocore.multiblock.industrial_flotation_cell.extension";
    @RegisterLanguage(cn = "线程数由 1 提升至 8，可安装激光仓、加速仓与输入输出仓", en = "Raises threads from 1 to 8; allows Laser Hatches, an Accelerate Hatch and input/output hatches")
    private static final String EXT_DESC = "gtocore.multiblock.industrial_flotation_cell.extension.desc";
    public static final StructureParameterKey EXTENSION = StructureParameterKey.of(EXT_NAME, EXT_DESC);
    @RegisterLanguage(cn = "并行重复配方", en = "Parallel Repeated Recipes")
    private static final Component REPEATED_RECIPES = Component.translatable("gtocore.multiblock.industrial_flotation_cell.repeated_recipes");
    @RegisterLanguage(cn = "需要搭建扩展浮选模块", en = "Requires the Flotation Extension")
    private static final Component REPEATED_RECIPES_UNAVAILABLE = Component.translatable("gtocore.multiblock.industrial_flotation_cell.repeated_recipes.unavailable");

    @SaveToDisk(defaultValue = "true")
    private boolean repeatedRecipes = true;

    public IndustrialFlotationCellMachine(MetaMachineBlockEntity holder) {
        super(holder, false, true, MachineUtils::getHatchParallel);
    }

    @Override
    public void addControls(ControlPanel controls) {
        super.addControls(controls);
        controls.addToggle(REPEATED_RECIPES, () -> repeatedRecipes, value -> repeatedRecipes = value)
                .disabled(() -> !getAssembly().has(EXTENSION), REPEATED_RECIPES_UNAVAILABLE);
    }

    @Override
    public int getThread() {
        return getAssembly().has(EXTENSION) ? 8 : 1;
    }

    @Override
    public boolean isRepeatedRecipes() {
        return repeatedRecipes;
    }

    @Override
    public double getOverclockFactor() {
        return 0.25;
    }
}

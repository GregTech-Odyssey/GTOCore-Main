package com.gtocore.data.recipe.misc;

import com.gtocore.common.data.GTOItems;

import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import static com.gtocore.common.data.GTORecipeTypes.ASSEMBLER_RECIPES;

public class InterstellarEngineering {

    public static void init() {
        // This class is used to trigger the static initializer for Interstellar Engineering recipes.
        ASSEMBLER_RECIPES.builder("sample_tube")
                .inputItems(TagPrefix.plate, GTMaterials.Polyethylene, 2)
                .inputItems(TagPrefix.springSmall, GTMaterials.Copper)
                .inputItems(TagPrefix.plate, GTMaterials.TreatedWood)
                .outputItems(GTOItems.SAMPLE_TUBE)
                .inputFluids(GTMaterials.BorosilicateGlass, 288)
                .EUt(30L)
                .duration(200)
                .save();
    }
}

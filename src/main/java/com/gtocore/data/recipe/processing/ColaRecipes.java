package com.gtocore.data.recipe.processing;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.config.GTORules;

import com.gtolib.utils.RegistriesUtils;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.content.Chance;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.world.item.Items;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.dust;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static com.gtocore.common.data.GTOItems.MYSTERIOUS_BOOST_DRINK;
import static com.gtocore.common.data.GTOMaterials.*;
import static com.gtocore.common.data.GTORecipeTypes.*;

public final class ColaRecipes {

    public static void init() {
        FERMENTING_RECIPES.builder("gto_exclusive_cola_lactic_acid")
                .inputItems("ad_astra:cheese")
                .inputFluids(GTOMaterials.GoldenAppleFlavoring, 1)
                .outputFluids(GTOMaterials.GTOExclusiveColaLacticAcid, 10)
                .EUt(30L)
                .duration(400)
                .save();
        CHEMICAL_BATH_RECIPES.builder("malic_acid_dust")
                .inputItems(GTOItems.MAGNETIZED_ENCHANTED_GOLDEN_APPLE)
                .inputItems(Items.GLASS_BOTTLE)
                .chancedOutput(ChemicalHelper.getItem(TagPrefix.dust, GTOMaterials.MalicAcid), Chance.of(1000).risePerOverclock(100))
                .outputItems("farmersdelight:apple_cider")
                .inputFluids(GTOMaterials.IsopropylAlcohol, 1000)
                .inputFluids(RegistriesUtils.getFluidStack("minecraft:water", 1000))
                .outputFluids(GTOMaterials.GoldenAppleFlavoring, 1000)
                .EUt(300L)
                .duration(700)
                .save();
        CHEMICAL_BATH_RECIPES.builder("malic_acid_d4ust")
                .inputItems(GTOItems.MAGNETIZED_GOLDEN_APPLE)
                .inputItems(Items.GLASS_BOTTLE)
                .chancedOutput(ChemicalHelper.getItem(TagPrefix.dust, GTOMaterials.MalicAcid), Chance.of(1000).risePerOverclock(100))
                .outputItems("farmersdelight:apple_cider")
                .inputFluids(GTOMaterials.IsopropylAlcohol, 1000)
                .inputFluids(RegistriesUtils.getFluidStack("minecraft:water", 1000))
                .outputFluids(GTOMaterials.GoldenAppleFlavoring, 75)
                .EUt(300L)
                .duration(300)
                .save();
        for (int tier = ULV; tier <= MAX; tier++) {
            var co2 = tier >= ZPM ? SupercriticalCarbonDioxide : GTMaterials.CarbonDioxide;
            var r = CANNER_RECIPES.builder("gto_overseer_coke_" + tier)
                    .inputItems("farmersrespite:strong_apple_cider")
                    .outputItems(MYSTERIOUS_BOOST_DRINK[tier])
                    .inputFluids(GTOMaterials.GTOExclusiveColaLacticAcid, 1000L << (tier * 2))
                    .inputFluids(co2, 1000 * (tier * tier))
                    .EUt(VA[tier] * 4L * GTORules.RECIPE_TIER.level())
                    .duration(200 * (tier + 1));
            if (!GTORules.RECIPE_TIER.isEasy() && tier >= LV) r.inputItems(MYSTERIOUS_BOOST_DRINK[tier - 1]);
            r.save();
        }
    }
}

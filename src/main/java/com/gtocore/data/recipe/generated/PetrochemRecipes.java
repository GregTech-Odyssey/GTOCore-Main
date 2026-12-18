package com.gtocore.data.recipe.generated;

import com.gregtechceu.gtceu.api.data.chemical.material.Material;

import static com.gregtechceu.gtceu.api.GTValues.LV;
import static com.gregtechceu.gtceu.api.GTValues.VA;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static com.gtocore.common.data.GTORecipeTypes.STEAM_CRACKING_RECIPES;

public final class PetrochemRecipes {

    public static void init() {
        crack(HeavyFuel, SeverelySteamCrackedHeavyFuel, LightlySteamCrackedHeavyFuel);
        crack(LightFuel, SeverelySteamCrackedLightFuel, LightlySteamCrackedLightFuel);
        crack(Naphtha, SeverelySteamCrackedNaphtha, LightlySteamCrackedNaphtha);
        crack(RefineryGas, SeverelySteamCrackedGas, LightlySteamCrackedGas);
    }

    private static void crack(Material feedstock, Material severelyCracked, Material lightlyCracked) {
        STEAM_CRACKING_RECIPES.recipeBuilder("steam_crack_" + feedstock.getName())
                .inputFluids(feedstock, 1000)
                .outputFluids(severelyCracked.getFluid(200), lightlyCracked.getFluid(200))
                .duration(200)
                .EUt(VA[LV])
                .HU(2)
                .save();
    }
}

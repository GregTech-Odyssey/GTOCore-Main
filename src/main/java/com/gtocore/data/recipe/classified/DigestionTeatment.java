package com.gtocore.data.recipe.classified;

import com.gtocore.common.data.GTOMaterials;

import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gtocore.common.data.GTORecipeTypes.*;

final class DigestionTeatment {

    public static void init() {
        DIGESTION_TREATMENT_RECIPES.recipeBuilder("rare_earth_oxide_dust")
                .inputItems(TagPrefix.dust, GTOMaterials.SodiumOxide, 3)
                .inputFluids(GTOMaterials.RareEarthChlorides, 1000)
                .outputItems(TagPrefix.dust, GTOMaterials.RareEarthOxide)
                .outputFluids(GTMaterials.SaltWater, 1000)
                .EUt(1920)
                .duration(800)
                .blastFurnaceTemp(2580)
                .save();

        DIGESTION_TREATMENT_RECIPES.recipeBuilder("naquadah_contain_rare_earth_dust")
                .inputItems(TagPrefix.dust, GTOMaterials.NaquadahContainRareEarthFluoride)
                .inputFluids(GTMaterials.Hydrogen, 2000)
                .outputItems(TagPrefix.dust, GTOMaterials.NaquadahContainRareEarth)
                .outputFluids(GTMaterials.HydrofluoricAcid, 2000)
                .EUt(491520)
                .duration(800)
                .blastFurnaceTemp(6800)
                .save();

        DIGESTION_TREATMENT_RECIPES.recipeBuilder("rare_earth_metal_dust")
                .inputItems(TagPrefix.dust, GTOMaterials.RareEarthOxide)
                .inputFluids(GTMaterials.Hydrogen, 1000)
                .outputItems(TagPrefix.dust, GTOMaterials.RareEarthMetal)
                .outputFluids(GTMaterials.Water, 500)
                .EUt(7680)
                .duration(400)
                .blastFurnaceTemp(1760)
                .save();

        DISTILLATION_RECIPES.recipeBuilder("enriched_naquadah_fuel")
                .inputFluids(GTOMaterials.RadonCrackedEnrichedAquadah, 1000)
                .outputFluids(GTOMaterials.EnrichedNaquadahFuel, 800)
                .outputFluids(GTMaterials.NaquadriaWaste, 100)
                .outputFluids(GTMaterials.Radon, 200)
                .outputFluids(GTMaterials.Fluorine, 200)
                .EUt(30720)
                .duration(600)
                .save();

        DISTILLATION_RECIPES.recipeBuilder("naquadah_fuel")
                .inputFluids(GTOMaterials.FluorineCrackedAquadah, 1000)
                .outputFluids(GTOMaterials.NaquadahFuel, 800)
                .outputFluids(GTMaterials.NitricAcid, 200)
                .outputFluids(GTMaterials.EnrichedNaquadahWaste, 100)
                .outputFluids(GTMaterials.Ammonia, 200)
                .outputFluids(GTMaterials.Fluorine, 200)
                .EUt(122880)
                .duration(600)
                .save();

        DISTILLATION_RECIPES.recipeBuilder("diphenylmethane_diisocyanate_dust")
                .inputFluids(GTOMaterials.DiphenylmethanediisocyanateMixture, 1000)
                .outputItems(TagPrefix.dust, GTOMaterials.DiphenylmethaneDiisocyanate, 29)
                .outputFluids(GTMaterials.HydrochloricAcid, 5000)
                .EUt(1920)
                .duration(700)
                .save();

        DISTILLATION_RECIPES.recipeBuilder("turpentine")
                .inputFluids(GTOMaterials.SteamCrackedTurpentine, 1000)
                .outputFluids(GTOMaterials.Turpentine, 1000)
                .outputFluids(GTMaterials.Naphtha, 900)
                .EUt(1920)
                .duration(400)
                .save();

        DISTILLATION_RECIPES.recipeBuilder("rawradox")
                .inputFluids(GTOMaterials.RawRadox, 5000)
                .outputItems(TagPrefix.dust, GTMaterials.Ash, 5)
                .outputFluids(GTMaterials.OilHeavy, 600)
                .outputFluids(GTMaterials.Oil, 300)
                .outputFluids(GTMaterials.Creosote, 1000)
                .outputFluids(GTMaterials.Water, 1400)
                .outputFluids(GTMaterials.Bacteria, 50)
                .outputFluids(GTMaterials.FermentedBiomass, 50)
                .outputFluids(GTOMaterials.SuperHeavyRadox, 100)
                .outputFluids(GTOMaterials.HeavyRadox, 100)
                .outputFluids(GTOMaterials.DilutedXenoxene, 100)
                .outputFluids(GTOMaterials.LightRadox, 100)
                .outputFluids(GTOMaterials.SuperLightRadox, 100)
                .EUt(491520)
                .duration(800)
                .save();

        DISTILLATION_RECIPES.recipeBuilder("dilutedxenoxene")
                .inputFluids(GTOMaterials.DilutedXenoxene, 1000)
                .outputItems(TagPrefix.dust, GTMaterials.Ash)
                .outputFluids(GTOMaterials.Xenoxene, 250)
                .outputFluids(GTOMaterials.LightRadox, 300)
                .EUt(491520)
                .duration(200)
                .save();

        DISTILLATION_RECIPES.recipeBuilder("radox_gas")
                .inputFluids(GTOMaterials.CrackedRadox, 1000)
                .outputItems(TagPrefix.dust, GTMaterials.Ash)
                .outputFluids(GTOMaterials.RadoxGas, 100)
                .outputFluids(GTOMaterials.LightRadox, 200)
                .EUt(491520)
                .duration(600)
                .save();

        REACTION_FURNACE_RECIPES.builder("titanium_silicalite_1_dust")
                .outputItems(TagPrefix.dust, GTOMaterials.TS1, 12)
                .outputItems(TagPrefix.dust, GTMaterials.Salt, 2)
                .inputFluids(GTMaterials.TitaniumTetrachloride, 500)
                .inputFluids(GTOMaterials.SilicaGelBase, 1000)
                .EUt(30720L)
                .duration(600)
                .blastFurnaceTemp(5600)
                .save();

        REACTION_FURNACE_RECIPES.builder("isobutylene")
                .catalyst(GTOMaterials.ZnFeAlClCatalyst, 1)
                .catalyst(GTOMaterials.OleflexCatalyst, 1)
                .inputFluids(GTMaterials.Butane, 1000)
                .outputFluids(GTOMaterials.Isobutylene, 250)
                .outputFluids(GTMaterials.Butene, 750)
                .EUt(480L)
                .duration(200)
                .blastFurnaceTemp(4500)
                .save();

        MIXER_RECIPES.builder("oleflex_catalyst_dust")
                .inputItems(TagPrefix.dust, GTMaterials.Platinum)
                .inputItems(TagPrefix.dust, GTMaterials.Tin)
                .inputItems(TagPrefix.dust, GTOMaterials.Alumina, 7)
                .outputItems(TagPrefix.dust, GTOMaterials.OleflexCatalyst, 9)
                .EUt(1920L)
                .duration(200)
                .cleanroom(1)
                .save();

        LARGE_CHEMICAL_RECIPES.builder("propylene_oxide")
                .catalyst(GTOMaterials.TS1)
                .notConsumableFluid(GTMaterials.Methanol.getFluid(1000))
                .inputFluids(GTMaterials.Propene, 1000)
                .inputFluids(GTMaterials.HydrogenPeroxide, 1000)
                .outputFluids(GTOMaterials.PropyleneOxide, 1000)
                .outputFluids(GTMaterials.Water, 1000)
                .EUt(VA[IV])
                .duration(200)
                .save();

        CHEMICAL_RECIPES.builder("propylene_glycol")
                .inputFluids(GTOMaterials.PropyleneOxide, 1000)
                .inputFluids(GTMaterials.Water, 1000)
                .outputFluids(GTOMaterials.PropyleneGlycol, 1000)
                .EUt(VA[EV])
                .duration(120)
                .save();

        POLYMERIZATION_REACTOR_RECIPES.builder("polypropylene_glycol_425")
                .notConsumable(TagPrefix.dust, GTMaterials.PotassiumHydroxide)
                .inputFluids(GTOMaterials.PropyleneGlycol, 1000)
                .inputFluids(GTOMaterials.PropyleneOxide, 6000)
                .outputFluids(GTOMaterials.PolypropyleneGlycol425, 7200)
                .EUt(VA[IV])
                .duration(400)
                .save();

        LARGE_CHEMICAL_RECIPES.builder("phosphine")
                .inputItems(TagPrefix.dust, GTMaterials.Phosphorus, 4)
                .inputItems(TagPrefix.dust, GTMaterials.SodiumHydroxide, 9)
                .notConsumableFluid(GTMaterials.Ethanol.getFluid(1000))
                .inputFluids(GTMaterials.Water, 3000)
                .outputItems(TagPrefix.dust, GTOMaterials.SodiumHypophosphite, 18)
                .outputFluids(GTOMaterials.Phosphine, 1000)
                .EUt(VA[IV])
                .duration(300)
                .save();

        LARGE_CHEMICAL_RECIPES.builder("crude_diisobutylphosphine")
                .inputFluids(GTOMaterials.Isobutylene, 2000)
                .inputFluids(GTOMaterials.Phosphine, 1000)
                .outputFluids(GTOMaterials.CrudeDiisobutylphosphine, 3000)
                .EUt(VA[ZPM])
                .duration(300)
                .save();

        DISTILLATION_RECIPES.builder("diisobutylphosphine")
                .inputFluids(GTOMaterials.CrudeDiisobutylphosphine, 1250)
                .outputFluids(GTOMaterials.Diisobutylphosphine, 1000)
                .EUt(VA[LuV])
                .duration(200)
                .save();

        LARGE_CHEMICAL_RECIPES.builder("sodium_diisobutyl_dithiophosphinate_solution")
                .inputItems(TagPrefix.dust, GTMaterials.Sulfur, 2)
                .inputItems(TagPrefix.dust, GTMaterials.SodiumHydroxide, 3)
                .inputFluids(GTOMaterials.Diisobutylphosphine, 1000)
                .inputFluids(GTMaterials.Water, 12000)
                .outputFluids(GTOMaterials.SodiumDiisobutylDithiophosphinateSolution, 18000)
                .EUt(VA[LuV])
                .duration(240)
                .save();
    }
}

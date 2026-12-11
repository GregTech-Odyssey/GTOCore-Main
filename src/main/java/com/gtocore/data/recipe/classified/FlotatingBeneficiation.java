package com.gtocore.data.recipe.classified;

import com.gtocore.api.data.tag.GTOTagPrefix;
import com.gtocore.common.data.GTOMaterials;

import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import static com.gtocore.common.data.GTORecipeTypes.FLOTATING_BENEFICIATION_RECIPES;

final class FlotatingBeneficiation {

    public static void init() {
        register("pyrope_front", GTOTagPrefix.MILLED, GTMaterials.Pyrope, GTOMaterials.PyropeFront,
                GTOMaterials.SodiumEthylxanthate, 32, 8000, 7680, 4800);
        register("redstone_front", GTOTagPrefix.MILLED, GTMaterials.Redstone, GTOMaterials.RedstoneFront,
                GTOMaterials.SodiumEthylxanthate, 32, 13000, 7680, 4800);
        register("chalcopyrite_front", GTOTagPrefix.MILLED, GTMaterials.Chalcopyrite, GTOMaterials.ChalcopyriteFront,
                GTOMaterials.PotassiumEthylxanthate, 32, 12000, 7680, 4800);
        register("metal_compound_particle_front", GTOTagPrefix.dust, GTOMaterials.MetalCompoundParticles, GTOMaterials.MetalCompoundParticleFront,
                GTOMaterials.SodiumEthylxanthate, 32, 12000, 7680, 4800);
        register("monazite_front", GTOTagPrefix.MILLED, GTMaterials.Monazite, GTOMaterials.MonaziteFront,
                GTOMaterials.SodiumEthylxanthate, 32, 30000, 30720, 4800);
        register("enriched_naquadah_front", GTOTagPrefix.MILLED, GTMaterials.NaquadahEnriched, GTOMaterials.EnrichedNaquadahFront,
                GTOMaterials.PotassiumEthylxanthate, 64, 280000, 491520, 2400);
        register("grossular_front", GTOTagPrefix.MILLED, GTMaterials.Grossular, GTOMaterials.GrossularFront,
                GTOMaterials.PotassiumEthylxanthate, 32, 28000, 30720, 4800);
        register("nickel_front", GTOTagPrefix.MILLED, GTMaterials.Nickel, GTOMaterials.NickelFront,
                GTOMaterials.PotassiumEthylxanthate, 32, 25000, 7680, 4800);
        register("almandine_front", GTOTagPrefix.MILLED, GTMaterials.Almandine, GTOMaterials.AlmandineFront,
                GTOMaterials.SodiumEthylxanthate, 32, 18000, 7680, 4800);
        register("platinum_front", GTOTagPrefix.MILLED, GTMaterials.Platinum, GTOMaterials.PlatinumFront,
                GTOMaterials.SodiumEthylxanthate, 32, 35000, 30720, 4800);
        register("pentlandite_front", GTOTagPrefix.MILLED, GTMaterials.Pentlandite, GTOMaterials.PentlanditeFront,
                GTOMaterials.PotassiumEthylxanthate, 32, 14000, 30720, 4800);
        register("spessartine_front", GTOTagPrefix.MILLED, GTMaterials.Spessartine, GTOMaterials.SpessartineFront,
                GTOMaterials.PotassiumEthylxanthate, 32, 35000, 30720, 4800);
        register("sphalerite_front", GTOTagPrefix.MILLED, GTMaterials.Sphalerite, GTOMaterials.SphaleriteFront,
                GTOMaterials.SodiumEthylxanthate, 32, 14000, 30720, 4800);
    }

    private static void register(String id, TagPrefix feedForm, Material feed, Material flotationFluid,
                                 Material xanthate, int xanthateAmount, int turpentineAmount, int eut, int duration) {
        int ppgAmount = turpentineAmount * 3 / 5;
        int collectorAmount = xanthateAmount * 1000 / 32;

        FLOTATING_BENEFICIATION_RECIPES.recipeBuilder(id)
                .inputItems(TagPrefix.dust, xanthate, xanthateAmount)
                .inputItems(feedForm, feed, 64)
                .inputFluids(GTOMaterials.Turpentine, turpentineAmount)
                .outputFluids(flotationFluid, 1000)
                .EUt(eut)
                .duration(duration)
                .save();

        FLOTATING_BENEFICIATION_RECIPES.recipeBuilder(id + "_with_ppg")
                .inputItems(TagPrefix.dust, xanthate, xanthateAmount)
                .inputItems(feedForm, feed, 64)
                .inputFluids(GTOMaterials.PolypropyleneGlycol425, ppgAmount)
                .outputFluids(flotationFluid, 1000)
                .EUt(eut)
                .duration(duration)
                .save();

        FLOTATING_BENEFICIATION_RECIPES.recipeBuilder(id + "_with_dithiophosphinate")
                .inputItems(feedForm, feed, 64)
                .inputFluids(GTOMaterials.PolypropyleneGlycol425, ppgAmount)
                .inputFluids(GTOMaterials.SodiumDiisobutylDithiophosphinateSolution, collectorAmount)
                .outputFluids(flotationFluid, 1750)
                .EUt(eut)
                .duration(duration)
                .save();
    }
}

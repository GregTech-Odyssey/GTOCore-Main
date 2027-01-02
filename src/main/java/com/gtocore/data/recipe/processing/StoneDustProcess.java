package com.gtocore.data.recipe.processing;

import com.gtocore.common.data.GTOBlocks;
import com.gtocore.common.data.GTOFluids;
import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.config.GTORules;

import com.gtolib.api.rule.TierRule;
import com.gtolib.utils.RegistriesUtils;

import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.recipe.content.Chance;
import com.gregtechceu.gtceu.api.recipe.content.ChanceBoostFunction;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.gto.registrate.util.entry.BlockEntry;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.dust;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static com.gtocore.common.data.GTOMaterials.*;
import static com.gtocore.common.data.GTORecipeTypes.*;
import static com.gtocore.common.machine.mana.CelestialHandler.STELLARM;

public final class StoneDustProcess {

    // 按原料性质和成分丰度分档。前三列是简单、普通、专家的百分比，超频加成以万分之一为单位。
    private static final Recovery BULK = new Recovery(40, 30, 20, 100);
    private static final Recovery RICH = new Recovery(32, 22, 14, 100);
    private static final Recovery COMMON = new Recovery(24, 15, 9, 75);
    private static final Recovery MINOR = new Recovery(15, 9, 5, 50);
    private static final Recovery RARE = new Recovery(8, 5, 3, 25);
    private static final Recovery TRACE = new Recovery(4, 2, 1, 10);
    private static final ChanceBoostFunction RECOVERY_BOOST = (chance, boost, recipeTier, chanceTier) -> Math.min(4000, ChanceBoostFunction.OVERCLOCK.getBoostedChance(chance, boost, recipeTier, chanceTier));

    public static void init() {
        extrasolarMinerals();

        MIXER_RECIPES.recipeBuilder("dirty_hexafluorosilicic_acid_output")
                .inputItems(dust, Stone, 24)
                .inputFluids(HydrofluoricAcid, 6000)
                .outputFluids(DirtyHexafluorosilicicAcid.getFluid(3000))
                .duration(40).EUt(VA[LV])
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("stone_dust_residue_output")
                .inputFluids(DirtyHexafluorosilicicAcid, 3000)
                .outputFluids(DiluteHexafluorosilicicAcid.getFluid(3000))
                .outputItems(dust, StoneDustResidue, 12)
                .duration(40).EUt(VA[LV])
                .save();

        DISTILLATION_RECIPES.recipeBuilder("dilute_hexafluorosilicic_acid")
                .inputFluids(DiluteHexafluorosilicicAcid, 3000)
                .outputFluids(Water.getFluid(2000))
                .outputFluids(FluorosilicicAcid.getFluid(1000))
                .duration(160).EUt(VA[MV])
                .save();

        CHEMICAL_RECIPES.recipeBuilder("ammonium_fluoride_output")
                .inputFluids(Water, 2000)
                .inputFluids(Ammonia, 6000)
                .inputFluids(FluorosilicicAcid, 1000)
                .outputItems(dust, SiliconDioxide, 3)
                .outputFluids(AmmoniumFluoride.getFluid(6000))
                .duration(320).EUt(VA[HV])
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("ammonium_bifluoride_output")
                .inputFluids(AmmoniumFluoride, 2000)
                .outputItems(dust, AmmoniumBifluoride, 8)
                .outputFluids(Ammonia.getFluid(1000))
                .duration(340).EUt(VA[MV])
                .save();

        MIXER_RECIPES.recipeBuilder("ammonium_bifluoride_soluition_output")
                .inputFluids(Water, 1000)
                .inputItems(dust, AmmoniumBifluoride, 8)
                .outputFluids(AmmoniumBifluorideSolution.getFluid(2000))
                .duration(140).EUt(VA[LV])
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("ammonium_bifluoride_solution")
                .inputFluids(AmmoniumBifluorideSolution, 2000)
                .outputFluids(Ammonia.getFluid(1000))
                .outputFluids(HydrofluoricAcid.getFluid(2000))
                .outputFluids(Water.getFluid(1000))
                .duration(260).EUt(VA[MV])
                .save();

        CHEMICAL_RECIPES.recipeBuilder("uncommon_residues_output")
                .inputFluids(SodiumHydroxideSolution, 1000)
                .inputItems(dust, StoneDustResidue, 24)
                .outputItems(dust, UncommonResidues, 1)
                .outputItems(dust, Magnetite, 1)
                .outputFluids(SodiumHydroxideSolution.getFluid(925))
                .outputFluids(RedMud.getFluid(75))
                .duration(40).EUt(VA[MV])
                .save();

        MIXER_RECIPES.recipeBuilder("sodium_hydroxide_solution_output")
                .circuitMeta(2)
                .inputItems(dust, SodiumHydroxide, 3)
                .inputFluids(Water, 1000)
                .outputFluids(SodiumHydroxideSolution.getFluid(1000))
                .duration(60).EUt(VA[LV])
                .save();

        CHEMICAL_RECIPES.recipeBuilder("partially_oxidized_residues_output")
                .inputItems(dust, UncommonResidues, 1)
                .inputFluids(DioxygenDifluoride, 1000)
                .outputItems(dust, PartiallyOxidizedResidues, 1)
                .duration(80).EUt(VA[MV])
                .save();

        MIXER_RECIPES.recipeBuilder("neutralised_red_mud_output")
                .inputFluids(RedMud, 1000)
                .inputFluids(HydrochloricAcid, 4000)
                .outputFluids(NeutralisedRedMud.getFluid(2000))
                .duration(100).EUt(VA[MV])
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("red_slurry_output")
                .inputFluids(NeutralisedRedMud, 2000)
                .outputFluids(RedSlurry.getFluid(500))
                .outputFluids(FerricReeChloride.getFluid(500))
                .outputFluids(Hydrogen.getFluid(4000))
                .duration(100).EUt(VA[MV])
                .save();

        CHEMICAL_RECIPES.recipeBuilder("titanyl_sulfate_output")
                .inputFluids(SulfuricAcid, 1000)
                .inputFluids(RedSlurry, 2000)
                .outputFluids(TitanylSulfate.getFluid(1000))
                .outputFluids(Water.getFluid(2000))
                .duration(160).EUt(VA[MV])
                .save();

        CHEMICAL_RECIPES.recipeBuilder("titanyl_sulfate")
                .inputFluids(HydrochloricAcid, 4000)
                .inputFluids(TitanylSulfate, 1000)
                .outputFluids(TitaniumTetrachloride.getFluid(1000))
                .outputFluids(SulfuricAcid.getFluid(1000))
                .duration(160).EUt(960)
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("ferric_ree_chloride")
                .inputFluids(FerricReeChloride, 2000)
                .outputFluids(RareEarthChlorides.getFluid(1000))
                .outputFluids(Iron3Chloride.getFluid(1000))
                .outputFluids(Water.getFluid(3000))
                .duration(320).EUt(VA[HV])
                .save();

        CHEMICAL_RECIPES.recipeBuilder("dioxygen_difluoride_output")
                .notConsumable(GTOItems.MICROFOCUS_X_RAY_TUBE)
                .inputFluids(Oxygen, 2000)
                .inputFluids(Fluorine, 2000)
                .outputFluids(DioxygenDifluoride.getFluid(1000))
                .duration(80).EUt(200)
                .save();

        DEHYDRATOR_RECIPES.recipeBuilder("oxidized_residues_output")
                .inputFluids(OxidizedResidualSolution, 2000)
                .outputItems(dust, OxidizedResidues, 1)
                .outputItems(dust, HeavyOxidizedResidues, 1)
                .duration(80).EUt(3000)
                .save();

        REACTION_FURNACE_RECIPES.recipeBuilder("metallic_residues_output")
                .inputItems(dust, OxidizedResidues, 10)
                .inputFluids(Hydrogen, 60000)
                .outputItems(dust, MetallicResidues, 1)
                .outputFluids(DiluteHydrofluoricAcid.getFluid(40000))
                .duration(1600).EUt(VA[EV])
                .blastFurnaceTemp(3500)
                .save();

        REACTION_FURNACE_RECIPES.recipeBuilder("heavy_metallic_residues_output")
                .inputItems(dust, HeavyOxidizedResidues, 10)
                .inputFluids(Hydrogen, 60000)
                .outputItems(dust, HeavyMetallicResidues, 1)
                .outputFluids(DiluteHydrofluoricAcid.getFluid(40000))
                .duration(1600).EUt(VA[EV])
                .blastFurnaceTemp(3500)
                .save();

        MIXER_RECIPES.recipeBuilder("ultraacidic_residue_solution_output")
                .inputFluids(HeliumIIIHydride, 1000)
                .inputItems(dust, CleanInertResidues, 1)
                .outputFluids(UltraacidicResidueSolution.getFluid(1000))
                .duration(160).EUt(VA[EV])
                .save();

        DISTILLATION_RECIPES.recipeBuilder("helium_iii_hydride_output")
                .inputFluids(TritiumHydride, 10000)
                .outputFluids(HeliumIIIHydride.getFluid(100))
                .outputFluids(TritiumHydride.getFluid(9900))
                .duration(800).EUt(200)
                .save();

        CHEMICAL_RECIPES.recipeBuilder("tritium_hydride_output")
                .catalyst(GTOMaterials.PlatinumSDBResin)
                .inputFluids(Hydrogen, 1000)
                .inputFluids(Tritium, 1000)
                .outputFluids(TritiumHydride.getFluid(1000))
                .duration(160).EUt(VA[EV])
                .save();
        REACTION_FURNACE_RECIPES.builder("tritium_hydride_output_inverted")
                .catalyst(GTOMaterials.PlatinumSDBResin)
                .inputFluids(GTOMaterials.TritiumHydride, 1000)
                .outputFluids(RegistriesUtils.getFluidStack("ad_astra:hydrogen", 1000))
                .outputFluids(GTMaterials.Tritium, 1000)
                .blastFurnaceTemp(2100)
                .duration(160).EUt(VA[EV])
                .save();

        LARGE_CHEMICAL_RECIPES.recipeBuilder("xenic_acid_output")
                .inputFluids(Xenon, 1000)
                .inputFluids(Oxygen.getFluid(FluidStorageKeys.LIQUID, 4000))
                .inputFluids(UltraacidicResidueSolution, 2000)
                .outputFluids(XenicAcid.getFluid(1000))
                .outputFluids(DustyLiquidHeliumIII.getFluid(2000))
                .duration(120).EUt(VA[EV])
                .save();

        ELECTROLYZER_RECIPES.recipeBuilder("ozone_output_1")
                .inputFluids(XenicAcid, 2000)
                .outputFluids(Xenon.getFluid(2000))
                .outputFluids(Water.getFluid(1000))
                .outputFluids(Ozone.getFluid(1000))
                .outputFluids(HydrogenPeroxide.getFluid(1000))
                .outputFluids(Oxygen.getFluid(2000))
                .duration(120).EUt(VA[HV])
                .save();

        DISTILLATION_RECIPES.recipeBuilder("hydrofluoric_acid_output")
                .inputFluids(DiluteHydrofluoricAcid, 2000)
                .outputFluids(Water.getFluid(1000))
                .outputFluids(HydrofluoricAcid.getFluid(1000))
                .duration(80).EUt(200)
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("metallic_residues_input")
                .notConsumable(GTOItems.SEPARATION_ELECTROMAGNET)
                .inputItems(dust, MetallicResidues, 10)
                .outputItems(dust, DiamagneticResidues, 3)
                .outputItems(dust, ParamagneticResidues, 3)
                .outputItems(dust, FerromagneticResidues, 3)
                .outputItems(dust, UncommonResidues, 1)
                .duration(80).EUt(VA[IV])
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("heavy_metallic_residues_input")
                .notConsumable(GTOItems.SEPARATION_ELECTROMAGNET)
                .inputItems(dust, HeavyMetallicResidues, 10)
                .outputItems(dust, HeavyDiamagneticResidues, 3)
                .outputItems(dust, HeavyParamagneticResidues, 3)
                .outputItems(dust, HeavyFerromagneticResidues, 3)
                .outputItems(dust, ExoticHeavyResidues, 1)
                .duration(80).EUt(VA[IV])
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("diamagnetic_residues_input")
                .inputItems(dust, DiamagneticResidues, 6)
                .chancedOutput(dust, Calcium, 1, Chance.of(2500))
                .chancedOutput(dust, Zinc, 1, Chance.of(2500))
                .chancedOutput(dust, Copper, 1, Chance.of(2500))
                .chancedOutput(dust, Gallium, 1, Chance.of(2500))
                .chancedOutput(dust, Beryllium, 1, Chance.of(2500))
                .chancedOutput(dust, Tin, 1, Chance.of(2500))
                .duration(100).EUt(3000)
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("paramagnetic_residues_input")
                .inputItems(dust, ParamagneticResidues, 6)
                .chancedOutput(dust, Sodium, 1, Chance.of(2500))
                .chancedOutput(dust, Potassium, 1, Chance.of(2500))
                .chancedOutput(dust, Magnesium, 1, Chance.of(2500))
                .chancedOutput(dust, Titanium, 1, Chance.of(2500))
                .chancedOutput(dust, Vanadium, 1, Chance.of(2500))
                .chancedOutput(dust, Manganese, 1, Chance.of(2500))
                .duration(100).EUt(3000)
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("ferromagnetic_residues_input")
                .inputItems(dust, FerromagneticResidues, 6)
                .chancedOutput(dust, Iron, 1, Chance.of(2500))
                .chancedOutput(dust, Nickel, 1, Chance.of(2500))
                .chancedOutput(dust, Cobalt, 1, Chance.of(2500))
                .duration(100).EUt(3000)
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("heavy_diamagnetic_residues_input")
                .inputItems(dust, HeavyDiamagneticResidues, 6)
                .chancedOutput(dust, Lead, 1, Chance.of(2500))
                .chancedOutput(dust, Cadmium, 1, Chance.of(2500))
                .chancedOutput(dust, Indium, 1, Chance.of(2500))
                .chancedOutput(dust, Gold, 1, Chance.of(2500))
                .chancedOutput(dust, Bismuth, 1, Chance.of(2500))
                .outputFluids(Mercury.getFluid(36))
                .duration(120).EUt(3000)
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("heavy_paramagnetic_residues_input")
                .inputItems(dust, HeavyParamagneticResidues, 6)
                .chancedOutput(dust, Thorium, 1, Chance.of(2500))
                .chancedOutput(dust, Uranium235, 1, Chance.of(2500))
                .chancedOutput(dust, Tungsten, 1, Chance.of(2500))
                .chancedOutput(dust, Hafnium, 1, Chance.of(2500))
                .chancedOutput(dust, Tantalum, 1, Chance.of(2500))
                .chancedOutput(dust, Thallium, 1, Chance.of(2500))
                .duration(120).EUt(3000)
                .save();

        CENTRIFUGE_RECIPES.recipeBuilder("heavy_ferromagnetic_residues_input")
                .inputItems(dust, HeavyFerromagneticResidues, 6)
                .chancedOutput(dust, Dysprosium, 1, Chance.of(2500))
                .duration(120).EUt(3000)
                .save();

        MIXER_RECIPES.recipeBuilder("exotic_heavy_residues_input")
                .inputItems(dust, ExoticHeavyResidues, 16)
                .inputItems(dust, SodiumHydroxide, 3)
                .inputItems(GTOItems.PROTONATED_FULLERENE_SIEVING_MATRIX)
                .inputFluids(Water, 2000)
                .outputItems(GTOItems.SATURATED_FULLERENE_SIEVING_MATRIX)
                .outputFluids(SodiumHydroxideSolution.getFluid(1000))
                .duration(40).EUt(VA[UHV])
                .save();

        ARC_GENERATOR_RECIPES.recipeBuilder("nitrogen_pentoxide")
                .circuitMeta(6)
                .inputFluids(Oxygen, 6000)
                .outputFluids(Ozone.getFluid(2000))
                .duration(120).EUt(VA[HV])
                .save();

        MACERATOR_RECIPES.builder("saturn_ring_grunt")
                .inputItems(GTOBlocks.SATURN_RING_STONE.asItem())
                .outputItems(GTOBlocks.SATURN_RING_GRUNT.asItem(), 4)
                .chancedOutput(TagPrefix.dust, GTOMaterials.Cruptix, Chance.of(1).risePerOverclock(22))
                .EUt(30)
                .duration(200)
                .save();
        CHEMICAL_BATH_RECIPES.builder("asteroid_fragment_dust")
                .inputItems(GTOBlocks.SATURN_RING_GRUNT.asItem())
                .outputItems(TagPrefix.dust, GTOMaterials.AsteroidFragment)
                .inputFluids(GTMaterials.SulfuricAcid, 100)
                .outputFluids(GTOMaterials.TitanylSulfate, 100)
                .EUt(1920)
                .duration(400)
                .save();
        ELECTROLYZER_RECIPES.builder("livingsteel_dust1")
                .inputItems(TagPrefix.dust, GTOMaterials.AsteroidFragment, 37)
                .outputItems(TagPrefix.dust, GTOMaterials.Livingsteel, 4)
                .outputItems(TagPrefix.dust, GTMaterials.WroughtIron, 6)
                .outputItems(TagPrefix.dust, GTMaterials.Neodymium, 2)
                .outputItems(TagPrefix.dust, GTMaterials.Lead, 1)
                .outputItems(TagPrefix.dust, GTMaterials.Stone, 16)
                .outputFluids(RegistriesUtils.getFluidStack("ad_astra:oxygen", 7000))
                .EUt(768)
                .duration(2000)
                .save();
        SIFTER_RECIPES.builder("prasiolite_d1ust")
                .inputItems(TagPrefix.dust, GTOMaterials.AsteroidFragment, 10)
                .outputItems(TagPrefix.dust, GTOMaterials.Prasiolite, 4)
                .outputItems(TagPrefix.dustImpure, GTMaterials.Iron, 4)
                .outputItems(TagPrefix.dust, GTMaterials.IndiumPhosphide)
                .outputItems(TagPrefix.dust, GTMaterials.Stone)
                .EUt(1536)
                .duration(520)
                .save();
        MANA_INFUSER_RECIPES.builder("gaia_core_or1e")
                .notConsumable(TagPrefix.block, GTOMaterials.Livingrock)
                .inputItems(TagPrefix.dust, GTOMaterials.AsteroidFragment, 4)
                .outputItems(TagPrefix.ore, GTOMaterials.GaiaCore)
                .circuitMeta(1)
                .duration(50)
                .MANAt(512)
                .save();
        CELESTIAL_CONDENSER_RECIPES.builder("cruptix_dust")
                .inputItems(TagPrefix.dust, GTOMaterials.AsteroidFragment, 16)
                .outputItems(TagPrefix.dust, GTOMaterials.Cruptix)
                .addData(STELLARM, 4000)
                .duration(256)
                .save();
    }

    private static void extrasolarMinerals() {
        // 岩石的主要矿物易粉碎，痕量矿物、锈蚀金属和生物组织的回收率较低。
        separate(GTOBlocks.FERRIC_SAND, 8, MV, Magnetite, RICH, SiliconDioxide, BULK);
        separate(GTOBlocks.DESERT_HARDPAN, 8, MV, Bauxite, COMMON, Rutile, MINOR);
        separate(GTOBlocks.CRACKED_SILT, 8, MV, SiliconDioxide, BULK, Gypsum, COMMON);
        separate(GTOBlocks.CALICHE, 8, MV, Calcite, BULK, Scheelite, TRACE);

        separateFluid(GTOBlocks.BOG_PEAT, 8, MV, Carbon, COMMON, WoodTar, 250, RARE);
        separateFluid(GTOBlocks.BOGWOOD, 4, MV, Wood, COMMON, WoodGas, 500, MINOR);
        separateFluid(GTOBlocks.PRIMEVAL_LOG, 4, MV, Wood, RICH, WoodTar, 500, MINOR);
        separateFluid(GTOBlocks.PRIMEVAL_LEAVES, 8, MV, Sugar, RARE, WoodVinegar, 250, TRACE);
        separateFluid(GTOBlocks.PRIMEVAL_MOSS, 8, MV, Carbon, RARE, Biomass, 500, RARE);
        separate(GTOBlocks.ROOTBOUND_LOAM, 8, MV, Wood, MINOR, Apatite, RARE);

        // 炫彩星供应稀土分离原料，火山岩供应高速钢的合金元素矿物。
        separate(GTOBlocks.CHROMATIC_STONE, 8, HV, Monazite, MINOR, RareEarth, TRACE);
        separate(GTOBlocks.CHROMATIC_CRUST, 8, HV, Bastnasite, COMMON, Barite, MINOR);
        separate(GTOBlocks.TOXIC_MARL, 8, HV, Barite, COMMON, RareEarth, RARE);
        separate(GTOBlocks.LEACHED_CLAY, 8, HV, Alumina, BULK, Monazite, RARE);
        separate(GTOBlocks.SLUDGE_CRUST, 4, HV, Gypsum, RICH, Bastnasite, RARE);

        separate(GTOBlocks.RED_SCORIA, 8, EV, Chromite, MINOR, Molybdenite, TRACE);
        separate(GTOBlocks.OXIDIZED_CRUST, 8, EV, VanadiumMagnetite, RICH, Scheelite, RARE);
        separate(GTOBlocks.COMPACTED_ASH, 8, EV, Tungstate, RARE, Cinnabar, TRACE);

        separate(GTOBlocks.SULFUR_CRUST, 8, EV, Gypsum, RICH, Molybdenite, TRACE);
        separate(GTOBlocks.ORANGE_OXIDIZED_CRUST, 8, EV, VanadiumMagnetite, COMMON, Chromite, MINOR);
        separate(GTOBlocks.INCANDESCENT_NODULE, 4, EV, Glowstone, RICH, Tungstate, RARE);

        separateFluid(GTOBlocks.SPORE_MAT, 8, IV, Apatite, TRACE, Biomass, 500, RARE);
        separateFluid(GTOBlocks.FUNGAL_TENDRILS, 4, IV, Glucose, RARE, Chitin, 250, RARE);
        separateFluid(GTOBlocks.SPORE_POD, 4, IV, Glutamine, TRACE, Chitin, 250, RARE);
        separateFluid(GTOBlocks.SCARLET_MUSHROOM_CAP, 8, IV, Glucose, RARE, Chitin, 500, TRACE);
        separateFluid(GTOBlocks.UMBER_MUSHROOM_CAP, 8, IV, Apatite, TRACE, Chitin, 500, RARE);
        separateFluid(GTOBlocks.FUNGAL_STALK, 8, IV, Wood, RARE, Chitin, 250, RARE);
        separateFluid(GTOBlocks.BOG_ALGAE, 4, IV, AlgaeExtract, RARE, Biomass, 500, RARE);
        separateFluid(GTOBlocks.DECAYING_TISSUE, 8, IV, Glutamine, TRACE, Biomass, 500, RARE);
        separate(GTOBlocks.BONE_MATRIX, 8, IV, Calcite, RARE, Apatite, COMMON);
        separate(GTOBlocks.OSSIFIED_RIB, 4, IV, Apatite, COMMON, Collagen, RARE);
        separate(GTOBlocks.LUMINOUS_GEL, 4, IV, Agar, RARE, Glucose, TRACE);

        MACERATOR_RECIPES.recipeBuilder("crystal_crust")
                .inputItems(GTOBlocks.CRYSTAL_CRUST.get(), 4)
                .chancedOutput(dust, SiliconDioxide, BULK.chance(GTORules.ORE_TIER))
                .duration(40).EUt(VA[HV])
                .chanceFunction(RECOVERY_BOOST)
                .save();
        separate(GTOBlocks.LUNARI_STEM, 4, IV, Quartzite, COMMON, Alumina, RARE);
        separate(GTOBlocks.LUNARI_BUBBLE, 1, IV, SiliconDioxide, BULK, GermaniumDioxide, TRACE);
        separateFluid(GTOBlocks.FROSTED_REGOLITH, 8, IV, Saltpeter, MINOR, LiquidNitrogen, 1000, RARE);
        separateFluid(GTOBlocks.FROST_CORAL, 8, IV, Fluorite, COMMON, LiquidNitrogen, 500, MINOR);
        separateFluid(GTOBlocks.CRYOGENIC_NODULE, 4, IV, Saltpeter, COMMON, Helium, 250, TRACE);
        separateFluid(GTOBlocks.FROST_STEM, 4, IV, Quartzite, COMMON, LiquidNitrogen, 250, MINOR);
        separate(GTOBlocks.FROST_NEEDLES, 8, IV, SiliconDioxide, RICH, GermaniumDioxide, TRACE);

        separateFluid(GTOBlocks.PROTOPLASM, 8, LuV, Glucose, RARE, Biomass, 1000, RARE);
        separateFluid(GTOBlocks.PROTOPLASM_MEMBRANE, 8, LuV, Glutamine, TRACE, Biomass, 500, RARE);
        separate(GTOBlocks.PROTOPLASM_NODULE, 4, LuV, Glutamine, RARE, Glucose, RARE);
        separate(GTOBlocks.ROSE_CELL_LAYER, 8, LuV, Glucose, RARE, AlgaeExtract, TRACE);
        separate(GTOBlocks.PLASMIC_SHELF, 8, LuV, Agar, RARE, Glutamine, TRACE);
        separate(GTOBlocks.ABYSSAL_CRUST, 8, LuV, Salt, BULK, AlgaeExtract, RARE);
        separate(GTOBlocks.VASCULAR_STEM, 2, LuV, Collagen, RARE, Glutamine, TRACE);
        CENTRIFUGE_RECIPES.recipeBuilder("cloud_crust")
                .inputItems(GTOBlocks.CLOUD_CRUST.get(), 8)
                .chancedOutput(Helium.getFluid(), 500, COMMON.chance(GTORules.FLUID_TIER))
                .chancedOutput(Helium3.getFluid(), 25, TRACE.chance(GTORules.FLUID_TIER))
                .duration(100).EUt(VA[LuV])
                .chanceFunction(RECOVERY_BOOST)
                .save();

        // 半影星的两种岩层分别提供铌酸锂光学晶体所需的铌和锂。
        separate(GTOBlocks.PENUMBRA_STONE, 8, ZPM, Graphite, RICH, Niobium, TRACE);
        separate(GTOBlocks.PENUMBRA_SHALE, 8, ZPM, Lithium, MINOR, Rutile, COMMON);

        separateOxides(GTOBlocks.AETHER_SHALE, 8, CeriumOxide, MINOR, LanthanumOxide, RARE);
        separateOxides(GTOBlocks.LUMINOUS_AETHER_VEIN, 4, YttriumOxide, COMMON, TerbiumOxide, RARE);
        separateOxides(GTOBlocks.AETHER_STEM, 4, NeodymiumOxide, RARE, SamariumOxide, TRACE);
        separateOxides(GTOBlocks.AETHER_CROWN, 4, GadoliniumOxide, RARE, EuropiumOxide, TRACE);
        separateOxides(GTOBlocks.ESTUARY_SILT, 8, PraseodymiumOxide, RARE, DysprosiumOxide, TRACE);
        // 机械废墟回收合金原料，焦油坑分离烃类。大面积地层的单次用量高于零散结构。
        separate(GTOBlocks.CRACKED_DECK_PLATE, 8, EV, Magnetite, RARE, Chromite, TRACE);
        separate(GTOBlocks.REINFORCED_DECK_PLATE, 16, EV, VanadiumMagnetite, RARE, Molybdenite, TRACE);
        separate(GTOBlocks.BRUSHED_ALLOY_DECK, 8, EV, Ilmenite, TRACE, Rutile, RARE);
        separate(GTOBlocks.REFRACTORY_EXHAUST_BRICK, 4, EV, Alumina, BULK, Tungstate, TRACE);
        separate(GTOBlocks.LATTICE_MAST, 2, EV, Chromite, RARE, Scheelite, TRACE);
        separateFluid(GTOBlocks.BITUMINOUS_SHALE, 8, HV, Carbon, COMMON, Oil, 250, MINOR);
        separateFluid(GTOBlocks.PITCH_CRUST, 4, HV, Carbon, RICH, CoalTar, 250, COMMON);
        separateFluid(GTOBlocks.TAR_SLUDGE, 4, HV, Sulfur, MINOR, Oil, 500, RICH);

        separateFluid(GTOBlocks.CHARTREUSE_BIOCRUST, 8, IV, AlgaeExtract, TRACE, Biomass, 500, RARE);
        separate(GTOBlocks.VIRIDIAN_CLAY, 8, IV, Alumina, RICH, Apatite, MINOR);
        separateFluid(GTOBlocks.GLACIAL_ICE, 16, IV, Fluorite, TRACE, LiquidNitrogen, 500, RARE);
        separateFluid(GTOBlocks.DENSE_GLACIAL_ICE, 8, IV, Saltpeter, RARE, LiquidNitrogen, 1000, MINOR);
        separate(GTOBlocks.DARK_SCORIA, 8, EV, Chromite, COMMON, Molybdenite, TRACE);
        separate(GTOBlocks.BANDED_BASALT, 8, EV, VanadiumMagnetite, COMMON, Scheelite, RARE);
        separate(GTOBlocks.FISSURED_MAGMA_ROCK, 4, EV, Sulfur, RICH, Tungstate, RARE);

        separate(GTOBlocks.SPALLED_CONCRETE, 8, HV, Calcite, RICH, Barite, RARE);
        separate(GTOBlocks.COMPACTED_AGGREGATE, 16, HV, SiliconDioxide, BULK, Alumina, RICH);
        separate(GTOBlocks.BROKEN_PAVER, 4, HV, Alumina, RICH, Monazite, TRACE);
        separate(GTOBlocks.OVERGROWN_PAVER, 4, HV, Apatite, MINOR, RareEarth, TRACE);
        separate(GTOBlocks.RAIL_BED_SLAB, 8, HV, Magnetite, RARE, Bastnasite, TRACE);

        separate(GTOBlocks.SCORCHED_PAVEMENT, 8, EV, Chromite, MINOR, VanadiumMagnetite, RARE);
        separate(GTOBlocks.CLINKER_RUBBLE, 16, EV, Magnetite, COMMON, Molybdenite, RARE);
        separate(GTOBlocks.CHARRED_CORNERSTONE, 2, EV, VanadiumMagnetite, MINOR, Scheelite, TRACE);
        separate(GTOBlocks.SPLIT_FIREBRICK, 4, EV, Alumina, BULK, Tungstate, TRACE);
        separate(GTOBlocks.FRACTURED_CINDER_BLOCK, 4, EV, Chromite, MINOR, Molybdenite, TRACE);
        separate(GTOBlocks.SINTERED_PIER, 4, EV, VanadiumMagnetite, MINOR, Chromite, RARE);
        separate(GTOBlocks.SCORCHED_PIER_CAP, 2, EV, Rutile, MINOR, Tungstate, RARE);

        separate(GTOBlocks.PRECURSOR_PAVEMENT, 8, EV, Alumina, BULK, Rutile, MINOR);
        separate(GTOBlocks.INLAID_PRECURSOR_RING, 4, EV, Ilmenite, RARE, Scheelite, TRACE);
        separate(GTOBlocks.ETCHED_PRECURSOR_CORE, 2, EV, Molybdenite, RARE, Tungstate, RARE);

        // 浅池每池九桶，海液可连续泵取，按四桶一批分离。
        separateLiquid(GTOFluids.LUNAR_EFFLUENT.getSource(), 1000, HV, Barite, MINOR, RareEarth, TRACE);
        separateLiquid(GTOFluids.IRRADIATED_LEACHATE.getSource(), 1000, HV, Monazite, RARE, Bastnasite, TRACE);
        separateLiquid(GTOFluids.ATROPUS_ICHOR.getSource(), 1000, IV, Glutamine, RARE, Collagen, TRACE);
        separateLiquid(GTOFluids.CELLULAR_BRINE.getSource(), 4000, LuV, AlgaeExtract, COMMON, Agar, RARE);
        separateLiquid(GTOFluids.ATROPUS_SERUM.getSource(), 4000, LuV, Glucose, MINOR, Glutamine, TRACE);
        separateLiquid(GTOFluids.ABYSSAL_ICHOR.getSource(), 4000, LuV, Collagen, RARE, Apatite, TRACE);
        CENTRIFUGE_RECIPES.recipeBuilder("sulfuric_brine")
                .inputFluids(new FluidStack(GTOFluids.SULFURIC_BRINE.getSource(), 4000))
                .chancedOutput(dust, Sulfur, RARE.chance(GTORules.ORE_TIER))
                .chancedOutput(DilutedSulfuricAcid.getFluid(), 250, RICH.chance(GTORules.FLUID_TIER))
                .duration(100).EUt(VA[EV])
                .chanceFunction(RECOVERY_BOOST)
                .save();
        CENTRIFUGE_RECIPES.recipeBuilder("raw_aether")
                .inputFluids(RawAether, 1000)
                .chancedOutput(Krypton.getFluid(), 50, RARE.chance(GTORules.FLUID_TIER))
                .chancedOutput(Xenon.getFluid(), 25, TRACE.chance(GTORules.FLUID_TIER))
                .duration(100).EUt(VA[UV])
                .chanceFunction(RECOVERY_BOOST)
                .save();
    }

    private static void separateLiquid(Fluid fluid, int amount, int tier,
                                       Material first, Recovery firstRate, Material second, Recovery secondRate) {
        CENTRIFUGE_RECIPES.recipeBuilder(RegistriesUtils.getIdLocation(fluid).getPath())
                .inputFluids(new FluidStack(fluid, amount))
                .chancedOutput(dust, first, firstRate.chance(GTORules.ORE_TIER))
                .chancedOutput(dust, second, secondRate.chance(GTORules.ORE_TIER))
                .duration(100).EUt(VA[tier])
                .chanceFunction(RECOVERY_BOOST)
                .save();
    }

    private static void separate(BlockEntry<? extends Block> block, int count, int tier,
                                 Material primary, Recovery primaryRate, Material secondary, Recovery secondaryRate) {
        CENTRIFUGE_RECIPES.recipeBuilder(block.getId().getPath())
                .inputItems(block.get(), count)
                .chancedOutput(dust, primary, 2, primaryRate.chance(GTORules.ORE_TIER))
                .chancedOutput(dust, secondary, secondaryRate.chance(GTORules.ORE_TIER))
                .duration(100).EUt(VA[tier])
                .chanceFunction(RECOVERY_BOOST)
                .save();
    }

    private static void separateFluid(BlockEntry<? extends Block> block, int count, int tier,
                                      Material solid, Recovery solidRate, Material fluid, int amount, Recovery fluidRate) {
        CENTRIFUGE_RECIPES.recipeBuilder(block.getId().getPath())
                .inputItems(block.get(), count)
                .chancedOutput(dust, solid, solidRate.chance(GTORules.ORE_TIER))
                .chancedOutput(fluid.getFluid(), amount, fluidRate.chance(GTORules.FLUID_TIER))
                .duration(100).EUt(VA[tier])
                .chanceFunction(RECOVERY_BOOST)
                .save();
    }

    private static void separateOxides(BlockEntry<? extends Block> block, int count,
                                       Material first, Recovery firstRate, Material second, Recovery secondRate) {
        RARE_EARTH_CENTRIFUGAL_RECIPES.recipeBuilder(block.getId().getPath())
                .inputItems(block.get(), count)
                .chancedOutput(dust, first, firstRate.chance(GTORules.ORE_TIER))
                .chancedOutput(dust, second, secondRate.chance(GTORules.ORE_TIER))
                .duration(40).EUt(VA[UV])
                .chanceFunction(RECOVERY_BOOST)
                .save();
    }

    private record Recovery(int easy, int normal, int expert, int boost) {

        private Chance chance(TierRule rule) {
            int percent = switch (rule.get()) {
                case EASY -> easy;
                case NORMAL, CUSTOM -> normal;
                case EXPERT -> expert;
            };
            return Chance.of(percent * 100).risePerOverclock(boost);
        }
    }
}

package com.gtocore.data.recipe.classified;

import com.gtocore.api.data.tag.GTOTagPrefix;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.common.data.GTORecipeDataKeys;

import com.gtolib.utils.RegistriesUtils;

import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.recipe.content.Chance;
import com.gregtechceu.gtceu.api.recipe.content.ChanceBoostFunction;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.world.item.Items;

import static com.gregtechceu.gtceu.api.GTValues.ULV;
import static com.gregtechceu.gtceu.api.GTValues.V;
import static com.gregtechceu.gtceu.api.recipe.content.ContentList.MAX_CHANCE;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static com.gregtechceu.gtceu.common.data.GTMaterials.Helium;
import static com.gregtechceu.gtceu.common.data.GTMaterials.NaturalGas;
import static com.gregtechceu.gtceu.common.data.GTMaterials.Steam;
import static com.gtocore.common.data.GTOMaterials.*;
import static com.gtocore.common.data.GTORecipeTypes.*;

public class ExpertFluidProcessing {

    public static void init() {
        registerFluidFuels();
        registerOneStepPetrochemicalRecipes();
        registerOneStepGasAndAcidRecipes();
        registerOilProcessing();
        registerFluidAndMineralPurification();
        registerCombinedResidualOilProcessing();
    }

    private static void registerOilProcessing() {
        CENTRIFUGE_RECIPES.builder("sand1")
                .chancedOutput(Items.SAND, Chance.of(3090).risePerOverclock(100))
                .inputFluids(LightOilWithSand, 1000)
                .outputFluids(LightOilSuspension, 750)
                .EUt(30)
                .duration(450)
                .save();
        AUTOCLAVE_RECIPES.builder("sedimentary_sludge_dust1")
                .chancedOutput(TagPrefix.dust, GTMaterials.Barite, Chance.of(400).risePerOverclock(50))
                .chancedOutput(TagPrefix.dust, GTOMaterials.SedimentarySludge, Chance.of(5000).risePerOverclock(100))
                .chancedOutput(TagPrefix.dust, GTOMaterials.MetamorphicSludge, Chance.of(5000).risePerOverclock(100))
                .inputFluids(GTOMaterials.LightOilSuspension, 1000)
                .outputFluids(GTMaterials.OilLight, 1000)
                .EUt(120)
                .duration(600)
                .save();
        CENTRIFUGE_RECIPES.builder("sand2")
                .chancedOutput(Items.SAND, Chance.of(3090).risePerOverclock(100))
                .inputFluids(HeavyOilWithSand, 1000)
                .outputFluids(HeavyOilSuspension, 750)
                .EUt(30)
                .duration(450)
                .save();
        AUTOCLAVE_RECIPES.builder("sedimentary_sludge_dust2")
                .chancedOutput(TagPrefix.dust, GTMaterials.Barite, Chance.of(400).risePerOverclock(50))
                .chancedOutput(TagPrefix.dust, GTOMaterials.SedimentarySludge, Chance.of(5000).risePerOverclock(100))
                .chancedOutput(TagPrefix.dust, GTOMaterials.MetamorphicSludge, Chance.of(5000).risePerOverclock(100))
                .inputFluids(GTOMaterials.HeavyOilSuspension, 1000)
                .outputFluids(GTMaterials.OilHeavy, 1000)
                .EUt(120)
                .duration(600)
                .save();

        PYROLYSE_RECIPES.builder("coal_dust1")
                .outputItems(TagPrefix.dust, AsphaltOilSlag)
                .inputFluids(ShaleOil, 1000)
                .outputFluids(RetortedShaleOil, 1000)
                .EUt(120)
                .duration(700)
                .save();
        DISTILLATION_RECIPES.builder("asphalt_residual_oil")
                .inputFluids(RetortedShaleOil, 8000)
                .outputFluids(ResidualOilMixture, 500)
                .outputFluids(RegistriesUtils.getFluidStack("ad_astra:oil", 6800))
                .outputFluids(ShaleGas, 700)
                .EUt(240)
                .duration(1200)
                .save();
        DISTILLATION_RECIPES.builder("helium_31")
                .inputFluids(ShaleGas, 6000)
                .outputFluids(Helium3, 7)
                .outputFluids(Steam, 100)
                .outputFluids(Helium, 80)
                .outputFluids(NaturalGas, 5700)
                .outputFluids(OilLight, 113)
                .EUt(240)
                .duration(900)
                .save();
        PYROLYSE_RECIPES.builder("coal_dust2")
                .outputItems(TagPrefix.dust, AsphaltOilSlag)
                .inputFluids(TightOilCrudeOil, 1000)
                .outputFluids(ProcessedTightOilCrudeOil, 1000)
                .EUt(120)
                .duration(700)
                .save();
        DISTILLATION_RECIPES.builder("oil_light1")
                .inputFluids(ProcessedTightOilCrudeOil, 14000)
                .outputFluids(ResidualOilMixture, 800)
                .outputFluids(RawOil, 10700)
                .outputFluids(OilLight, 750)
                .outputFluids(Steam, 750)
                .outputFluids(NaturalGas, 1000)
                .EUt(240)
                .duration(1600)
                .save();
        CENTRIFUGE_RECIPES.builder("small_rock_salt_dust1")
                .outputItems(TagPrefix.dustSmall, RockSalt)
                .outputItems(TagPrefix.dustSmall, Salt)
                .inputFluids(ResidualOilMixture, 2000)
                .outputFluids(SulfurContainingAsphaltResidualOil, 1500)
                .outputFluids(RegistriesUtils.getFluidStack("minecraft:water", 200))
                .EUt(120)
                .duration(400)
                .save();
        DESULFURIZER_RECIPES.builder("sulfur_dust2")
                .outputItems(TagPrefix.dust, Sulfur)
                .inputFluids(SulfurContainingAsphaltResidualOil, 8000)
                .outputFluids(AsphaltResidualOil, 8000)
                .EUt(30)
                .duration(120)
                .save();
        CHEMICAL_RECIPES.builder("hydrogen_sulfide2")
                .inputFluids(SulfurContainingAsphaltResidualOil, 4000)
                .inputFluids(RegistriesUtils.getFluidStack("ad_astra:hydrogen", 1000))
                .outputFluids(HydrogenSulfide, 480)
                .outputFluids(AsphaltResidualOil, 4000)
                .EUt(7)
                .duration(400)
                .save();
        CRACKING_RECIPES.builder("cracked_asphalt_residual_oil")
                .inputFluids(AsphaltResidualOil, 1000)
                .inputFluids(RegistriesUtils.getFluidStack("ad_astra:hydrogen", 6000))
                .outputFluids(CrackedAsphaltResidualOil, 1000)
                .EUt(120)
                .duration(600)
                .save();
        DISTILLATION_RECIPES.builder("ammonia3")
                .inputFluids(CrackedAsphaltResidualOil, 1000)
                .outputFluids(Ammonia, 60)
                .outputFluids(Octane, 100)
                .outputFluids(Cetane, 140)
                .outputFluids(Phenol, 160)
                .outputFluids(OilHeavy, 300)
                .outputFluids(Naphthalene, 140)
                .outputFluids(Dimethylnaphthalene, 100)
                .EUt(240)
                .duration(1200)
                .save();
        GAS_COMPRESSOR_RECIPES.builder("low_pressure_aromatic_hydrocarbon_mixture")
                .inputFluids(AromaticHydrocarbonMixture, 1000)
                .outputFluids(LowPressureAromaticHydrocarbonMixture, 4000)
                .EUt(120)
                .duration(400)
                .save();
        GAS_COMPRESSOR_RECIPES.builder("low_pressure_light_gas")
                .inputFluids(LightGas, 1000)
                .outputFluids(LowPressureLightGas, 4000)
                .EUt(120)
                .duration(400)
                .save();
        DISTILLATION_RECIPES.builder("helium4")
                .inputFluids(LowPressureLightGas, 4000)
                .outputFluids(Helium, 10)
                .outputFluids(CarbonMonoxide, 300)
                .outputFluids(Methane, 600)
                .outputFluids(RegistriesUtils.getFluidStack("ad_astra:hydrogen", 90))
                .EUt(240)
                .duration(600)
                .save();
        DISTILLATION_RECIPES.builder("naphthalene1")
                .inputFluids(LowPressureAromaticHydrocarbonMixture, 4000)
                .outputFluids(Naphthalene, 140)
                .outputFluids(Dimethylbenzene, 12)
                .outputFluids(Styrene, 12)
                .outputFluids(Toluene, 120)
                .outputFluids(Benzene, 500)
                .outputFluids(Ethylbenzene, 100)
                .outputFluids(Cumene, 10)
                .EUt(240)
                .duration(600)
                .save();
    }

    private static void registerFluidAndMineralPurification() {
        impureToPure(EasyToEscapeMixedGas, PureHelium, SedimentarySludge, FineDustSoil);
        impureToPure(EasyToEscapeMixedIsotopeGas, PureHelium3, SedimentarySludge, FineDustSoil);
        impureToPure(MixedNeon, PureNeon, FineDustSoil, MixedMetalDustSoil, IgneousSludge);
        impureToPure(MixedArgon, PureArgon, FineDustSoil, MixedMetalDustSoil, MetamorphicSludge);
        impureToPure(MixedKrypton, PureKrypton, FineDustSoil, GlassySludge, IgneousSludge);
        impureToPure(MixedXenon, PureXenon, FineDustSoil, GlassySludge, MetamorphicSludge);
        impureToPure(HighRadiationGas, PureRadon, RadioactiveWasteMud, CalcareousSludge);
        impureToPure(BleachingGas, PureChlorine, BleachingStone, CalcareousSludge);
        impureToPure(FlashExplosionGas, PureHydrogen, MixedMetalDustSoil);
        impureToPure(HeavyFlashExplosionGas, PureDeuterium, MixedMetalDustSoil);
        impureToPure(MixedFluorine, PureFluorine, FluorideContainingSlagMud);
        impureToPure(ImpureSulfuricAcid, PureSulfuricAcid, CalciumSulfateStone);
        impureToPure(ImpureNitricAcid, PureNitricAcid, AcidicOxidizedMudSlag);
        impureToPure(MixedHydrochloricAcid, PureHydrochloricAcid, AcidicOxidizedMudSlag);

        CHEMICAL_BATH_RECIPES.builder("neon1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(200).dropPerOverclock(10))
                .inputFluids(PureNeon, 1000)
                .outputFluids(Neon, 1000)
                .EUt(120)
                .duration(350)
                .save();
        CHEMICAL_BATH_RECIPES.builder("argon1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(200).dropPerOverclock(10))
                .inputFluids(PureArgon, 1000)
                .outputFluids(Argon, 1000)
                .EUt(120)
                .duration(350)
                .save();
        CHEMICAL_BATH_RECIPES.builder("krypton1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(200).dropPerOverclock(10))
                .inputFluids(PureKrypton, 1000)
                .outputFluids(Krypton, 1000)
                .EUt(120)
                .duration(350)
                .save();
        CHEMICAL_BATH_RECIPES.builder("xenon1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(200).dropPerOverclock(10))
                .inputFluids(PureXenon, 1000)
                .outputFluids(Xenon, 1000)
                .EUt(120)
                .duration(350)
                .save();
        CHEMICAL_BATH_RECIPES.builder("radon1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(200).dropPerOverclock(10))
                .inputFluids(PureRadon, 1000)
                .outputFluids(Radon, 1000)
                .EUt(120)
                .duration(350)
                .save();
        CHEMICAL_BATH_RECIPES.builder("chlorine1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(200).dropPerOverclock(10))
                .inputFluids(PureChlorine, 1000)
                .outputFluids(Chlorine, 1000)
                .EUt(120)
                .duration(350)
                .save();
        CHEMICAL_BATH_RECIPES.builder("sulfuric_acid1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(200).dropPerOverclock(10))
                .inputFluids(PureSulfuricAcid, 1000)
                .outputFluids(SulfuricAcid, 1000)
                .EUt(120)
                .duration(350)
                .save();
        CHEMICAL_BATH_RECIPES.builder("nitric_acid1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(200).dropPerOverclock(10))
                .inputFluids(PureNitricAcid, 1000)
                .outputFluids(NitricAcid, 1000)
                .EUt(120)
                .duration(350)
                .save();
        CHEMICAL_BATH_RECIPES.builder("hydrochloric_acid1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(200).dropPerOverclock(10))
                .inputFluids(PureHydrochloricAcid, 1000)
                .outputFluids(HydrochloricAcid, 1000)
                .EUt(120)
                .duration(350)
                .save();
        CHEMICAL_BATH_RECIPES.builder("fluorine1")
                .chancedInput(TagPrefix.dust, GoldTrifluoride, Chance.of(200).dropPerOverclock(10))
                .inputFluids(PureFluorine, 1000)
                .outputFluids(Fluorine, 1000)
                .EUt(120)
                .duration(350)
                .save();
        REACTION_FURNACE_RECIPES.builder("hydrogen1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(600).dropPerOverclock(30))
                .inputFluids(PureHydrogen, 3000)
                .outputFluids(RegistriesUtils.getFluidStack("ad_astra:hydrogen", 2970))
                .outputFluids(Deuterium, 24)
                .outputFluids(HydrogenDeuterium, 6)
                .EUt(120)
                .duration(1050)
                .save();
        REACTION_FURNACE_RECIPES.builder("helium1")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(400).dropPerOverclock(20))
                .inputFluids(PureHelium, 2000)
                .outputFluids(Helium, 1998)
                .outputFluids(Helium3, 2)
                .EUt(120)
                .duration(700)
                .save();
        REACTION_FURNACE_RECIPES.builder("helium3333")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(400).dropPerOverclock(20))
                .inputFluids(PureHelium3, 2000)
                .outputFluids(Helium, 1250)
                .outputFluids(Helium3, 750)
                .EUt(120)
                .duration(700)
                .save();
        CENTRIFUGE_RECIPES.builder("tritium_hydreide")
                .chancedInput(TagPrefix.dust, SilicaGel, Chance.of(400).dropPerOverclock(20))
                .inputFluids(GTOMaterials.PureDeuterium, 9000)
                .outputFluids(GTOMaterials.TritiumHydride, 500)
                .outputFluids(GTOMaterials.HydrogenDeuterium, 6000)
                .outputFluids(RegistriesUtils.getFluidStack("ad_astra:hydrogen", 2000))
                .outputFluids(GTMaterials.Deuterium, 500)
                .EUt(1920)
                .duration(1536)
                .save();
        SIFTER_RECIPES.builder("stone_dust2")
                .inputItems(TagPrefix.dust, SedimentarySludge)
                .outputItems(TagPrefix.dust, Clay)
                .chancedOutput(TagPrefix.dustImpure, Calcite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, RockSalt, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Apatite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Pyrolusite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Goethite, Chance.of(7500).risePerOverclock(700))
                .EUt(30)
                .duration(2000)
                .save();
        SIFTER_RECIPES.builder("glass_dust2")
                .inputItems(TagPrefix.dust, GlassySludge)
                .chancedOutput(TagPrefix.dustImpure, Quartzite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Spessartine, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Pollucite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Opal, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Borax, Chance.of(7500).risePerOverclock(700))
                .EUt(30)
                .duration(2000)
                .save();
        SIFTER_RECIPES.builder("impure_ilmeniete_dust")
                .inputItems(TagPrefix.dust, IgneousSludge)
                .chancedOutput(TagPrefix.dustImpure, Ilmenite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Monazite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, GarnetRed, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Lepidolite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, BasalticMineralSand, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dust, ZirconiumOxide, Chance.of(2000).risePerOverclock(100))
                .EUt(30)
                .duration(2000)
                .save();
        SIFTER_RECIPES.builder("impure_lepideolite_dust")
                .inputItems(TagPrefix.dust, MetamorphicSludge)
                .chancedOutput(TagPrefix.dustImpure, Lepidolite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, GreenSapphire, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dust, MetalMixture, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Graphite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dust, MetallicResidues, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Cassiterite, Chance.of(7500).risePerOverclock(700))
                .EUt(30)
                .duration(2000)
                .save();
        SIFTER_RECIPES.builder("quicklieme_dust")
                .inputItems(TagPrefix.dust, CalcareousSludge)
                .chancedOutput(TagPrefix.dust, Quicklime, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Calcite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Pyrite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Magnesite, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dustImpure, Gypsum, Chance.of(7500).risePerOverclock(700))
                .chancedOutput(TagPrefix.dust, Clay, Chance.of(7500).risePerOverclock(700))
                .EUt(30)
                .duration(2000)
                .save();
        CENTRIFUGE_RECIPES.builder("calcium_chloreide_dust")
                .inputItems(TagPrefix.dust, GTOMaterials.BleachingStone, 6)
                .outputItems(TagPrefix.dust, GTMaterials.CalciumChloride)
                .outputItems(TagPrefix.dust, GTMaterials.FullersEarth)
                .outputItems(TagPrefix.dust, GTMaterials.CalciumCarbonate)
                .outputItems(TagPrefix.dust, GTMaterials.MagnesiumChloride)
                .outputFluids(GTMaterials.Chlorine, 1000)
                .outputFluids(RegistriesUtils.getFluidStack("ad_astra:oxygen", 1000))
                .EUt(120)
                .duration(300)
                .save();
        CENTRIFUGE_RECIPES.builder("uvarovite_deust")
                .inputItems(TagPrefix.dust, GTOMaterials.CalciumSulfateStone, 9)
                .outputItems(TagPrefix.dust, GTMaterials.Uvarovite)
                .outputItems(TagPrefix.dustImpure, GTMaterials.TricalciumPhosphate)
                .outputItems(TagPrefix.dustImpure, GTMaterials.Borax)
                .outputItems(TagPrefix.dustImpure, GTMaterials.Gypsum, 5)
                .outputFluids(GTMaterials.DilutedSulfuricAcid, 1000)
                .EUt(120)
                .duration(300)
                .save();
        CENTRIFUGE_RECIPES.builder("aluminium_treifluoride_dust")
                .inputItems(TagPrefix.dust, GTOMaterials.FluorideContainingSlagMud, 29)
                .outputItems(TagPrefix.dust, GTOMaterials.AluminiumTrifluoride, 12)
                .outputItems(TagPrefix.dust, GTOMaterials.NaquadahContainRareEarthFluoride)
                .outputItems(TagPrefix.dust, GTMaterials.TitaniumTrifluoride, 4)
                .outputItems(TagPrefix.dust, GTOMaterials.Fluorite, 11)
                .chancedOutput(TagPrefix.dust, GTOMaterials.TriniumTetrafluoride, Chance.of(1250).risePerOverclock(125))
                .EUt(120)
                .duration(3000)
                .save();
        CENTRIFUGE_RECIPES.builder("iron_58e_dust")
                .inputItems(TagPrefix.dust, GTOMaterials.RadioactiveWasteMud, 15)
                .outputItems(TagPrefix.dust, GTOMaterials.Iron58Source)
                .outputItems(TagPrefix.dust, GTMaterials.Technetium)
                .outputItems(TagPrefix.dust, GTOMaterials.Chromium54Source, 4)
                .outputItems(TagPrefix.dustImpure, GTMaterials.Lead, 5)
                .outputItems(TagPrefix.dustImpure, BlueTopaz)
                .outputItems(TagPrefix.dust, GTOMaterials.Zinc70Source)
                .outputFluids(GTMaterials.Radon, 1000)
                .outputFluids(GTOMaterials.Titanium50Tetrafluoride, 1000)
                .EUt(120)
                .duration(3000)
                .save();
        CENTRIFUGE_RECIPES.builder("chromium_tri3oxide_dust")
                .inputItems(TagPrefix.dust, GTOMaterials.AcidicOxidizedMudSlag, 6)
                .outputItems(TagPrefix.dust, GTMaterials.ChromiumTrioxide)
                .outputItems(TagPrefix.dust, GTOMaterials.Alumina)
                .outputItems(TagPrefix.dust, GTMaterials.PhosphorusPentoxide)
                .outputItems(TagPrefix.dust, GTMaterials.SiliconDioxide)
                .outputFluids(GTMaterials.NitricAcid, 1000)
                .outputFluids(GTMaterials.Iron3Chloride, 1000)
                .EUt(120)
                .duration(300)
                .save();
        CENTRIFUGE_RECIPES.builder("small_clay_d3ust")
                .inputItems(TagPrefix.dust, GTOMaterials.FineDustSoil)
                .outputItems(TagPrefix.dustSmall, GTMaterials.Clay)
                .outputItems(TagPrefix.dustTiny, GTMaterials.Diatomite)
                .outputItems(TagPrefix.dustTiny, GTOMaterials.GnomeCrystal)
                .outputItems(TagPrefix.dustTiny, GTOMaterials.SylphCrystal)
                .EUt(120)
                .duration(300)
                .save();
        CENTRIFUGE_RECIPES.builder("ferromagnetic_residues_3dust")
                .inputItems(TagPrefix.dust, GTOMaterials.MixedMetalDustSoil, 4)
                .outputItems(TagPrefix.dust, GTOMaterials.FerromagneticResidues)
                .outputItems(TagPrefix.dust, GTOMaterials.FineDustSoil)
                .outputItems(TagPrefix.dust, GTOMaterials.ParamagneticResidues)
                .outputItems(TagPrefix.dust, GTOMaterials.HeavyFerromagneticResidues)
                .EUt(120)
                .duration(3000)
                .save();
    }

    private static void registerCombinedResidualOilProcessing() {
        PETROCHEMICAL_PLANT_RECIPES.builder("salt21_water")
                .inputFluids(GTOMaterials.ResidualOilMixture, 1000)
                .inputFluids(RegistriesUtils.getFluidStack("ad_astra:hydrogen", 37500 / 8))
                .outputFluids(GTMaterials.SaltWater, 1000 / 8)
                .outputFluids(GTMaterials.Naphthalene, 840 / 8)
                .outputFluids(GTMaterials.Phenol, 960 / 8)
                .outputFluids(GTMaterials.Octane, 600 / 8)
                .outputFluids(GTOMaterials.Dimethylnaphthalene, 600 / 8)
                .outputFluids(GTOMaterials.Cetane, 840 / 8)
                .outputFluids(GTMaterials.OilHeavy, 1800 / 8)
                .EUt(1920)
                .duration(600)
                .save();
    }

    private static void impureToPure(Material impure, Material pure, Material... extra) {
        var c = CENTRIFUGE_RECIPES.builder("pure_" + pure.getName())
                .inputFluids(impure, 1000)
                .outputFluids(pure, 650)
                .chancedOutput(pure.getFluid(350), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(pure.getFluid(250), Chance.of(3000).risePerOverclock(500))
                .EUt(120)
                .duration(400);
        for (Material m : extra) {
            c.chancedOutput(TagPrefix.dust, m, Chance.of(1500).risePerOverclock(500));
        }
        c.save();
    }

    private static void registerFluidFuels() {
        SEMI_FLUID_GENERATOR_FUELS.recipeBuilder("oil_heavy_sand")
                .inputFluids(HeavyOilWithSand, 3)
                .inputFluids(Air, 12)
                .duration(22)
                .EUt(-V[ULV])
                .save();
        SEMI_FLUID_GENERATOR_FUELS.recipeBuilder("oil_h6eavy_sand")
                .inputFluids(HeavyOilSuspension, 3)
                .inputFluids(Air, 12)
                .duration(24)
                .EUt(-V[ULV])
                .save();
        SEMI_FLUID_GENERATOR_FUELS.recipeBuilder("oil_ligh1t_sand")
                .inputFluids(LightOilWithSand, 3)
                .inputFluids(Air, 8)
                .duration(14)
                .EUt(-V[ULV])
                .save();
        SEMI_FLUID_GENERATOR_FUELS.recipeBuilder("oil_light_sand")
                .inputFluids(LightOilWithSand, 3)
                .inputFluids(Air, 8)
                .duration(14)
                .EUt(-V[ULV])
                .save();
        SEMI_FLUID_GENERATOR_FUELS.recipeBuilder("oil_lig2ht_sand")
                .inputFluids(ShaleOil, 3)
                .inputFluids(Air, 14)
                .duration(24)
                .EUt(-V[ULV])
                .save();

        SEMI_FLUID_GENERATOR_FUELS.recipeBuilder("oil_lig1ht4_sand")
                .inputFluids(RetortedShaleOil, 3)
                .inputFluids(Air, 14)
                .duration(25)
                .EUt(-V[ULV])
                .save();
        SEMI_FLUID_GENERATOR_FUELS.recipeBuilder("oil_lig3ht4_sand")
                .inputFluids(TightOilCrudeOil, 3)
                .inputFluids(Air, 14)
                .duration(18)
                .EUt(-V[ULV])
                .save();
        SEMI_FLUID_GENERATOR_FUELS.recipeBuilder("oil_light24_sand")
                .inputFluids(ProcessedTightOilCrudeOil, 3)
                .inputFluids(Air, 14)
                .duration(20)
                .EUt(-V[ULV])
                .save();
        GAS_TURBINE_FUELS.recipeBuilder("oil_l3ght_sa4nd")
                .inputFluids(ShaleGas, 3)
                .inputFluids(Air, 6)
                .duration(8)
                .EUt(-V[ULV])
                .save();
    }

    // Compound chances retain the overclock bonus of each stage before multiplication.
    private static int oneStepChance(int chance, int boost, int recipeTier, int chanceTier) {
        int overclocks = Math.max(0, chanceTier - recipeTier - (recipeTier == ULV ? 1 : 0));
        return switch (chance) {
            case 62 -> combinedChance(overclocks, 1500, 500, 7500, 700, 550, 55);
            case 93 -> combinedChance(overclocks, 1500, 500, 7500, 700, 825, 80);
            case 125 -> combinedChance(overclocks, 1500, 500, 7500, 700, 1111, 0);
            case 188 -> combinedChance(overclocks, 1500, 500, 1250, 125, 10000, 0);
            case 206 -> combinedChance(overclocks, 5000, 100, 7500, 700, 550, 55);
            case 250 -> combinedChance(overclocks, 1500, 500, 7500, 700, 2222, 0);
            case 281 -> combinedChance(overclocks, 1500, 500, 7500, 700, 2500, 0);
            case 300 -> combinedChance(overclocks, 1500, 500, 2000, 100, 10000, 0);
            case 309 -> combinedChance(overclocks, 5000, 100, 7500, 700, 825, 80);
            case 375 -> combinedChance(overclocks, 1500, 500, 2500, 0, 10000, 0);
            case 417 -> combinedChance(overclocks, 5000, 100, 7500, 700, 1111, 0);
            case 833 -> combinedChance(overclocks, 5000, 100, 7500, 700, 2222, 0);
            case 938 -> combinedChance(overclocks, 5000, 100, 7500, 700, 2500, 0);
            case 1125 -> combinedChance(overclocks, 1500, 500, 7500, 700, 10000, 0);
            case 3750 -> combinedChance(overclocks, 5000, 100, 7500, 700, 10000, 0);
            default -> ChanceBoostFunction.OVERCLOCK.getBoostedChance(chance, boost, recipeTier, chanceTier);
        };
    }

    private static int combinedChance(int overclocks, int firstChance, int firstBoost, int secondChance, int secondBoost, int thirdChance, int thirdBoost) {
        long first = Math.min(MAX_CHANCE, firstChance + (long) firstBoost * overclocks);
        long second = Math.min(MAX_CHANCE, secondChance + (long) secondBoost * overclocks);
        long third = Math.min(MAX_CHANCE, thirdChance + (long) thirdBoost * overclocks);
        long scale = (long) MAX_CHANCE * MAX_CHANCE;
        return (int) ((first * second * third + scale / 2) / scale);
    }

    private static void registerOneStepPetrochemicalRecipes() {
        registerOneStepOilSandRecipe("light_oil_with_sand", LightOilWithSand, OilLight, 3200);
        registerOneStepOilSandRecipe("heavy_oil_with_sand", HeavyOilWithSand, OilHeavy, 200);

        // 按十批蒸馏及所需热解的总耗电量折算 IV 耗时，不足一 tick 向上取整。
        PETROCHEMICAL_PLANT_RECIPES.builder("shale_oil")
                .inputFluids(ShaleOil, 80000)
                .outputFluids(ResidualOilMixture, 5000)
                .outputFluids(RegistriesUtils.getFluidStack("ad_astra:oil", 68000))
                .outputFluids(ShaleGas, 7000)
                .EUt(7680L)
                .duration(1250)
                .save();
        PETROCHEMICAL_PLANT_RECIPES.builder("tight_oil_crude_oil")
                .inputFluids(TightOilCrudeOil, 140000)
                .outputFluids(ResidualOilMixture, 8000)
                .outputFluids(RawOil, 107000)
                .outputFluids(OilLight, 7500)
                .outputFluids(Steam, 7500)
                .outputFluids(NaturalGas, 10000)
                .EUt(7680L)
                .duration(2032)
                .save();

        PETROCHEMICAL_PLANT_RECIPES.builder("aromatic_hydrocarbon_mixture")
                .inputFluids(AromaticHydrocarbonMixture, 1000)
                .outputFluids(Naphthalene, 140)
                .outputFluids(Dimethylbenzene, 12)
                .outputFluids(Styrene, 12)
                .outputFluids(Toluene, 120)
                .outputFluids(Benzene, 500)
                .outputFluids(Ethylbenzene, 100)
                .outputFluids(Cumene, 10)
                .EUt(7680L)
                .duration(200)
                .save();
    }

    private static void registerOneStepOilSandRecipe(String id, Material sandyOil, Material separatedOil, int duration) {
        // Carry the probability of each processing path; omit asphalt oil slag and uncommon residues.
        PETROCHEMICAL_PLANT_RECIPES.builder(id)
                .inputFluids(sandyOil, 80000)
                .chancedOutput(Items.SAND, 80, Chance.of(3090).risePerOverclock(100))
                .chancedOutput(TagPrefix.dust, Barite, 60, Chance.of(400).risePerOverclock(50))
                .chancedOutput(TagPrefix.dust, Clay, 60, Chance.of(5000).risePerOverclock(100))
                .chancedOutput(TagPrefix.dust, Calcite, 60, Chance.of(3750))
                .chancedOutput(TagPrefix.dust, RockSalt, 60, Chance.of(3750))
                .chancedOutput(TagPrefix.dust, Apatite, 60, Chance.of(3750))
                .chancedOutput(TagPrefix.dust, Pyrolusite, 60, Chance.of(3750))
                .chancedOutput(TagPrefix.dust, Goethite, 60, Chance.of(3750))
                .chancedOutput(TagPrefix.dust, Lepidolite, 60, Chance.of(3750))
                .chancedOutput(TagPrefix.dust, GreenSapphire, 60, Chance.of(3750))
                .chancedOutput(TagPrefix.dust, Hematite, 60, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Bauxite, 60, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Pyrolusite, 60, Chance.of(833))
                .chancedOutput(TagPrefix.dust, Barite, 60, Chance.of(417))
                .chancedOutput(TagPrefix.dust, Chromite, 60, Chance.of(309))
                .chancedOutput(TagPrefix.dust, Ilmenite, 60, Chance.of(206))
                .chancedOutput(TagPrefix.dust, Graphite, 60, Chance.of(3750))
                .chancedOutput(TagPrefix.dust, Calcium, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Zinc, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Copper, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Gallium, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Beryllium, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Tin, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Sodium, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Potassium, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Magnesium, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Titanium, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Vanadium, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Manganese, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Iron, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Nickel, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Cobalt, 3, Chance.of(938))
                .chancedOutput(TagPrefix.dust, Cassiterite, 60, Chance.of(3750))
                .outputFluids(separatedOil, 60000)
                .EUt(7680L)
                .duration(duration)
                .chanceFunction(ExpertFluidProcessing::oneStepChance)
                .save();
    }

    private static void registerOneStepGasAndAcidRecipes() {
        // Use the integer batch count nearest 1 kB at 10x throughput.
        // Silica gel and nanites remain per-operation costs.
        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("easy_to_escape_mixed_gas")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(EasyToEscapeMixedGas, 1000000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dustSmall, Clay, 5000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Calcite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, RockSalt, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Apatite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Pyrolusite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Goethite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dustTiny, Diatomite, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, GnomeCrystal, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, SylphCrystal, 1000, Chance.of(1500).risePerOverclock(500))
                .outputFluids(Helium, 649350)
                .chancedOutput(Helium.getFluid(349650), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Helium.getFluid(249750), Chance.of(3000).risePerOverclock(500))
                .outputFluids(Helium3, 650)
                .chancedOutput(Helium3.getFluid(350), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Helium3.getFluid(250), Chance.of(3000).risePerOverclock(500))
                .EUt(7680L)
                .duration(1000)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .chanceFunction(ExpertFluidProcessing::oneStepChance)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("easy_to_escape_mixed_isotope_gas")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(EasyToEscapeMixedIsotopeGas, 1000000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dustSmall, Clay, 5000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Calcite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, RockSalt, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Apatite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Pyrolusite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Goethite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dustTiny, Diatomite, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, GnomeCrystal, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, SylphCrystal, 1000, Chance.of(1500).risePerOverclock(500))
                .outputFluids(Helium, 406250)
                .chancedOutput(Helium.getFluid(218750), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Helium.getFluid(156250), Chance.of(3000).risePerOverclock(500))
                .outputFluids(Helium3, 243750)
                .chancedOutput(Helium3.getFluid(131250), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Helium3.getFluid(93750), Chance.of(3000).risePerOverclock(500))
                .EUt(7680L)
                .duration(1000)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .chanceFunction(ExpertFluidProcessing::oneStepChance)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("mixed_neon")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(MixedNeon, 1008000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dustSmall, Clay, 1260, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, Diatomite, 1260, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, GnomeCrystal, 1260, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, SylphCrystal, 1260, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Iron, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Nickel, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Cobalt, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Sodium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Potassium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Magnesium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Titanium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Vanadium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Manganese, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Dysprosium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Ilmenite, 1008, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Monazite, 1008, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, GarnetRed, 1008, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Lepidolite, 1008, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, BasalticMineralSand, 1008, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, ZirconiumOxide, 1008, Chance.of(300))
                .outputFluids(Neon, 655200)
                .chancedOutput(Neon.getFluid(352800), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Neon.getFluid(252000), Chance.of(3000).risePerOverclock(500))
                .EUt(7680L)
                .duration(1008)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .chanceFunction(ExpertFluidProcessing::oneStepChance)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("mixed_krypton")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(MixedKrypton, 1000000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dustSmall, Clay, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, Diatomite, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, GnomeCrystal, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, SylphCrystal, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Quartzite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Spessartine, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Pollucite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Opal, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Borax, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Ilmenite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Monazite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, GarnetRed, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Lepidolite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, BasalticMineralSand, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, ZirconiumOxide, 1000, Chance.of(300))
                .outputFluids(Krypton, 650000)
                .chancedOutput(Krypton.getFluid(350000), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Krypton.getFluid(250000), Chance.of(3000).risePerOverclock(500))
                .EUt(7680L)
                .duration(1000)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .chanceFunction(ExpertFluidProcessing::oneStepChance)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("mixed_xenon")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(MixedXenon, 1000000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dustSmall, Clay, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, Diatomite, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, GnomeCrystal, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, SylphCrystal, 1000, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Quartzite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Spessartine, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Pollucite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Opal, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Borax, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Lepidolite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, GreenSapphire, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Hematite, 1000, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Bauxite, 1000, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Pyrolusite, 1000, Chance.of(250))
                .chancedOutput(TagPrefix.dust, Barite, 1000, Chance.of(125))
                .chancedOutput(TagPrefix.dust, Chromite, 1000, Chance.of(93))
                .chancedOutput(TagPrefix.dust, Ilmenite, 1000, Chance.of(62))
                .chancedOutput(TagPrefix.dust, Graphite, 1000, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Calcium, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Zinc, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Copper, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Gallium, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Beryllium, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Tin, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Sodium, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Potassium, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Magnesium, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Titanium, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Vanadium, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Manganese, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Iron, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Nickel, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Cobalt, 50, Chance.of(281))
                .chancedOutput(TagPrefix.dust, Cassiterite, 1000, Chance.of(1125))
                .outputFluids(Xenon, 650000)
                .chancedOutput(Xenon.getFluid(350000), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Xenon.getFluid(250000), Chance.of(3000).risePerOverclock(500))
                .EUt(7680L)
                .duration(1000)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .chanceFunction(ExpertFluidProcessing::oneStepChance)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("high_radiation_gas")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(HighRadiationGas, 1005000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dust, Iron58Source, 67, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Technetium, 67, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Chromium54Source, 268, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Lead, 335, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, BlueTopaz, 67, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Zinc70Source, 67, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Quicklime, 1005, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Calcite, 1005, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Pyrite, 1005, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Magnesite, 1005, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Gypsum, 1005, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Clay, 1005, Chance.of(1125))
                .outputFluids(Radon, 653250)
                .chancedOutput(Radon.getFluid(351750), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Radon.getFluid(251250), Chance.of(3000).risePerOverclock(500))
                .chancedOutput(Radon.getFluid(67000), Chance.of(1500).risePerOverclock(500))
                .chancedOutput(Titanium50Tetrafluoride.getFluid(67000), Chance.of(1500).risePerOverclock(500))
                .EUt(7680L)
                .duration(1005)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .chanceFunction(ExpertFluidProcessing::oneStepChance)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("bleaching_gas")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(BleachingGas, 1002000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dust, CalciumChloride, 167, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, FullersEarth, 167, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, CalciumCarbonate, 167, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, MagnesiumChloride, 167, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Quicklime, 1002, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Calcite, 1002, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Pyrite, 1002, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Magnesite, 1002, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Gypsum, 1002, Chance.of(1125))
                .chancedOutput(TagPrefix.dust, Clay, 1002, Chance.of(1125))
                .outputFluids(Chlorine, 651300)
                .chancedOutput(Chlorine.getFluid(350700), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Chlorine.getFluid(250500), Chance.of(3000).risePerOverclock(500))
                .chancedOutput(Chlorine.getFluid(167000), Chance.of(1500).risePerOverclock(500))
                .EUt(7680L)
                .duration(1002)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .chanceFunction(ExpertFluidProcessing::oneStepChance)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("heavy_flash_explosion_gas")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(HeavyFlashExplosionGas, 1008000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dust, Iron, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Nickel, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Cobalt, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dustSmall, Clay, 252, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, Diatomite, 252, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, GnomeCrystal, 252, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dustTiny, SylphCrystal, 252, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Sodium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Potassium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Magnesium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Titanium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Vanadium, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Manganese, 42, Chance.of(375))
                .chancedOutput(TagPrefix.dust, Dysprosium, 42, Chance.of(375))
                .outputFluids(TritiumHydride, 36400)
                .chancedOutput(TritiumHydride.getFluid(19600), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(TritiumHydride.getFluid(14000), Chance.of(3000).risePerOverclock(500))
                .outputFluids(HydrogenDeuterium, 436800)
                .chancedOutput(HydrogenDeuterium.getFluid(235200), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(HydrogenDeuterium.getFluid(168000), Chance.of(3000).risePerOverclock(500))
                .outputFluids(RegistriesUtils.getFluidStack("ad_astra:hydrogen", 145600))
                .chancedOutput(RegistriesUtils.getFluidStack("ad_astra:hydrogen", 78400), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(RegistriesUtils.getFluidStack("ad_astra:hydrogen", 56000), Chance.of(3000).risePerOverclock(500))
                .outputFluids(Deuterium, 36400)
                .chancedOutput(Deuterium.getFluid(19600), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Deuterium.getFluid(14000), Chance.of(3000).risePerOverclock(500))
                .EUt(7680L)
                .duration(1008)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .chanceFunction(ExpertFluidProcessing::oneStepChance)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("mixed_fluorine")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(MixedFluorine, 986000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dust, AluminiumTrifluoride, 408, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, NaquadahContainRareEarthFluoride, 34, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, TitaniumTrifluoride, 136, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Fluorite, 374, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, TriniumTetrafluoride, 34, Chance.of(188))
                .outputFluids(Fluorine, 640900)
                .chancedOutput(Fluorine.getFluid(345100), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(Fluorine.getFluid(246500), Chance.of(3000).risePerOverclock(500))
                .EUt(7680L)
                .duration(986)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .chanceFunction(ExpertFluidProcessing::oneStepChance)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("impure_sulfuric_acid")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(ImpureSulfuricAcid, 999000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dust, Uvarovite, 111, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, TricalciumPhosphate, 111, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Borax, 111, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Gypsum, 555, Chance.of(1500).risePerOverclock(500))
                .outputFluids(SulfuricAcid, 649350)
                .chancedOutput(SulfuricAcid.getFluid(349650), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(SulfuricAcid.getFluid(249750), Chance.of(3000).risePerOverclock(500))
                .chancedOutput(DilutedSulfuricAcid.getFluid(111000), Chance.of(1500).risePerOverclock(500))
                .EUt(7680L)
                .duration(999)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("impure_nitric_acid")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(ImpureNitricAcid, 1002000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dust, ChromiumTrioxide, 167, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Alumina, 167, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, PhosphorusPentoxide, 167, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, SiliconDioxide, 167, Chance.of(1500).risePerOverclock(500))
                .outputFluids(NitricAcid, 651300)
                .chancedOutput(NitricAcid.getFluid(350700), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(NitricAcid.getFluid(250500), Chance.of(3000).risePerOverclock(500))
                .chancedOutput(NitricAcid.getFluid(167000), Chance.of(1500).risePerOverclock(500))
                .chancedOutput(Iron3Chloride.getFluid(167000), Chance.of(1500).risePerOverclock(500))
                .EUt(7680L)
                .duration(1002)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .save();

        NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.builder("mixed_hydrochloric_acid")
                .inputItems(GTOTagPrefix.NANITES, Iron)
                .inputItems(TagPrefix.dust, GTOMaterials.SilicaGel)
                .inputFluids(MixedHydrochloricAcid, 1002000)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, Iron)
                .chancedOutput(TagPrefix.dust, ChromiumTrioxide, 167, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, Alumina, 167, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, PhosphorusPentoxide, 167, Chance.of(1500).risePerOverclock(500))
                .chancedOutput(TagPrefix.dust, SiliconDioxide, 167, Chance.of(1500).risePerOverclock(500))
                .outputFluids(HydrochloricAcid, 651300)
                .chancedOutput(HydrochloricAcid.getFluid(350700), Chance.of(5000).risePerOverclock(500))
                .chancedOutput(HydrochloricAcid.getFluid(250500), Chance.of(3000).risePerOverclock(500))
                .chancedOutput(NitricAcid.getFluid(167000), Chance.of(1500).risePerOverclock(500))
                .chancedOutput(Iron3Chloride.getFluid(167000), Chance.of(1500).risePerOverclock(500))
                .EUt(7680L)
                .duration(1002)
                .blastFurnaceTemp(7777)
                .addData(GTORecipeDataKeys.MODULE, 1)
                .save();
    }
}

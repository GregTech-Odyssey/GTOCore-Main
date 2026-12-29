package com.gtocore.data.recipe.misc;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMachines;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.common.data.GTORecipeDataKeys;
import com.gtocore.data.techtree.SpaceNodes;

import com.gtolib.api.recipe.OuterSpaceCondition;

import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;

import net.minecraft.world.level.block.Blocks;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static com.gtocore.common.data.GTORecipeTypes.*;

public class InterstellarEngineering {

    public static void init() {
        ASSEMBLER_RECIPES.builder("sample_tube")
                .inputItems(plate, Polyethylene, 2)
                .inputItems(springSmall, Copper)
                .inputItems(plate, TreatedWood)
                .outputItems(GTOItems.SAMPLE_TUBE)
                .inputFluids(BorosilicateGlass, 288)
                .EUt(30L)
                .duration(200)
                .save();
        ASSEMBLER_RECIPES.builder("humus_soil_accelerator")
                .researchNode(SpaceNodes.HumusSoilAccelerator, true)
                .inputItems(GTMachines.HULL[LV])
                .inputItems(Blocks.COMPOSTER)
                .inputItems(GTItems.ELECTRIC_MOTOR_LV, 2)
                .inputItems(CustomTags.LV_CIRCUITS, 2)
                .inputItems(cableGtSingle, Tin, 2)
                .outputItems(GTOMachines.HUMUS_SOIL_ACCELERATOR)
                .duration(200).EUt(VA[LV]).save();

        lunarProcessing();
        martianProcessing();
        earthOrbitExperiments();
        orbitalMaterialsResearch();
        ioWasteRecovery();
        orbitalCrystalGrowth();
        glacioResearch();
        elevatorResearch();
    }

    private static void lunarProcessing() {
        CRACKING_RECIPES.builder("lunar_bauxite_cracking")
                .researchNode(SpaceNodes.LunarBauxite, true)
                .circuitMeta(25)
                .inputFluids(BauxiteSlurry, 16000)
                .inputFluids(Steam, 1000)
                .outputFluids(CrackedBauxiteSlurry, 16000)
                .duration(250).EUt(VA[HV]).save();

        MIXER_RECIPES.builder("lunar_borosilicate_dust")
                .researchNode(SpaceNodes.LunarGlass, true)
                .circuitMeta(25)
                .inputItems(dust, Boron)
                .inputItems(dust, Glass, 7)
                .outputItems(dust, BorosilicateGlass, 8)
                .duration(100).EUt(VA[ULV]).save();

        REACTION_FURNACE_RECIPES.builder("lunar_ilmenite_reduction")
                .researchNode(SpaceNodes.LunarRutile, true)
                .inputItems(dust, Ilmenite, 5)
                .inputItems(dust, Coke)
                .outputItems(ingot, WroughtIron)
                .outputItems(dust, Rutile, 3)
                .outputFluids(CarbonDioxide, 1000)
                .blastFurnaceTemp(1700)
                .duration(1000).EUt(VA[HV]).save();
    }

    private static void martianProcessing() {
        LARGE_CHEMICAL_RECIPES.builder("martian_tetrafluoroethylene")
                .researchNode(SpaceNodes.MartianFluorochemistry, true)
                .circuitMeta(25)
                .inputFluids(HydrofluoricAcid, 4000)
                .inputFluids(Methane, 2000)
                .inputFluids(Chlorine, 12000)
                .outputFluids(Tetrafluoroethylene, 1000)
                .outputFluids(HydrochloricAcid, 12000)
                .duration(720).EUt(VA[EV]).save();

        VACUUM_RECIPES.builder("martian_liquid_nitrogen")
                .researchNode(SpaceNodes.MartianCryogenics, true)
                .inputFluids(Nitrogen, 1000)
                .outputFluids(GTOMaterials.LiquidNitrogen, 1000)
                .duration(200).EUt(VA[EV]).save();

        VACUUM_RECIPES.builder("martian_liquid_oxygen")
                .researchNode(SpaceNodes.MartianCryogenics, true)
                .inputFluids(Oxygen, 1000)
                .outputFluids(Oxygen.getFluid(FluidStorageKeys.LIQUID, 1000))
                .duration(160).EUt(VA[EV]).save();
    }

    private static void earthOrbitExperiments() {
        ASSEMBLER_RECIPES.builder("orbital_experimental_platform")
                .inputItems(GTMachines.HULL[EV])
                .inputItems(GTItems.ELECTRIC_PUMP_EV)
                .inputItems(GTItems.SENSOR_EV)
                .inputItems(CustomTags.EV_CIRCUITS, 2)
                .inputItems(plate, Polytetrafluoroethylene, 2)
                .inputFluids(SolderingAlloy, 144)
                .outputItems(GTOMachines.ORBITAL_EXPERIMENTAL_PLATFORM)
                .duration(200).EUt(VA[EV]).save();

        POLYMERIZATION_REACTOR_RECIPES.builder("orbital_ptfe")
                .researchNode(SpaceNodes.OrbitalPTFE, true)
                .circuitMeta(25)
                .inputFluids(Oxygen, 1000)
                .inputFluids(Tetrafluoroethylene, L)
                .outputFluids(Polytetrafluoroethylene, 216)
                .duration(80).EUt(VA[LV]).save();

        CHEMICAL_RECIPES.builder("orbital_trichlorosilane")
                .researchNode(SpaceNodes.OrbitalTrichlorosilane, true)
                .inputItems(dust, GTOMaterials.PickledElectronicGradeSilicon)
                .circuitMeta(25)
                .inputFluids(HydrochloricAcid, 3000)
                .outputFluids(GTOMaterials.PureTrichlorosilane, 1000)
                .outputFluids(Hydrogen, 1000)
                .duration(150).EUt(VA[HV]).save();
    }

    private static void orbitalMaterialsResearch() {
        CENTRIFUGE_RECIPES.builder("orbital_yttrium_sample")
                .addCondition(OuterSpaceCondition.INSTANCE)
                .notConsumable(GTItems.ITEM_MAGNET_HV.asItem())
                .inputItems(GTOItems.SAMPLE_TUBE)
                .inputFluids(GTOMaterials.TbHoOxidesSolution, 250)
                .outputItems(GTOItems.ORBITAL_YTTRIUM_SAMPLE)
                .duration(400).EUt(VA[EV]).save();

        CHEMICAL_RECIPES.builder("orbital_yttrium_oxide")
                .researchNode(SpaceNodes.OrbitalYttrium, true)
                .circuitMeta(25)
                .inputFluids(GTOMaterials.TbHoOxidesSolution, 4000)
                .inputFluids(GTOMaterials.OxalicAcid, 1000)
                .outputItems(dust, GTOMaterials.YttriumOxide, 5)
                .duration(320).EUt(VA[EV]).save();

        CANNER_RECIPES.builder("orbital_hot_ybco_sample")
                .addCondition(OuterSpaceCondition.INSTANCE)
                .inputItems(GTOItems.SAMPLE_TUBE)
                .inputItems(ingotHot, YttriumBariumCuprate)
                .inputFluids(Oxygen, 250)
                .outputItems(GTOItems.ORBITAL_HOT_YBCO_SAMPLE)
                .duration(200).EUt(VA[EV]).save();

        VACUUM_RECIPES.builder("orbital_ybco_sample")
                .inputItems(GTOItems.ORBITAL_HOT_YBCO_SAMPLE)
                .inputFluids(GTOMaterials.LiquidNitrogen, 1000)
                .outputItems(GTOItems.ORBITAL_YBCO_SAMPLE)
                .outputFluids(Nitrogen, 1000)
                .duration(200).EUt(VA[EV]).save();

        ARC_FURNACE_RECIPES.builder("orbital_ybco_sintering")
                .researchNode(SpaceNodes.OrbitalYBCO, true)
                .inputItems(dust, GTOMaterials.WellMixedYbcOxides, 12)
                .inputFluids(Oxygen.getFluid(FluidStorageKeys.LIQUID, 1000))
                .outputItems(ingotHot, YttriumBariumCuprate, 13)
                .duration(1290).EUt(VA[EV]).save();
    }

    private static void ioWasteRecovery() {
        CANNER_RECIPES.builder("io_waste_sample")
                .inputItems(GTOItems.IO_ROCK_SAMPLE)
                .inputItems(GTOItems.NUCLEAR_WASTE)
                .outputItems(GTOItems.IO_WASTE_SAMPLE)
                .duration(200).EUt(VA[IV]).save();

        COMPRESSOR_RECIPES.builder("compacted_nuclear_waste")
                .researchNode(SpaceNodes.IoWasteRecovery, true)
                .inputItems(GTOItems.NUCLEAR_WASTE, 9)
                .outputItems(GTOItems.COMPACTED_NUCLEAR_WASTE)
                .duration(100).EUt(VA[EV]).save();

        CENTRIFUGE_RECIPES.builder("io_waste_recovery")
                .researchNode(SpaceNodes.IoWasteRecovery, true)
                .inputItems(GTOItems.COMPACTED_NUCLEAR_WASTE)
                .outputItems(dust, Plutonium239)
                .outputItems(dust, Polonium)
                .outputItems(dust, Uranium238)
                .outputItems(dust, Thorium)
                .outputItems(dust, Protactinium)
                .outputItems(dust, Neptunium)
                .duration(800).EUt(2048).save();
    }

    private static void orbitalCrystalGrowth() {
        ASSEMBLER_RECIPES.builder("orbital_crystal_chamber")
                .inputItems(GTMachines.HULL[IV])
                .inputItems(GTItems.ELECTRIC_MOTOR_IV, 2)
                .inputItems(GTItems.SENSOR_IV)
                .inputItems(GTItems.ELECTRIC_PUMP_IV)
                .inputItems(ingot, BorosilicateGlass, 4)
                .inputFluids(SolderingAlloy, 288)
                .outputItems(GTOMachines.ORBITAL_CRYSTAL_CHAMBER)
                .duration(600).EUt(VA[IV]).save();

        AUTOCLAVE_RECIPES.builder("orbital_crystal_sample")
                .addCondition(OuterSpaceCondition.INSTANCE)
                .inputItems(GTOItems.SAMPLE_TUBE)
                .inputItems(GTItems.RAW_CRYSTAL_CHIP_PART)
                .inputFluids(GTOMaterials.FlocculentWater, 1000)
                .outputItems(GTOItems.SEALED_CRYSTAL_SEED)
                .duration(400).EUt(VA[IV]).save();

        AUTOCLAVE_RECIPES.builder("orbital_crystal_growth")
                .researchNode(SpaceNodes.OrbitalCrystalGrowth, true)
                .inputItems(GTItems.RAW_CRYSTAL_CHIP_PART)
                .inputItems(nugget, Europium)
                .inputFluids(GTOMaterials.FlocculentWater, 1000)
                .outputItems(GTItems.RAW_CRYSTAL_CHIP)
                .cleanroom(1)
                .duration(6000).EUt(VA[HV]).save();
    }

    private static void glacioResearch() {
        CANNER_RECIPES.builder("glacio_coolant_sample")
                .inputItems(GTOItems.GLACIO_SNOW_SAMPLE)
                .inputFluids(PCBCoolant, 250)
                .outputItems(GTOItems.GLACIO_COOLANT_SAMPLE)
                .duration(200).EUt(VA[LuV]).save();

        CHEMICAL_RECIPES.builder("glacio_pcb_coolant")
                .researchNode(SpaceNodes.GlacioCoolant, true)
                .inputItems(dust, Lazurite, 2)
                .inputFluids(DistilledWater, 1000)
                .inputFluids(PolychlorinatedBiphenyl, 3000)
                .outputFluids(PCBCoolant, 4000)
                .duration(300).EUt(VA[EV]).save();

        LASER_ENGRAVER_RECIPES.builder("glacio_fiber_sample")
                .inputItems(GTOItems.GLACIO_ROCK_SAMPLE)
                .inputItems(GTOItems.SIMPLE_FIBER_OPTIC_ROUGH)
                .outputItems(GTOItems.GLACIO_FIBER_SAMPLE)
                .duration(300).EUt(VA[LuV]).save();

        PRECISION_ASSEMBLER_RECIPES.builder("glacio_optical_pipe")
                .researchNode(SpaceNodes.GlacioFiber, true)
                .inputItems(GTOItems.SIMPLE_FIBER_OPTIC_ROUGH, 8)
                .inputItems(foil, Polyethylene, 32)
                .inputItems(foil, Graphene, 8)
                .inputItems(GTItems.DUCT_TAPE)
                .inputFluids(GTOMaterials.EthylAcrylate, L)
                .inputFluids(Polytetrafluoroethylene, 8 * L)
                .outputItems(GTBlocks.OPTICAL_PIPES[0])
                .cleanroom(1)
                .duration(100).EUt(VA[IV]).save();
    }

    private static void elevatorResearch() {
        CANNER_RECIPES.builder("jupiter_air_sample")
                .inputItems(GTOItems.SAMPLE_TUBE)
                .notConsumable(GTOItems.SPACE_DRONE_MK1.asItem())
                .inputFluids(GTOMaterials.JupiterAir, FluidStorageKeys.GAS, 1000)
                .outputItems(GTOItems.JUPITER_AIR_SAMPLE)
                .duration(200).EUt(VA[ZPM]).save();

        CANNER_RECIPES.builder("barnard_sealed_sample")
                .inputItems(GTOItems.SAMPLE_TUBE)
                .inputItems(GTOItems.STERILIZED_PETRI_DISH)
                .inputFluids(GTOMaterials.UnknowWater, 250)
                .outputItems(GTOItems.BARNARD_SEALED_SAMPLE)
                .cleanroom(2)
                .duration(200).EUt(VA[ZPM]).save();

        NEUTRON_IRRADIATION_RECIPES.builder("barnard_irradiated_sample")
                .inputItems(GTOItems.BARNARD_SEALED_SAMPLE)
                .outputItems(GTOItems.BARNARD_IRRADIATED_SAMPLE)
                .addData(GTORecipeDataKeys.NEUTRON_FLUX, 16f)
                .duration(1200).save();

        PRECISION_ASSEMBLER_RECIPES.builder("barnard_wired_petri_dish")
                .researchNode(SpaceNodes.BarnardSealing, true)
                .inputItems(GTItems.PETRI_DISH)
                .inputItems(wireFine, Titanium)
                .inputFluids(GTOMaterials.AbsoluteEthanol, 100)
                .inputFluids(Polyethylene, 9 * L)
                .outputItems(GTOItems.ELECTRICALY_WIRED_PETRI_DISH)
                .cleanroom(2)
                .duration(100).EUt(VA[IV]).save();
    }
}

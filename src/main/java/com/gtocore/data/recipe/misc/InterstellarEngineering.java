package com.gtocore.data.recipe.misc;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMachines;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.data.techtree.SpaceNodes;

import com.gtolib.api.data.Dimension;

import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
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
        CHEMICAL_RECIPES.builder("orbital_ptfe_sample")
                .dimension(Dimension.OVERWORLD.getOrbit())
                .inputItems(GTOItems.SAMPLE_TUBE)
                .inputItems(plate, Polytetrafluoroethylene)
                .inputFluids(AquaRegia, 1000)
                .outputItems(GTOItems.ORBITAL_PTFE_SAMPLE)
                .duration(400).EUt(VA[EV]).save();

        CHEMICAL_RECIPES.builder("orbital_trichlorosilane_sample")
                .dimension(Dimension.OVERWORLD.getOrbit())
                .inputItems(GTOItems.SAMPLE_TUBE)
                .inputItems(dust, GTOMaterials.PickledElectronicGradeSilicon)
                .inputFluids(HydrochloricAcid, 1000)
                .outputItems(GTOItems.ORBITAL_TRICHLOROSILANE_SAMPLE)
                .duration(400).EUt(VA[EV]).save();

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
                .dimension(Dimension.OVERWORLD.getOrbit())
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
                .dimension(Dimension.OVERWORLD.getOrbit())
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
}

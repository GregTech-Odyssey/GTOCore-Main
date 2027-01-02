package com.gtocore.common.data;

import com.gtocore.api.lang.GTOTips;
import com.gtocore.api.machine.part.GTOPartAbility;
import com.gtocore.client.renderer.machine.*;
import com.gtocore.common.blockentity.TesseractBlockEntity;
import com.gtocore.common.cover.HeatInterfaceCover;
import com.gtocore.common.data.machines.*;
import com.gtocore.common.data.translation.GTOMachineStories;
import com.gtocore.common.data.translation.GTOMachineTooltips;
import com.gtocore.common.data.translation.GTOMachineTooltipsA;
import com.gtocore.common.machine.dev.CreativeHeatProviderMachine;
import com.gtocore.common.machine.dev.TestReportOutput;
import com.gtocore.common.machine.electric.DataExportMachine;
import com.gtocore.common.machine.electric.ElectricHeaterMachine;
import com.gtocore.common.machine.electric.VacuumPumpMachine;
import com.gtocore.common.machine.electric.beam.*;
import com.gtocore.common.machine.generator.LightningRodMachine;
import com.gtocore.common.machine.generator.WindMillTurbineMachine;
import com.gtocore.common.machine.multiblock.electric.miner.SingleDigitalMiner;
import com.gtocore.common.machine.multiblock.part.*;
import com.gtocore.common.machine.multiblock.part.maintenance.*;
import com.gtocore.common.machine.multiblock.part.voiding.*;
import com.gtocore.common.machine.noenergy.*;
import com.gtocore.common.machine.noenergy.PlatformDeployment.PlatformDeploymentMachine;
import com.gtocore.common.machine.noenergy.game.game2048.Game2048Machine;
import com.gtocore.common.machine.noenergy.game.game24.Game24Machine;
import com.gtocore.common.machine.noenergy.game.justGet10.JustGet10Machine;
import com.gtocore.common.machine.noenergy.game.klotski.KlotskiMachine;
import com.gtocore.common.machine.noenergy.game.minesweeper.MinesweeperCoreMachine;
import com.gtocore.common.machine.noenergy.game.numberPuzzle.NumberPuzzleMachine;
import com.gtocore.common.machine.noenergy.game.slidey.SlideyMachine;
import com.gtocore.common.machine.noenergy.game.slotMachine.SlotMachine;
import com.gtocore.common.machine.noenergy.game.slotMachine.SlotMachineRules;
import com.gtocore.common.machine.noenergy.game.sokoban.SokobanMachine;
import com.gtocore.common.machine.noenergy.game.sudoku.SudokuMachine;
import com.gtocore.common.machine.noenergy.game.tetris.TetrisMachine;
import com.gtocore.common.machine.noenergy.heat.*;
import com.gtocore.common.machine.noenergy.tradingstation.TradingStationMachine;
import com.gtocore.common.machine.steam.SteamVacuumPumpMachine;
import com.gtocore.common.machine.tesseract.AdvancedTesseractMachine;
import com.gtocore.common.machine.tesseract.TesseractMachine;
import com.gtocore.config.GTORules;
import com.gtocore.data.tag.Tags;
import com.gtocore.integration.ae.wireless.MeWirelessConnectMachine;

import com.gtolib.GTOCore;
import com.gtolib.api.GTOValues;
import com.gtolib.api.data.storage.SuperStorageRegistration;
import com.gtolib.api.lang.GTOAttributes;
import com.gtolib.api.machine.SimpleNoEnergyMachine;
import com.gtolib.api.machine.feature.multiblock.IParallelMachine;
import com.gtolib.api.machine.impl.CraftingStationMachine;
import com.gtolib.api.machine.impl.HumusSoilAcceleratorMachine;
import com.gtolib.api.machine.impl.WorldAcceleratorMachine;
import com.gtolib.api.machine.impl.crystal.CrystalChamberRenderer;
import com.gtolib.api.machine.impl.crystal.CrystalChamberStructure;
import com.gtolib.api.machine.impl.crystal.OrbitalCrystalChamber;
import com.gtolib.api.machine.impl.orbital.OrbitalExperimentalPlatform;
import com.gtolib.api.machine.impl.part.*;
import com.gtolib.api.machine.part.ItemPartMachine;
import com.gtolib.api.machine.storage.TravelAnchorRenderer;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.feature.ICleanroomProvider;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.steam.SimpleSteamMachine;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.api.tooltip.StatKind;
import com.gregtechceu.gtceu.api.tooltip.TipRole;
import com.gregtechceu.gtceu.api.tooltip.Tips;
import com.gregtechceu.gtceu.client.renderer.machine.*;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;
import com.gregtechceu.gtceu.common.item.TurbineRotorBehaviour;
import com.gregtechceu.gtceu.common.machine.multiblock.part.DualHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.hepdd.gtmthings.GTMThings;
import it.unimi.dsi.fastutil.Pair;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.machine.multiblock.PartAbility.PARALLEL_HATCH;
import static com.gregtechceu.gtceu.api.recipe.handler.IO.IN;
import static com.gtocore.api.machine.part.GTOPartAbility.HEAT_CONDUCTION;
import static com.gtocore.utils.register.MachineRegisterUtils.*;

public final class GTOMachines {

    public static void init() {
        SuperStorageRegistration.init();
        ManaMachine.init();
        GeneratorMultiblock.init();
        ExResearchMachines.init();
        MultiBlockA.init();
        MultiBlockB.init();
        MultiBlockC.init();
        MultiBlockD.init();
        MultiBlockE.init();
        MultiBlockF.init();
        MultiBlockG.init();
        MultiBlockH.init();
        MultiBlockI.init();
        SpaceMultiblock.init();

        OptionalMachine.init(); // 限制模式不注册会出现多方块预览错误

        if (GTCEu.isDev() || GTCEu.isDataGen()) {
            final MachineDefinition TEST_REPORT_OUTPUT = machine("test_report_output", "测试报告输出器", TestReportOutput::new)
                    .allRotation()
                    .tip(TipRole.FEATURE, "打印一些测试用信息", "Print some test information")
                    .register();
        }
        if (GTCEu.isClientSide()) {
            ClientData.init();
        }
    }

    //////////////////////////////////////
    // *** Simple Machine ***//
    /// ///////////////////////////////////
    public static final Pair<MachineDefinition, MachineDefinition> STEAM_VACUUM_PUMP = registerSteamMachines("steam_vacuum_pump", "真空泵", SteamVacuumPumpMachine::new, (pressure, builder) -> builder
            .noneRotation()
            .recipeType(GTORecipeTypes.VACUUM_PUMP_RECIPES)
            .recipeModifier(SimpleSteamMachine::recipeModifier)
            .tips(Tips.stat(Component.translatable("gtocore.recipe.vacuum.tier", pressure ? 2 : 1)))
            .tips(Tips.feature(Component.translatable("gtocore.machine.vacuum_pump.tooltip.0")))
            .renderer(() -> new WorkableSteamMachineRenderer(pressure, GTOCore.id("block/machines/vacuum_pump")))
            .register());

    public static final MachineDefinition[] SEMI_FLUID_GENERATOR = registerSimpleGenerator("semi_fluid", "半流质发电机",
            GTORecipeTypes.SEMI_FLUID_GENERATOR_FUELS, t -> 6400, ULV, LV, MV, HV);

    public static final MachineDefinition[] THERMAL_GENERATOR = registerSimpleGenerator("thermal_generator", "热力发电机",
            GTORecipeTypes.THERMAL_GENERATOR_FUELS, tier -> (tier + 1) * 1000, ULV, LV, MV);

    public static final MachineDefinition[] ROCKET_ENGINE_GENERATOR = registerRocketSimpleGenerator("rocket_engine", "火箭引擎", GTORecipeTypes.ROCKET_ENGINE_FUELS,
            GTMachineUtils.genericGeneratorTankSizeFunction, EV, IV, LuV);

    public static final MachineDefinition[] NAQUADAH_REACTOR_GENERATOR = registerSimpleGenerator("naquadah_reactor", "硅岩反应堆", GTORecipeTypes.NAQUADAH_REACTOR,
            GTMachineUtils.genericGeneratorTankSizeFunction, IV, LuV, ZPM);

    public static final MachineDefinition[] ARC_GENERATOR = registerSimpleMachines("arc_generator", "电弧发生器", GTORecipeTypes.ARC_GENERATOR_RECIPES, GTMachineUtils.defaultTankSizeFunction);

    public static final MachineDefinition[] DEHYDRATOR = registerSimpleMachines("dehydrator", "脱水机", GTORecipeTypes.DEHYDRATOR_RECIPES, GTMachineUtils.defaultTankSizeFunction);

    public static final MachineDefinition[] UNPACKER = registerSimpleMachines("unpacker", "解包机", GTORecipeTypes.UNPACKER_RECIPES, GTMachineUtils.defaultTankSizeFunction);

    public static final MachineDefinition[] CLUSTER = registerSimpleMachines("cluster", "多辊式轧机", GTORecipeTypes.CLUSTER_RECIPES, GTMachineUtils.defaultTankSizeFunction);

    public static final MachineDefinition[] ROLLING = registerSimpleMachines("rolling", "辊轧机", GTORecipeTypes.ROLLING_RECIPES, GTMachineUtils.defaultTankSizeFunction);

    public static final MachineDefinition[] LAMINATOR = registerSimpleMachines("laminator", "过胶机", GTORecipeTypes.LAMINATOR_RECIPES, GTMachineUtils.defaultTankSizeFunction);

    public static final MachineDefinition[] LOOM = registerSimpleMachines("loom", "织布机", GTORecipeTypes.LOOM_RECIPES, GTMachineUtils.defaultTankSizeFunction);

    public static final MachineDefinition[] LASER_WELDER = registerSimpleMachines("laser_welder", "激光焊接器", GTORecipeTypes.LASER_WELDER_RECIPES, GTMachineUtils.defaultTankSizeFunction);

    public static final MachineDefinition[] WORLD_DATA_SCANNER = registerSimpleMachines("world_data_scanner", "世界信息扫描仪",
            GTORecipeTypes.WORLD_DATA_SCANNER_RECIPES, tier -> 64000);

    public static final MachineDefinition[] NEUTRON_COMPRESSOR = registerSimpleMachines("neutron_compressor", "中子压缩机",
            GTORecipeTypes.NEUTRON_COMPRESSOR_RECIPES, GTMachineUtils.defaultTankSizeFunction, MAX);

    public static final MachineDefinition[] ULV_WIREMILL = registerSimpleMachines("wiremill", "线材轧机", GTORecipeTypes.WIREMILL_RECIPES, GTMachineUtils.defaultTankSizeFunction, GTCEu.id("block/machines/wiremill"), ULV);
    public static final MachineDefinition[] ULV_LATHE = registerSimpleMachines("lathe", "车床", GTORecipeTypes.LATHE_RECIPES, GTMachineUtils.defaultTankSizeFunction, GTCEu.id("block/machines/lathe"), ULV);
    public static final MachineDefinition[] ULV_FLUID_SOLIDIFIER = registerSimpleMachines("fluid_solidifier", "流体固化器", GTORecipeTypes.FLUID_SOLIDFICATION_RECIPES, GTMachineUtils.defaultTankSizeFunction, GTCEu.id("block/machines/fluid_solidifier"), ULV);
    public static final MachineDefinition[] ULV_CHEMICAL_REACTOR = registerSimpleMachines("chemical_reactor", "化学反应釜", GTORecipeTypes.CHEMICAL_RECIPES, GTMachineUtils.defaultTankSizeFunction, GTCEu.id("block/machines/chemical_reactor"), ULV);
    public static final MachineDefinition[] ULV_ASSEMBLER = registerSimpleMachines("assembler", "组装机", GTORecipeTypes.ASSEMBLER_RECIPES, GTMachineUtils.defaultTankSizeFunction, GTCEu.id("block/machines/assembler"), ULV);
    public static final MachineDefinition[] ULV_PACKER = registerSimpleMachines("packer", "打包机", GTORecipeTypes.PACKER_RECIPES, GTMachineUtils.defaultTankSizeFunction, GTCEu.id("block/machines/packer"), ULV);
    public static final MachineDefinition[] ULV_UNPACKER = registerSimpleMachines("unpacker", "解包机", GTORecipeTypes.UNPACKER_RECIPES, GTMachineUtils.defaultTankSizeFunction, ULV);
    public static final MachineDefinition[] ULV_LOOM = registerSimpleMachines("loom", "织布机", GTORecipeTypes.LOOM_RECIPES, GTMachineUtils.defaultTankSizeFunction, ULV);

    public static final MachineDefinition[] VACUUM_PUMP = registerTieredMachines("vacuum_pump", tier -> "%s真空泵%s".formatted(GTOValues.VLVHCN[tier], VLVT[tier]), VacuumPumpMachine::new,
            (tier, builder) -> builder
                    .langValue("%s Vacuum Pump%s".formatted(VLVH[tier], VLVT[tier]))
                    .nonYAxisRotation()
                    .editableUI(SimpleTieredMachine.EDITABLE_UI_CREATOR.apply(GTCEu.id("vacuum_pump"), GTORecipeTypes.VACUUM_PUMP_RECIPES))
                    .recipeType(GTORecipeTypes.VACUUM_PUMP_RECIPES)
                    .workableTieredHullRenderer(GTOCore.id("block/machines/vacuum_pump"))
                    .tips(Tips.stat(Component.translatable("gtocore.recipe.vacuum.tier", tier + 1)))
                    .tips(Tips.feature(Component.translatable("gtocore.machine.vacuum_pump.tooltip.0")))
                    .tips(GTMachineUtils.workableTiered(tier, V[tier], V[tier] << 6, GTORecipeTypes.VACUUM_PUMP_RECIPES, GTMachineUtils.defaultTankSizeFunction.apply(tier), true))
                    .register(),
            LV, MV, HV);

    public static final MachineDefinition ORBITAL_EXPERIMENTAL_PLATFORM = machine("orbital_experimental_platform", "轨道实验平台", OrbitalExperimentalPlatform::new)
            .langValue("Orbital Experimental Platform")
            .tier(EV)
            .nonYAxisRotation()
            .recipeType(GTRecipeTypes.DUMMY_RECIPES)
            .tieredHullRenderer(GTOCore.id("block/machine/orbital_experimental_platform"))
            .tip(TipRole.FEATURE, "在外太空进行聚四氟乙烯耐蚀试验和三氯硅烷合成试验", "Test PTFE corrosion resistance and synthesize trichlorosilane in outer space")
            .tip(TipRole.CONTROL, "选中耐蚀试验后可连接热管，预热至 40–60°C 再投料", "Select PTFE to enable heat pipes. Preheat to 40–60°C before starting.")
            .tip(TipRole.STAT, "两项 EV 试验每次消耗 %s EU", "Each EV experiment costs %s EU", OrbitalExperimentalPlatform.EU_PER_ATTEMPT)
            .tip(TipRole.CONTROL, "装入轨道晶体生长室后可控制晶体生长，由 IV 能源仓供电", "Install in the orbital crystal chamber to control growth. The IV hatch supplies power.")
            .tips(Tips.stat(StatKind.VOLTAGE_IN, ElectricText.voltage(V[EV], EV)),
                    Tips.energy(StatKind.ENERGY_CAPACITY, V[EV] * 64L, EV))
            .register();

    public static final MultiblockMachineDefinition ORBITAL_CRYSTAL_CHAMBER = multiblock("orbital_crystal_chamber", "轨道晶体生长室", OrbitalCrystalChamber::new)
            .langValue("Orbital Crystal Growth Chamber")
            .nonYAxisRotation()
            .mountedOn(GTOMachineProtocols.STATION_JUNCTION)
            .workableInSpace()
            .tier(IV)
            .recipeType(GTRecipeTypes.DUMMY_RECIPES)
            .block(GTBlocks.CASING_TITANIUM_STABLE)
            .structure(CrystalChamberStructure::create)
            .tip(TipRole.FEATURE, "在外太空培育密封晶种。将三个指针保持在绿色区间。", "Grow sealed seeds in outer space. Keep all three markers in the green bands.")
            .tip(TipRole.STAT, "底座 11 × 11，高 21 格。右侧对接环伸出 4 格。", "11 × 11 base, 21 blocks tall. The right docking ring extends 4 blocks.")
            .tip(TipRole.FEATURE, "主机朝向右侧通道。正门对接环可扩建衔接舱。", "Face the controller into the right passage. Add a station junction at the front ring.")
            .tip(TipRole.STAT, "在中控室安装轨道实验平台和 IV 能源仓。无需对接空间站。", "Fit an Orbital Experimental Platform and an IV energy hatch in the control room. Docking is optional.")
            .tip(TipRole.STAT, "每秒消耗 %s EU，断电暂停", "Uses %s EU per second. Pauses without power.", OrbitalCrystalChamber.EU_PER_SECOND)
            .renderer(CrystalChamberRenderer::new)
            .hasTESR(true)
            .register();

    public static final MachineDefinition HUMUS_SOIL_ACCELERATOR = machine("humus_soil_accelerator", "腐殖土加速器", HumusSoilAcceleratorMachine::new)
            .langValue("Humus Soil Accelerator")
            .tier(LV)
            .noneRotation()
            .recipeType(GTRecipeTypes.DUMMY_RECIPES)
            .tieredHullRenderer(GTOCore.id("block/machine/humus_soil_accelerator"))
            .tip(TipRole.FEATURE, "每秒让相邻的有机堆肥熟化一个阶段，直至变成沃土", "Advances adjacent Organic Compost one stage per second until it becomes Rich Soil")
            .tip(TipRole.STAT, "每次消耗 %s EU", "Uses %s EU per cycle", HumusSoilAcceleratorMachine.EU_PER_CYCLE)
            .tips(Tips.stat(StatKind.VOLTAGE_IN, ElectricText.voltage(V[LV], LV)),
                    Tips.energy(StatKind.ENERGY_CAPACITY, V[LV] * 64L, LV))
            .register();

    public static final MachineDefinition[] WORLD_ACCELERATOR = GTMachineUtils.registerTieredMachines("world_accelerator",
            WorldAcceleratorMachine::new,
            (tier, builder) -> builder
                    .noneRotation()
                    .langValue("%s World Accelerator%s".formatted(VLVH[tier], VLVT[tier]))
                    .recipeType(GTRecipeTypes.DUMMY_RECIPES)
                    .renderer(() -> new WorldAcceleratorRenderer(tier))
                    .tips(Tips.feature(Component.translatable("gtocore.machine.world_accelerator.description")),
                            Tips.control(Component.translatable("gtocore.machine.world_accelerator.mode_control")),
                            Tips.stat(Component.translatable("gtocore.machine.world_accelerator.random_range", (tier << 1) + 1)),
                            Tips.stat(Component.translatable("gtocore.machine.world_accelerator.block_entity_range")),
                            Tips.stat(Component.translatable("gtocore.machine.world_accelerator.block_entity_speed", WorldAcceleratorMachine.speedForTier(tier))),
                            Tips.stat(Component.translatable("gtceu.universal.tooltip.voltage_in", ElectricText.voltage(V[tier], tier))),
                            Tips.energy(StatKind.ENERGY_CAPACITY, V[tier] * 256L, tier))
                    .register(),
            LV, MV, HV, EV, IV, LuV, ZPM, UV);

    public static final MachineDefinition[] BEAM_GENERATOR = registerTieredMachines("raybeam_generator", tier -> "%s射线发生器%s".formatted(GTOValues.VLVHCN[tier], VLVT[tier]), BeamGeneratorMachine::new,
            (tier, builder) -> builder
                    .langValue("%s Beam Generator%s".formatted(VLVH[tier], VLVT[tier]))
                    .noneRotation()
                    .recipeModifier(BeamGeneratorMachine.BEAM_OVERCLOCK)
                    .editableUI(SimpleTieredMachine.EDITABLE_UI_CREATOR.apply(GTCEu.id("raybeam_generator"), GTORecipeTypes.BEAM_GENERATE_RECIPES))
                    .recipeType(GTORecipeTypes.BEAM_GENERATE_RECIPES)
                    .workableTieredHullRenderer(GTOCore.id("block/machines/raybeam_generator"))
                    .tips(GTOMachineTooltipsA.BeamGeneratorTooltips)
                    .tips(GTMachineUtils.workableTiered(tier, V[tier], V[tier] << 6, GTORecipeTypes.BEAM_GENERATE_RECIPES, GTMachineUtils.defaultTankSizeFunction.apply(tier), true))
                    .register(),
            UV, UHV, UEV, UIV, UXV, OpV);

    public static final MachineDefinition ADJUSTABLE_SEMI_REFLECTOR = machine("adjustable_semi_reflector", "可调节半透镜", AdjustableSemiReflector::new)
            .tier(UV)
            .recipeType(GTORecipeTypes.DUMMY_RECIPES)
            .tips(GTOMachineTooltipsA.BeamSemiReflectorTooltips)
            .noRecipeModifier()
            .noneRotation()
            .renderer(() -> new MachineRenderer(GTOCore.id("block/semi_reflector")))
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition BEAM_REDIRECTOR = machine("beam_redirector", "光束偏向器", BeamRedirector::new)
            .tier(UV)
            .recipeType(GTORecipeTypes.DUMMY_RECIPES)
            .noRecipeModifier()
            .tips(GTOMachineTooltipsA.BeamRedirectorTooltips)
            .noneRotation()
            .renderer(() -> new MachineRenderer(GTOCore.id("block/redirector")))
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition EXCITATION_CRYSTAL = machine("excitation_crystal", "激发晶体", ExcitationCrystal::new)
            .tier(UV)
            .recipeType(GTORecipeTypes.DUMMY_RECIPES)
            .tips(GTOMachineTooltipsA.ExcitationCrystalTooltips)
            .noRecipeModifier()
            .noneRotation()
            .renderer(() -> new MachineRenderer(GTOCore.id("block/excitation_crystal")))
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition[] CRYSTAL_EXCITER = registerTieredMachines("crystal_exciter", tier -> "%s晶体激发器%s".formatted(GTOValues.VLVHCN[tier], VLVT[tier]), CrystalExciterMachine::new,
            (tier, builder) -> builder
                    .recipeType(GTORecipeTypes.DUMMY_RECIPES)
                    .noRecipeModifier()
                    .noneRotation()
                    .workableTieredHullRenderer(GTOCore.id("block/machines/crystal_exciter"))
                    .tips(GTOMachineTooltipsA.CrystalExciterTooltips)
                    .register(),
            UV, UHV, UEV, UIV, UXV, OpV);

    public static final MachineDefinition RAY_BEAM_POLARIZER = machine("ray_beam_polarizer", "光束偏振器", BeamPolarizerMachine::new)
            .tier(UV)
            .langValue("Beam Polarizer")
            .recipeType(GTORecipeTypes.BEAM_POLARIZE_RECIPES)
            .editableUI(SimpleNoEnergyMachine.EDITABLE_UI_CREATOR.apply(GTCEu.id("ray_beam_polarizer"), GTORecipeTypes.BEAM_POLARIZE_RECIPES))
            .noneRotation()
            .renderer(() -> new MachineRenderer(GTOCore.id("block/polarizer")))
            .tips(GTOMachineTooltipsA.BeamPolarizerTooltips)
            .tips(GTMachineUtils.workableTiered(UV, V[UV], V[UV] << 6, GTORecipeTypes.BEAM_POLARIZE_RECIPES, 16000L, true))
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition[] LIGHTNING_ROD = registerTieredMachines(
            "lightning_rod", tier -> "%s避雷针%s".formatted(GTOValues.VLVHCN[tier], VLVT[tier]),
            LightningRodMachine::new,
            (tier, builder) -> builder
                    .langValue("%s Lightning Rod%s".formatted(VLVH[tier], VLVT[tier]))
                    .nonYAxisRotation()
                    .renderer(() -> new SimpleGeneratorMachineRenderer(tier, GTOCore.id("block/generators/lightning_rod")))
                    .tips(Tips.feature(Component.translatable("gtocore.machine.lightning_rod.tooltip.0")))
                    .tips(Tips.warning(Component.translatable("gtocore.machine.lightning_rod.tooltip.1")))
                    .tips(Tips.warning(Component.translatable("gtocore.machine.lightning_rod.tooltip.2")))
                    .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.amperage_out", ElectricText.amps(256))))
                    .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.voltage_out", ElectricText.voltage(V[tier - 1], tier - 1))))
                    .tips(Tips.energy(StatKind.ENERGY_CAPACITY, 24414 * (1L << (2 * tier)), tier))
                    .ruleTooltips(GTORules.LIGHTNING_ROD_BREAK)
                    .register(),
            EV, IV, LuV);

    public static final MachineDefinition[] WIND_MILL_TURBINE = registerTieredMachines(
            "wind_mill_turbine", tier -> "%s风力发电机%s".formatted(GTOValues.VLVHCN[tier], VLVT[tier]),
            WindMillTurbineMachine::new,
            (tier, builder) -> builder
                    .langValue("%s Wind Mill Turbine%s".formatted(VLVH[tier], VLVT[tier]))
                    .nonYAxisRotation()
                    .renderer(() -> new WindMillTurbineRenderer(tier))
                    .ruleTooltips(GTORules.WIND_MILL_AMPERAGE)
                    .hasTESR(true)
                    .tips(Tips.warning(Component.translatable("gtocore.machine.wind_mill_turbine.tooltip.0")))
                    .tips(Tips.bonus(Component.translatable("gtocore.machine.wind_mill_turbine.tooltip.1")))
                    .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.voltage_out", ElectricText.voltage(V[tier], tier))))
                    .tips(Tips.energy(StatKind.ENERGY_CAPACITY, V[tier] << 6, tier))
                    .register(),
            ULV, LV, MV, HV);

    public static final MachineDefinition HEATER = machine("heater", "加热器", HeaterMachine::new)
            .tier(ULV)
            .editableUI(SimpleNoEnergyMachine.EDITABLE_UI_CREATOR.apply(GTCEu.id("heater"), GTRecipeTypes.STEAM_BOILER_RECIPES))
            .recipeType(GTRecipeTypes.STEAM_BOILER_RECIPES)
            .noRecipeModifier()
            .nonYAxisRotation()
            .tips(GTOMachineTooltips.HeaterMachineTooltips)
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.MAX_TEMPERATURE, 800)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.HEAT_CAPACITY, 1)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.TRANSFER_RATE, 0.4)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.COOLDOWN_RATE, 0.01)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.GENERATION_RATE, 0.8)))
            .renderer(() -> new HeaterRenderer(ULV))
            .register();

    public static final MachineDefinition COOLER = machine("cooler", "水冷降温器", CoolerMachine::new)
            .tier(ULV)
            .editableUI(SimpleNoEnergyMachine.EDITABLE_UI_CREATOR.apply(GTCEu.id("cooler"), GTORecipeTypes.F1A1B))
            .recipeType(GTRecipeTypes.DUMMY_RECIPES)
            .noRecipeModifier()
            .nonYAxisRotation()
            .tips(GTOMachineTooltips.CoolerMachineTooltips)
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.MAX_TEMPERATURE, 750)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.HEAT_CAPACITY, 2)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.TRANSFER_RATE, 0.2)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.COOLDOWN_RATE, 0.01)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.CONSUMPTION_RATE, 0.4)))
            .workableTieredHullRenderer(GTOCore.id("block/machines/cooler"))
            .register();

    public static final MachineDefinition ADVANCED_COOLER = machine("advanced_cooler", "高级冷却器", AdvancedCoolerMachine::new)
            .tier(MV)
            .editableUI(SimpleNoEnergyMachine.EDITABLE_UI_CREATOR.apply(GTCEu.id("advanced_cooler"), GTORecipeTypes.F1A1B))
            .recipeType(GTRecipeTypes.DUMMY_RECIPES)
            .noRecipeModifier()
            .nonYAxisRotation()
            .tips(GTOMachineTooltips.AdvancedCoolerMachineTooltips)
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.MAX_TEMPERATURE, 3000)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.HEAT_CAPACITY, 2)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.TRANSFER_RATE, 4)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.COOLDOWN_RATE, 0.01)))
            .workableTieredHullRenderer(GTOCore.id("block/machines/cooler"))
            .register();

    public static final MachineDefinition HEAT_VALVE = machine("heat_valve", "热阀", HeatValveMachine::new)
            .tier(LV)
            .recipeType(GTRecipeTypes.DUMMY_RECIPES)
            .noRecipeModifier()
            .nonYAxisRotation()
            .tips(GTOMachineTooltips.HeatValveMachineTooltips)
            .workableTieredHullRenderer(GTOCore.id("block/machines/heat_valve"))
            .register();

    public static final MachineDefinition BOILER = machine("boiler", "外置热源锅炉", BoilWaterMachine::new)
            .tier(ULV)
            .editableUI(SimpleNoEnergyMachine.EDITABLE_UI_CREATOR.apply(GTCEu.id("boiler"), GTORecipeTypes.F1A1B))
            .recipeType(GTRecipeTypes.DUMMY_RECIPES)
            .noRecipeModifier()
            .nonYAxisRotation()
            .tips(GTOMachineTooltips.BoilWaterMachineTooltips)
            .tips(Tips.warning(Component.translatable("gtocore.machine.boiler.tooltip.warning")))
            .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.produces_fluid", 48)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.MAX_TEMPERATURE, 600)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.HEAT_CAPACITY, 2)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.TRANSFER_RATE, 0.6)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.COOLDOWN_RATE, 0.01)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.CONSUMPTION_RATE, 0.5)))
            .workableTieredHullRenderer(GTCEu.id("block/generators/boiler/lava"))
            .register();

    public static final MachineDefinition REDSTONE_TIMER = machine("redstone_timer", "红石定时器", RedstoneTimerMachine::new)
            .nonYAxisRotation()
            .renderer(RedstoneTimerRenderer::new)
            .tips(GTOMachineTooltips.RedstoneTimerTooltips)
            .shape(Shapes.box(0, 0, 0, 1, 0.125, 1))
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition PERFORMANCE_MONITOR = machine("performance_monitor", "性能监控器", PerformanceMonitorMachine::new)
            .nonYAxisRotation()
            .tips(GTOMachineTooltips.PerformanceMonitorMachineTooltips)
            .workableTieredHullRenderer(GTMThings.id("block/machines/wireless_energy_monitor"))
            .tier(LV)
            .register();

    public static final MachineDefinition ELECTRIC_HEATER = machine("electric_heater", "电力加热器", ElectricHeaterMachine::new)
            .tier(LV)
            .editableUI(SimpleNoEnergyMachine.EDITABLE_UI_CREATOR.apply(GTCEu.id("electric_heater"), GTORecipeTypes.MANA_HEATER_RECIPES))
            .recipeType(GTORecipeTypes.MANA_HEATER_RECIPES)
            .noRecipeModifier()
            .nonYAxisRotation()
            .tips(GTOMachineTooltips.ElectricHeaterMachineTooltips)
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.MAX_TEMPERATURE, 1200)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.HEAT_CAPACITY, 2)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.TRANSFER_RATE, 0.4)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.COOLDOWN_RATE, 0.01)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.GENERATION_RATE, 1.6)))
            .renderer(() -> new HeaterRenderer(LV))
            .register();
    public static final MachineDefinition DATA_EXPORT_MACHINE = machine("data_export_machine", "配方刻录机", DataExportMachine::new)
            .langValue("Recipe Exporter")
            .tier(IV)
            .recipeType(GTRecipeTypes.DUMMY_RECIPES)
            .nonYAxisRotation()
            .tips(GTOMachineTooltipsA.DataExportMachineTooltips)
            .workableTieredHullRenderer(GTOCore.id("block/machines/world_data_scanner"))
            .register();

    //////////////////////////////////////
    // ********** Part **********//
    /// ///////////////////////////////////
    public static final MachineDefinition[] THREAD_HATCH = registerTieredMachines("thread_hatch", tier -> GTOValues.VNFR[tier] + "线程仓",
            ThreadPartMachine::new, (tier, builder) -> builder
                    .langValue(GTOValues.VNFR[tier] + " Thread Hatch")
                    .allRotation()
                    .abilities(GTOPartAbility.THREAD_HATCH)
                    .workableTieredHullRenderer(GTOCore.id("block/machines/thread_hatch/thread_hatch_mk" + (tier - 7)))
                    .tips(Tips.bonus(Component.translatable("gtocore.machine.thread_hatch.tooltip.0", 1 << (tier - LuV))))
                    .notAllowSharedTooltips().register(),
            UV, UHV, UEV, UIV, UXV, OpV, MAX);

    public static final MachineDefinition[] OVERCLOCK_HATCH = registerTieredMachines("overclock_hatch", tier -> GTOValues.VNFR[tier] + "超频仓",
            OverclockPartMachine::new, (tier, builder) -> builder
                    .langValue(GTOValues.VNFR[tier] + " Overclock Hatch")
                    .allRotation()
                    .abilities(GTOPartAbility.OVERCLOCK_HATCH)
                    .attribute(GTOAttributes.ORDER_GENERIC, Tips.stat(GTOAttributes.MAIN_FUNCTION, GTOTips.global("让机器超频", "accelerate machine")),
                            Tips.detail(GTOTips.global("§m不安装本仓时，功率每乘以4，机器耗时×55%§r", "§mWhen this hatch is not installed, for every 4 times power used, machine duration ×55%§r")),
                            Tips.detail(GTOTips.global("§a安装本仓后，超频效果最高提升为功率每乘以4，机器耗时×%s%%§r".formatted(FormattingUtil.formatNumber2Places(100D / (tier - 6))), "§aAfter installing this hatch, the overclocking effect is increased to a maximum of every 4 times power used, machine duration ×%s%%§r".formatted(FormattingUtil.formatNumber2Places(100D / (tier - 6))))),
                            Tips.detail(GTOTips.global("更激进的超频策略，更强悍的机器性能，更极限的处理速度！", "More aggressive overclocking strategies, more powerful machine performance, and more extreme processing speeds!")))
                    .workableTieredHullRenderer(GTOCore.id("block/machines/overclock_hatch/overclock_hatch_mk" + (tier - 7)))
                    .notAllowSharedTooltips()
                    .register(),
            UV, UHV, UEV, UIV, UXV, OpV, MAX);

    public static final MachineDefinition[] ACCELERATE_HATCH = registerTieredMachines("accelerate_hatch", tier -> GTOValues.VNFR[tier] + "加速仓",
            AccelerateHatchPartMachine::new, (tier, builder) -> builder
                    .langValue(GTOValues.VNFR[tier] + " Accelerate Hatch")
                    .allRotation()
                    .abilities(GTOPartAbility.ACCELERATE_HATCH)
                    .attribute(GTOAttributes.ORDER_GENERIC, Tips.stat(GTOAttributes.MAIN_FUNCTION, GTOTips.global("无条件加速机器运行速度", "Unconditionally accelerates machine operation speed")),
                            Tips.detail(GTOTips.global("运行时长调整范围：%s%%~100%%".formatted(FormattingUtil.formatNumber2Places(52.0 - tier * 2.0)), "Operation duration adjustment range: %s%%~100%%".formatted(FormattingUtil.formatNumber2Places(52.0 - tier * 2.0)))),
                            Tips.detail(GTOTips.global("加速仓等级低于配方电压等级时，每低1级回调20%", "When the accelerate hatch tier is lower than the recipe voltage tier, duration is increased by 20% per missing tier")),
                            Tips.detail(GTOTips.global("来自 GTO 的神秘力量", "Mysterious power from GTO")),
                            Tips.detail(GTOTips.global("尽情享受吧！", "Enjoy it to the fullest!")))
                    .notAllowSharedTooltips()
                    .workableTieredHullRenderer(GTOCore.id("block/machines/accelerate_hatch/accelerate_hatch_mk" + tier))
                    .register(),
            tiersBetween(LV, MAX));

    public static final MachineDefinition[] PROGRAMMABLEC_HATCH = registerTieredMachines("programmablec_hatch", tier -> GTOValues.VNFR[tier] + "可编程仓",
            (holder, tier) -> new ProgrammableHatchPartMachine(holder, tier, IN),
            (tier, builder) -> builder
                    .langValue("%s Programmable Hatch".formatted(GTOValues.VNFR[tier]))
                    .allRotation()
                    .abilities(PartAbility.IMPORT_ITEMS, PartAbility.DUAL_INPUT)
                    .renderer(() -> new OverlayTieredMachineRenderer(tier, GTCEu.id("block/machine/part/dual_hatch.import")))
                    .tips(Tips.feature(Component.translatable("gtceu.machine.dual_hatch.import.tooltip")),
                            Tips.feature(Component.translatable("gtocore.machine.programmablec_hatch.extra_tooltip.0")),
                            Tips.feature(Component.translatable("gtocore.machine.programmablec_hatch.extra_tooltip.1")),
                            Tips.stat(Component.translatable("gtceu.universal.tooltip.item_storage_capacity", tier * tier)),
                            Tips.stat(Component.translatable("gtceu.universal.tooltip.fluid_storage_capacity_mult", tier, DualHatchPartMachine.getTankCapacity(DualHatchPartMachine.INITIAL_TANK_CAPACITY, tier))),
                            Tips.stat(Component.translatable("gtocore.machine.programmablec_hatch.extra_tooltip.2")))
                    .allowCoverOnFront(true)
                    .register(),
            tiersBetween(LV, MAX));

    public static final MachineDefinition[] ENERGY_INPUT_HATCH_4A = registerTieredMachines("energy_input_hatch_4a", tier -> 4 + "安" + GTOValues.VNFR[tier] + "能源仓",
            (holder, tier) -> new EnergyHatchPartMachine(holder, tier, IO.IN, 4),
            (tier, builder) -> builder
                    .langValue(GTOValues.VNFR[tier] + " 4A Energy Hatch")
                    .allRotation()
                    .abilities(PartAbility.INPUT_ENERGY)
                    .tips(EnergyHatchPartMachine.hatchTips(tier, IO.IN, 4))
                    .tips(Tips.feature(Component.translatable("gtceu.machine.energy_hatch.input_hi_amp.tooltip")))
                    .renderer(() -> new OverlayTieredMachineRenderer(tier, GTCEu.id("block/machine/part/" + "energy_hatch.input_4a")))
                    .register(),
            tiersBetween(LV, HV));

    public static final MachineDefinition[] ENERGY_OUTPUT_HATCH_4A = registerTieredMachines("energy_output_hatch_4a", tier -> 4 + "安" + GTOValues.VNFR[tier] + "动力仓",
            (holder, tier) -> new EnergyHatchPartMachine(holder, tier, IO.OUT, 4),
            (tier, builder) -> builder
                    .langValue(GTOValues.VNFR[tier] + " 4A Dynamo Hatch")
                    .allRotation()
                    .abilities(PartAbility.OUTPUT_ENERGY)
                    .tips(EnergyHatchPartMachine.hatchTips(tier, IO.OUT, 4))
                    .tips(Tips.feature(Component.translatable("gtceu.machine.energy_hatch.output_hi_amp.tooltip")))
                    .renderer(() -> new OverlayTieredMachineRenderer(tier, GTCEu.id("block/machine/part/" + "energy_hatch.output_4a")))
                    .register(),
            tiersBetween(LV, HV));

    public static final MachineDefinition[] ENERGY_INPUT_HATCH_16A = registerTieredMachines("energy_input_hatch_16a", tier -> 16 + "安" + GTOValues.VNFR[tier] + "能源仓",
            (holder, tier) -> new EnergyHatchPartMachine(holder, tier, IO.IN, 16),
            (tier, builder) -> builder
                    .langValue(GTOValues.VNFR[tier] + " 16A Energy Hatch")
                    .allRotation()
                    .abilities(PartAbility.INPUT_ENERGY)
                    .tips(EnergyHatchPartMachine.hatchTips(tier, IO.IN, 16))
                    .tips(Tips.feature(Component.translatable("gtceu.machine.energy_hatch.input_hi_amp.tooltip")))
                    .renderer(() -> new OverlayTieredMachineRenderer(tier, GTCEu.id("block/machine/part/" + "energy_hatch.input_16a")))
                    .register(),
            tiersBetween(LV, HV));

    public static final MachineDefinition[] ENERGY_OUTPUT_HATCH_16A = registerTieredMachines("energy_output_hatch_16a", tier -> 16 + "安" + GTOValues.VNFR[tier] + "动力仓",
            (holder, tier) -> new EnergyHatchPartMachine(holder, tier, IO.OUT, 16),
            (tier, builder) -> builder
                    .langValue(GTOValues.VNFR[tier] + " 16A Dynamo Hatch")
                    .allRotation()
                    .abilities(PartAbility.OUTPUT_ENERGY)
                    .tips(EnergyHatchPartMachine.hatchTips(tier, IO.OUT, 16))
                    .tips(Tips.feature(Component.translatable("gtceu.machine.energy_hatch.output_hi_amp.tooltip")))
                    .renderer(() -> new OverlayTieredMachineRenderer(tier, GTCEu.id("block/machine/part/" + "energy_hatch.output_16a")))
                    .register(),
            tiersBetween(LV, HV));

    public static final MachineDefinition[] DRONE_HATCH = registerTieredMachines("drone_hatch", tier -> GTOValues.VNFR[tier] + "无人机仓",
            DroneHatchPartMachine::new, (tier, builder) -> builder
                    .langValue(GTOValues.VNFR[tier] + " Drone Hatch")
                    .allRotation()
                    .abilities(GTOPartAbility.DRONE_HATCH)
                    .notAllowSharedTooltips()
                    .renderer(() -> new OverlayTieredMachineRenderer(tier, GTCEu.id("block/machine/part/item_bus.import")))
                    .allowCoverOnFront(true)
                    .register(),
            HV, EV, IV);

    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_2 = registerWirelessEnergyHatch(IO.IN, 2,
            PartAbility.INPUT_ENERGY);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_2 = registerWirelessEnergyHatch(IO.OUT, 2,
            PartAbility.OUTPUT_ENERGY);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_4 = registerWirelessEnergyHatch(IO.IN, 4,
            PartAbility.INPUT_ENERGY);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_4 = registerWirelessEnergyHatch(IO.OUT, 4,
            PartAbility.OUTPUT_ENERGY);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_16 = registerWirelessEnergyHatch(IO.IN, 16,
            PartAbility.INPUT_ENERGY);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_16 = registerWirelessEnergyHatch(IO.OUT, 16,
            PartAbility.OUTPUT_ENERGY);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_64 = registerWirelessEnergyHatch(IO.IN, 64,
            PartAbility.INPUT_ENERGY);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_64 = registerWirelessEnergyHatch(IO.OUT, 64,
            PartAbility.OUTPUT_ENERGY);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_256 = registerWirelessEnergyHatch(IO.IN, 256,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_256 = registerWirelessEnergyHatch(IO.OUT, 256,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_1024 = registerWirelessEnergyHatch(IO.IN, 1024,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_1024 = registerWirelessEnergyHatch(IO.OUT, 1024,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_4096 = registerWirelessEnergyHatch(IO.IN, 4096,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_4096 = registerWirelessEnergyHatch(IO.OUT, 4096,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_16384 = registerWirelessEnergyHatch(IO.IN, 16384,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_16384 = registerWirelessEnergyHatch(IO.OUT, 16384,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_65536 = registerWirelessEnergyHatch(IO.IN, 65536,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_65536 = registerWirelessEnergyHatch(IO.OUT, 65536,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_262144 = registerWirelessEnergyHatch(IO.IN, 262144,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_262144 = registerWirelessEnergyHatch(IO.OUT, 262144,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_1048576 = registerWirelessEnergyHatch(IO.IN, 1048576,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_1048576 = registerWirelessEnergyHatch(IO.OUT, 1048576,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_4194304 = registerWirelessEnergyHatch(IO.IN, 4194304,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_4194304 = registerWirelessEnergyHatch(IO.OUT, 4194304,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] WIRELESS_INPUT_HATCH_16777216 = registerWirelessEnergyHatch(IO.IN, 16777216,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] WIRELESS_OUTPUT_HATCH_16777216 = registerWirelessEnergyHatch(IO.OUT, 16777216,
            PartAbility.OUTPUT_LASER);

    public static final MachineDefinition[] LASER_INPUT_HATCH_16384 = registerLaserHatch(IO.IN, 16384,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] LASER_OUTPUT_HATCH_16384 = registerLaserHatch(IO.OUT, 16384,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] LASER_INPUT_HATCH_65536 = registerLaserHatch(IO.IN, 65536,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] LASER_OUTPUT_HATCH_65536 = registerLaserHatch(IO.OUT, 65536,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] LASER_INPUT_HATCH_262144 = registerLaserHatch(IO.IN, 262144,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] LASER_OUTPUT_HATCH_262144 = registerLaserHatch(IO.OUT, 262144,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] LASER_INPUT_HATCH_1048576 = registerLaserHatch(IO.IN, 1048576,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] LASER_OUTPUT_HATCH_1048576 = registerLaserHatch(IO.OUT, 1048576,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] LASER_INPUT_HATCH_4194304 = registerLaserHatch(IO.IN, 4194304,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] LASER_OUTPUT_HATCH_4194304 = registerLaserHatch(IO.OUT, 4194304,
            PartAbility.OUTPUT_LASER);
    public static final MachineDefinition[] LASER_INPUT_HATCH_16777216 = registerLaserHatch(IO.IN, 16777216,
            PartAbility.INPUT_LASER);
    public static final MachineDefinition[] LASER_OUTPUT_HATCH_16777216 = registerLaserHatch(IO.OUT, 16777216,
            PartAbility.OUTPUT_LASER);

    public static final MachineDefinition VOID_ENERGY_HATCH = machine("void_energy_hatch", "能量销毁仓", VoidEnergyHatch::new)
            .tier(MAX)
            .abilities(PartAbility.OUTPUT_ENERGY, PartAbility.OUTPUT_LASER)
            .renderer(() -> new OverlayTieredMachineRenderer(MAX, GTCEu.id("block/machine/part/" + "energy_hatch.output_16a")))
            .tip(TipRole.WARNING, "§c直接销毁发电机产生的能量§r", "§cVoid energy generated from generator machine§r")
            .register();

    public static final MachineDefinition ME_WIRELESS_CONNECTION_MACHINE = machine("me_wireless_connection_machine", "ME无线连接机", MeWirelessConnectMachine::new)
            .renderer(MeWirelessConnectMachineRenderer::new)
            .tips(GTOMachineTooltips.MeWirelessConnectionMachineTooltips)
            .allRotation()
            .register();

    public static final MachineDefinition[] NEUTRON_ACCELERATOR = registerTieredMachines("neutron_accelerator", tier -> GTOValues.VNFR[tier] + "中子加速器",
            NeutronAcceleratorPartMachine::new,
            (tier, builder) -> builder
                    .langValue(GTOValues.VNFR[tier] + " Neutron Accelerator")
                    .allRotation()
                    .abilities(GTOPartAbility.NEUTRON_ACCELERATOR)
                    .tips(GTOMachineTooltips.NeutronAcceleratorTooltips(V[tier], VNF[tier], (V[tier] << 3) / 10, 2 * V[tier]))
                    .notAllowSharedTooltips()
                    .overlayTieredHullRenderer("neutron_accelerator")
                    .register(),
            GTMachineUtils.ALL_TIERS);

    public static final MachineDefinition LARGE_STEAM_HATCH = machine("large_steam_input_hatch", "大型蒸汽输入仓", h -> new LargeSteamHatchPartMachine(h, 2, 6, 2, GTMaterials.Steam.getFluid(1)))
            .allRotation()
            .abilities(PartAbility.STEAM)
            .renderer(() -> new OverlaySteamMachineRenderer(GTCEu.id("block/machine/part/" + "steam_hatch")))
            .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.fluid_storage_capacity", FormattingUtil.formatNumbers(4096000))),
                    Tips.stat(Component.translatable("gtceu.machine.steam.steam_hatch.tooltip")),
                    Tips.stat(Component.translatable(LargeSteamHatchPartMachine.CONVERSION_RATE, Component.literal("2").withStyle(ChatFormatting.RED))))
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition HIGH_PRESSURE_STEAM_INPUT_HATCH = machine("high_pressure_steam_input_hatch", "高压蒸汽输入仓", h -> new LargeSteamHatchPartMachine(h, 4, 10, 0.25, GTOMaterials.HighPressureSteam.getFluid(1)))
            .allRotation()
            .abilities(PartAbility.STEAM)
            .renderer(() -> new OverlaySteamMachineRenderer(GTCEu.id("block/machine/part/" + "steam_hatch")))
            .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.fluid_storage_capacity", FormattingUtil.formatNumbers(65536000))),
                    Tips.stat(Component.translatable(LargeSteamHatchPartMachine.ACCEPTED_FLUID).append(GTOMaterials.HighPressureSteam.getFluid(1).getDisplayName())),
                    Tips.stat(Component.translatable(LargeSteamHatchPartMachine.CONVERSION_RATE, Component.literal("0.25").withStyle(ChatFormatting.GREEN))))
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition SUPERCRITICAL_STEAM_INPUT_HATCH = machine("supercritical_steam_input_hatch", "超临界蒸汽输入仓", h -> new LargeSteamHatchPartMachine(h, 6, 14, 0.125, GTOMaterials.SupercriticalSteam.getFluid(1)))
            .allRotation()
            .abilities(PartAbility.STEAM)
            .renderer(() -> new OverlaySteamMachineRenderer(GTCEu.id("block/machine/part/" + "steam_hatch")))
            .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.fluid_storage_capacity", FormattingUtil.formatNumbers(1048576000))),
                    Tips.stat(Component.translatable(LargeSteamHatchPartMachine.ACCEPTED_FLUID).append(GTOMaterials.SupercriticalSteam.getFluid(1).getDisplayName())),
                    Tips.stat(Component.translatable(LargeSteamHatchPartMachine.CONVERSION_RATE, Component.literal("0.125").withStyle(ChatFormatting.GREEN))))
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition STERILE_CLEANING_MAINTENANCE_HATCH = machine("sterile_cleaning_maintenance_hatch", "无菌维护仓", holder -> new CMHatchPartMachine(holder, CMHatchPartMachine.STERILE_DUMMY_CLEANROOM))
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .notAllowSharedTooltips().tips(Tips.feature(Component.translatable("gtceu.machine.maintenance_hatch_cleanroom_auto.tooltip.0")),
                    Tips.heading(Component.translatable("gtceu.machine.maintenance_hatch_cleanroom_auto.tooltip.1")))
            .tooltipBuilder((stack, tooltips) -> {
                for (int tier = 1; tier <= CMHatchPartMachine.STERILE_DUMMY_CLEANROOM.getCleanroomTier(); tier++) {
                    tooltips.add(Tips.feature(Component.literal("  ").append(ICleanroomProvider.getCleanroomTooltip(tier))));
                }
            })
            .renderer(() -> new MaintenanceHatchPartRenderer(7, GTOCore.id("block/machine/part/maintenance.sterile_cleaning")))
            .register();

    public static final MachineDefinition LAW_CLEANING_MAINTENANCE_HATCH = machine("law_cleaning_maintenance_hatch", "绝对洁净维护仓", holder -> new CMHatchPartMachine(holder, CMHatchPartMachine.LAW_DUMMY_CLEANROOM))
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .notAllowSharedTooltips().tips(Tips.feature(Component.translatable("gtceu.machine.maintenance_hatch_cleanroom_auto.tooltip.0")),
                    Tips.heading(Component.translatable("gtceu.machine.maintenance_hatch_cleanroom_auto.tooltip.1")))
            .tooltipBuilder((stack, tooltips) -> {
                for (int tier = 1; tier <= CMHatchPartMachine.LAW_DUMMY_CLEANROOM.getCleanroomTier(); tier++) {
                    tooltips.add(Tips.feature(Component.literal("  ").append(ICleanroomProvider.getCleanroomTooltip(tier))));
                }
            })
            .renderer(() -> new MaintenanceHatchPartRenderer(10, GTOCore.id("block/machine/part/maintenance.law_cleaning")))
            .register();

    public static final MachineDefinition AUTO_CONFIGURATION_MAINTENANCE_HATCH = machine("auto_configuration_maintenance_hatch", "负荷调节自动维护仓", ACMHatchPartMachine::new)
            .langValue("Load Regulating Auto Maintenance Hatch")
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .ruleTooltips(GTORules.CONFIGURABLE_MAINTENANCE_MAX, GTORules.CONFIGURABLE_MAINTENANCE_MIN)
            .tips(ACMHatchPartMachine.tips())
            .notAllowSharedTooltips()
            .renderer(() -> new MaintenanceHatchPartRenderer(5, GTCEu.id("block/machine/part/maintenance.full_auto")))
            .register();

    public static final MachineDefinition MODULAR_CONFIGURATION_MAINTENANCE_HATCH = machine("modular_configuration_maintenance_hatch", "环境控制自动维护仓", ModularHatchPartMachine::new)
            .langValue("Environment Control Auto Maintenance Hatch")
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .ruleTooltips(GTORules.CONFIGURABLE_MAINTENANCE_MAX, GTORules.CONFIGURABLE_MAINTENANCE_MIN)
            .tips(ModularHatchPartMachine.tips())
            .notAllowSharedTooltips()
            .renderer(() -> new MaintenanceHatchPartRenderer(6, GTCEu.id("block/machine/part/maintenance.full_auto")))
            .register();

    public static final MachineDefinition HEAT_HATCH = machine("heat_hatch", "导热仓", h -> new HeatHatchPartMachine(h, 850, 1, 1))
            .allRotation()
            .abilities(PartAbility.UTILITY, HEAT_CONDUCTION)
            .tips(GTOMachineTooltips.TempInterfaceTooltips)
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.MAX_TEMPERATURE, 850)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.HEAT_CAPACITY, 1)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.TRANSFER_RATE, 1)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.COOLDOWN_RATE, 0.01)))
            .tier(ULV)
            .overlayTieredHullRenderer("neutron_sensor")
            .register();

    public static final MachineDefinition ADVANCED_HEAT_HATCH = machine("advanced_heat_hatch", "高级导热仓", h -> new HeatHatchPartMachine(h, 3600, 2, 4, false))
            .allRotation()
            .abilities(PartAbility.UTILITY, HEAT_CONDUCTION)
            .tips(GTOMachineTooltips.TempInterfaceTooltips)
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.MAX_TEMPERATURE, 3600)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.HEAT_CAPACITY, 2)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.TRANSFER_RATE, 4)))
            .tips(Tips.stat(Component.translatable(HeatInterfaceCover.COOLDOWN_RATE, 0.01)))
            .tier(IV)
            .overlayTieredHullRenderer("neutron_sensor")
            .register();

    public static final MachineDefinition VACUUM_INTERFACE = machine("vacuum_interface", "真空接口", VacuumInterfacePartMachine::new)
            .allRotation()
            .abilities(PartAbility.UTILITY)
            .tips(GTOMachineTooltips.VacuumInterfaceTooltips)
            .tier(LV)
            .overlayTieredHullRenderer("neutron_sensor")
            .register();

    public static final MachineDefinition SPACE_SHIELD_HATCH = machine("space_shield_hatch", "太空屏障仓", SpaceShieldHatch::new)
            .allRotation()
            .abilities(PartAbility.UTILITY)
            .notAllowSharedTooltips()
            .tips(GTOMachineTooltips.spaceShieldHatchTooltips)
            .renderer(() -> new OverlayTieredMachineRenderer(UEV, GTCEu.id("block/machine/part/optical_data_hatch")))
            .register();

    public static final MachineDefinition CLEANING_CONFIGURATION_MAINTENANCE_HATCH = machine("cleaning_configuration_maintenance_hatch", "超净负荷调节自动维护仓", holder -> new CCMHatchPartMachine(holder, CMHatchPartMachine.DUMMY_CLEANROOM))
            .langValue("Cleanroom Load Regulating Auto Maintenance Hatch")
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .ruleTooltips(GTORules.CONFIGURABLE_MAINTENANCE_MAX, GTORules.CONFIGURABLE_MAINTENANCE_MIN)
            .notAllowSharedTooltips()
            .tips(CCMHatchPartMachine.tips(CMHatchPartMachine.DUMMY_CLEANROOM))
            .renderer(() -> new MaintenanceHatchPartRenderer(5, GTCEu.id("block/machine/part/maintenance.cleaning")))
            .register();

    public static final MachineDefinition STERILE_CONFIGURATION_CLEANING_MAINTENANCE_HATCH = machine("sterile_configuration_cleaning_maintenance_hatch", "无菌负荷调节自动维护仓", holder -> new CCMHatchPartMachine(holder, CMHatchPartMachine.STERILE_DUMMY_CLEANROOM))
            .langValue("Sterile Load Regulating Auto Maintenance Hatch")
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .ruleTooltips(GTORules.CONFIGURABLE_MAINTENANCE_MAX, GTORules.CONFIGURABLE_MAINTENANCE_MIN)
            .notAllowSharedTooltips()
            .tips(CCMHatchPartMachine.tips(CMHatchPartMachine.STERILE_DUMMY_CLEANROOM))
            .renderer(() -> new MaintenanceHatchPartRenderer(9, GTOCore.id("block/machine/part/maintenance.sterile_cleaning")))
            .register();

    public static final MachineDefinition LAW_CONFIGURATION_CLEANING_MAINTENANCE_HATCH = machine("law_configuration_cleaning_maintenance_hatch", "绝对洁净负荷调节自动维护仓", holder -> new CCMHatchPartMachine(holder, CMHatchPartMachine.LAW_DUMMY_CLEANROOM))
            .langValue("Absolute Clean Load Regulating Auto Maintenance Hatch")
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .ruleTooltips(GTORules.CONFIGURABLE_MAINTENANCE_MAX, GTORules.CONFIGURABLE_MAINTENANCE_MIN)
            .notAllowSharedTooltips()
            .tips(CCMHatchPartMachine.tips(CMHatchPartMachine.LAW_DUMMY_CLEANROOM))
            .renderer(() -> new MaintenanceHatchPartRenderer(12, GTOCore.id("block/machine/part/maintenance.law_cleaning")))
            .register();

    public static final MachineDefinition GRAVITY_HATCH = machine("gravity_hatch", "重力控制维护仓", GravityHatchPartMachine::new)
            .langValue("Gravity Maintenance Hatch")
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .notAllowSharedTooltips()
            .renderer(() -> new MaintenanceHatchPartRenderer(8, GTCEu.id("block/machine/part/maintenance.full_auto")))
            .register();

    public static final MachineDefinition GRAVITY_CONFIGURATION_HATCH = machine("gravity_configuration_hatch", "重力负荷调节自动维护仓", CGCHatchPartMachine::new)
            .langValue("Gravity Load Regulating Auto Maintenance Hatch")
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .ruleTooltips(GTORules.CONFIGURABLE_MAINTENANCE_MAX, GTORules.CONFIGURABLE_MAINTENANCE_MIN)
            .tips(CGCHatchPartMachine.tips())
            .notAllowSharedTooltips()
            .renderer(() -> new MaintenanceHatchPartRenderer(10, GTCEu.id("block/machine/part/maintenance.full_auto")))
            .register();

    public static final MachineDefinition VACUUM_HATCH = machine("vacuum_hatch", "真空维护仓", VacuumHatchPartMachine::new)
            .langValue("Vacuum Maintenance Hatch")
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .tips(Tips.stat(Component.translatable("gtocore.recipe.vacuum.tier", 4)))
            .notAllowSharedTooltips()
            .renderer(() -> new MaintenanceHatchPartRenderer(4, GTCEu.id("block/machine/part/maintenance.full_auto")))
            .register();

    public static final MachineDefinition VACUUM_CONFIGURATION_HATCH = machine("vacuum_configuration_hatch", "真空负荷调节自动维护仓", CVCHatchPartMachine::new)
            .langValue("Vacuum Load Regulating Auto Maintenance Hatch")
            .allRotation()
            .abilities(PartAbility.MAINTENANCE)
            .ruleTooltips(GTORules.CONFIGURABLE_MAINTENANCE_MAX, GTORules.CONFIGURABLE_MAINTENANCE_MIN)
            .tips(CVCHatchPartMachine.tips())
            .notAllowSharedTooltips()
            .renderer(() -> new MaintenanceHatchPartRenderer(6,
                    GTCEu.id("block/machine/part/maintenance.full_auto")))
            .register();

    public static final MachineDefinition NEUTRON_SENSOR = machine("neutron_sensor", "中子传感器", SensorPartMachine::new)
            .tier(IV)
            .allRotation()
            .tips(GTOMachineTooltips.SensorTooltips)
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("neutron_sensor")
            .register();

    public static final MachineDefinition PH_SENSOR = machine("ph_sensor", "pH 传感器", SensorPartMachine::new)
            .langValue("pH Sensor")
            .tier(EV)
            .allRotation()
            .tips(GTOMachineTooltips.SensorTooltips)
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("neutron_sensor")
            .register();

    public static final MachineDefinition HEAT_SENSOR = machine("heat_sensor", "热传感器", SensorPartMachine::new)
            .tier(LV)
            .allRotation()
            .tips(GTOMachineTooltips.SensorTooltips)
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("neutron_sensor")
            .register();

    public static final MachineDefinition ION_ACTIVITY_SENSOR = machine("ion_activity_sensor", "离子活度传感器", SensorPartMachine::new)
            .tier(LuV)
            .allRotation()
            .tips(GTOMachineTooltips.SensorTooltips)
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("neutron_sensor")
            .register();
    public static final MachineDefinition SEMIPERMEABLE_MEMBRANE_HATCH = machine("semipermeable_membrane_hatch", "半透膜仓", SemipermeableMembraneHatch::new)
            .tier(IV)
            .allRotation()
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("radiation_hatch")
            .register();
    public static final MachineDefinition ADVANCED_SEMIPERMEABLE_MEMBRANE_HATCH = machine("advanced_semipermeable_membrane_hatch", "高级半透膜仓", AdvancedSemipermeableMembraneHatch::new)
            .langValue("Advanced Ion Membrane Hatch")
            .tier(UHV)
            .allRotation()
            .tips(GTOMachineTooltips.AdvancedMembraneHatchTooltips)
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("radiation_hatch")
            .register();
    public static final MachineDefinition TISSUE_SENSOR = machine("tissue_sensor", "组织传感器", SensorPartMachine::new)
            .tier(ZPM)
            .allRotation()
            .tips(GTOMachineTooltips.SensorTooltips)
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("neutron_sensor")
            .register();

    public static final MachineDefinition GRIND_BALL_HATCH = machine("grind_ball_hatch", "研磨球仓", BallHatchPartMachine::new)
            .tier(IV)
            .allRotation()
            .notAllowSharedTooltips()
            .renderer(BallHatchRenderer::new)
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition RADIATION_HATCH = machine("radiation_hatch", "放射仓", RadiationHatchPartMachine::new)
            .tier(ZPM)
            .tips(GTOMachineTooltips.RadiationHatchTooltips)
            .notAllowSharedTooltips()
            .recipeType(GTORecipeTypes.RADIATION_HATCH_RECIPES)
            .allRotation()
            .abilities(GTOPartAbility.RADIATION_HATCH)
            .overlayTieredHullRenderer("radiation_hatch")
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition CREATIVE_RADIATION_HATCH = machine("creative_radiation_hatch", "创造放射仓", CreativeRadiationHatch::new)
            .tier(MAX)
            .tips(GTOMachineTooltips.RadiationHatchTooltips)
            .tooltipBuilder(GTMachines.CREATIVE_TOOLTIPS)
            .notAllowSharedTooltips()
            .recipeType(GTORecipeTypes.RADIATION_HATCH_RECIPES)
            .allRotation()
            .abilities(GTOPartAbility.RADIATION_HATCH)
            .overlayTieredHullRenderer("radiation_hatch")
            .allowCoverOnFront(false)
            .register();

    public static final MachineDefinition CREATIVE_HEAT_SOURCE = machine("creative_heat_source", "创造恒温热源", CreativeHeatProviderMachine::new)
            .tier(MAX)
            .allRotation()
            .overlayTieredHullRenderer("radiation_hatch")
            .tooltipBuilder(GTMachines.CREATIVE_TOOLTIPS)
            .allowCoverOnFront(false)
            .register();

    public static final MachineDefinition SPOOL_HATCH = machine("spool_hatch", "线轴仓", SpoolHatchPartMachine::new)
            .tier(IV)
            .allRotation()
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("radiation_hatch")
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition ROTOR_HATCH = machine("rotor_hatch", "转子仓", h -> new ItemPartMachine(h, 1, i -> TurbineRotorBehaviour.getBehaviour(i) != null))
            .tips(GTOMachineTooltips.RotorHatchTooltips)
            .tier(EV)
            .allRotation()
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("rotor_hatch")
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition PRIMITIVE_BLAST_FURNACE_HATCH = machine("primitive_blast_furnace_hatch", "土高炉仓", PrimitiveBlastFurnaceHatch::new)
            .allRotation()
            .notAllowSharedTooltips()
            .modelRenderer(() -> GTCEu.id("block/machine/part/primitive_blast_furnace_hatch"))
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition VAULT_HATCH = machine("vault_hatch", "保险库仓", MEStorageHatch::new)
            .allRotation()
            .tips(GTOMachineTooltips.VaultHatchTooltips)
            .tier(ULV)
            .overlayTieredHullRenderer("vault_hatch")
            .register();

    public static final MachineDefinition BLOCK_BUS = machine("block_bus", "方块总线", BlockBusPartMachine::new)
            .tier(LuV)
            .allRotation()
            .notAllowSharedTooltips()
            .renderer(() -> new OverlayTieredMachineRenderer(LuV, GTCEu.id("block/machine/part/item_bus.import")))
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition LENS_HOUSING = machine("lens_housing", "透镜仓", h -> new ItemPartMachine(h, 1, i -> i.is(Tags.LENSES)))
            .tier(EV)
            .allRotation()
            .notAllowSharedTooltips()
            .renderer(() -> new OverlayTieredMachineRenderer(EV, GTCEu.id("block/machine/part/item_bus.import")))
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition LENS_INDICATOR_HATCH = machine("lens_indicator_hatch", "透镜指示仓", IndicatorHatchPartMachine::new)
            .tier(HV)
            .allRotation()
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("neutron_sensor")
            .register();

    public static final MachineDefinition DEGASSING_CONTROL_HATCH = machine("degassing_control_hatch", "脱气控制仓", IndicatorHatchPartMachine::new)
            .tier(LuV)
            .allRotation()
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("neutron_sensor")
            .register();

    public static final MachineDefinition CATALYST_HATCH = machine("catalyst_hatch", "催化剂仓", h -> new CatalystHatchPartMachine(h, 2))
            .tier(MV)
            .tips(GTOMachineTooltips.CatalystHatchTooltips)
            .allRotation()
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("catalyst_hatch")
            .abilities(GTOPartAbility.CATALYST_HATCH)
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition ADVANCED_CATALYST_HATCH = machine("advanced_catalyst_hatch", "进阶催化剂仓", h -> new CatalystHatchPartMachine(h, 7))
            .tier(IV)
            .tips(GTOMachineTooltips.CatalystHatchTooltips)
            .allRotation()
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("catalyst_hatch")
            .abilities(GTOPartAbility.CATALYST_HATCH)
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition MACHINE_ACCESS_INTERFACE = machine("machine_access_interface", "机器访问接口", MachineAccessInterfacePartMachine::new)
            .tier(IV)
            .allRotation()
            .notAllowSharedTooltips()
            .renderer(() -> new OverlayTieredMachineRenderer(IV, GTCEu.id("block/machine/part/data_access_hatch")))
            .register();

    public static final MachineDefinition MACHINE_ACCESS_TERMINAL = machine("machine_access_terminal", "机器访问终端", MachineAccessTerminalPartMachine::new)
            .tier(UEV)
            .allRotation()
            .notAllowSharedTooltips()
            .renderer(() -> new OverlayTieredMachineRenderer(UEV, GTCEu.id("block/machine/part/data_access_hatch")))
            .register();

    public static final MachineDefinition MACHINE_ACCESS_LINK = machine("machine_access_link", "机器访问链接仓", MachineAccessLinkPartMachine::new)
            .tier(UIV)
            .allRotation()
            .notAllowSharedTooltips()
            .renderer(() -> new OverlayTieredMachineRenderer(UIV, GTCEu.id("block/machine/part/data_access_hatch")))
            .register();

    public static final MachineDefinition THERMAL_CONDUCTOR_HATCH = machine("thermal_conductor_hatch", "导热剂仓", ThermalConductorHatchPartMachine::new)
            .tier(LuV)
            .allRotation()
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("neutron_sensor")
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition INFINITE_PARALLEL_HATCH = machine("infinite_parallel_hatch", "无限并行控制仓", h -> new ParallelHatchPartMachine(h, -1))
            .langValue("Infinite Parallel Control Hatch")
            .tier(MAX)
            .allRotation()
            .abilities(PARALLEL_HATCH)
            .attribute(GTOAttributes.ORDER_PARALLEL_NUMBER, Tips.stat(StatKind.PARALLEL, StatKind.number(IParallelMachine.MAX_PARALLEL)))
            .notAllowSharedTooltips()
            .workableTieredHullRenderer(GTCEu.id("block/machines/parallel_hatch"))
            .register();

    public static final MachineDefinition INFINITE_WATER_HATCH = machine("infinite_water_hatch", "无限水仓", InfiniteWaterHatchPartMachine::new)
            .tier(IV)
            .allRotation()
            .abilities(PartAbility.IMPORT_FLUIDS)
            .tips(Tips.stat(Component.translatable("gtceu.part_sharing.enabled")))
            .renderer(() -> new OverlayTieredMachineRenderer(IV, GTCEu.id("block/machine/part/reservoir_hatch")))
            .register();

    public static final MachineDefinition INFINITE_INTAKE_HATCH = machine("infinite_intake_hatch", "无限进气仓", InfiniteIntakeHatchPartMachine::new)
            .tier(ULV)
            .allRotation()
            .abilities(PartAbility.IMPORT_FLUIDS)
            .tips(Tips.stat(Component.translatable("gtceu.part_sharing.enabled")))
            .overlayTieredHullRenderer("intake_hatch")
            .register();

    public static final MachineDefinition HUGE_ITEM_IMPORT_BUS = machine("huge_item_import_bus", "巨型输入总线", HugeBusPartMachine::new)
            .tier(ZPM)
            .langValue("Huge Input Bus")
            .allRotation()
            .abilities(PartAbility.IMPORT_ITEMS, GTOPartAbility.ITEMS_INPUT_BUS)
            .tips(Tips.stat(Component.translatable("gtceu.part_sharing.enabled")))
            .tooltipBuilder(GTMachineUtils.CHEST_TOOLTIPS)
            .renderer(() -> new OverlayTieredMachineRenderer(ZPM, GTCEu.id("block/machine/part/item_bus.import")))
            .register();

    public static final MachineDefinition VOID_OUTPUT_BUS = machine("void_output_bus", "虚空输出总线", VoidOutputBusPartMachine::new)
            .tier(LV)
            .allRotation()
            .abilities(PartAbility.EXPORT_ITEMS)
            .tips(Tips.stat(Component.translatable("gtceu.part_sharing.enabled")))
            .overlayTieredHullRenderer("void_bus")
            .register();

    public static final MachineDefinition VOID_OUTPUT_HATCH = machine("void_output_hatch", "虚空输出仓", VoidOutputHatchPartMachine::new)
            .tier(LV)
            .allRotation()
            .abilities(PartAbility.EXPORT_FLUIDS)
            .tips(Tips.stat(Component.translatable("gtceu.part_sharing.enabled")))
            .overlayTieredHullRenderer("void_hatch")
            .register();

    public static final MachineDefinition FILTER_VOID_OUTPUT_BUS = machine("filter_void_output_bus", "过滤虚空输出总线", FilterVoidOutputBusPartMachine::new)
            .tier(MV)
            .allRotation()
            .abilities(PartAbility.EXPORT_ITEMS)
            .tips(Tips.stat(Component.translatable("gtceu.part_sharing.enabled")))
            .overlayTieredHullRenderer("void_bus")
            .register();

    public static final MachineDefinition FILTER_VOID_OUTPUT_HATCH = machine("filter_void_output_hatch", "过滤虚空输出仓", FilterVoidOutputHatchPartMachine::new)
            .tier(MV)
            .allRotation()
            .abilities(PartAbility.EXPORT_FLUIDS)
            .tips(Tips.stat(Component.translatable("gtceu.part_sharing.enabled")))
            .overlayTieredHullRenderer("void_hatch")
            .register();

    public static final MachineDefinition TAG_FILTER_VOID_OUTPUT_BUS = machine("tag_filter_void_output_bus", "标签过滤虚空输出总线", TagFilterVoidOutputBusPartMachine::new)
            .tier(HV)
            .allRotation()
            .abilities(PartAbility.EXPORT_ITEMS)
            .tips(Tips.stat(Component.translatable("gtceu.part_sharing.enabled")))
            .overlayTieredHullRenderer("void_bus")
            .register();

    public static final MachineDefinition TAG_FILTER_VOID_OUTPUT_HATCH = machine("tag_filter_void_output_hatch", "标签过滤虚空输出仓", TagFilterVoidOutputHatchPartMachine::new)
            .tier(HV)
            .allRotation()
            .abilities(PartAbility.EXPORT_FLUIDS)
            .tips(Tips.stat(Component.translatable("gtceu.part_sharing.enabled")))
            .overlayTieredHullRenderer("void_hatch")
            .register();

    public static final MachineDefinition STEAM_FLUID_INPUT_HATCH = machine("steam_fluid_input_hatch", "蒸汽流体输入仓", holder -> new SteamFluidHatchPartMachine(holder, IO.IN))
            .langValue("Fluid Input Hatch (Steam)")
            .allRotation()
            .abilities(GTOPartAbility.STEAM_IMPORT_FLUIDS)
            .tips(Tips.feature(Component.translatable("gtceu.machine.fluid_hatch.import.tooltip")))
            .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.fluid_storage_capacity", FormattingUtil.formatNumbers(16000))))
            .renderer(() -> new OverlaySteamMachineRenderer(GTCEu.id("block/machine/part/fluid_hatch.import")))
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition STEAM_FLUID_OUTPUT_HATCH = machine("steam_fluid_output_hatch", "蒸汽流体输出仓", holder -> new SteamFluidHatchPartMachine(holder, IO.OUT))
            .langValue("Fluid Output Hatch (Steam)")
            .allRotation()
            .abilities(GTOPartAbility.STEAM_EXPORT_FLUIDS)
            .tips(Tips.feature(Component.translatable("gtceu.machine.fluid_hatch.export.tooltip")))
            .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.fluid_storage_capacity", FormattingUtil.formatNumbers(16000))))
            .renderer(() -> new OverlaySteamMachineRenderer(GTCEu.id("block/machine/part/fluid_hatch.export")))
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition STEAM_VENT_HATCH = machine("steam_vent_hatch", "蒸汽排气仓", SteamVentHatchMachine::new)
            .allRotation()
            .notAllowSharedTooltips()
            .renderer(() -> new OverlaySteamMachineRenderer(GTOCore.id("block/machine/part/" + "vent_hatch")))
            .langValue("Steam Vent Hatch")
            .register();

    public static final MachineDefinition WIRELESS_DATA_HATCH_TRANSMITTER = machine("wireless_data_transmitter_hatch", "无线光学数据源仓", (holder) -> new WirelessOpticalDataHatchMachine(holder, true))
            .allRotation()
            .abilities(PartAbility.OPTICAL_DATA_TRANSMISSION)
            .renderer(() -> new OverlayTieredMachineRenderer(UV, GTCEu.id("block/machine/part/optical_data_hatch")))
            .tips(Tips.feature(Component.translatable("gtceu.machine.data_transmitter_hatch.tooltip")), Tips.requirement(Component.translatable("gtocore.machine.wireless_data_transmitter_hatch.tooltip.0")))
            .notAllowSharedTooltips()
            .tier(UV)
            .register();

    public static final MachineDefinition WIRELESS_DATA_HATCH_RECEIVER = machine("wireless_data_receiver_hatch", "无线光学数据靶仓", (holder) -> new WirelessOpticalDataHatchMachine(holder, false))
            .allRotation()
            .abilities(PartAbility.OPTICAL_DATA_RECEPTION)
            .renderer(() -> new OverlayTieredMachineRenderer(UV, GTCEu.id("block/machine/part/optical_data_hatch")))
            .tips(Tips.feature(Component.translatable("gtceu.machine.data_receiver_hatch.tooltip")), Tips.requirement(Component.translatable("gtocore.machine.wireless_data_receiver_hatch.tooltip.0")))
            .notAllowSharedTooltips()
            .tier(UV)
            .register();

    public static final MachineDefinition WIRELESS_NETWORK_COMPUTATION_HATCH_TRANSMITTER = machine("wireless_network_computation_transmitter_hatch", "无线网络算力源仓", (holder) -> new WirelessNetworkComputationHatchMachine(holder, true))
            .allRotation()
            .abilities(PartAbility.COMPUTATION_DATA_TRANSMISSION)
            .renderer(() -> new OverlayTieredMachineRenderer(UEV, GTCEu.id("block/machine/part/computation_data_hatch")))
            .tier(UEV)
            .register();

    public static final MachineDefinition WIRELESS_NETWORK_COMPUTATION_HATCH_RECEIVER = machine("wireless_network_computation_receiver_hatch", "无线网络算力靶仓", (holder) -> new WirelessNetworkComputationHatchMachine(holder, false))
            .allRotation()
            .abilities(PartAbility.COMPUTATION_DATA_RECEPTION)
            .renderer(() -> new OverlayTieredMachineRenderer(UEV, GTCEu.id("block/machine/part/computation_data_hatch")))
            .tier(UEV)
            .register();

    public static final MachineDefinition WIRELESS_ENERGY_INTERFACE_HATCH = machine("wireless_energy_interface_hatch", "无线能源接口仓", WirelessEnergyInterfacePartMachine::new)
            .allRotation()
            .renderer(() -> new OverlayTieredMachineRenderer(MAX, GTCEu.id("block/machine/part/energy_hatch.input")))
            .tier(MAX)
            .register();

    public static final MachineDefinition MIRROR_HATCH = machine("mirror_hatch", "IO镜像仓", MirrorHatchPartMachine::new)
            .langValue("IO Mirror Hatch")
            .tier(HV)
            .allRotation()
            .abilities(PartAbility.IMPORT_ITEMS, PartAbility.IMPORT_FLUIDS, PartAbility.EXPORT_FLUIDS, PartAbility.EXPORT_ITEMS)
            .tips(GTOMachineTooltips.MirrorHatchTooltips)
            .renderer(() -> new OverlayTieredMachineRenderer(HV, GTCEu.id("block/machine/part/dual_hatch.import")))
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition TESSERACT_GENERATOR = blockEntityMachine("tesseract_generator", "超立方体发生器", TesseractMachine::new, TesseractBlockEntity::new)
            .allRotation()
            .tips(GTOMachineTooltips.HyperCubeMachineTooltips)
            .modelRenderer(() -> GTOCore.id("block/machine/tesseract_generator"))
            .tier(HV)
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition ADVANCED_TESSERACT_GENERATOR = blockEntityMachine("advanced_tesseract_generator", "进阶超立方体发生器", AdvancedTesseractMachine::new, TesseractBlockEntity::new)
            .allRotation()
            .tips(GTOMachineTooltips.AdvancedHyperCubeMachineTooltips)
            .modelRenderer(() -> GTOCore.id("block/machine/tesseract_generator"))
            .tier(IV)
            .allowCoverOnFront(true)
            .register();

    public static final MachineDefinition INDUSTRIAL_PLATFORM_DEPLOYMENT_TOOLS = machine("industrial_platform_deployment_tools", "工业平台展开工具", PlatformDeploymentMachine::new)
            .tips(GTOMachineTooltips.IndustrialPlatformDeploymentToolsTooltips)
            .nonYAxisRotation()
            .workableManaTieredHullRenderer(2, GTCEu.id("block/multiblock/fusion_reactor"))
            .register();

    public static final MachineDefinition VILLAGE_TRADING_STATION = machine("village_trading_station", "村民交易站", VillageTradingStationMachine::new)
            .recipeTypes(GTRecipeTypes.DUMMY_RECIPES)
            .tips(GTOMachineTooltips.VillageTradingStationTooltips)
            .nonYAxisRotation()
            .modelRenderer(() -> GTOCore.id("block/machine/village_trading_station"))
            .register();

    public static final MachineDefinition TRAVEL_ANCHOR = machine("travel_anchor", "旅行锚", TravelAnchorMachine::new)
            .noneRotation()
            .tips(GTOMachineStories.travelAnchorTooltips)
            .renderer(TravelAnchorRenderer::new)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition[] TRADING_STATION = registerTieredMachines("trading_station", tier -> "泛银河系格雷科技贸易站 " + "Tier " + tier, TradingStationMachine::new,
            (tier, builder) -> builder
                    .langValue("Pan-Galactic Gray Technology Trading Station " + "Tier " + tier)
                    .tips(GTOMachineTooltips.PanGalaxyGregTechTradingStationTooltips)
                    .nonYAxisRotation()
                    .modelRenderer(() -> GTOCore.id("block/machine/trading_station"))
                    .register(),
            GTValues.tiersBetween(1, 8));

    public static final MachineDefinition CRAFTING_STATION = machine("crafting_station", "合成站", CraftingStationMachine::new)
            .langValue("Crafting Station")
            .nonYAxisRotation()
            .register();

    private static final VoxelShape SLOT_MACHINE_SHAPE = Shapes.or(
            Shapes.box(0, 0, 0, 1, 2 / 16.0, 1),
            Shapes.box(1 / 16.0, 2 / 16.0, 1 / 16.0, 15 / 16.0, 17 / 16.0, 15 / 16.0),
            Shapes.box(1.75 / 16.0, 15.9 / 16.0, -0.25 / 16.0, 14.25 / 16.0, 16.9 / 16.0, 0.7 / 16.0),
            Shapes.box(1.75 / 16.0, 3.1 / 16.0, -0.25 / 16.0, 14.25 / 16.0, 4.1 / 16.0, 0.7 / 16.0),
            Shapes.box(1.25 / 16.0, 3.1 / 16.0, -0.25 / 16.0, 2.25 / 16.0, 16.9 / 16.0, 0.7 / 16.0),
            Shapes.box(13.75 / 16.0, 3.1 / 16.0, -0.25 / 16.0, 14.75 / 16.0, 16.9 / 16.0, 0.7 / 16.0),
            Shapes.box(2 / 16.0, 4 / 16.0, 0.3 / 16.0, 14 / 16.0, 1, 1.3 / 16.0),
            Shapes.box(1 / 16.0, 2 / 16.0, 0.5 / 16.0, 15 / 16.0, 4 / 16.0, 1 / 16.0),
            Shapes.box(9 / 16.0, 2.4 / 16.0, -0.05 / 16.0, 13 / 16.0, 3.9 / 16.0, 0.5 / 16.0),
            Shapes.box(4.5 / 16.0, 2.4 / 16.0, 0, 8 / 16.0, 3.9 / 16.0, 0.5 / 16.0),
            Shapes.box(1 / 16.0, 17 / 16.0, 1 / 16.0, 15 / 16.0, 23 / 16.0, 15 / 16.0),
            Shapes.box(1.25 / 16.0, 17.75 / 16.0, -0.5 / 16.0, 14.75 / 16.0, 21.75 / 16.0, 0.6 / 16.0),
            Shapes.box(0.5 / 16.0, 23 / 16.0, 0.5 / 16.0, 15.5 / 16.0, 24.5 / 16.0, 15.5 / 16.0));

    public static final MachineDefinition SLOT_MACHINE = machine("slot_machine", "老虎机", holder -> new SlotMachine(holder, SlotMachineRules.CLASSIC))
            .langValue("Slot Machine")
            .tips(GTOMachineTooltips.SlotMachineTooltips)
            .nonYAxisRotation()
            .modelRenderer(() -> GTOCore.id("block/machine/slot_machine"))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition WIDE_SLOT_MACHINE = machine("wide_slot_machine", "宽幅老虎机", holder -> new SlotMachine(holder, SlotMachineRules.WIDE))
            .langValue("Wide Slot Machine")
            .tips(GTOMachineTooltips.WideSlotMachineTooltips)
            .nonYAxisRotation()
            .modelRenderer(() -> GTOCore.id("block/machine/slot_machine"))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition JUST_GET_10 = machine("just_get_10_game_machine", "合成UHV游戏机", JustGet10Machine::new)
            .langValue("Just Get UHV Game Machine")
            .tips(GTOMachineTooltips.JustGet10MachineTooltips)
            .nonYAxisRotation()
            .renderer(() -> new CompositeMachineRenderer(GTOCore.id("block/machine/game/base"),
                    GTOCore.id("block/machine/game/just_get_10")))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition GAME_2048 = machine("game_2048_machine", "电路2048游戏机", Game2048Machine::new)
            .langValue("Circuit 2048 Game Machine")
            .tips(GTOMachineTooltips.Game2048MachineTooltips)
            .nonYAxisRotation()
            .renderer(() -> new CompositeMachineRenderer(GTOCore.id("block/machine/game/base"),
                    GTOCore.id("block/machine/game/game_2048")))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition GAME_24 = machine("game_24_machine", "24点游戏机", Game24Machine::new)
            .langValue("24 Game Machine")
            .tips(GTOMachineTooltips.Game24MachineTooltips)
            .nonYAxisRotation()
            .renderer(() -> new CompositeMachineRenderer(GTOCore.id("block/machine/game/base"),
                    GTOCore.id("block/machine/game/game_24")))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition NUMBER_PUZZLE = machine("number_puzzle_machine", "数字华容道游戏机", NumberPuzzleMachine::new)
            .langValue("Number Puzzle Game Machine")
            .tips(GTOMachineTooltips.NumberPuzzleTooltips)
            .nonYAxisRotation()
            .renderer(() -> new CompositeMachineRenderer(GTOCore.id("block/machine/game/base"),
                    GTOCore.id("block/machine/game/number_puzzle")))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition KLOTSKI = machine("klotski_machine", "经典华容道游戏机", KlotskiMachine::new)
            .langValue("Klotski Game Machine")
            .tips(GTOMachineTooltips.KlotskiTooltips)
            .nonYAxisRotation()
            .renderer(() -> new CompositeMachineRenderer(GTOCore.id("block/machine/game/base"),
                    GTOCore.id("block/machine/game/klotski")))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition TETRIS = machine("tetris_machine", "俄罗斯方块游戏机", TetrisMachine::new)
            .langValue("Tetris Game Machine")
            .tips(GTOMachineTooltips.TetrisTooltips)
            .nonYAxisRotation()
            .renderer(() -> new CompositeMachineRenderer(GTOCore.id("block/machine/game/base"),
                    GTOCore.id("block/machine/game/tetris")))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition SLIDEY = machine("slidey_machine", "土耳其方块游戏机", SlideyMachine::new)
            .langValue("Turkish Blocks Game Machine")
            .tips(GTOMachineTooltips.SlideyTooltips)
            .nonYAxisRotation()
            .renderer(() -> new CompositeMachineRenderer(GTOCore.id("block/machine/game/base"),
                    GTOCore.id("block/machine/game/slidey")))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition SUDOKU = machine("sudoku_machine", "数独游戏机", SudokuMachine::new)
            .langValue("Sudoku Game Machine")
            .tips(GTOMachineTooltips.SudokuTooltips)
            .nonYAxisRotation()
            .renderer(() -> new CompositeMachineRenderer(GTOCore.id("block/machine/game/base"),
                    GTOCore.id("block/machine/game/sudoku")))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition SOKOBAN = machine("sokoban_machine", "推箱子游戏机", SokobanMachine::new)
            .langValue("Sokoban Game Machine")
            .tips(GTOMachineTooltips.SokobanTooltips)
            .nonYAxisRotation()
            .renderer(() -> new CompositeMachineRenderer(GTOCore.id("block/machine/game/base"),
                    GTOCore.id("block/machine/game/sokoban")))
            .shape(SLOT_MACHINE_SHAPE)
            .blockProp(BlockBehaviour.Properties::noOcclusion)
            .register();

    public static final MachineDefinition MINESWEEPER_CORE = machine("minesweeper_core", "扫雷核心方块", MinesweeperCoreMachine::new)
            .langValue("Minesweeper Core")
            .tips(GTOMachineTooltips.MinesweeperCoreTooltips)
            .nonYAxisRotation()
            .modelRenderer(() -> GTOCore.id("block/machine/minesweeper_core"))
            .register();

    public static final MachineDefinition[] DIGITAL_MINER = registerTieredMachines("digital_miner", tier -> "%s数字型采矿机%s".formatted(GTOValues.VLVHCN[tier], VLVT[tier]), SingleDigitalMiner::new,
            (tier, builder) -> builder
                    .langValue("%s DIGITAL_MINER%s".formatted(VLVH[tier], VLVT[tier]))
                    .nonYAxisRotation()
                    .recipeType(GTORecipeTypes.DIGITAL_MINER_RECIPE)
                    .workableTieredHullRenderer(GTCEu.id("block/machines/miner"))
                    .tips(Tips.requirement(Component.translatable("gtceu.universal.tooltip.uses_per_tick", ElectricText.power(GTValues.VEX[tier - 1]))))
                    .tips(Tips.requirement(Component.translatable("gtceu.machine.miner.per_block", Math.pow(2, 1 - tier))))
                    .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.voltage_in", ElectricText.voltage(GTValues.VEX[tier], tier))))
                    .tips(Tips.stat(Component.translatable("gtceu.universal.tooltip.working_area_max", (int) (8 * Math.pow(2, tier)), (int) (8 * Math.pow(2, tier)))))
                    .register(),
            LV, MV, HV);

    public static final MachineDefinition EXHAUST_FAN = machine("exhaust_fan", "消声仓排气口", ExhaustFanMachine::new)
            .allRotation()
            .tip(TipRole.FEATURE, "连接到消声仓烟管，可将消声仓内的烟雾导出到此", "Connected to the exhaust pipe of the silencer, which can export the smoke in the silencer to this")
            .overlayTieredHullRenderer("rotor_hatch")
            .tier(0)
            .register();

    public static final MachineDefinition BEAM_ACCESS_HATCH = machine("beam_access_hatch", "光束接入仓", BeamAccessPartMachine::new)
            .allRotation()
            .tips(GTOMachineTooltipsA.BeamAccessHatchTooltips)
            .overlayTieredHullRenderer("neutron_sensor")
            .tier(UV)
            .register();

    public static final MachineDefinition CONNECTING_ROD_HATCH = machine("connecting_rod_hatch", "连接杆仓", ConnectingRodHatch::new)
            .tier(ZPM)
            .allRotation()
            .tips(GTOMachineTooltipsA.ConnectingRodHatchTooltips)
            .notAllowSharedTooltips()
            .overlayTieredHullRenderer("catalyst_hatch")
            .register();

    public static final MachineDefinition NEUTRON_IRRADIATION_HATCH = machine("neutron_irradiation_hatch", "中子辐照仓", h -> new NeutronIrradiationPartMachine(h, 16))
            .tier(IV)
            .tips(GTOMachineTooltipsA.NeutronIrradiationPartMachineTooltips)
            .notAllowSharedTooltips()
            .allRotation()
            .recipeTypes(GTORecipeTypes.NEUTRON_IRRADIATION_RECIPES)
            .overlayTieredHullRenderer("radiation_hatch")
            .register();
}

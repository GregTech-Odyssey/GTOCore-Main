package com.gtocore.data.techtree;

import com.gtocore.api.research.ResearchRequirements;
import com.gtocore.api.research.techtree.TechNode;
import com.gtocore.common.data.GTOBlocks;
import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.common.data.machines.MultiBlockD;

import com.gregtechceu.gtceu.common.data.GTItems;

import net.celsiusqc.ad_astra_rocketed.common.registry.ModItems;
import net.minecraft.world.level.ItemLike;

import static com.gtocore.api.research.ResearchTag.INTERSTELLAR_ENGINEERING;
import static com.gtocore.api.research.ResearchTag.MECHANICS;
import static com.gtocore.data.techtree.BaseNodes.eurekaRate1;

public final class SpaceNodes {

    public static final TechNode SuperRocketTech = BaseNodes.SpaceTree.builder("super_rocket_tech", "超级火箭技术", "Super Rocket Technology")
            .description("掌握超级火箭的设计与制造技术，实现更高效的太空运输与探索", "Master the design and manufacturing technology of super rockets, achieving more efficient space transportation and exploration")
            .icon(ModItems.TIER_7_ROCKET.get())
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(64 * 20 * 120L)
                            .setEureka(GTOMaterials.StellarEnergyRocketFuel, eurekaRate1)
                            .addMaterialNeeded(INTERSTELLAR_ENGINEERING, 180)
                            .build())
            .tier(2)
            .build();

    public static final TechNode SpaceElevator = BaseNodes.SpaceTree.builder("space_elevator", "太空电梯", "Space Elevator")
            .description("建造一条连接地球与太空的电梯，把手可摘星辰变为现实", "Build an elevator connecting the Earth and space, turning the dream of reaching the stars into reality")
            .icon(MultiBlockD.SPACE_ELEVATOR)
            .prerequisites(SuperRocketTech)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(64 * 20 * 1200L)
                            .addMaterialNeeded(INTERSTELLAR_ENGINEERING, 400)
                            .setEureka(GTItems.GRAVITATION_ENGINE, eurekaRate1)
                            .build())
            .tier(2)
            .build();

    public static final TechNode SpaceElevator2 = BaseNodes.SpaceTree.builder("space_elevator2", "太空电梯动力改良", "Space Elevator Power Improvement")
            .description("改良太空电梯的动力系统，实现更高效的能量传输与运输能力", "Improve the power system of the space elevator, achieving more efficient energy transmission and transportation capabilities")
            .icon(GTOBlocks.SPACE_ELEVATOR_POWER_MODULE_2)
            .prerequisites(SpaceElevator)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(512 * 20 * 1200L)
                            .addMaterialNeeded(INTERSTELLAR_ENGINEERING, 1920)
                            .setEureka(GTOBlocks.SPACE_ELEVATOR_POWER_MODULE_1, eurekaRate1)
                            .build())
            .tier(3)
            .build();

    public static final TechNode SpaceElevator3 = BaseNodes.SpaceTree.builder("space_elevator3", "太空电梯动力改良II", "Space Elevator Power Improvement II")
            .description("升级太空电梯的动力系统，实现更高效的能量传输与运输能力", "Upgrade the power system of the space elevator, achieving more efficient energy transmission and transportation capabilities")
            .icon(GTOBlocks.SPACE_ELEVATOR_POWER_MODULE_3)
            .prerequisites(SpaceElevator2)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(512 * 20 * 2400L)
                            .addMaterialNeeded(INTERSTELLAR_ENGINEERING, 7680)
                            .setEureka(GTOBlocks.SPACE_ELEVATOR_POWER_MODULE_2, eurekaRate1)
                            .build())
            .tier(3)
            .build();

    public static final TechNode SpaceElevator4 = BaseNodes.SpaceTree.builder("space_elevator4", "太空电梯动力改良III", "Space Elevator Power Improvement III")
            .description("我要是能乘坐在上面观光就好了", "I wish I could take a sightseeing ride on it")
            .icon(GTOBlocks.SPACE_ELEVATOR_POWER_MODULE_4)
            .prerequisites(SpaceElevator3)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(512 * 20 * 4800L)
                            .addMaterialNeeded(INTERSTELLAR_ENGINEERING, 15360)
                            .setEureka(GTOBlocks.SPACE_ELEVATOR_POWER_MODULE_3, eurekaRate1)
                            .build())
            .tier(4)
            .build();

    public static final TechNode SpaceElevator5 = BaseNodes.SpaceTree.builder("space_elevator5", "太空电梯动力改良IV", "Space Elevator Power Improvement IV")
            .description("全GTO寰宇重工最快的电梯！", "The fastest elevator in the entire GTO Universal Heavy Industries!")
            .icon(GTOBlocks.SPACE_ELEVATOR_POWER_MODULE_5)
            .prerequisites(SpaceElevator4)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(512 * 20 * 9600L)
                            .addMaterialNeeded(INTERSTELLAR_ENGINEERING, 25600)
                            .setEureka(GTOBlocks.SPACE_ELEVATOR_POWER_MODULE_4, eurekaRate1)
                            .build())
            .tier(4)
            .build();

    public static final TechNode SpaceProbeSurfaceReception = BaseNodes.SpaceTree.builder("space_probe_surface_reception", "空间探测器表面接收技术", "Space Probe Surface Reception Technology")
            .description("将空间中杂乱的辐射能量进行收集与转换，转化为可用的资源", "Collect and convert the chaotic radiation energy in space into usable resources")
            .icon(MultiBlockD.SPACE_PROBE_SURFACE_RECEPTION)
            .prerequisites(SpaceElevator5)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(1024 * 20 * 4800L)
                            .addMaterialNeeded(INTERSTELLAR_ENGINEERING, 16000)
                            .addMaterialNeeded(MECHANICS, 128)
                            .setEureka(GTOBlocks.COSMIC_DETECTION_RECEIVER_MATERIAL_RAY_ABSORBING_ARRAY, eurekaRate1)
                            .build())
            .tier(4)
            .build();

    public static final TechNode HumusSoilAccelerator = sampleResearch("humus_soil_accelerator", "腐殖土加速器", "Humus Soil Accelerator",
            "扫描地球地质样本，解锁腐殖土加速器的组装配方。",
            "Scan an Earth Geological Sample to unlock the Humus Soil Accelerator recipe in the Assembler.",
            GTOItems.EARTH_GEOLOGICAL_SAMPLE);

    public static final TechNode LunarBauxite = sampleResearch("lunar_bauxite_cracking", "铝土浆液快速裂化", "Rapid Bauxite Slurry Cracking",
            "裂化机设为 25 号电路，铝土浆液裂化耗时减半。",
            "Use circuit 25 in the cracking unit to halve the time needed to crack bauxite slurry.",
            GTOItems.LUNAR_HIGHLAND_SAMPLE);

    public static final TechNode LunarGlass = sampleResearch("lunar_borosilicate", "硼硅玻璃快速混合", "Rapid Borosilicate Mixing",
            "搅拌机设为 25 号电路，混合硼硅玻璃粉耗时减半。",
            "Use circuit 25 in the mixer to halve the mixing time for borosilicate glass dust.",
            GTOItems.LUNAR_WASTELAND_SAMPLE);

    public static final TechNode LunarRutile = sampleResearch("lunar_ilmenite_reduction", "焦煤还原钛铁矿", "Ilmenite Reduction with Coke",
            "反应炉用焦煤粉代替碳粉，加快钛铁矿还原。",
            "Use coke dust in place of carbon dust to reduce ilmenite faster in the reaction furnace.",
            GTOItems.LUNAR_DEEPSLATE_SAMPLE);

    public static final TechNode MartianFluorochemistry = sampleResearch("martian_fluorochemistry", "四氟乙烯直接合成", "Direct Tetrafluoroethylene Synthesis",
            "大型化学反应釜设为 25 号电路，用甲烷一步合成四氟乙烯。",
            "Use circuit 25 in a large chemical reactor to make tetrafluoroethylene from methane in one step at EV voltage.",
            GTOItems.MARTIAN_SAND_SAMPLE);

    public static final TechNode MartianScheelite = sampleResearch("martian_scheelite_leaching", "白钨矿快速浸出", "Rapid Scheelite Leaching",
            "化学反应釜用盐酸浸出白钨矿粉，比化学浸洗机省时三分之一。",
            "Leach scheelite dust with hydrochloric acid in a chemical reactor in two thirds of the chemical bath time.",
            GTOItems.MARTIAN_ROCK_SAMPLE);

    public static final TechNode MartianCryogenics = sampleResearch("martian_cryogenics", "常压气体液化", "Direct Gas Liquefaction",
            "真空冷冻机可直接液化氮气和氧气，无需压缩。",
            "Liquefy nitrogen and oxygen in a vacuum freezer without compressing them first.",
            GTOItems.MARTIAN_SNOW_SAMPLE);

    public static final TechNode OrbitalPTFE = sampleResearch("orbital_ptfe", "四氟乙烯快速聚合", "Rapid Tetrafluoroethylene Polymerization",
            "聚合反应器设为 25 号电路。用氧气聚合四氟乙烯，耗时减半。",
            "Use circuit 25 in the polymerization reactor to halve the time needed to make PTFE with oxygen.",
            GTOItems.ORBITAL_PTFE_SAMPLE);

    public static final TechNode OrbitalTrichlorosilane = sampleResearch("orbital_trichlorosilane", "高纯三氯硅烷快速合成", "Rapid High-Purity Trichlorosilane Synthesis",
            "化学反应釜设为 25 号电路，合成高纯三氯硅烷耗时减半。",
            "Use circuit 25 in the chemical reactor to halve the time needed to make high-purity trichlorosilane.",
            GTOItems.ORBITAL_TRICHLOROSILANE_SAMPLE);

    public static final TechNode OrbitalYttrium = sampleResearch("orbital_yttrium", "选择性分离氧化钇", "Selective Yttrium Oxide Separation",
            "化学反应釜设为 25 号电路。用草酸分离铽-钬氧化物溶液，固定产出 5 份氧化钇粉。",
            "Use circuit 25 in the chemical reactor. Oxalic acid extracts five units of yttrium oxide dust per batch of Tb-Ho oxides solution.",
            GTOItems.ORBITAL_YTTRIUM_SAMPLE);

    public static final TechNode OrbitalYBCO = sampleResearch("orbital_ybco", "钇钡铜氧快速烧结", "Rapid YBCO Sintering",
            "电弧炉改用液氧，烧结钇钡铜氧化物耗时减半。",
            "Use liquid oxygen in the arc furnace to halve the sintering time for yttrium barium cuprate.",
            GTOItems.ORBITAL_YBCO_SAMPLE);

    public static final TechNode IoWasteRecovery = sampleResearch("io_waste_recovery", "核废料批量回收", "Bulk Nuclear Waste Recovery",
            "将 9 份核废料压成一块，再用离心机回收 6 种金属粉各 1 份。",
            "Compress nine units of nuclear waste into a block. Centrifuge it to recover one full dust of each of six elements.",
            GTOItems.IO_WASTE_SAMPLE);

    public static final TechNode OrbitalCrystalGrowth = sampleResearch("orbital_crystal_growth", "晶种快速生长", "Rapid Seeded Crystal Growth",
            "洁净室内的高压釜改用铕粒和絮凝水，晶体芯片原料的生长时间减半。",
            "Use a europium nugget and flocculent water in a cleanroom autoclave to grow a raw crystal chip in half the time.",
            GTOItems.ORBITAL_CRYSTAL_SAMPLE);

    public static final TechNode GlacioCoolant = sampleResearch("glacio_coolant", "多氯联苯冷却液直配", "Direct PCB Coolant Mixing",
            "化学反应釜用蓝金石粉、蒸馏水和多氯联苯直接配制 4000 mB 冷却液。",
            "Mix lazurite dust, distilled water and polychlorinated biphenyl in a chemical reactor to make 4,000 mB of PCB coolant in one step.",
            GTOItems.GLACIO_COOLANT_SAMPLE);

    public static final TechNode GlacioFiber = sampleResearch("glacio_fiber", "光纤涂覆与光缆组装", "Integrated Optical Cable Assembly",
            "超净间内的精密组装机可在组装光缆时直接涂覆 8 根简易光纤粗坯。",
            "Coat eight rough optical fibers and assemble an optical cable in one pass in a cleanroom precision assembler.",
            GTOItems.GLACIO_FIBER_SAMPLE);

    public static final TechNode JupiterAir = sampleResearch("jupiter_air_collection", "木星浅层大气采集", "Jovian Upper Atmosphere Collection",
            "太空电梯资源采集模块可用 28 号电路和 16 架太空无人机采集木星空气。",
            "Use circuit 28 and 16 space drones in the space elevator resource collection module to collect Jupiter air.",
            GTOItems.JUPITER_AIR_SAMPLE);

    public static final TechNode BarnardSealing = sampleResearch("barnard_sealing", "电信号培养皿一体组装", "Integrated Wired Petri Dish Assembly",
            "无菌超净间内的精密组装机可直接将普通培养皿制成电信号培养皿。",
            "Use a precision assembler in a sterile cleanroom to make wired Petri dishes directly from ordinary Petri dishes.",
            GTOItems.BARNARD_IRRADIATED_SAMPLE);

    private SpaceNodes() {}

    private static TechNode sampleResearch(String id, String cn, String en, String cnDesc, String enDesc, ItemLike sample) {
        return BaseNodes.SpaceTree.builder(id, cn, en)
                .description(cnDesc, enDesc)
                .icon(sample)
                .requirements(new ResearchRequirements.Builder()
                        .setCWUNeeded(32 * 20 * 120L)
                        .setEureka(sample, 1.0f)
                        .build())
                .build();
    }

    public static void init() {}
}

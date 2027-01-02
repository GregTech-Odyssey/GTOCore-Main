package com.gtocore.data.quest.chapter;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMachines;
import com.gtocore.common.data.machines.GCYMMachines;
import com.gtocore.common.data.machines.GeneratorMultiblock;
import com.gtocore.common.data.machines.ManaMachine;
import com.gtocore.common.data.machines.MultiBlockD;
import com.gtocore.data.quest.QuestTextures;

import com.gtolib.api.quest.Quest;
import com.gtolib.api.quest.QuestChapter;
import com.gtolib.api.quest.QuestImage;
import com.gtolib.api.quest.QuestShape;
import com.gtolib.api.quest.task.Task;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;

import net.minecraft.world.item.Items;

import static com.gtolib.api.quest.QuestStyle.*;

public final class GeneratorChapter {

    public static final QuestChapter CHAPTER = QuestChapter.of("generator", c -> c
            .title("发电线路")
            .subtitle("Power Generation Guide")
            .icon(GTItems.ULTIMATE_BATTERY));

    public static final Quest ULV_THERMAL_GENERATOR = CHAPTER.quest("ulv_thermal_generator", q -> q
            .at(-9, -10.5)
            .desc(d -> d.line("很经典的斯特林发电机，直接烧物品进行发电."))
            .task(Task.item(GTOMachines.THERMAL_GENERATOR[GTValues.ULV]))
            .dependsOn(UlvChapter.WELCOME_TO_THE_ULTRA_LOW_PRESSURE));

    public static final Quest LV_THERMAL_GENERATOR = CHAPTER.quest("lv_thermal_generator", q -> q
            .at(-7.5, -10.5)
            .task(Task.item(GTOMachines.THERMAL_GENERATOR[GTValues.LV]))
            .dependsOn(LvChapter.WELCOME_TO_THE_LOW_VOLTAGE_STAGE));

    public static final Quest MV_THERMAL_GENERATOR = CHAPTER.quest("mv_thermal_generator", q -> q
            .at(-6, -10.5)
            .task(Task.item(GTOMachines.THERMAL_GENERATOR[GTValues.MV]))
            .dependsOn(MvChapter.WELCOME_TO_THE_MEDIUM_VOLTAGE_STAGE));

    public static final Quest ULV_SEMI_FLUID = CHAPTER.quest("ulv_semi_fluid", q -> q
            .at(-9, -9)
            .desc(d -> d.line("该系列发电的燃料主要是杂酚油和重燃油.由于半流质发电燃料的燃值普遍不高，MV-HV之后需要转内燃机或者燃气轮机."))
            .task(Task.item(GTOMachines.SEMI_FLUID_GENERATOR[GTValues.ULV]))
            .dependsOn(UlvChapter.WELCOME_TO_THE_ULTRA_LOW_PRESSURE));

    public static final Quest LV_SEMI_FLUID = CHAPTER.quest("lv_semi_fluid", q -> q
            .at(-7.5, -9)
            .task(Task.item(GTOMachines.SEMI_FLUID_GENERATOR[GTValues.LV]))
            .dependsOn(LvChapter.WELCOME_TO_THE_LOW_VOLTAGE_STAGE));

    public static final Quest MV_SEMI_FLUID = CHAPTER.quest("mv_semi_fluid", q -> q
            .at(-6, -9)
            .task(Task.item(GTOMachines.SEMI_FLUID_GENERATOR[GTValues.MV]))
            .dependsOn(MvChapter.WELCOME_TO_THE_MEDIUM_VOLTAGE_STAGE));

    public static final Quest HV_SEMI_FLUID = CHAPTER.quest("hv_semi_fluid", q -> q
            .at(-4.5, -9)
            .task(Task.item(GTOMachines.SEMI_FLUID_GENERATOR[GTValues.HV]))
            .dependsOn(HvChapter.WELCOME_TO_THE_HIGH_VOLTAGE_STAGE));

    public static final Quest LARGE_SEMI_FLUID_GENERATOR = CHAPTER.quest("large_semi_fluid_generator", q -> q
            .at(-1.5, -9)
            .desc(d -> d
                    .line("你怎么还在这")
                    .line()
                    .line("它需要[item]才能制作，所以比较鸡肋", item(GCYMMachines.BLAST_ALLOY_SMELTER)))
            .nodeScale(1)
            .task(Task.item(GeneratorMultiblock.LARGE_SEMI_FLUID_GENERATOR))
            .dependsOn(EvChapter.ALLOY_BLAST_SMELTER));

    public static final Quest ULV_WIND_MILL_TURBINE = CHAPTER.quest("ulv_wind_mill_turbine", q -> q
            .at(-9, -12)
            .icon(GTOMachines.WIND_MILL_TURBINE[GTValues.ULV])
            .desc(d -> d
                    .line("风力发电机中，风力取决于发电机自身的Y轴高度，在雨天会进行1.5倍风力加成，暴雨则是2倍风力加成.")
                    .line("{注意，发电机会因为风力过大导致过载爆炸.具体表现为:将原始风力发电机放在511高度下会立马爆炸.}", RED))
            .task(
                    Task.item(GTOMachines.WIND_MILL_TURBINE[GTValues.ULV]),
                    Task.item(GTOItems.WOOD_ROTOR),
                    Task.item(GTOItems.CARBON_ROTOR),
                    Task.item(GTOItems.STEEL_ROTOR),
                    Task.item(GTOItems.IRON_ROTOR))
            .dependsOn(UlvChapter.WELCOME_TO_THE_ULTRA_LOW_PRESSURE));

    public static final Quest LV_WIND_MILL_TURBINE = CHAPTER.quest("lv_wind_mill_turbine", q -> q
            .at(-7.5, -12)
            .task(Task.item(GTOMachines.WIND_MILL_TURBINE[GTValues.LV]))
            .dependsOn(LvChapter.WELCOME_TO_THE_LOW_VOLTAGE_STAGE));

    public static final Quest MV_WIND_MILL_TURBINE = CHAPTER.quest("mv_wind_mill_turbine", q -> q
            .at(-6, -12)
            .task(Task.item(GTOMachines.WIND_MILL_TURBINE[GTValues.MV]))
            .dependsOn(MvChapter.WELCOME_TO_THE_MEDIUM_VOLTAGE_STAGE));

    public static final Quest HV_WIND_MILL_TURBINE = CHAPTER.quest("hv_wind_mill_turbine", q -> q
            .at(-4.5, -12)
            .task(Task.item(GTOMachines.WIND_MILL_TURBINE[GTValues.HV]))
            .dependsOn(HvChapter.WELCOME_TO_THE_HIGH_VOLTAGE_STAGE));

    public static final Quest LV_COMBUSTION = CHAPTER.quest("lv_combustion", q -> q
            .at(-7.5, -6)
            .desc(d -> d
                    .line()
                    .line("使用石化处理的产物发电.")
                    .line("由于GTM的交互比GT5的方便，只需要小机器就能完成高十六产线的搭建.")
                    .line("只烧高十六，可以支撑你到IV中期,再往后，你就需要火箭燃料发电."))
            .task(Task.item(GTMachines.COMBUSTION[GTValues.LV]))
            .dependsOn(LvChapter.WELCOME_TO_THE_LOW_VOLTAGE_STAGE));

    public static final Quest MV_COMBUSTION = CHAPTER.quest("mv_combustion", q -> q
            .at(-6, -6)
            .task(Task.item(GTMachines.COMBUSTION[GTValues.MV]))
            .dependsOn(MvChapter.WELCOME_TO_THE_MEDIUM_VOLTAGE_STAGE));

    public static final Quest HV_COMBUSTION = CHAPTER.quest("hv_combustion", q -> q
            .at(-4.5, -6)
            .task(Task.item(GTMachines.COMBUSTION[GTValues.HV]))
            .dependsOn(HvChapter.WELCOME_TO_THE_HIGH_VOLTAGE_STAGE));

    public static final Quest LARGE_COMBUSTION_ENGINE = CHAPTER.quest("large_combustion_engine", q -> q
            .at(-1.5, -6)
            .nodeScale(1)
            .task(Task.item(GTMultiMachines.LARGE_COMBUSTION_ENGINE))
            .dependsOn(EvChapter.WELCOME_TO_THE_EXTREME_VOLTAGE_STAGE));

    public static final Quest EXTREME_COMBUSTION_ENGINE = CHAPTER.quest("extreme_combustion_engine", q -> q
            .at(1.5, -6)
            .nodeScale(1)
            .task(Task.item(GTMultiMachines.EXTREME_COMBUSTION_ENGINE))
            .dependsOn(LARGE_COMBUSTION_ENGINE, IvChapter.WELCOME_TO_THE_HIGH_PRESSURE_STAGE));

    public static final Quest ENERGETIC_PHOTOVOLTAIC_POWER_STATION = CHAPTER.quest("energetic_photovoltaic_power_station", q -> q
            .at(-6, -13.5)
            .desc(d -> d
                    .line("光伏发电的发电量取决于机器所在维度.")
                    .line("在空间站可以无视天气，昼夜循环进行发电，并且达到最高发电.")
                    .line("{普通模式下极限发电为1aHv}", RED))
            .task(Task.item(GeneratorMultiblock.PHOTOVOLTAIC_POWER_STATION_ENERGETIC))
            .dependsOn(MvChapter.WELCOME_TO_THE_MEDIUM_VOLTAGE_STAGE));

    public static final Quest PULSATING_PHOTOVOLTAIC_POWER_STATION = CHAPTER.quest("pulsating_photovoltaic_power_station", q -> q
            .at(-1.5, -13.5)
            .desc(d -> d.line("{普通模式下极限发电为1aEv}", RED))
            .task(Task.item(GeneratorMultiblock.PHOTOVOLTAIC_POWER_STATION_PULSATING))
            .dependsOn(EvChapter.WELCOME_TO_THE_EXTREME_VOLTAGE_STAGE));

    public static final Quest VIBRANT_PHOTOVOLTAIC_POWER_STATION = CHAPTER.quest("vibrant_photovoltaic_power_station", q -> q
            .at(1.5, -13.5)
            .nodeScale(1)
            .desc(d -> d.line("{普通模式下极限发电为1aIv}", RED))
            .task(Task.item(GeneratorMultiblock.PHOTOVOLTAIC_POWER_STATION_VIBRANT))
            .dependsOn(IvChapter.WELCOME_TO_THE_HIGH_PRESSURE_STAGE));

    public static final Quest LV_GAS_TURBINE = CHAPTER.quest("lv_gas_turbine", q -> q
            .at(-7.5, -4.5)
            .desc(d -> d
                    .line("该系列发电燃料的燃料主力是苯.")
                    .line("由于燃值低，发电极限最多撑到EV后期，往后就吃力许多了."))
            .task(Task.item(GTMachines.GAS_TURBINE[GTValues.LV]))
            .dependsOn(LvChapter.WELCOME_TO_THE_LOW_VOLTAGE_STAGE));

    public static final Quest MV_GAS_TURBINE = CHAPTER.quest("mv_gas_turbine", q -> q
            .at(-6, -4.5)
            .task(Task.item(GTMachines.GAS_TURBINE[GTValues.MV]))
            .dependsOn(MvChapter.WELCOME_TO_THE_MEDIUM_VOLTAGE_STAGE));

    public static final Quest HV_GAS_TURBINE = CHAPTER.quest("hv_gas_turbine", q -> q
            .at(-4.5, -4.5)
            .task(Task.item(GTMachines.GAS_TURBINE[GTValues.HV]))
            .dependsOn(HvChapter.WELCOME_TO_THE_HIGH_VOLTAGE_STAGE));

    public static final Quest GAS_LARGE_TURBINE = CHAPTER.quest("gas_large_turbine", q -> q
            .at(-3, -4.5)
            .nodeScale(1)
            .task(Task.item(GTMultiMachines.LARGE_GAS_TURBINE))
            .dependsOn(HvChapter.WELCOME_TO_THE_HIGH_VOLTAGE_STAGE));

    public static final Quest GAS_MEGA_TURBINE = CHAPTER.quest("gas_mega_turbine", q -> q
            .at(0, -4.5)
            .nodeScale(1)
            .task(Task.item(GeneratorMultiblock.GAS_MEGA_TURBINE))
            .dependsOn(GAS_LARGE_TURBINE, EvChapter.NANOPROCESSOR_MAINFRAME));

    public static final Quest EV_ROCKET_ENGINE = CHAPTER.quest("ev_rocket_engine", q -> q
            .at(-1.5, -7.5)
            .nodeScale(1)
            .desc(d -> d
                    .line("火箭燃料的推荐在化学篇章有提到.")
                    .line("该系列属于内燃机系列的上位替代，在转子的产能加持下也能在ZPM后期搏一搏.")
                    .line("但对于LUV之后解锁的新发电机而言，有点弱."))
            .task(Task.item(GTOMachines.ROCKET_ENGINE_GENERATOR[GTValues.EV]), Task.checkmark())
            .dependsOn(EvChapter.WELCOME_TO_THE_EXTREME_VOLTAGE_STAGE));

    public static final Quest IV_ROCKET_ENGINE = CHAPTER.quest("iv_rocket_engine", q -> q
            .at(1.5, -7.5)
            .desc(d -> d
                    .line("有了强大的多方块火箭引擎，谁还会用这个呢？")
                    .line()
                    .line("{其实前期空间站也许会用得上}", DARK_GRAY.italic()))
            .nodeScale(1)
            .task(Task.item(GTOMachines.ROCKET_ENGINE_GENERATOR[GTValues.IV]), Task.checkmark())
            .dependsOn(IvChapter.WELCOME_TO_THE_HIGH_PRESSURE_STAGE));

    public static final Quest LUV_ROCKET_ENGINE = CHAPTER.quest("luv_rocket_engine", q -> q
            .at(4.5, -7.5)
            .desc(d -> d
                    .line("为什么要做这个"))
            .nodeScale(1)
            .task(Task.item(GTOMachines.ROCKET_ENGINE_GENERATOR[GTValues.LuV]), Task.checkmark())
            .dependsOn(LuvChapter.WELCOME_TO_THE_DRAMA_PRESSURE_STAGE));

    public static final Quest ROCKET_LARGE_TURBINE = CHAPTER.quest("rocket_large_turbine", q -> q
            .at(0, -7.5)
            .nodeScale(1)
            .task(Task.item(GeneratorMultiblock.ROCKET_LARGE_TURBINE))
            .dependsOn(EV_ROCKET_ENGINE, EvChapter.WELCOME_TO_THE_EXTREME_VOLTAGE_STAGE));

    public static final Quest ROCKET_MEGA_TURBINE = CHAPTER.quest("rocket_mega_turbine", q -> q
            .at(3, -7.5)
            .nodeScale(1)
            .task(Task.item(GeneratorMultiblock.ROCKET_MEGA_TURBINE))
            .dependsOn(ROCKET_LARGE_TURBINE, IvChapter.QUANTUM_PROCESSOR_MAINFRAME));

    public static final Quest CHEMICAL_ENERGY_DEVOURER = CHAPTER.quest("chemical_energy_devourer", q -> q
            .at(4.5, -6)
            .nodeScale(1.25)
            .desc(d -> d
                    .line("做好充足准备和产线去维持该机器发电.")
                    .line("尽量采取热值更高，更方便生产的燃料，比如，火箭燃料.")
                    .line()
                    .line("在普通模式下，使用火箭燃料偏二甲肼-四氧化二氮 联合促燃后的发电为1aUHV.")
                    .line("相较于其他同时期发电设施，这个是更偏向于耐烧."))
            .task(Task.item(GeneratorMultiblock.CHEMICAL_ENERGY_DEVOURER))
            .dependsOn(EXTREME_COMBUSTION_ENGINE, LuvChapter.WELCOME_TO_THE_DRAMA_PRESSURE_STAGE)
            .requireAnyStarted());

    public static final Quest IV_NAQUADAH_REACTOR = CHAPTER.quest("iv_naquadah_reactor", q -> q
            .at(1.5, -10.5)
            .nodeScale(1)
            .desc(d -> d
                    .line("硅岩发电，小机器发电更多是为了提供一些特殊情况的时候,比如超净间.去外太空放矿机，钻机.")
                    .line("但由于无线能源的普及，显得格外弱鸡了."))
            .task(Task.item(GTOMachines.NAQUADAH_REACTOR_GENERATOR[GTValues.IV]))
            .dependsOn(IvChapter.WELCOME_TO_THE_HIGH_PRESSURE_STAGE));

    public static final Quest LUV_NAQUADAH_REACTOR = CHAPTER.quest("luv_naquadah_reactor", q -> q
            .at(4.5, -10.5)
            .nodeScale(1)
            .task(Task.item(GTOMachines.NAQUADAH_REACTOR_GENERATOR[GTValues.LuV]))
            .dependsOn(LuvChapter.WELCOME_TO_THE_DRAMA_PRESSURE_STAGE));

    public static final Quest ZPM_NAQUADAH_REACTOR = CHAPTER.quest("zpm_naquadah_reactor", q -> q
            .at(7.5, -10.5)
            .nodeScale(1)
            .task(Task.item(GTOMachines.NAQUADAH_REACTOR_GENERATOR[GTValues.ZPM]))
            .dependsOn(ZpmChapter.WELCOME_TO_THE_ZERO_PRESSURE_PHASE));

    public static final Quest LARGE_NAQUADAH_REACTOR = CHAPTER.quest("large_naquadah_reactor", q -> q
            .at(9, -10.5)
            .nodeScale(1)
            .desc(d -> d
                    .line("普通模式下，至少发电为1A {UIV}，极限大约为1A{ }{OpV}", YELLOW, DARK_PURPLE, BLUE))
            .task(Task.item(GeneratorMultiblock.LARGE_NAQUADAH_REACTOR))
            .dependsOn(ZpmChapter.WETWARE_PROCESSOR_MAINFRAME));

    public static final Quest HYPER_REACTOR = CHAPTER.quest("hyper_reactor", q -> q
            .at(12, -10.5)
            .nodeScale(1)
            .desc(d -> d
                    .line("使用超能燃料进行发电，提供额外的等离子体可以进行16并行发电.")
                    .line()
                    .line("超能燃料1使用{山铜等离子体}进行并行发电，极限1A{ MAX+1}", RED, RED)
                    .line("超能燃料2使用{末影素等离子体}进行并行发电，极限1A {MAX+3}", RED, RED)
                    .line("超能燃料3使用{魔金等离子体}进行并行发电，极限1A {MAX+4}", RED, RED)
                    .line("超能燃料4使用{亚稳态𬭶等离子体}进行并行发电，极限1A {MAX+5}", RED, RED)
                    .line()
                    .line("极限发电消耗较高，通常发电只有极限的1/4左右"))
            .task(Task.item(GeneratorMultiblock.HYPER_REACTOR))
            .dependsOn(UvChapter.BIOACTIVITY_PROCESSOR_CONTROLLER));

    public static final Quest ADVANCED_HYPER_REACTOR = CHAPTER.quest("advanced_hyper_reactor", q -> q
            .at(13.5, -10.5)
            .nodeScale(1.5)
            .desc(d -> d
                    .line("不并行情况下，浓缩燃料1极限1A  {MAX+5}，浓缩燃料2极限1A{ MAX+6}.", RED, RED)
                    .line("8并行情况下，浓缩燃料1极限2A {MAX+6}，浓缩燃料2极限2A {MAX+7}.", RED, RED)
                    .line("16并行情况下，浓缩燃料1极限1A {MAX+7}，浓缩燃料2极限1A{ MAX+8}.", RED, RED)
                    .line()
                    .line("极限发电消耗较高，通常发电只有极限的1/4左右"))
            .task(Task.item(GeneratorMultiblock.ADVANCED_HYPER_REACTOR))
            .dependsOn(UevChapter.EXOTIC_MAINFRAME));

    public static final Quest LV_STEAM_TURBINE = CHAPTER.quest("lv_steam_turbine", q -> q
            .at(-7.5, -3)
            .desc(d -> d.line("蒸汽产出靠锅炉.可以压缩成高压蒸汽进行发电."))
            .task(Task.item(GTMachines.STEAM_TURBINE[GTValues.LV]))
            .dependsOn(LvChapter.WELCOME_TO_THE_LOW_VOLTAGE_STAGE));

    public static final Quest MV_STEAM_TURBINE = CHAPTER.quest("mv_steam_turbine", q -> q
            .at(-6, -3)
            .task(Task.item(GTMachines.STEAM_TURBINE[GTValues.MV]))
            .dependsOn(MvChapter.WELCOME_TO_THE_MEDIUM_VOLTAGE_STAGE));

    public static final Quest HV_STEAM_TURBINE = CHAPTER.quest("hv_steam_turbine", q -> q
            .at(-4.5, -3)
            .task(Task.item(GTMachines.STEAM_TURBINE[GTValues.HV]))
            .dependsOn(HvChapter.WELCOME_TO_THE_HIGH_VOLTAGE_STAGE));

    public static final Quest STEAM_LARGE_TURBINE = CHAPTER.quest("steam_large_turbine", q -> q
            .at(-3, -3)
            .nodeScale(1)
            .task(Task.item(GTMultiMachines.LARGE_STEAM_TURBINE))
            .dependsOn(HvChapter.WELCOME_TO_THE_HIGH_VOLTAGE_STAGE));

    public static final Quest STEAM_MEGA_TURBINE = CHAPTER.quest("steam_mega_turbine", q -> q
            .at(-1.5, -3)
            .desc(d -> d
                    .line("你可能需要[item]才能发挥它的全部力量", item(MultiBlockD.FISSION_REACTOR)))
            .nodeScale(1)
            .task(Task.item(GeneratorMultiblock.STEAM_MEGA_TURBINE))
            .dependsOn(STEAM_LARGE_TURBINE, EvChapter.WELCOME_TO_THE_EXTREME_VOLTAGE_STAGE));

    public static final Quest GENERATOR_ARRAY = CHAPTER.quest("generator_array", q -> q
            .at(-9, -5)
            .nodeScale(1.5)
            .subtitle("大哥阵列幼年版")
            .desc(d -> d
                    .line("塞入小发电机进行并行发电，还有额外发电倍率。")
                    .line("无线电网启用有5%损耗")
                    .line("{最多可塞入4个小发电机}", RED))
            .task(Task.item(GeneratorMultiblock.GENERATOR_ARRAY))
            .requireAny()
            .dependsOn(LvChapter.WELCOME_TO_THE_LOW_VOLTAGE_STAGE));

    public static final Quest DYSON_SPHERE_LAUNCH_SILO = CHAPTER.quest("dyson_sphere_launch_silo", q -> q
            .at(13.5, -6.5)
            .nodeScale(1)
            .desc(d -> d
                    .line("在行星上发射模块，为本队建设戴森球。每个星系单独计算进度。")
                    .line("用 /gtocore space dyson info 查看本队进度和星系代号。")
                    .line("先停止发电或探测器增产，再在发射井面板收起戴森球。模块和损伤都会保留。")
                    .line("以太阳系为例，输入 /gtocore space dyson fold SOLAR 收起。")
                    .line("输入 /gtocore space dyson unfold SOLAR 重新展开。")
                    .line("旧存档的单人房主可用 /gtocore space dyson info legacy 查询未认领的进度。")
                    .line("用 /gtocore space dyson assign SOLAR 为本队认领太阳系进度。多人服请联系管理员。"))
            .task(Task.item(GeneratorMultiblock.DYSON_SPHERE_LAUNCH_SILO))
            .dependsOn(UevChapter.EXOTIC_MAINFRAME));

    public static final Quest DYSON_SPHERE_RECEIVING_STATION = CHAPTER.quest("dyson_sphere_receiving_station", q -> q
            .at(13.5, -8.5)
            .nodeScale(1.5)
            .desc(d -> d
                    .line("每个展开的模块提供 1A{ MAX} 基础功率。", RED)
                    .line("本队在同一星系只能用戴森球给一台接收站发电，或给一台探测器增产。")
                    .line("其他队伍可以同时使用自己的戴森球。"))
            .task(Task.item(GeneratorMultiblock.DYSON_SPHERE_RECEIVING_STATION).consume())
            .dependsOn(DYSON_SPHERE_LAUNCH_SILO));

    public static final Quest ANNIHILATE_GENERATOR = CHAPTER.quest("annihilate_generator", q -> q
            .at(16.5, -8.5)
            .nodeScale(3)
            .desc(d -> d
                    .line("最强发电.")
                    .line()
                    .line()
                    .line("{高能机械方块除了在主机旁边，斜边也有一些.}", DARK_GRAY))
            .task(Task.item(GeneratorMultiblock.ANNIHILATE_GENERATOR))
            .dependsOn(UevChapter.COSMIC_MAINFRAME));

    public static final Quest GENERATE_POWER_DIRECTLY_USING_PLASMA_GOODBYE = CHAPTER.quest("generate_power_directly_using_plasma_goodbye", q -> q
            .at(6, -9)
            .nodeScale(1.5)
            .title("直接使用等离子发电,告别中间商赚差价.")
            .subtitle("划算的生意")
            .desc(d -> d
                    .line("发电量主要取决于激光仓的电压等级和超频次数")
                    .line()
                    .line("你需要{大量的等离子体}，甚至可能需要为它单独建设一座{狂飙一号}", RED, GOLD)
                    .line()
                    .line("{LuV}阶段使用氦有极限2A {UIV}，使用氖有极限2A {UXV}的发电量", LIGHT_PURPLE, DARK_GREEN, YELLOW)
                    .line("{ZPM}阶段使用氦或氧有极限1A {UXV}，使用锡有极限1A {OpV}的发电量", RED, YELLOW, BLUE)
                    .line()
                    .line("{UV}阶段解锁附属模块", DARK_AQUA)
                    .line()
                    .line("{UV}阶段使用氦或氧有不超频2A {OpV}，极限2A {MAX+2}的发电量", DARK_AQUA, BLUE, RED)
                    .line("{UHV}阶段使用氦或氧有不超频1.6A {MAX}，极限1.6A {MAX+3}的发电量", DARK_RED, RED, RED)
                    .line("{UEV}阶段使用氦或氧有不超频1.2A {MAX+1}，极限1.2A {MAX+4}的发电量", GREEN, RED, RED)
                    .line()
                    .line("{给我一些时间启动...}", DARK_GRAY.italic()))
            .task(Task.item(GeneratorMultiblock.MAGNETIC_FLUID_GENERATOR))
            .dependsOn(LuvChapter.PRECISION_ASSEMBLER));

    public static final Quest SUPERCRITICAL_STEAM_TURBINE = CHAPTER.quest("supercritical_steam_turbine", q -> q
            .at(4.5, -3)
            .desc(d -> d
                    .line("可以通过[item]或{热交换机冷却等离子体}获取超临界蒸汽", item(MultiBlockD.FISSION_REACTOR), GOLD)
                    .line()
                    .line("{或许应该直接做右边那个大的}", DARK_GRAY.italic()))
            .nodeScale(1)
            .task(Task.item(GeneratorMultiblock.SUPERCRITICAL_STEAM_TURBINE))
            .dependsOn(LuvChapter.WELCOME_TO_THE_DRAMA_PRESSURE_STAGE));

    public static final Quest SUPERCRITICAL_MEGA_STEAM_TURBINE = CHAPTER.quest("supercritical_mega_steam_turbine", q -> q
            .at(6, -3)
            .subtitle("人类科技的尽头是烧开水")
            .desc(d -> d
                    .line("使用[item]或{热交换机冷却等离子体}获取足够的超临界蒸汽", item(MultiBlockD.FISSION_REACTOR), GOLD)
                    .line()
                    .line("{ZPM}使用[item]有1.5A {UEV}的产能", RED, item(TagPrefix.turbineRotor, GTMaterials.HSSE), GREEN)
                    .line()
                    .line("之后每提升一级电压产能大致翻倍")
                    .line()
                    .line("{哈啊！究极烧开水！}", DARK_GRAY.italic()))
            .nodeScale(1.5)
            .task(Task.item(GeneratorMultiblock.SUPERCRITICAL_MEGA_STEAM_TURBINE))
            .dependsOn(SUPERCRITICAL_STEAM_TURBINE, LuvChapter.CRYSTAL_PROCESSOR_MAINFRAME));

    public static final Quest NOTE = CHAPTER.quest("note", q -> q
            .at(10.5, -4)
            .shape(QuestShape.PENTAGON)
            .nodeScale(3)
            .icon(Items.OAK_SIGN)
            .title("注意")
            .desc(d -> d
                    .line("注意，发电量取决于你选的难度，专家难度下的发电是比普通难度低的.")
                    .line()
                    .line("本章节的发电数据均来自普通模式下."))
            .task(Task.checkmark().title("请确认")));

    public static final Quest IV_LIGHTNING_ROD = CHAPTER.quest("iv_lightning_rod", q -> q
            .at(1.5, -12)
            .nodeScale(1)
            .subtitle("从此主世界再无晴天")
            .desc(d -> d
                    .line("单次雷劈产生的能量是随机的，但是不会超过缓存上限"))
            .task(Task.item(GTOMachines.LIGHTNING_ROD[GTValues.IV]))
            .dependsOn(IvChapter.WELCOME_TO_THE_HIGH_PRESSURE_STAGE));

    public static final Quest LUV_LIGHTNING_ROD = CHAPTER.quest("luv_lightning_rod", q -> q
            .at(4.5, -12)
            .nodeScale(1)
            .desc(d -> d
                    .line("单次雷劈产生的能量是随机的，但是不会超过缓存上限"))
            .task(Task.item(GTOMachines.LIGHTNING_ROD[GTValues.LuV]))
            .dependsOn(LuvChapter.WELCOME_TO_THE_DRAMA_PRESSURE_STAGE));

    public static final Quest FUEL_CELL_GENERATOR = CHAPTER.quest("fuel_cell_generator", q -> q
            .at(6, -6)
            .subtitle("化学反应的终点")
            .nodeScale(1.5)
            .desc(d -> d
                    .line("新时代发电机，榨干燃料中的所有能量")
                    .line()
                    .line("通过制作高级但复杂的电解液，你有机会在{LuV}阶段就获得{MAX}级别的产能", LIGHT_PURPLE, RED)
                    .line()
                    .line("{这不是挂？}", DARK_GRAY.italic()))
            .task(Task.item(GeneratorMultiblock.FUEL_CELL_GENERATOR))
            .dependsOn(CHEMICAL_ENERGY_DEVOURER));

    public static final Quest LV_PRIMITIVE_MAGIC_ENERGY = CHAPTER.quest("lv_primitive_magic_energy", q -> q
            .at(-7.5, -7.5)
            .task(Task.item(ManaMachine.PRIMITIVE_MAGIC_ENERGY[GTValues.LV]))
            .dependsOn(LvChapter.WELCOME_TO_THE_LOW_VOLTAGE_STAGE));

    public static final Quest MV_PRIMITIVE_MAGIC_ENERGY = CHAPTER.quest("mv_primitive_magic_energy", q -> q
            .at(-6, -7.5)
            .task(Task.item(ManaMachine.PRIMITIVE_MAGIC_ENERGY[GTValues.MV]))
            .dependsOn(MvChapter.WELCOME_TO_THE_MEDIUM_VOLTAGE_STAGE));

    public static final Quest EV_LIGHTNING_ROD = CHAPTER.quest("ev_lightning_rod", q -> q
            .at(-1.5, -12)
            .desc(d -> d
                    .line("插上一根避雷针，在雷雨天气下即可工作")
                    .line("并不是类似于GT5的避雷针一样的工作，而是偶尔雷劈一下.发电并不稳定，不过可以通过堆数量改变")
                    .line()
                    .line("单次雷劈产生的能量是随机的，但是不会超过缓存上限")
                    .line()
                    .line("{三叉戟引雷可以发电}", DARK_GRAY.italic()))
            .task(Task.item(GTOMachines.LIGHTNING_ROD[GTValues.EV]))
            .dependsOn(EvChapter.WELCOME_TO_THE_EXTREME_VOLTAGE_STAGE));

    public static final Quest BIO_OSCILLATION_GENERATOR = CHAPTER.quest("bio_oscillation_generator", q -> q
            .at(10.5, -12.5)
            .desc(d -> d
                    .line("以下数据为估算")
                    .line()
                    .line("[item]发电量：{MAX} - {MAX+5}", item(GTOItems.BIO_CARDIOMYOCYTE_CLUSTER), RED, RED)
                    .line("[item]发电量：{MAX+1} - {MAX+6}", item(GTOItems.MUTANT_CARDIOMYOCYTE_CLUSTER), RED, RED)
                    .line("[item]发电量：{MAX+2} - {MAX+7}", item(GTOItems.DRAGON_CARDIOMYOCYTE_CLUSTER), RED, RED)
                    .line("[item]发电量：{MAX+3} - {MAX+8}", item(GTOItems.MODIFIED_DRAGON_HEART), RED, RED)
                    .line("[item]发电量：{MAX+4} - {MAX+9}", item(GTOItems.AWAKENED_DRAGON_HEART), RED, RED))
            .nodeScale(1.5)
            .task(Task.item(GeneratorMultiblock.BIO_OSCILLATION_GENERATOR))
            .dependsOn(UvChapter.BIOACTIVITY_PROCESSOR_CONTROLLER));

    static {
        CHAPTER.decorate(d -> d
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_ULV, -9, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_LV, -7.5, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_MV, -6, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_HV, -4.5, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_EV, -1.5, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_LUV, 4.5, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_ZPM, 7.5, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_UV, 9, -14, 1, 1))

                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_UHV, 10.5, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_UEV, 12, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_UIV, 13.6, -14, 1, 1))

                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_UXV, 15, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_OPV, 16.5, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_IV, 1.5, -14, 1, 1))
                .image(QuestImage.of(QuestTextures.CIRCUIT_SUPRACHRONAL_LV, -9.5, -5.5, 1, 1))
                .line(ENERGETIC_PHOTOVOLTAIC_POWER_STATION, PULSATING_PHOTOVOLTAIC_POWER_STATION)
                .line(PULSATING_PHOTOVOLTAIC_POWER_STATION, VIBRANT_PHOTOVOLTAIC_POWER_STATION)
                .line(EV_LIGHTNING_ROD, IV_LIGHTNING_ROD)
                .line(IV_LIGHTNING_ROD, LUV_LIGHTNING_ROD)
                .line(IV_NAQUADAH_REACTOR, LUV_NAQUADAH_REACTOR)
                .line(LUV_NAQUADAH_REACTOR, ZPM_NAQUADAH_REACTOR)
                .line(ULV_WIND_MILL_TURBINE, LV_WIND_MILL_TURBINE)
                .line(LV_WIND_MILL_TURBINE, MV_WIND_MILL_TURBINE)
                .line(MV_WIND_MILL_TURBINE, HV_WIND_MILL_TURBINE)
                .line(ULV_THERMAL_GENERATOR, LV_THERMAL_GENERATOR)
                .line(LV_THERMAL_GENERATOR, MV_THERMAL_GENERATOR)
                .line(ULV_SEMI_FLUID, LV_SEMI_FLUID)
                .line(LV_SEMI_FLUID, MV_SEMI_FLUID)
                .line(MV_SEMI_FLUID, HV_SEMI_FLUID)
                .line(HV_SEMI_FLUID, LARGE_SEMI_FLUID_GENERATOR)
                .line(ZPM_NAQUADAH_REACTOR, LARGE_NAQUADAH_REACTOR)
                .line(LV_PRIMITIVE_MAGIC_ENERGY, MV_PRIMITIVE_MAGIC_ENERGY)
                .line(LV_COMBUSTION, MV_COMBUSTION)
                .line(MV_COMBUSTION, HV_COMBUSTION)
                .line(LV_GAS_TURBINE, MV_GAS_TURBINE)
                .line(MV_GAS_TURBINE, HV_GAS_TURBINE)
                .line(LV_STEAM_TURBINE, MV_STEAM_TURBINE)
                .line(MV_STEAM_TURBINE, HV_STEAM_TURBINE)
                .line(HV_COMBUSTION, LARGE_COMBUSTION_ENGINE)
                .line(HV_GAS_TURBINE, GAS_LARGE_TURBINE)
                .line(HV_STEAM_TURBINE, STEAM_LARGE_TURBINE)
                .line(STEAM_MEGA_TURBINE, SUPERCRITICAL_STEAM_TURBINE)
                .line(ROCKET_MEGA_TURBINE, CHEMICAL_ENERGY_DEVOURER)
                .line(GAS_MEGA_TURBINE, CHEMICAL_ENERGY_DEVOURER)
                .line(ROCKET_MEGA_TURBINE, LUV_ROCKET_ENGINE)
                .line(LARGE_NAQUADAH_REACTOR, HYPER_REACTOR)
                .line(HYPER_REACTOR, ADVANCED_HYPER_REACTOR));
    }
}

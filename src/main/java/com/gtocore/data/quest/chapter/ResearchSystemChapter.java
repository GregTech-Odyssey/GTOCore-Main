package com.gtocore.data.quest.chapter;

import com.gtocore.api.data.tag.GTOTagPrefix;
import com.gtocore.common.data.GTOBlocks;
import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMachines;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.common.data.machines.ExResearchMachines;

import com.gtolib.api.quest.Quest;
import com.gtolib.api.quest.QuestChapter;
import com.gtolib.api.quest.QuestShape;
import com.gtolib.api.quest.task.Task;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterialItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.data.machines.GTResearchMachines;

import vazkii.botania.common.BotaniaItems;

import static com.gtolib.api.quest.QuestStyle.*;

public final class ResearchSystemChapter {

    public static final QuestChapter CHAPTER = QuestChapter.of("research_system", c -> c
            .title("研究体系")
            .icon(ExResearchMachines.DATA_CENTER)
            .autofocus(ResearchSystemChapter.SAMPLE_CRYSTAL_MK1));

    public static final Quest SAMPLE_CRYSTAL_MK1 = CHAPTER.quest("sample_crystal_mk1", q -> q
            .title("样本晶片 MK1")
            .at(0, 0)
            .mainNode()
            .icon(GTOItems.DATA_CRYSTAL_MK1)
            .task(Task.item(GTOItems.DATA_CRYSTAL_MK1))
            .desc(d -> d
                    .line("按 {H} 键可随时打开科技树界面；整套研究体系由常规机器冷启动，按横向主线依次推进即可完成闭环。", GOLD)
                    .line("样本晶片 MK1 无需科技解锁，可在 EV 组装机直接合成，用于承接扫描仪与实验设备写入的学识数据。")
                    .line("上方垂直分支为高阶样本晶片升级链，容量逐级提升，可减少单次解析往返。")));

    public static final Quest SAMPLE_CRYSTAL_MK2 = CHAPTER.quest("sample_crystal_mk2", q -> q
            .title("样本晶片 MK2")
            .at(0, -2)
            .icon(GTOItems.DATA_CRYSTAL_MK2)
            .task(Task.item(GTOItems.DATA_CRYSTAL_MK2))
            .desc(d -> d
                    .line("LuV 阶段样本晶片，数据容量高于 MK1，适合承接中高阶材料扫描与单台实验设备的多轮产出。"))
            .dependsOn(SAMPLE_CRYSTAL_MK1));

    public static final Quest SAMPLE_CRYSTAL_MK3 = CHAPTER.quest("sample_crystal_mk3", q -> q
            .title("样本晶片 MK3")
            .at(0, -4)
            .icon(GTOItems.DATA_CRYSTAL_MK3)
            .task(Task.item(GTOItems.DATA_CRYSTAL_MK3))
            .desc(d -> d
                    .line("UHV 阶段光学样本晶片，适用于大规模自动化扫描与光学、生物学等高产学科的数据采集。"))
            .dependsOn(SAMPLE_CRYSTAL_MK2));

    public static final Quest SAMPLE_CRYSTAL_MK4 = CHAPTER.quest("sample_crystal_mk4", q -> q
            .title("样本晶片 MK4")
            .at(0, -6)
            .icon(GTOItems.DATA_CRYSTAL_MK4)
            .task(Task.item(GTOItems.DATA_CRYSTAL_MK4))
            .desc(d -> d
                    .line("UIV 阶段样本晶片，拥有海量单片容量，面向后期跨学科批量采集与高频解析流程。"))
            .dependsOn(SAMPLE_CRYSTAL_MK3));

    public static final Quest SAMPLE_CRYSTAL_MK5 = CHAPTER.quest("sample_crystal_mk5", q -> q
            .title("样本晶片 MK5")
            .at(0, -8)
            .icon(GTOItems.DATA_CRYSTAL_MK5)
            .task(Task.item(GTOItems.DATA_CRYSTAL_MK5))
            .desc(d -> d
                    .line("OpV 阶段终极样本晶片，单片容量接近上限，满足终局阶段的极限数据采集需求。"))
            .dependsOn(SAMPLE_CRYSTAL_MK4));

    public static final Quest SCANNER_IV = CHAPTER.quest("scanner_iv", q -> q
            .title("扫描仪与尤里卡冷启动")
            .at(3, 0)
            .mainNode()
            .icon(GTMachines.SCANNER[GTValues.IV])
            .task(Task.anyOf(1,
                    GTMachines.SCANNER[GTValues.IV],
                    GTMachines.SCANNER[GTValues.LuV],
                    GTMachines.SCANNER[GTValues.ZPM],
                    GTMachines.SCANNER[GTValues.UV]))
            .desc(d -> d
                    .line("将样本晶片与目标物品或流体共同放入扫描仪，既可采集学识数据，也可触发科技节点的{尤里卡加成}。", GOLD)
                    .line("{冷启动核心机制：当科技节点具备 100% 尤里卡且无未满足的学识门槛时，在扫描仪中扫描对应尤里卡物品即可直接免费解锁，无需算力与科研数据中心。}", GREEN)
                    .line("所有前置研究设施（数据库、HPCA、样本解析站）均由此机制起步；同种物品重复扫描收益会衰减。"))
            .dependsOn(SAMPLE_CRYSTAL_MK1));

    public static final Quest SCANNER_INTELLIGENT = CHAPTER.quest("scanner_intelligent", q -> q
            .title("智能扫描管理平台")
            .at(3, -2)
            .icon(ExResearchMachines.INTELLIGENT_SCANNING_MANAGEMENT_PLATFORM)
            .task(
                    Task.item(ExResearchMachines.INTELLIGENT_SCANNING_MANAGEMENT_PLATFORM),
                    Task.item(ExResearchMachines.INTELLIGENT_SCANNING_ME_PROXY).optional())
            .desc(d -> d
                    .line("需解锁科技节点「{扫描仪革新}」后制造（扫描 UHV 世界信息扫描仪可触发尤里卡加成），接入 AE 网络后可自动检索尚未扫描的物品与流体。", GOLD)
                    .line("配合智能扫描 ME 代理即可自动调取库存并写入样本晶片，彻底省去手动逐项投料。"))
            .dependsOn(SCANNER_IV));

    public static final Quest RECIPE_EXPORTER = CHAPTER.quest("recipe_exporter", q -> q
            .title("配方刻录机")
            .at(6, -1.5)
            .mainNode()
            .icon(GTOMachines.DATA_EXPORT_MACHINE)
            .task(Task.item(GTOMachines.DATA_EXPORT_MACHINE))
            .desc(d -> d
                    .line("配方刻录机{无需科技解锁}，可在组装机中直接由 IV 扫描仪合成，是冷启动阶段制造装配线设备的关键工具。", GREEN)
                    .line("科技节点一旦解锁（包括 100% 尤里卡直接解锁），即可在此机将配方刻录至空白 {STC 载体（标准制作模板载体）}，如闪存、数据球或数据模块。", GOLD)
                    .line("每张 STC 载体承载一条独立配方；若单个科技节点解锁多条配方，按需分别刻录至多张载体并放入装配线的数据访问仓即可。"))
            .dependsOn(SCANNER_IV));

    public static final Quest BASE_DATA_ACCESS = CHAPTER.quest("base_data_access", q -> q
            .title("数据访问仓")
            .at(6, 1.5)
            .mainNode()
            .icon(GTResearchMachines.DATA_ACCESS_HATCH)
            .task(Task.item(GTResearchMachines.DATA_ACCESS_HATCH))
            .desc(d -> d
                    .line("基础数据访问仓{无需科技解锁}，可在 EV 组装机直接合成，装入装配线后用于存放已刻录的 STC。", GREEN)
                    .line("{起步操作：多制造一台数据访问仓并放入扫描仪扫描，即可触发 100% 尤里卡，立即免费解锁科技节点「数据库」。}", YELLOW))
            .dependsOn(SCANNER_IV));

    public static final Quest DATA_BANK_NETWORK = CHAPTER.quest("data_bank_network", q -> q
            .title("数据库与光学传输")
            .at(9, 0)
            .mainNode()
            .icon(GTResearchMachines.DATA_BANK)
            .task(
                    Task.item(GTResearchMachines.DATA_BANK),
                    Task.item(GTResearchMachines.DATA_HATCH_TRANSMITTER).optional(),
                    Task.item(GTResearchMachines.DATA_HATCH_RECEIVER).optional(),
                    Task.item(GTBlocks.OPTICAL_PIPES[0]).optional())
            .desc(d -> d
                    .line("解锁「{数据库}」节点后，用配方刻录机将数据库 STC 刻录进闪存，装入装配线的数据访问仓即可制造。", GOLD)
                    .line("数据库集中存放多条产线的 STC 并通过光缆路由至各装配线，同时也是制造 HPCA、样本解析站与科研数据中心的必备原料。")
                    .line("解锁数据库后，右侧三条分支（HPCA、网络交换机、样本解析站）均可直接通过 100% 尤里卡并行推进。"))
            .dependsOn(RECIPE_EXPORTER, BASE_DATA_ACCESS));

    public static final Quest COMPUTATION_HPCA = CHAPTER.quest("computation_hpca", q -> q
            .title("高性能计算阵列（HPCA）")
            .at(13, -2.5)
            .mainNode()
            .icon(GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY)
            .task(
                    Task.item(GTResearchMachines.HIGH_PERFORMANCE_COMPUTING_ARRAY),
                    Task.item(GTResearchMachines.HPCA_COMPUTATION_COMPONENT).optional(),
                    Task.item(GTResearchMachines.HPCA_ACTIVE_COOLER_COMPONENT).optional(),
                    Task.item(GTResearchMachines.COMPUTATION_HATCH_TRANSMITTER).optional(),
                    Task.item(GTResearchMachines.COMPUTATION_HATCH_RECEIVER).optional())
            .desc(d -> d
                    .line("{解锁方式：在扫描仪中扫描「屏幕覆盖板」触发 100% 尤里卡，无需算力即可直接解锁「算力供应传输基础」节点。}", GREEN)
                    .line("用配方刻录机刻录 STC 并在装配线制造 HPCA；各类算力与冷却组件均可在组装机直接合成。")
                    .line("HPCA 是整套研究体系的起步算力源，同时为样本解析站与科研数据中心供应 CWU 算力。"))
            .dependsOn(DATA_BANK_NETWORK));

    public static final Quest COMPUTATION_SUPERCOMPUTING = CHAPTER.quest("computation_supercomputing", q -> q
            .title("运算中心")
            .at(13, -4.5)
            .icon(ExResearchMachines.SUPERCOMPUTING_CENTER)
            .task(Task.item(ExResearchMachines.SUPERCOMPUTING_CENTER))
            .desc(d -> d
                    .line("需解锁科技节点「{超算集群}」，可容纳更大规模的计算与冷却模块，面向中后期高 CWU 消耗节点。", GOLD))
            .dependsOn(COMPUTATION_HPCA));

    public static final Quest COMPUTATION_NICH = CHAPTER.quest("computation_nich", q -> q
            .title("中子信息计算中心（NICH）")
            .at(13, -6.5)
            .icon(ExResearchMachines.NICH_COMPUTING_COMPONENTS)
            .task(
                    Task.item(ExResearchMachines.NICH_COMPUTING_COMPONENTS),
                    Task.item(ExResearchMachines.NICH_COOLING_COMPONENTS).optional(),
                    Task.item(ExResearchMachines.NICH_BRIDGE_COMPONENT).optional())
            .desc(d -> d
                    .line("需解锁科技节点「{生物件超算}」，以生物计算机框架与相变冷却大幅拉升单组算力密度。", GOLD))
            .dependsOn(COMPUTATION_SUPERCOMPUTING));

    public static final Quest COMPUTATION_GWCA = CHAPTER.quest("computation_gwca", q -> q
            .title("引力波计算阵列（GWCA）")
            .at(13, -8.5)
            .icon(ExResearchMachines.GWCA_COMPUTING_COMPONENTS)
            .task(
                    Task.item(ExResearchMachines.GWCA_COMPUTING_COMPONENTS),
                    Task.item(ExResearchMachines.GWCA_COOLING_COMPONENTS).optional(),
                    Task.item(GTOBlocks.GRAVITON_COMPUTER_CASING).optional())
            .desc(d -> d
                    .line("需解锁科技节点「{GWCA计算技术}」，为终局阶段的海量算力消耗与科研数据中心超频提供支撑。", GOLD))
            .dependsOn(COMPUTATION_NICH));

    public static final Quest COMPUTATION_SWITCH = CHAPTER.quest("computation_switch", q -> q
            .title("网络交换机")
            .at(13, 0)
            .icon(GTResearchMachines.NETWORK_SWITCH)
            .task(Task.item(GTResearchMachines.NETWORK_SWITCH))
            .desc(d -> d
                    .line("与 HPCA 同属科技节点「{算力供应传输基础}」，扫描屏幕覆盖板后同步解锁。", GOLD)
                    .line("用于将单台或多台算力集群的 CWU 分流路由至样本解析站与多台科研数据中心，避免反复拆接光缆。"))
            .dependsOn(DATA_BANK_NETWORK));

    public static final Quest SAMPLE_ANALYSIS_STATION = CHAPTER.quest("sample_analysis_station", q -> q
            .title("样本解析站")
            .at(13, 2.5)
            .mainNode()
            .icon(ExResearchMachines.PRIMORDIAL_SCANNING_STATION)
            .task(
                    Task.item(ExResearchMachines.PRIMORDIAL_SCANNING_STATION),
                    Task.item(ExResearchMachines.RESEARCH_HOLDER))
            .desc(d -> d
                    .line("{解锁方式：在扫描仪中扫描一台「LuV 扫描仪」触发 100% 尤里卡，无需算力即可直接解锁「样本解析站」节点。}", GREEN)
                    .line("用配方刻录机刻录 STC，在装配线制造样本解析站与样本解析支架，搭建后接入 {HPCA 算力}与供电即可运行。", GOLD)
                    .line("团队学识点数为门槛条件，解锁科技节点时{不会消耗}；单张晶片解析耗时与耗能固定，尽量写满后再解析。", GREEN)
                    .line("下方扇形展开全部 {16 项研究点数}：左侧 3 项为通用扫描学识，中间 8 项配有专职实验与采样设备，右侧 5 项当前版本暂未启用。", AQUA))
            .dependsOn(DATA_BANK_NETWORK));

    public static final Quest TAG_MATERIAL = CHAPTER.quest("tag_material", q -> q
            .title("材料研究点数")
            .at(9.3, 4.03)
            .shape(QuestShape.CIRCLE)
            .icon(ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.Titanium))
            .task(Task.checkmark().title("了解材料学识获取方式"))
            .desc(d -> d
                    .line("{无专职设备，完全由扫描仪获取}；每点占用 16 B。", GREEN)
                    .line("扫描任意格雷材料对应的物品或流体均可产出 32 点材料学识；同种材料的不同形态共用扫描记录与重复扫描衰减。")
                    .line("可在 EMI 中搜索「材料」查看全部可扫描对象清单。"))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest TAG_MECHANICS = CHAPTER.quest("tag_mechanics", q -> q
            .title("机械研究点数")
            .at(8.05, 5.53)
            .shape(QuestShape.CIRCLE)
            .icon(GTMultiMachines.ELECTRIC_BLAST_FURNACE)
            .task(Task.checkmark().title("了解机械学识获取方式"))
            .desc(d -> d
                    .line("{无专职设备，完全由扫描仪获取}；每点占用 1024 B。", GREEN)
                    .line("扫描各类多方块机器主机可得 1 至 4 点机械学识，扫描指南针亦可得 1 点。")
                    .line("广泛应用于多方块机器、工程装配与巨构类科技节点。"))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest TAG_ASSEMBLY = CHAPTER.quest("tag_assembly", q -> q
            .title("组装研究点数")
            .at(9.96, 5.1)
            .shape(QuestShape.CIRCLE)
            .icon(GTItems.ROBOT_ARM_IV)
            .task(Task.checkmark().title("了解组装学识获取方式"))
            .desc(d -> d
                    .line("{无专职设备，完全由扫描仪获取}；每点占用 128 B。", GREEN)
                    .line("扫描由组装机、电路组装机、装配线或太空组装模块产出的物品，每次新扫描可得 4 点组装学识。")
                    .line("面向装配线部件、高阶外壳与 ME 自动化组件类科技节点。"))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest EXP_COMPUTATION = CHAPTER.quest("exp_computation", q -> q
            .title("计算研究点数")
            .at(9.23, 6.91)
            .shape(QuestShape.RSQUARE)
            .icon(ExResearchMachines.COMPUTATIONAL_DATA_HOLDER)
            .task(Task.item(ExResearchMachines.COMPUTATIONAL_DATA_HOLDER))
            .desc(d -> d
                    .line("专职设备所属科技：「{算力供应传输基础}」（与 HPCA 同步解锁）；每点占用 128 B。", GOLD)
                    .line("{无常规扫描来源，仅靠计算采样支架获取}：贴合 HPCA 或高阶超算运行，每 5 秒按算力规模写入样本晶片，可快速凑齐科研数据中心所需的 120 点计算学识。", AQUA))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest EXP_DATA_STORAGE = CHAPTER.quest("exp_data_storage", q -> q
            .title("数据存储研究点数")
            .at(10.91, 5.91)
            .shape(QuestShape.RSQUARE)
            .icon(ExResearchMachines.DATA_FORM_TESTING_PLANT)
            .task(
                    Task.item(ExResearchMachines.DATA_FORM_TESTING_PLANT),
                    Task.item(ExResearchMachines.DATA_FORM_TESTING_ME_INTERFACE),
                    Task.item(ExResearchMachines.STORAGE_DATA_HOLDER))
            .desc(d -> d
                    .line("专职设备所属科技：「{数据存储迭代}」；每点占用 64 B。", GOLD)
                    .line("早期可扫描 1M 至 256M 存储组件、闪存、数据球与数据模块取得起步点数（满足科研数据中心所需的 14 点）；中后期通过{数据存储测试厂}对接 AE 存储网络批量产出。", AQUA))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest EXP_THERMODYNAMICS = CHAPTER.quest("exp_thermodynamics", q -> q
            .title("热力学研究点数")
            .at(10.78, 7.86)
            .shape(QuestShape.RSQUARE)
            .icon(ExResearchMachines.THERMODYNAMIC_ANALYSIS_PLATFORM)
            .task(
                    Task.item(ExResearchMachines.THERMODYNAMIC_ANALYSIS_PLATFORM),
                    Task.item(ExResearchMachines.THERMODYNAMIC_DATA_HOLDER))
            .desc(d -> d
                    .line("专职设备所属科技：「{热力学研究}」；每点占用 128 B。", GOLD)
                    .line("扫描电动高炉、真空冷冻机等热力学设备可得少量点数；主力产出依赖{热力学分析平台}搭配热力学采样支架，按冷热温差持续生成。", AQUA))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest EXP_ENERGY = CHAPTER.quest("exp_energy", q -> q
            .title("能源研究点数")
            .at(12.07, 6.39)
            .shape(QuestShape.RSQUARE)
            .icon(ExResearchMachines.ENERGY_DATA_HOLDER)
            .task(Task.item(ExResearchMachines.ENERGY_DATA_HOLDER))
            .desc(d -> d
                    .line("专职设备所属科技：「{能量流分析}」；每点占用 128 B。", GOLD)
                    .line("扫描能源水晶、兰波顿电池与高阶电池可得基础点数；将{能源采样支架}安装于大型涡轮等高功率发电多方块上，可随输出功率等级持续批量采集。", AQUA))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest EXP_CATALYSIS = CHAPTER.quest("exp_catalysis", q -> q
            .title("催化研究点数")
            .at(12.54, 8.28)
            .shape(QuestShape.RSQUARE)
            .icon(ExResearchMachines.CATALYSIS_DATA_HOLDER)
            .task(Task.item(ExResearchMachines.CATALYSIS_DATA_HOLDER))
            .desc(d -> d
                    .line("专职设备所属科技：「{化工厂环境控制}」；每点占用 256 B。", GOLD)
                    .line("扫描催化剂基底及含催化属性材料可得少量点数；将{催化采样支架}安装于大型化学反应釜或化工厂旁，随催化工艺配方运行持续采集。", AQUA))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest EXP_BIOLOGY = CHAPTER.quest("exp_biology", q -> q
            .title("生物研究点数")
            .at(13.31, 6.49)
            .shape(QuestShape.RSQUARE)
            .icon(ExResearchMachines.BIOLOGY_DATA_HOLDER)
            .task(Task.item(ExResearchMachines.BIOLOGY_DATA_HOLDER))
            .desc(d -> d
                    .line("专职设备所属科技：「{湿件技术}」；每点占用 4096 B。", GOLD)
                    .line("扫描干细胞、生物细胞、菌种粉与心肌细胞簇可得前期点数；通过{生物采样支架}配合生物研究培养设施可大量稳定产出。", AQUA))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest EXP_INTERSTELLAR = CHAPTER.quest("exp_interstellar", q -> q
            .title("星际工程研究点数")
            .at(14.35, 8.14)
            .shape(QuestShape.RSQUARE)
            .icon(ExResearchMachines.INTERSTELLAR_ENGINEERING_DATA_HOLDER)
            .task(Task.item(ExResearchMachines.INTERSTELLAR_ENGINEERING_DATA_HOLDER))
            .desc(d -> d
                    .line("专职设备所属科技：「{太空电梯}」；每点占用 512 B。", GOLD)
                    .line("首次解锁星球将按星球等级自动奖励点数，扫描火箭、太空电梯及太空多方块主机也可获取；后期配合{星际工程采样支架}随太空电梯工程模块持续产出。", AQUA))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest EXP_OPTICS = CHAPTER.quest("exp_optics", q -> q
            .title("光学研究点数")
            .at(14.53, 6.2)
            .shape(QuestShape.RSQUARE)
            .icon(ExResearchMachines.LASER_COMPUTATION_TESTING_PLATFORM)
            .task(
                    Task.item(ExResearchMachines.LASER_COMPUTATION_TESTING_PLATFORM),
                    Task.item(ExResearchMachines.OPTICAL_DATA_HOLDER))
            .desc(d -> d
                    .line("专职设备所属科技：「{激发晶体光束研究}」；每点占用 65536 B。", GOLD)
                    .line("扫描激光二极管、非线性光学透镜与光学晶圆可得少量起步点数；主力产出依赖{光学共振测试平台}搭配光学采样支架，依光束波长、强度与偏振条件生成。", AQUA))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest TAG_ALFHEIMY = CHAPTER.quest("tag_alfheimy", q -> q
            .title("精灵研究点数（暂未启用）")
            .at(16.03, 7.45)
            .shape(QuestShape.CIRCLE)
            .icon(BotaniaItems.getItem("mana_pearl"))
            .task(Task.checkmark().title("暂未启用"))
            .desc(d -> d
                    .line("{当前版本科技树尚未启用此学识（暂无节点需求）。}", GRAY)
                    .line("每点占用 256 B；扫描魔法类材料物品或流体时可自动产出 8 点，现仅作后续魔法科技分支预留。"))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest TAG_PARTICLE = CHAPTER.quest("tag_particle", q -> q
            .title("粒子研究点数（暂未启用）")
            .at(15.6, 5.54)
            .shape(QuestShape.CIRCLE)
            .icon(GTMaterialItems.MATERIAL_ITEMS.get(GTOTagPrefix.PARTICLE_SOURCE, GTOMaterials.AlphaParticleSource))
            .task(Task.checkmark().title("暂未启用"))
            .desc(d -> d
                    .line("{当前版本科技树尚未启用此学识（暂无节点需求）。}", GRAY)
                    .line("每点占用 4096 B；当前版本无扫描产出亦无专职设备，仅为粒子物理分支预留。"))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest TAG_QUANTUM = CHAPTER.quest("tag_quantum", q -> q
            .title("量子研究点数（暂未启用）")
            .at(17.41, 6.27)
            .shape(QuestShape.CIRCLE)
            .icon(GTOItems.QUANTUM_ANOMALY)
            .task(Task.checkmark().title("暂未启用"))
            .desc(d -> d
                    .line("{当前版本科技树尚未启用此学识（暂无节点需求）。}", GRAY)
                    .line("每点占用 2 MB；当前版本无扫描产出亦无专职设备，仅为后期量子科技分支预留。"))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest TAG_EXOTIC = CHAPTER.quest("tag_exotic", q -> q
            .title("奇异研究点数（暂未启用）")
            .at(16.41, 4.59)
            .shape(QuestShape.CIRCLE)
            .icon(GTOItems.OBSIDIAN_MATRIX)
            .task(Task.checkmark().title("暂未启用"))
            .desc(d -> d
                    .line("{当前版本科技树尚未启用此学识（暂无节点需求）。}", GRAY)
                    .line("每点占用 64 MB；扫描龙心肌细胞簇、改造与觉醒龙心、里德伯旋量组件与黑曜石矩阵可产出 1 至 3 点，尚无对应节点消耗。"))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest TAG_SUPRACAUSAL = CHAPTER.quest("tag_supracausal", q -> q
            .title("超因果研究点数（暂未启用）")
            .at(18.36, 4.72)
            .shape(QuestShape.CIRCLE)
            .icon(GTOItems.MICROCOSM)
            .task(Task.checkmark().title("暂未启用"))
            .desc(d -> d
                    .line("{当前版本科技树尚未启用此学识（暂无节点需求）。}", GRAY)
                    .line("每点占用 2 GB；扫描闭合类时曲线制导单元与微缩宇宙可产出 1 点，尚无对应节点消耗。"))
            .dependsOn(SAMPLE_ANALYSIS_STATION));

    public static final Quest RESEARCH_DATA_CENTER = CHAPTER.quest("research_data_center", q -> q
            .title("科研数据中心")
            .at(17, 0)
            .mainNode()
            .icon(ExResearchMachines.DATA_CENTER)
            .task(Task.item(ExResearchMachines.DATA_CENTER))
            .desc(d -> d
                    .line("{解锁方式：经样本解析站累计「数据存储 ≥ 14」与「计算 ≥ 120」两项学识后，在扫描仪中扫描一台「数据库」触发 100% 尤里卡，即可直接解锁「科研数据中心」节点。}", GREEN)
                    .line("放置后自动绑定当前队伍并在科技树（{H} 键）右侧研究队列提供槽位；接入算力后即可攻克全部需要消耗 CWU 的中后期科技节点。", GOLD)
                    .line("单台算力上限取决于玻璃等级、数据访问仓槽位数与已存 STC 数量，同时内置配方刻录功能。"))
            .dependsOn(COMPUTATION_HPCA, COMPUTATION_SWITCH, SAMPLE_ANALYSIS_STATION));

    public static final Quest ADVANCED_DATA_ACCESS = CHAPTER.quest("advanced_data_access", q -> q
            .title("高级数据访问仓")
            .at(17, -2)
            .icon(GTResearchMachines.ADVANCED_DATA_ACCESS_HATCH)
            .task(Task.item(GTResearchMachines.ADVANCED_DATA_ACCESS_HATCH))
            .desc(d -> d
                    .line("随「{科研数据中心}」节点同步解锁，提供更多 STC 槽位并提升科研数据中心的算力上限。", GOLD))
            .dependsOn(RESEARCH_DATA_CENTER));

    public static final Quest BIO_DATA_ACCESS = CHAPTER.quest("bio_data_access", q -> q
            .title("生物数据访问仓")
            .at(17, -4)
            .icon(ExResearchMachines.BIO_DATA_ACCESS_HATCH)
            .task(Task.item(ExResearchMachines.BIO_DATA_ACCESS_HATCH))
            .desc(d -> d
                    .line("需解锁科技节点「{生物件数据存储}」，单仓 STC 容量与科研数据中心算力上限进一步提升。", GOLD))
            .dependsOn(ADVANCED_DATA_ACCESS));

    public static final Quest BLACK_HOLE_DATA_ACCESS = CHAPTER.quest("black_hole_data_access", q -> q
            .title("黑洞数据访问仓")
            .at(17, -6)
            .icon(ExResearchMachines.BLACK_HOLE_DATA_ACCESS_HATCH)
            .task(Task.item(ExResearchMachines.BLACK_HOLE_DATA_ACCESS_HATCH))
            .desc(d -> d
                    .line("需解锁科技节点「{黑洞数据存储技术}」，满足高密度装配线与多节点并行研究的数据需求。", GOLD))
            .dependsOn(BIO_DATA_ACCESS));

    public static final Quest VIRTUAL_UNIVERSE_DATA_ACCESS = CHAPTER.quest("virtual_universe_data_access", q -> q
            .title("虚拟宇宙数据访问仓")
            .at(17, -8)
            .icon(ExResearchMachines.VIRTUAL_UNIVERSE_DATA_ACCESS_HATCH)
            .task(Task.item(ExResearchMachines.VIRTUAL_UNIVERSE_DATA_ACCESS_HATCH))
            .desc(d -> d
                    .line("需解锁科技节点「{虚拟宇宙数据存储技术}」，终局级数据访问仓，提供最高档 STC 槽位容量。", GOLD))
            .dependsOn(BLACK_HOLE_DATA_ACCESS));
}

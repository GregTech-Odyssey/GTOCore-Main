package com.gtocore.data.techtree;

import com.gtocore.api.research.ResearchRequirements;
import com.gtocore.api.research.techtree.TechNode;
import com.gtocore.common.data.GTOAEParts;
import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMachines;
import com.gtocore.common.data.machines.GTAEMachines;
import com.gtocore.common.data.machines.MultiBlockG;
import com.gtocore.config.GTORules;

import appeng.core.definitions.AEItems;

import com.glodblock.github.extendedae.common.EPPItemAndBlock;

import static com.gtocore.api.research.ResearchTag.ASSEMBLY;
import static com.gtocore.api.research.ResearchTag.CATALYSIS;
import static com.gtocore.api.research.ResearchTag.DATA_STORAGE;
import static com.gtocore.api.research.ResearchTag.MATERIAL;
import static com.gtocore.api.research.ResearchTag.MECHANICS;
import static com.gtocore.data.techtree.BaseNodes.eurekaRate1;

public final class AENodes {

    public static final TechNode BaseMEMachines = BaseNodes.AETree.builder("base_me_machines", "基础ME机器", "Basic ME Machines")
            .description("在AE网络内高速传输与组装物质信息，并和生产设备深度交互", "High-speed transmission and assembly of matter information within the AE network, and deep interaction with production equipment")
            .icon(MultiBlockG.SUPER_MOLECULAR_ASSEMBLER)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(32 * 20 * 240L)
                            .setEureka(EPPItemAndBlock.EX_ASSEMBLER, GTORules.TECH_TREE_TIER.isExpert() ? 0.9f : 1f)
                            .build())
            .build();

    public static final TechNode MECapacityExpansion = BaseNodes.AETree.builder("me_capacity_expansion", "ME设备扩容", "ME Capacity Expansion")
            .description("扩展ME设备的存储容量，实现更大规模的物质信息存储与管理", "Expand the storage capacity of ME devices, achieving larger-scale matter information storage and management")
            .icon(GTOItems.PATTERN_BUFFER_UPGRADER1)
            .prerequisites(BaseMEMachines)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(64 * 20 * 1200L)
                            .addMaterialNeeded(DATA_STORAGE, 250)
                            .setEureka(GTAEMachines.ME_PATTERN_BUFFER_PROXY, eurekaRate1)
                            .build())
            .tier(2)
            .build();

    public static final TechNode MEAdvancedAssembly = BaseNodes.AETree.builder("me_advanced_assembly", "ME高级组装", "ME Advanced Assembly")
            .description("在ME网络中实现更高效的物质信息组装，扩充生产线的跨产品处理能力", "Achieve more efficient matter information assembly in the ME network, expanding the cross-product processing capabilities of production lines")
            .icon(MultiBlockG.SUPER_MOLECULAR_ASSEMBLER.asStack())
            .prerequisites(BaseMEMachines)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(64 * 20 * 1200L)
                            .addMaterialNeeded(DATA_STORAGE, 150)
                            .addMaterialNeeded(ASSEMBLY, 150)
                            .setEureka(GTAEMachines.ME_PATTERN_BUFFER, eurekaRate1)
                            .build())
            .tier(2)
            .build();

    public static final TechNode MECatalystSupplying = BaseNodes.AETree.builder("me_catalyst_supplying", "ME催化剂供应", "ME Catalyst Supplying")
            .description("将催化剂的损耗降低到零点，并与ME设备深度交互，使得带有催化剂的生产线被更方便的管理", "Reduce the loss of catalysts to zero and interact deeply with ME devices, making production lines with catalysts easier to manage")
            .icon(GTAEMachines.ME_CATALYST_ME_PATTERN_BUFFER)
            .prerequisites(BaseMEMachines)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(64 * 20 * 1200L)
                            .addMaterialNeeded(MATERIAL, 640)
                            .addMaterialNeeded(CATALYSIS, 256)
                            .setEureka(GTOMachines.ADVANCED_CATALYST_HATCH, GTORules.TECH_TREE_TIER.isEasy() ? 1f : eurekaRate1)
                            .build())
            .tier(2)
            .build();

    public static final TechNode MESmartGatingClustering = BaseNodes.AETree.builder("me_smart_gating_clustering", "ME智能分流集群", "ME Smart Gating Clustering")
            .description("将ME设备的物质信息进行智能分流与集群化管理，实现更高效的生产线调度与资源利用", "Intelligently divert and cluster the matter information of ME devices, achieving more efficient production line scheduling and resource utilization")
            .icon(GTAEMachines.ME_WILDCARD_PATTERN_BUFFER)
            .prerequisites(BaseMEMachines)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(64 * 20 * 1200L)
                            .addMaterialNeeded(DATA_STORAGE, 25L << (GTORules.TECH_TREE_TIER.level() * 2))
                            .addMaterialNeeded(MECHANICS, 12L * GTORules.TECH_TREE_TIER.level())
                            .setEureka(GTOAEParts.Pattern_Content_Access_Terminal.get(), GTORules.TECH_TREE_TIER.isEasy() ? 1f : eurekaRate1)
                            .build())
            .tier(GTORules.TECH_TREE_TIER.level())
            .build();

    public static final TechNode MEWasteRecycling = BaseNodes.AETree.builder("me_waste_recycling", "ME废料回收", "ME Waste Recycling")
            .description("通过回收和再利用生产设备的废料，减少环境污染并提高资源利用率", "By recycling and reusing waste from production equipment, reduce environmental pollution and improve resource utilization")
            .icon(GTAEMachines.MUFFLER_HATCH_ME)
            .prerequisites(BaseMEMachines)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(64 * 20 * 1200L)
                            .addMaterialNeeded(MATERIAL, 640)
                            .addMaterialNeeded(CATALYSIS, 128)
                            .setEureka(GTOItems.IV_DRONE, GTORules.TECH_TREE_TIER.isEasy() ? 1f : eurekaRate1)
                            .build())
            .tier(GTORules.TECH_TREE_TIER.isEasy() ? 1 : 2)
            .build();

    public static final TechNode MEBufferExpansion1 = BaseNodes.addRewardDescription(BaseNodes.AETree.builder("me_buffer_expansion_1", "ME缓冲扩容 I", "ME Buffer Expansion I")
            .description("优化 ME 输入与输出仓室的内部物质缓存结构，提升单种资源的缓冲上限", "Optimize the internal matter buffering structure of ME input and output hatches to raise per-resource buffer limits")
            .icon(AEItems.CELL_COMPONENT_256K.asItem())
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(15)
                            .setEureka(AEItems.CELL_COMPONENT_256K.asItem(), 1.0F)
                            .build())
            .build(),
            "ME 输入与输出仓室单种缓存上限提升至 16,384 物品 / 256,000 mB 流体（简单难度为 8 倍）",
            "Raises ME input and output hatch per-resource buffer limit to 16,384 items / 256,000 mB fluid (8x in Easy mode)");

    public static final TechNode MEBufferExpansion2 = BaseNodes.addRewardDescription(BaseNodes.AETree.builder("me_buffer_expansion_2", "ME缓冲扩容 II", "ME Buffer Expansion II")
            .description("引入高密度存储单元拓扑，大幅扩展 ME 仓室的单种资源缓存容量", "Introduce high-density storage cell topology to greatly expand per-resource buffering in ME hatches")
            .icon(GTOItems.CELL_COMPONENT_1M)
            .prerequisites(MEBufferExpansion1)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(15)
                            .setEureka(GTOItems.CELL_COMPONENT_1M, 1.0F)
                            .build())
            .build(),
            "ME 输入与输出仓室单种缓存上限提升至 131,072 物品 / 2,048,000 mB 流体（简单难度为 8 倍）",
            "Raises ME input and output hatch per-resource buffer limit to 131,072 items / 2,048,000 mB fluid (8x in Easy mode)");

    public static final TechNode MEBufferExpansion3 = BaseNodes.addRewardDescription(BaseNodes.AETree.builder("me_buffer_expansion_3", "ME缓冲扩容 III", "ME Buffer Expansion III")
            .description("结合大规模数据存储架构，使 ME 仓室能够承载高并行多方块产线的瞬时吞吐", "Combine large-scale data storage architecture so ME hatches sustain high-parallel multiblock throughput")
            .icon(GTOItems.CELL_COMPONENT_4M)
            .prerequisites(MEBufferExpansion2)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(64 * 20 * 600L)
                            .addMaterialNeeded(DATA_STORAGE, 48)
                            .setEureka(GTOItems.CELL_COMPONENT_4M, eurekaRate1)
                            .build())
            .tier(1)
            .build(),
            "ME 输入与输出仓室单种缓存上限提升至 4,194,304 物品 / 65,536,000 mB 流体（简单难度为 8 倍）",
            "Raises ME input and output hatch per-resource buffer limit to 4,194,304 items / 65,536,000 mB fluid (8x in Easy mode)");

    public static final TechNode MEBufferUnlimited = BaseNodes.addRewardDescription(BaseNodes.AETree.builder("me_buffer_unlimited", "ME无限缓冲", "ME Unlimited Buffer")
            .description("突破物质缓存的空间约束，彻底解除 ME 输入与输出仓室的单种缓存上限", "Break spatial constraints on matter buffering and remove per-resource buffer limits from ME input and output hatches")
            .icon(GTOItems.CELL_COMPONENT_16M)
            .prerequisites(MEBufferExpansion3)
            .requirements(
                    new ResearchRequirements.Builder()
                            .setCWUNeeded(64 * 20 * 1200L)
                            .addMaterialNeeded(DATA_STORAGE, 192)
                            .addMaterialNeeded(MECHANICS, 24)
                            .setEureka(GTOItems.CELL_COMPONENT_16M, eurekaRate1)
                            .build())
            .tier(2)
            .build(),
            "彻底解除 ME 输入与输出仓室的单种缓存上限",
            "Removes per-resource buffer limits from ME input and output hatches");

    private AENodes() {}

    public static void init() {}
}

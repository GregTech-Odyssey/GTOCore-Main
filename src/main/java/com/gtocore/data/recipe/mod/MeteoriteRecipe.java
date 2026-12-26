package com.gtocore.data.recipe.mod;

import com.gtocore.api.data.tag.GTOTagPrefix;
import com.gtocore.api.report.OreStatistics;
import com.gtocore.common.data.GTOBlocks;
import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.data.recipe.builder.ars.MeteoriteRegistryHelper;

import com.gtolib.api.data.Dimension;
import com.gtolib.utils.RegistriesUtils;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import appeng.core.definitions.AEItems;

import com.hollingsworth.arsnouveau.setup.registry.ItemsRegistry;
import earth.terrarium.adastra.common.registry.ModBlocks;

public final class MeteoriteRecipe {

    public static void init() {
        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.AIR, 1, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        Blocks.STONE, Blocks.DEEPSLATE, Blocks.ANDESITE, Blocks.DIORITE, Blocks.GRANITE,
                        Blocks.TUFF, Blocks.COBBLESTONE, Blocks.BLACKSTONE, Blocks.BASALT, Blocks.CALCITE,
                        Blocks.MAGMA_BLOCK, ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Iron), ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Gold) },
                new int[] {
                        200, 180, 150, 150, 150,
                        120, 100, 80, 60, 40,
                        20, 5, 1 });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.PRISMARINE_SHARD, 5, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        Blocks.PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE,
                        Blocks.SEA_LANTERN, Blocks.SEA_PICKLE, Blocks.BUBBLE_CORAL_BLOCK,
                        Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK,
                        Blocks.BARREL, Blocks.CHISELED_STONE_BRICKS, Blocks.SPONGE
                },
                new int[] {
                        100, 50, 40,
                        30, 25, 25,
                        15, 15, 10,
                        3, 2, 1
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.SAND, 5, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CHISELED_SANDSTONE,
                        Blocks.TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.WHITE_TERRACOTTA,
                        Blocks.CACTUS, Blocks.DEAD_BUSH, Blocks.SAND, Blocks.RED_SAND,
                        Blocks.SMOOTH_QUARTZ, Blocks.QUARTZ_PILLAR
                },
                new int[] {
                        120, 100, 110, 100,
                        80, 80, 60, 50,
                        20, 15, 15, 10,
                        2, 1
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.ICE, 5, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE,
                        Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW, Blocks.SNOW,
                        Blocks.CALCITE, Blocks.POINTED_DRIPSTONE,
                        Blocks.POLISHED_DIORITE, Blocks.QUARTZ_BLOCK
                },
                new int[] {
                        200, 150, 120,
                        100, 80, 50,
                        30, 20,
                        1, 1
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.NETHER_BRICK, 10, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        Blocks.NETHERRACK, Blocks.BLACKSTONE, Blocks.BASALT, Blocks.MAGMA_BLOCK,
                        Blocks.SOUL_SAND, Blocks.SOUL_SOIL, Blocks.GLOWSTONE, Blocks.SHROOMLIGHT,
                        ChemicalHelper.getBlock(TagPrefix.oreNetherrack, GTMaterials.NetherQuartz), ChemicalHelper.getBlock(TagPrefix.oreNetherrack, GTMaterials.Gold), Blocks.GILDED_BLACKSTONE,
                        Blocks.CRACKED_NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS, Blocks.RED_NETHER_BRICKS
                },
                new int[] {
                        200, 180, 150, 120,
                        50, 40, 30, 25,
                        20, 15, 15,
                        2, 1, 1
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.ENDER_PEARL, 25, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        Blocks.END_STONE, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.PURPUR_PILLAR,
                        Blocks.CHORUS_PLANT, Blocks.CHORUS_FLOWER,
                        Blocks.OBSIDIAN, Blocks.IRON_BARS, Blocks.END_ROD,
                        Blocks.DRAGON_HEAD, Blocks.PURPUR_SLAB
                },
                new int[] {
                        250, 200, 150, 120,
                        30, 80,
                        50, 40, 30,
                        1, 1,
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.GLOW_BERRIES, 5, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET, Blocks.AZALEA, Blocks.FLOWERING_AZALEA,
                        Blocks.GLOW_LICHEN, Blocks.SPORE_BLOSSOM, Blocks.HANGING_ROOTS,
                        Blocks.CLAY, Blocks.DRIPSTONE_BLOCK, Blocks.POINTED_DRIPSTONE,
                        Blocks.COBBLED_DEEPSLATE, Blocks.ROOTED_DIRT, Blocks.SCULK
                },
                new int[] {
                        200, 10, 20, 20,
                        5, 5, 10,
                        150, 80, 60,
                        30, 25, 25
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.RED_DYE, 2, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        Blocks.RED_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.YELLOW_TERRACOTTA,
                        Blocks.WHITE_TERRACOTTA, Blocks.BROWN_TERRACOTTA,
                        Blocks.TERRACOTTA, Blocks.RED_SAND, Blocks.RED_SANDSTONE,
                        Blocks.CACTUS, Blocks.DEAD_BUSH, ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Gold),
                        Blocks.RAIL, Blocks.CHISELED_SANDSTONE
                },
                new int[] {
                        180, 160, 140, 120, 100,
                        80, 60, 50,
                        40, 30, 20,
                        5, 5
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.COAL, 20, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Coal), ChemicalHelper.getBlock(TagPrefix.oreDeepslate, GTMaterials.Coal), Blocks.COAL_BLOCK,
                        Blocks.STONE, Blocks.DEEPSLATE, Blocks.TUFF,
                        Blocks.ANDESITE, Blocks.GRAVEL,
                        Blocks.MOSSY_COBBLESTONE, ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Iron)
                },
                new int[] {
                        30, 25, 5,
                        20, 15, 10,
                        8, 5,
                        5, 3
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.IRON_INGOT, 25, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Iron), ChemicalHelper.getBlock(TagPrefix.oreDeepslate, GTMaterials.Iron), Blocks.RAW_IRON_BLOCK,
                        Blocks.IRON_BLOCK,
                        Blocks.STONE, Blocks.DEEPSLATE, Blocks.TUFF,
                        Blocks.DIORITE, Blocks.GRANITE,
                        ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Copper), ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Lapis), ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Emerald)
                },
                new int[] {
                        30, 25, 8, 5,
                        18, 15, 10,
                        8, 6,
                        4, 3, 2
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.COPPER_INGOT, 20, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Copper), ChemicalHelper.getBlock(TagPrefix.oreDeepslate, GTMaterials.Copper),
                        Blocks.RAW_COPPER_BLOCK, Blocks.OXIDIZED_COPPER,
                        Blocks.DRIPSTONE_BLOCK, Blocks.POINTED_DRIPSTONE,
                        Blocks.CALCITE, Blocks.TUFF,
                        Blocks.WEATHERED_COPPER, Blocks.MOSS_BLOCK
                },
                new int[] {
                        35, 25, 10, 5,
                        15, 10,
                        8, 7,
                        5, 2
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.GOLD_INGOT, 30, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Gold), ChemicalHelper.getBlock(TagPrefix.oreDeepslate, GTMaterials.Gold),
                        Blocks.RAW_GOLD_BLOCK, Blocks.GILDED_BLACKSTONE,
                        Blocks.NETHERRACK, Blocks.BLACKSTONE,
                        Blocks.BASALT, Blocks.MAGMA_BLOCK,
                        ChemicalHelper.getBlock(TagPrefix.oreNetherrack, GTMaterials.Gold), Blocks.ANCIENT_DEBRIS
                },
                new int[] {
                        30, 20, 8, 5,
                        25, 15,
                        10, 5,
                        4, 2
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.DIAMOND, 50, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new Block[] {
                        ChemicalHelper.getBlock(TagPrefix.ore, GTMaterials.Diamond), ChemicalHelper.getBlock(TagPrefix.oreDeepslate, GTMaterials.Diamond),
                        Blocks.DIAMOND_BLOCK,
                        Blocks.DEEPSLATE, Blocks.TUFF, Blocks.SCULK,
                        Blocks.OBSIDIAN, Blocks.BUDDING_AMETHYST
                },
                new int[] {
                        35, 30, 5,
                        25, 20, 10,
                        3, 1
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                Items.NETHER_STAR, 200, 0, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE,
                new Block[] {
                        Blocks.ANCIENT_DEBRIS, Blocks.NETHERITE_BLOCK,
                        Blocks.BASALT, Blocks.BLACKSTONE,
                        Blocks.MAGMA_BLOCK, Blocks.SOUL_SAND,
                        Blocks.CRYING_OBSIDIAN, Blocks.LODESTONE
                },
                new int[] {
                        40, 2,
                        180, 150,
                        90, 60,
                        10, 5
                });

        MeteoriteRegistryHelper.registerMeteoriteType(
                "ars_nouveau:archwood_planks",
                50, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new String[] {
                        "ars_nouveau:archwood_planks",

                        "ars_nouveau:blue_archwood_leaves",
                        "ars_nouveau:blue_archwood_log",
                        "ars_nouveau:blue_archwood_wood",
                        "ars_nouveau:stripped_blue_archwood_log",
                        "ars_nouveau:stripped_blue_archwood_wood",

                        "ars_nouveau:green_archwood_leaves",
                        "ars_nouveau:green_archwood_log",
                        "ars_nouveau:green_archwood_wood",
                        "ars_nouveau:stripped_green_archwood_log",
                        "ars_nouveau:stripped_green_archwood_wood",

                        "ars_nouveau:purple_archwood_leaves",
                        "ars_nouveau:purple_archwood_log",
                        "ars_nouveau:purple_archwood_wood",
                        "ars_nouveau:stripped_purple_archwood_log",
                        "ars_nouveau:stripped_purple_archwood_wood",

                        "ars_nouveau:red_archwood_leaves",
                        "ars_nouveau:red_archwood_log",
                        "ars_nouveau:red_archwood_wood",
                        "ars_nouveau:stripped_red_archwood_log",
                        "ars_nouveau:stripped_red_archwood_wood",
                },
                new int[] { 120, 20, 80, 40, 5, 5, 20, 80, 40, 5, 5, 20, 80, 40, 5, 5, 20, 80, 40, 5, 5, });

        MeteoriteRegistryHelper.registerMeteoriteType(
                "ars_nouveau:sourcestone",
                200, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new String[] {
                        "ars_nouveau:sourcestone",
                        "ars_nouveau:sourcestone_alternating",
                        "ars_nouveau:sourcestone_basketweave",
                        "ars_nouveau:sourcestone_large_bricks",
                        "ars_nouveau:sourcestone_mosaic",
                        "ars_nouveau:sourcestone_small_bricks",

                        "ars_nouveau:smooth_sourcestone",
                        "ars_nouveau:smooth_sourcestone_alternating",
                        "ars_nouveau:smooth_sourcestone_basketweave",
                        "ars_nouveau:smooth_sourcestone_large_bricks",
                        "ars_nouveau:smooth_sourcestone_mosaic",
                        "ars_nouveau:smooth_sourcestone_small_bricks",

                        "ars_nouveau:gilded_sourcestone_alternating",
                        "ars_nouveau:gilded_sourcestone_basketweave",
                        "ars_nouveau:gilded_sourcestone_large_bricks",
                        "ars_nouveau:gilded_sourcestone_mosaic",
                        "ars_nouveau:gilded_sourcestone_small_bricks",

                        "ars_nouveau:smooth_gilded_sourcestone_alternating",
                        "ars_nouveau:smooth_gilded_sourcestone_basketweave",
                        "ars_nouveau:smooth_gilded_sourcestone_large_bricks",
                        "ars_nouveau:smooth_gilded_sourcestone_mosaic",
                        "ars_nouveau:smooth_gilded_sourcestone_small_bricks",
                },
                new int[] { 50, 50, 50, 50, 50, 50, 40, 40, 40, 40, 40, 40, 30, 30, 30, 30, 30, 20, 20, 20, 20, 20 });

        MeteoriteRegistryHelper.registerMeteoriteType(
                "botania:fertilizer",
                50, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new String[] {
                        "botania:white_petal_block",
                        "botania:orange_petal_block",
                        "botania:magenta_petal_block",
                        "botania:light_blue_petal_block",

                        "botania:yellow_petal_block",
                        "botania:lime_petal_block",
                        "botania:pink_petal_block",
                        "botania:gray_petal_block",

                        "botania:light_gray_petal_block",
                        "botania:cyan_petal_block",
                        "botania:purple_petal_block",
                        "botania:blue_petal_block",

                        "botania:brown_petal_block",
                        "botania:green_petal_block",
                        "botania:red_petal_block",
                        "botania:black_petal_block",
                },
                new int[] { 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, });

        MeteoriteRegistryHelper.registerMeteoriteType(
                "botania:life_essence",
                500, 0, ItemsRegistry.SOURCE_GEM.get().asItem(),
                new String[] {
                        "botania:livingrock",
                        "botania:livingwood",
                        "botania:dreamwood",

                        "botania:shimmerrock",
                        "botania:glimmering_livingwood",
                        "botania:glimmering_dreamwood",

                        "botania:dark_quartz",
                        "botania:mana_quartz",
                        "botania:blaze_quartz",
                        "botania:lavender_quartz",
                        "botania:red_quartz",
                        "botania:elf_quartz",
                        "botania:sunny_quartz",

                        "botania:cell_block",
                        "botania:enchanted_soil",

                        "botania:manasteel_block",
                        "botania:terrasteel_block",
                        "botania:elementium_block",
                        "botania:mana_diamond_block",
                        "botania:dragonstone_block",

                        "botania:mana_glass",
                        "botania:elf_glass",
                        "botania:bifrost_perm",

                        "botania:mana_pylon",
                        "botania:natura_pylon",
                        "botania:gaia_pylon",
                },
                new int[] { 200, 200, 100, 150, 150, 60, 80, 80, 80, 80, 80, 80, 80, 20, 20, 30, 30, 20, 30, 20, 60, 40, 20, 15, 10, 1 });

        MeteoriteRegistryHelper.registerMeteoriteType(
                "ae2:singularity",
                10, 3, AEItems.FLUIX_PEARL.asItem(),
                new String[] {
                        "ae2:mysterious_cube",

                        "ae2:flawless_budding_quartz",
                        "ae2:flawed_budding_quartz",
                        "ae2:chipped_budding_quartz",
                        "ae2:damaged_budding_quartz",
                        "ae2:quartz_block",
                        "ae2:fluix_block",

                        "ae2:quartz_block",
                        "ae2:fluix_block",
                        "ae2:sky_stone_block",
                        "ae2:smooth_sky_stone_block"
                },
                new int[] { 1, 50, 60, 70, 80, 90, 20, 10, 5, 150, 50 },
                new int[] { 1, 6, 4, 10, 50, 100 });

        MeteoriteRegistryHelper.registerMeteoriteType(
                GTItems.TOOL_MATCHES.asItem(),
                50, 0, GTItems.TOOL_MATCHBOX.asItem(),
                new Block[] {
                        Blocks.TNT,
                        GTBlocks.INDUSTRIAL_TNT.get(),
                        GTBlocks.POWDERBARREL.get(),
                        Blocks.REDSTONE_BLOCK,
                },
                new int[] { 50, 30, 30, 5 });

        MeteoriteRegistryHelper.registerMeteoriteType(
                GTItems.TOOL_LIGHTER_INVAR.asItem(),
                250, 0, GTItems.TOOL_LIGHTER_PLATINUM.asItem(),
                new Block[] {
                        Blocks.TNT,
                        GTBlocks.INDUSTRIAL_TNT.get(),
                        GTBlocks.POWDERBARREL.get(),
                        GTOBlocks.NUKE_BOMB.get(),
                        Blocks.REDSTONE_BLOCK,
                },
                new int[] { 100, 80, 80, 1, 5 });

        MeteoriteRegistryHelper.registerMeteoriteType(
                GTOBlocks.SATURN_RING_GRUNT.asItem(), 5000, 0, GTOBlocks.SATURN_RING_STONE.asItem(),
                new Block[] {
                        GTOBlocks.SATURN_RING_GRUNT.get(), RegistriesUtils.getBlock("ad_astra:sky_stone"), GTOBlocks.SATURN_RING_STONE.get()
                },
                new int[] {
                        100, 50, 1
                });

        // 仅为已有输入和催化剂的维度注册两档陨星，新增矿脉不会自动开启新维度。
        var ores = OreStatistics.collect();
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.OVERWORLD.getLocation()), TagPrefix.ore,
                ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.Steel), ChemicalHelper.getItem(TagPrefix.ingot, GTOMaterials.Manasteel),
                1, 5, GTOItems.COLORFUL_MYSTICAL_FLOWER.asItem(),
                new Block[] { Blocks.STONE, Blocks.DEEPSLATE }, new int[] { 200, 50 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.ANCIENT_WORLD.getLocation()), TagPrefix.oreDeepslate,
                GTOItems.ULV_ROBOT_ARM.asItem(), GTOItems.ULV_FLUID_REGULATOR.asItem(),
                2, 10, GTOItems.PRECISION_STEAM_MECHANISM.asItem(),
                new Block[] { Blocks.DEEPSLATE, Blocks.CLAY }, new int[] { 200, 50 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.THE_NETHER.getLocation()), TagPrefix.oreNetherrack,
                Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, Items.NETHERITE_INGOT,
                5, 50, Items.WITHER_SKELETON_SKULL,
                new Block[] { Blocks.NETHERRACK, Blocks.BASALT }, new int[] { 200, 50 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.MOON.getLocation()), GTOTagPrefix.MOON_STONE,
                GTItems.ROBOT_ARM_EV.asItem(), GTItems.FLUID_REGULATOR_EV.asItem(),
                20, 100, GTItems.FIELD_GENERATOR_EV.asItem(),
                new Block[] { ModBlocks.MOON_STONE.get(), ModBlocks.MOON_SAND.get(), ModBlocks.MOON_CHEESE_ORE.get() }, new int[] { 200, 50, 20 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.MARS.getLocation()), GTOTagPrefix.MARS_STONE,
                ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.TungstenSteel), ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.RTMAlloy),
                30, 150, GTItems.NANO_PROCESSOR_ASSEMBLY_EV.asItem(),
                new Block[] { ModBlocks.MARS_STONE.get(), ModBlocks.MARS_SAND.get(), ModBlocks.MARS_ICE_SHARD_ORE.get() }, new int[] { 200, 50, 20 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.VENUS.getLocation()), GTOTagPrefix.VENUS_STONE,
                ChemicalHelper.getItem(TagPrefix.ingot, GTOMaterials.Desh), ChemicalHelper.getItem(TagPrefix.plateDense, GTOMaterials.Desh),
                30, 150, ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.UraniumTriplatinum),
                new Block[] { ModBlocks.VENUS_STONE.get(), ModBlocks.VENUS_SAND.get(), ModBlocks.VENUS_SANDSTONE.get() }, new int[] { 200, 50, 20 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.MERCURY.getLocation()), GTOTagPrefix.MERCURY_STONE,
                ChemicalHelper.getItem(TagPrefix.ingot, GTOMaterials.Calorite), ChemicalHelper.getItem(TagPrefix.plateDense, GTOMaterials.Calorite),
                80, 400, GTOItems.GRAPHENE_IRON_PLATE.asItem(),
                new Block[] { ModBlocks.MERCURY_STONE.get() }, new int[] { 200 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.CERES.getLocation()), GTOTagPrefix.CERES_STONE,
                ChemicalHelper.getItem(TagPrefix.ingot, GTOMaterials.Ostrum), ChemicalHelper.getItem(TagPrefix.plateDense, GTOMaterials.Ostrum),
                80, 400, ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.Plutonium241),
                new Block[] { GTOBlocks.CERES_STONE.get(), GTOBlocks.CERES_GRUNT.get() }, new int[] { 200, 50 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.IO.getLocation()), GTOTagPrefix.IO_STONE,
                ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.NaquadahAlloy), ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.Naquadria),
                160, 800, ChemicalHelper.getItem(GTOTagPrefix.FLAKES, GTOMaterials.SiliconNitrideCeramic),
                new Block[] { GTOBlocks.IO_STONE.get(), GTOBlocks.IO_ASH.get() }, new int[] { 200, 50 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.GANYMEDE.getLocation()), GTOTagPrefix.GANYMEDE_STONE,
                ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.Naquadah), ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.Trinium),
                160, 800, GTItems.RAW_CRYSTAL_CHIP.asItem(),
                new Block[] { GTOBlocks.GANYMEDE_STONE.get(), GTOBlocks.GANYMEDE_GRUNT.get() }, new int[] { 200, 50 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.ENCELADUS.getLocation()), GTOTagPrefix.ENCELADUS_STONE,
                ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Tellurium), ChemicalHelper.getItem(TagPrefix.dust, GTMaterials.Rubidium),
                300, 1500, ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.UraniumRhodiumDinaquadide),
                new Block[] { GTOBlocks.ENCELADUS_STONE.get() }, new int[] { 200 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.TITAN.getLocation()), GTOTagPrefix.TITAN_STONE,
                ChemicalHelper.getItem(GTOTagPrefix.FLAKES, GTOMaterials.HydroxyapatiteCeramic), ChemicalHelper.getItem(TagPrefix.ingot, GTOMaterials.Sunnarium),
                300, 1500, GTOItems.SUPER_CEREBRUM.asItem(),
                new Block[] { GTOBlocks.TITAN_STONE.get(), GTOBlocks.TITAN_GRUNT.get() }, new int[] { 200, 50 });
        MeteoriteRegistryHelper.registerPlanet(ores.remove(Dimension.PLUTO.getLocation()), GTOTagPrefix.PLUTO_STONE,
                ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.Darmstadtium), ChemicalHelper.getItem(TagPrefix.ingot, GTMaterials.Tritanium),
                300, 1500, GTItems.STEM_CELLS.asItem(),
                new Block[] { GTOBlocks.PLUTO_STONE.get(), GTOBlocks.PLUTO_GRUNT.get() }, new int[] { 200, 50 });
    }
}

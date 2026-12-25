package com.gtocore.gametest.worldgen;

import com.gtocore.api.research.ResearchTag;
import com.gtocore.api.research.scanning.DataScanningManager;
import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.SolarSystemDefinitions;
import com.gtocore.common.forge.ForgeCommonEvent;
import com.gtocore.data.quest.chapter.EvChapter;
import com.gtocore.data.quest.chapter.HvChapter;

import com.gtolib.GTOCore;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.dimension.DimensionManager;
import com.gtolib.api.quest.Quest;
import com.gtolib.api.quest.reward.ItemReward;
import com.gtolib.api.quest.task.ItemTask;
import com.gtolib.utils.RLUtils;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import appeng.api.stacks.AEItemKey;

import com.mojang.authlib.GameProfile;
import earth.terrarium.adastra.common.registry.ModBlocks;

import java.util.UUID;

@GameTestHolder("gtocore")
@PrefixGameTestTemplate(false)
public final class PlanetarySamplingTests {

    private PlanetarySamplingTests() {}

    private static void checkExpedition(GameTestHelper helper, Quest landing, Quest expedition) {
        helper.assertTrue(expedition.isOptional() && !expedition.sequentialTasks() && expedition.dependents().isEmpty(),
                "Fieldwork must not gate progression or prescribe a sampling order");
        helper.assertTrue(expedition.dependencies().size() == 1 && expedition.dependencies().getFirst() == landing,
                "Fieldwork should open on landing");
        long bottles = 0;
        for (var reward : landing.rewards()) {
            if (reward instanceof ItemReward item && item.template().is(Items.GLASS_BOTTLE)) bottles += item.count();
        }
        helper.assertTrue(bottles == 3 && expedition.tasks().size() == 3, "Landing kit must cover the three samples");
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty", timeoutTicks = 200)
    public static void collectAndScan(GameTestHelper helper) {
        checkExpedition(helper, HvChapter.HEAD_TO_THE_MOON, HvChapter.LUNAR_EXPEDITION);
        var moon = DimensionManager.get(helper.getLevel().getServer()).loadNow(GTODimensions.MOON);
        var player = new FakePlayer(moon, new GameProfile(UUID.randomUUID(), "LunarSurvey"));
        var high = site(moon, GTOCore.id("lunar_highlands"));
        var low = site(moon, RLUtils.ad("lunar_wastelands"));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModBlocks.MOON_COBBLESTONE.get(), 2));
        moon.setBlockAndUpdate(high, ModBlocks.MOON_STONE.get().defaultBlockState());
        click(player, high);
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) && player.getOffhandItem().getCount() == 2, "Survey consumed items");
        player.setShiftKeyDown(true);
        moon.setBlockAndUpdate(low, ModBlocks.MOON_STONE.get().defaultBlockState());
        click(player, low);
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) && player.getOffhandItem().getCount() == 2, "Stone accepted in wastelands");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.COBBLESTONE));
        click(player, high);
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) && player.getOffhandItem().is(Items.COBBLESTONE), "Accepted terrestrial cobblestone");
        collect(helper, player, high, ModBlocks.MOON_STONE.get(), ModBlocks.MOON_COBBLESTONE.get(), GTOItems.LUNAR_HIGHLAND_SAMPLE.get(), 1);
        collect(helper, player, low, ModBlocks.MOON_SAND.get(), ModBlocks.MOON_SAND.get(), GTOItems.LUNAR_WASTELAND_SAMPLE.get(), 1);
        var deep = high.atY(0);
        moon.setBlockAndUpdate(deep, ModBlocks.MOON_DEEPSLATE.get().defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModBlocks.MOON_DEEPSLATE.get()));
        click(player, deep);
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) && !player.getOffhandItem().isEmpty(), "Accepted deepslate at Y 0");
        collect(helper, player, deep.below(), ModBlocks.MOON_DEEPSLATE.get(), ModBlocks.MOON_DEEPSLATE.get(), GTOItems.LUNAR_DEEPSLATE_SAMPLE.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 2));
        click(player, deep.below());
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) && player.getMainHandItem().getCount() == 1 &&
                player.getOffhandItem().isEmpty() && player.getInventory().countItem(GTOItems.LUNAR_DEEPSLATE_SAMPLE.get()) == 1, "Stacked bottle exchange failed");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty", timeoutTicks = 200)
    public static void martianFieldwork(GameTestHelper helper) {
        checkExpedition(helper, EvChapter.VISIT_MARS, EvChapter.MARTIAN_EXPEDITION);
        var mars = DimensionManager.get(helper.getLevel().getServer()).loadNow(GTODimensions.MARS);
        var player = new FakePlayer(mars, new GameProfile(UUID.randomUUID(), "MarsSurvey"));
        var canyon = site(mars, SolarSystemDefinitions.MARTIAN_CANYON);
        var plains = site(mars, SolarSystemDefinitions.MARTIAN_WASTELANDS);
        var pole = site(mars, SolarSystemDefinitions.MARTIAN_POLAR_CAPS);
        var vein = GTRegistries.ORE_VEINS.get(GTCEu.id("scheelite_vein"));
        helper.assertTrue(vein.weightForBiome(mars.getBiome(canyon)) == 30 && vein.weightForBiome(mars.getBiome(plains)) == 20 &&
                vein.weightForBiome(mars.getBiome(pole)) == 20, "Scheelite bonus should apply only in the canyon");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SNOWBALL));
        mars.setBlockAndUpdate(pole, Blocks.SNOW_BLOCK.defaultBlockState());
        click(player, pole);
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) && player.getOffhandItem().is(Items.SNOWBALL), "Survey consumed snow");
        player.setShiftKeyDown(true);
        mars.setBlockAndUpdate(plains, Blocks.SNOW_BLOCK.defaultBlockState());
        click(player, plains);
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) && player.getOffhandItem().is(Items.SNOWBALL), "Accepted nonpolar snow");
        collect(helper, player, pole, Blocks.SNOW_BLOCK, Items.SNOWBALL, GTOItems.MARTIAN_SNOW_SAMPLE.get(), 2);
        collect(helper, player, canyon, ModBlocks.MARS_STONE.get(), ModBlocks.MARS_COBBLESTONE.get(), GTOItems.MARTIAN_ROCK_SAMPLE.get(), 2);
        collect(helper, player, plains, ModBlocks.MARS_SAND.get(), ModBlocks.MARS_SAND.get(), GTOItems.MARTIAN_SAND_SAMPLE.get(), 2);
        helper.succeed();
    }

    private static BlockPos site(ServerLevel level, ResourceLocation id) {
        var chunks = level.getChunkSource();
        var source = chunks.getGenerator().getBiomeSource();
        var sampler = chunks.randomState().sampler();
        for (int x = -1024; x <= 1024; x += 32) {
            for (int z = -1024; z <= 1024; z += 32) {
                if (source.getNoiseBiome(x, 40, z, sampler).is(id)) {
                    var pos = new BlockPos(x * 4 + 2, 162, z * 4 + 2);
                    if (level.getBiome(pos).is(id)) return pos;
                }
            }
        }
        throw new AssertionError("No sample site for " + id);
    }

    private static void collect(GameTestHelper helper, FakePlayer player, BlockPos pos, Block block, ItemLike drop, Item sample, long points) {
        if (block == ModBlocks.MARS_SAND.get()) player.level().setBlockAndUpdate(pos.below(), ModBlocks.MARS_STONE.get().defaultBlockState());
        player.level().setBlockAndUpdate(pos, block.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(drop, 2));
        click(player, pos);
        helper.assertTrue(player.getMainHandItem().is(sample) && player.getOffhandItem().getCount() == 1, "Incorrect exchange for " + sample);
        helper.assertTrue(player.level().getBlockState(pos).is(block), "Sampling changed the terrain");
        int matches = 0;
        var expedition = player.level().dimension() == GTODimensions.MARS ? EvChapter.MARTIAN_EXPEDITION : HvChapter.LUNAR_EXPEDITION;
        for (var task : expedition.tasks()) {
            if (task instanceof ItemTask item && !item.consumes() && item.countIn(player.getInventory()) == item.count()) matches++;
        }
        helper.assertTrue(matches == 1, "Expected one non-consuming expedition objective for " + sample);
        var key = AEItemKey.of(sample);
        var team = player.getUUID();
        helper.assertTrue(DataScanningManager.scanData(key, team, true).getLong(ResearchTag.INTERSTELLAR_ENGINEERING) == points, "Wrong scan preview");
        helper.assertTrue(DataScanningManager.scanData(key, team, false).getLong(ResearchTag.INTERSTELLAR_ENGINEERING) == points, "Wrong first scan");
        long repeated = (long) (points * DataScanningManager.getRepeatedScanPenalty());
        helper.assertTrue(DataScanningManager.scanData(key, team, true).getLong(ResearchTag.INTERSTELLAR_ENGINEERING) == repeated, "Wrong repeat credit");
    }

    private static void click(FakePlayer player, BlockPos pos) {
        player.setPos(pos.getX(), pos.getY() + 1, pos.getZ());
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit);
        ForgeCommonEvent.onRightClickBlock(event);
        if (!event.isCanceled()) throw new AssertionError("Bottle interaction passed through");
    }
}

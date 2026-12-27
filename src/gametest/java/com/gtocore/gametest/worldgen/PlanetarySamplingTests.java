package com.gtocore.gametest.worldgen;

import com.gtocore.api.research.ResearchTag;
import com.gtocore.api.research.scanning.DataScanningManager;
import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.SolarSystemDefinitions;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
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
        long tubes = 0;
        for (var reward : landing.rewards()) {
            if (reward instanceof ItemReward item && item.template().is(GTOItems.SAMPLE_TUBE.get())) tubes += item.count();
        }
        helper.assertTrue(tubes == 3 && expedition.tasks().size() == 3, "Landing kit must cover the three samples");
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty", timeoutTicks = 200)
    public static void collectAndScan(GameTestHelper helper) {
        checkExpedition(helper, HvChapter.HEAD_TO_THE_MOON, HvChapter.LUNAR_EXPEDITION);
        var moon = DimensionManager.get(helper.getLevel().getServer()).loadNow(GTODimensions.MOON);
        var player = sampler(moon);
        var high = site(moon, GTOCore.id("lunar_highlands"));
        var low = site(moon, RLUtils.ad("lunar_wastelands"));
        player.setItemInHand(InteractionHand.MAIN_HAND, GTOItems.SAMPLE_TUBE.asStack());
        moon.setBlockAndUpdate(high, ModBlocks.MOON_STONE.get().defaultBlockState());
        helper.assertTrue(start(player, high) && player.getUseItemRemainingTicks() == 20, "Expected one second of sampling");
        player.releaseUsingItem();
        helper.assertTrue(player.getMainHandItem().is(GTOItems.SAMPLE_TUBE.get()), "Early release consumed tube");
        moon.setBlockAndUpdate(low, ModBlocks.MOON_STONE.get().defaultBlockState());
        helper.assertTrue(!start(player, low), "Stone accepted in wastelands");
        collect(helper, player, high, ModBlocks.MOON_STONE.get(), GTOItems.LUNAR_HIGHLAND_SAMPLE.get(), 1);
        collect(helper, player, low, ModBlocks.MOON_SAND.get(), GTOItems.LUNAR_WASTELAND_SAMPLE.get(), 1);
        var deep = high.atY(0);
        moon.setBlockAndUpdate(deep, ModBlocks.MOON_DEEPSLATE.get().defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, GTOItems.SAMPLE_TUBE.asStack());
        helper.assertTrue(!start(player, deep), "Accepted deepslate at Y 0");
        moon.removeBlock(deep, false);
        moon.removeBlock(deep.above(), false);
        collect(helper, player, deep.below(), ModBlocks.MOON_DEEPSLATE.get(), GTOItems.LUNAR_DEEPSLATE_SAMPLE.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, GTOItems.SAMPLE_TUBE.asStack(2));
        finish(player, deep.below());
        helper.assertTrue(player.getMainHandItem().is(GTOItems.SAMPLE_TUBE.get()) && player.getMainHandItem().getCount() == 1 &&
                player.getOffhandItem().isEmpty() && player.getInventory().countItem(GTOItems.LUNAR_DEEPSLATE_SAMPLE.get()) == 1, "Stacked tube exchange failed");
        helper.succeed();
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty", timeoutTicks = 200)
    public static void martianFieldwork(GameTestHelper helper) {
        checkExpedition(helper, EvChapter.VISIT_MARS, EvChapter.MARTIAN_EXPEDITION);
        var mars = DimensionManager.get(helper.getLevel().getServer()).loadNow(GTODimensions.MARS);
        var player = sampler(mars);
        var canyon = site(mars, SolarSystemDefinitions.MARTIAN_CANYON);
        var plains = site(mars, SolarSystemDefinitions.MARTIAN_WASTELANDS);
        var pole = site(mars, SolarSystemDefinitions.MARTIAN_POLAR_CAPS);
        var vein = GTRegistries.ORE_VEINS.get(GTCEu.id("scheelite_vein"));
        helper.assertTrue(vein.weightForBiome(mars.getBiome(canyon)) == 30 && vein.weightForBiome(mars.getBiome(plains)) == 20 &&
                vein.weightForBiome(mars.getBiome(pole)) == 20, "Scheelite bonus should apply only in the canyon");
        player.setItemInHand(InteractionHand.MAIN_HAND, GTOItems.SAMPLE_TUBE.asStack());
        mars.setBlockAndUpdate(plains, Blocks.SNOW_BLOCK.defaultBlockState());
        helper.assertTrue(!start(player, plains), "Accepted nonpolar snow");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.COBBLESTONE));
        collect(helper, player, pole, Blocks.SNOW_BLOCK, GTOItems.MARTIAN_SNOW_SAMPLE.get(), 2);
        collect(helper, player, canyon, ModBlocks.MARS_STONE.get(), GTOItems.MARTIAN_ROCK_SAMPLE.get(), 2);
        collect(helper, player, plains, ModBlocks.MARS_SAND.get(), GTOItems.MARTIAN_SAND_SAMPLE.get(), 2);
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

    private static void collect(GameTestHelper helper, FakePlayer player, BlockPos pos, Block block, Item sample, long points) {
        if (block == ModBlocks.MARS_SAND.get()) player.level().setBlockAndUpdate(pos.below(), ModBlocks.MARS_STONE.get().defaultBlockState());
        player.level().setBlockAndUpdate(pos, block.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, GTOItems.SAMPLE_TUBE.asStack());
        var offhand = player.getOffhandItem().copy();
        finish(player, pos);
        helper.assertTrue(player.getMainHandItem().is(sample) && ItemStack.matches(offhand, player.getOffhandItem()), "Incorrect exchange for " + sample);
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

    private static FakePlayer sampler(ServerLevel level) {
        return new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Sampler")) {

            @Override
            public void displayClientMessage(Component message, boolean overlay) {
                throw new AssertionError("Unexpected sampling message " + message);
            }
        };
    }

    private static boolean start(FakePlayer player, BlockPos pos) {
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        player.setXRot(90);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        return player.getMainHandItem().getItem().useOn(context).consumesAction() && player.isUsingItem();
    }

    private static void finish(FakePlayer player, BlockPos pos) {
        if (!start(player, pos)) throw new AssertionError("Unable to start sampling");
        var result = player.getUseItem().finishUsingItem(player.level(), player);
        player.stopUsingItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, result);
    }
}

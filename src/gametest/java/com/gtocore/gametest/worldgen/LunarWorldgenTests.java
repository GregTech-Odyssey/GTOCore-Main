package com.gtocore.gametest.worldgen;

import com.gtocore.api.data.tag.GTOTagPrefix;

import com.gtolib.GTOCore;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.dimension.DimensionManager;
import com.gtolib.utils.RLUtils;
import com.gtolib.worldgen.LunarBauxiteOutcrop;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.worldgen.ores.GeneratedVeinMetadata;
import com.gregtechceu.gtceu.api.data.worldgen.ores.OreIndicatorPlacer;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.BulkSectionAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import earth.terrarium.adastra.common.registry.ModBlocks;

import java.util.EnumSet;

@GameTestHolder("gtocore")
@PrefixGameTestTemplate(false)
public final class LunarWorldgenTests {

    private LunarWorldgenTests() {}

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty", timeoutTicks = 200)
    public static void bauxiteExposure(GameTestHelper helper) {
        var id = GTCEu.id("bauxite_vein");
        var vein = GTRegistries.ORE_VEINS.get(id);
        helper.assertTrue(vein.indicatorGenerators().contains(LunarBauxiteOutcrop.INSTANCE), "Missing lunar indicator");
        var center = new BlockPos(-48, 154, -48);
        var chunk = new ChunkPos(center);
        var data = new GeneratedVeinMetadata(id, chunk, center, vein);
        var placements = LunarBauxiteOutcrop.INSTANCE.generate(RandomSource.create(42), data);
        helper.assertTrue(placements.size() == 1 && placements.containsKey(chunk.toLong()), "Indicator crossed the chunk boundary");
        var placer = placements.get(chunk.toLong());
        var moon = DimensionManager.get(helper.getLevel().getServer()).loadNow(GTODimensions.MOON);
        checkExposure(helper, moon, center, placer, false, false);
        checkExposure(helper, helper.getLevel(), center, placer, true, false);
        checkExposure(helper, moon, center, placer, true, true);
        checkExposure(helper, moon, center, placer, true, false);
        helper.succeed();
    }

    private static void checkExposure(GameTestHelper helper, ServerLevel level, BlockPos center, OreIndicatorPlacer placer,
                                      boolean deposit, boolean obstructed) {
        var top = center.offset(3, 12, 3);
        var buried = top.below(12);
        var ore = ChemicalHelper.getBlock(GTOTagPrefix.MOON_STONE, GTMaterials.Bauxite);
        helper.assertTrue(ore != null, "Missing lunar bauxite block");
        var stone = ModBlocks.MOON_STONE.get();
        var floor = BlockPos.betweenClosed(top.offset(-3, 0, -3), top.offset(3, 0, 3));
        for (var pos : floor) helper.assertTrue(level.isEmptyBlock(pos), "Test area obstructed");
        helper.assertTrue(level.isEmptyBlock(buried), "Test deposit obstructed");
        try {
            for (var pos : floor) level.setBlock(pos, stone.defaultBlockState(), 2);
            if (obstructed) level.setBlock(top, Blocks.BRICKS.defaultBlockState(), 2);
            if (deposit) level.setBlock(buried, ore.defaultBlockState(), 2);
            Heightmap.primeHeightmaps(level.getChunkAt(top), EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG));
            try (var access = new BulkSectionAccess(level)) {
                placer.placeIndicators(access, level);
            }
            boolean expected = deposit && !obstructed && level.dimension() == GTODimensions.MOON;
            var core = obstructed ? Blocks.BRICKS : expected ? ore : stone;
            helper.assertTrue(level.getBlockState(top).is(core), "Wrong mineral exposure");
            int cobble = 0;
            int calcite = 0;
            int paleTips = 0;
            for (var pos : floor) {
                var state = level.getBlockState(pos);
                if (pos.equals(top)) continue;
                if (state.is(ModBlocks.MOON_COBBLESTONE.get())) cobble++;
                else if (state.is(Blocks.CALCITE)) {
                    calcite++;
                    if (pos.distManhattan(top) == 4) paleTips++;
                } else helper.assertTrue(state.is(stone), "Unexpected surface at " + pos);
            }
            helper.assertTrue(cobble == (expected ? 2 : 0) && calcite == (expected ? 8 : 0), "Incorrect outcrop footprint");
            helper.assertTrue(paleTips == (expected ? 2 : 0), "Calcite should extend to both bends");
            helper.assertTrue(level.getBlockState(buried).is(ore) == deposit, "Changed underground deposit");
        } finally {
            for (var pos : floor) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            if (deposit) level.setBlock(buried, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty", timeoutTicks = 200)
    public static void lunarRegions(GameTestHelper helper) {
        var moon = DimensionManager.get(helper.getLevel().getServer()).loadNow(GTODimensions.MOON);
        var chunks = moon.getChunkSource();
        var source = chunks.getGenerator().getBiomeSource();
        var sampler = chunks.randomState().sampler();
        var highlands = GTOCore.id("lunar_highlands");
        var wastelands = RLUtils.ad("lunar_wastelands");
        var bauxite = GTRegistries.ORE_VEINS.get(GTCEu.id("bauxite_vein"));
        TagKey<Biome> village = TagKey.create(Registries.BIOME, RLUtils.ad("has_structure/lunarian_village"));
        TagKey<Biome> dungeon = TagKey.create(Registries.BIOME, RLUtils.ad("has_structure/moon_dungeon"));
        boolean foundLow = false;
        boolean foundDeep = false;
        int sampledChunks = 0;
        // 每隔 128 格采样，只在高地生成少量验证区块。
        for (int x = -1024; x <= 1024; x += 32) {
            for (int z = -1024; z <= 1024; z += 32) {
                var biome = source.getNoiseBiome(x, 24, z, sampler);
                helper.assertTrue(biome.is(village) && biome.is(dungeon), "Missing lunar structure tags");
                if (biome.is(wastelands)) {
                    helper.assertTrue(bauxite.weightForBiome(biome) == 40, "Wasteland bauxite weight changed");
                    foundLow = true;
                } else {
                    helper.assertTrue(biome.is(highlands) && bauxite.weightForBiome(biome) == 60, "Invalid highland vein weight");
                    if (!foundDeep && sampledChunks < 4 && source.getNoiseBiome(x + 3, -8, z + 3, sampler).is(highlands)) {
                        sampledChunks++;
                        var chunk = moon.getChunk(x >> 2, z >> 2);
                        var pos = new BlockPos.MutableBlockPos();
                        for (int y = -48; y <= -10 && !foundDeep; y++) {
                            for (int i = 0; i < 256 && !foundDeep; i++) {
                                pos.set(x * 4 + (i & 15), y, z * 4 + (i >> 4));
                                foundDeep = chunk.getBlockState(pos).is(ModBlocks.MOON_DEEPSLATE.get());
                            }
                        }
                    }
                }
                if (foundLow && foundDeep) {
                    helper.succeed();
                    return;
                }
            }
        }
        helper.fail("Missing lunar wastelands or highland deepslate");
    }
}

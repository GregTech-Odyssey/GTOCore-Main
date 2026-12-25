package com.gtocore.gametest.worldgen;

import com.gtolib.GTOCore;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.dimension.DimensionManager;
import com.gtolib.utils.RLUtils;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import earth.terrarium.adastra.common.registry.ModBlocks;

@GameTestHolder("gtocore")
@PrefixGameTestTemplate(false)
public final class LunarWorldgenTests {

    private LunarWorldgenTests() {}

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

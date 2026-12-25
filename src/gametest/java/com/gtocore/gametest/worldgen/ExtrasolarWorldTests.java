package com.gtocore.gametest.worldgen;

import com.gtocore.common.saved.CelestialSavedData;

import com.gtolib.api.dimension.DimensionManager;
import com.gtolib.api.galaxy.ExtrasolarChart;
import com.gtolib.api.galaxy.ExtrasolarWorlds;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;

@GameTestHolder("gtocore")
@PrefixGameTestTemplate(false)
public final class ExtrasolarWorldTests {

    private ExtrasolarWorldTests() {}

    @GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty", timeoutTicks = 600)
    public static void chartAndTerrain(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var manager = DimensionManager.get(server);
        long seed = CelestialSavedData.get(server).seed();
        var seen = EnumSet.noneOf(ExtrasolarChart.Surface.class);
        for (int number = 1; number <= ExtrasolarChart.SYSTEMS; number++) {
            var system = ExtrasolarChart.generate(seed, number);
            for (int orbit = 1; orbit <= ExtrasolarChart.ORBITS; orbit++) {
                var surface = system.surface(orbit);
                if (!seen.add(surface)) continue;
                long instances = manager.instances().count();
                int levels = manager.levels().size();
                var address = ExtrasolarWorlds.address(manager, seed, number, orbit);
                helper.assertTrue(manager.instances().count() == instances && manager.levels().size() == levels, "Address loaded a world");
                var descriptor = manager.getOrCreateSeries(address);
                helper.assertTrue(manager.levels().size() == levels, "Descriptor loaded a world");
                var repeat = ExtrasolarWorlds.address(manager, seed, number, orbit);
                helper.assertTrue(descriptor.dimension() == manager.getOrCreateSeries(repeat).dimension(), "Address changed");
                var level = manager.loadNow(descriptor.dimension());
                int y = level.getChunk(0, 0).getHeight(Heightmap.Types.WORLD_SURFACE, 8, 8);
                var pos = new BlockPos(8, y, 8);
                helper.assertTrue(level.getBiome(pos).is(surface.id), "Wrong biome for " + surface);
                var state = level.getBlockState(pos);
                boolean valid = switch (surface) {
                    case CHROMATIC -> state.is(Blocks.PURPLE_TERRACOTTA) || state.is(Blocks.CYAN_TERRACOTTA);
                    case PENUMBRA -> state.is(Blocks.BLACKSTONE) || state.is(Blocks.SMOOTH_BASALT);
                    case ICE_WASTE -> state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.BLUE_ICE);
                };
                helper.assertTrue(valid, "Unexpected " + surface + " surface at " + pos + ": " + state);
            }
        }
        helper.assertTrue(seen.size() == ExtrasolarChart.Surface.values().length, "Incomplete sector");
        helper.succeed();
    }
}

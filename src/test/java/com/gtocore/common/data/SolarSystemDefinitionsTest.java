package com.gtocore.common.data;

import com.gtolib.api.dimension.DimensionTemplate;
import com.gtolib.api.galaxy.ExtrasolarChart;
import com.gtolib.api.galaxy.ExtrasolarWorlds;
import com.gtolib.api.galaxy.GalaxyCatalog;
import com.gtolib.api.galaxy.OrbitSlot;
import com.gtolib.api.galaxy.PlanetLayer;
import com.gtolib.api.galaxy.PlanetWorldDefinition;
import com.gtolib.api.galaxy.RegionRole;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Climate;

import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;

import static com.gtocore.common.data.SolarSystemDefinitions.*;
import static com.gtolib.api.galaxy.CandidatePool.Membership.*;
import static org.junit.jupiter.api.Assertions.*;

class SolarSystemDefinitionsTest {

    private static final ResourceLocation SYSTEM = ResourceLocation.fromNamespaceAndPath("ad_astra", "solar_system");
    private static final ResourceLocation EARTH = ResourceLocation.fromNamespaceAndPath("minecraft", "overworld");
    private static final ResourceLocation MOON = ResourceLocation.fromNamespaceAndPath("ad_astra", "moon");
    private final GalaxyCatalog catalog = SolarSystemDefinitions.create(SYSTEM, EARTH, MOON);

    @Test
    void everyResolvedFuBiomeHasAResourceAndAnIndexedHost() throws IOException {
        var file = Path.of("GTOLib", "docs", "gto 星系大修资料", "FU生成关系", "分层集合数据.json");
        try (var reader = Files.newBufferedReader(file)) {
            var reference = JsonParser.parseReader(reader).getAsJsonObject();
            assertEquals(78, reference.size());
            int mapped = 0;
            for (var world : reference.entrySet()) {
                var planet = ResourceLocation.parse("gtocore:extrasolar/" + world.getKey());
                for (var entry : world.getValue().getAsJsonObject().getAsJsonObject("layers").entrySet()) {
                    var layer = switch (entry.getKey()) {
                        case "surface" -> PlanetLayer.SURFACE;
                        case "subsurface" -> PlanetLayer.SUBSURFACE;
                        case "underground1" -> PlanetLayer.UNDERGROUND_1;
                        case "underground2" -> PlanetLayer.UNDERGROUND_2;
                        case "underground3" -> PlanetLayer.UNDERGROUND_3;
                        default -> throw new AssertionError(entry.getKey());
                    };
                    for (var field : entry.getValue().getAsJsonObject().entrySet()) {
                        var role = field.getKey().equals("primaryRegion") ? RegionRole.PRIMARY : RegionRole.SECONDARY;
                        var expected = field.getValue().getAsJsonObject();
                        var pool = catalog.biomes(planet, layer, role);
                        var host = new GalaxyCatalog.BiomeHost(planet, layer, role);
                        if (!expected.getAsJsonArray("pending").isEmpty() || !expected.get("fieldState").getAsString().equals("explicit")) {
                            assertFalse(pool.complete(), host.toString());
                        }
                        for (var name : expected.getAsJsonArray("biomes")) {
                            var key = ResourceLocation.parse("gtocore:extrasolar/" + name.getAsString());
                            assertEquals(PRESENT, pool.membership(key), host + " " + key);
                            assertTrue(catalog.knownHosts(key).contains(host), key.toString());
                            assertNotNull(getClass().getResource("/data/gtocore/worldgen/biome/" + key.getPath() + ".json"), key.toString());
                            mapped++;
                        }
                    }
                }
            }
            assertEquals(3359, mapped);
        }
    }

    @Test
    void redDesertSeparatesSurfaceRolesWithoutClaimingAnOrbit() {
        var desert = ResourceLocation.parse("gtocore:extrasolar/desertwastes");
        var river = ResourceLocation.parse("gtocore:extrasolar/dryriverbed");
        assertEquals(desert, ExtrasolarWorlds.RED_DESERT.id());
        assertEquals(List.of(desert), catalog.biomes(desert, PlanetLayer.SURFACE, RegionRole.PRIMARY).entries());
        var belts = catalog.biomes(desert, PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertEquals(21, belts.entries().size());
        assertEquals(PRESENT, belts.membership(river));
        for (var code : List.of("cactiplace", "calichefield", "crystaldesert", "pitchfield", "finesand")) {
            assertEquals(PRESENT, belts.membership(ResourceLocation.parse("gtocore:extrasolar/" + code)));
        }
        assertFalse(catalog.biomes(desert, PlanetLayer.SURFACE, RegionRole.SECONDARY).complete());
        assertTrue(catalog.knownHosts(river).contains(new GalaxyCatalog.BiomeHost(desert, PlanetLayer.SURFACE, RegionRole.SECONDARY)));
        assertEquals(UNKNOWN, catalog.biomes(desert, PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(river));
        for (var star : ExtrasolarChart.Star.values()) {
            for (String slot : List.of("inner", "outer")) {
                var orbit = new OrbitSlot(ResourceLocation.parse("gtocore:extrasolar/" + slot), OrbitSlot.BodyRole.PRIMARY);
                assertEquals(ABSENT, catalog.planetCandidate(star.id, orbit, desert));
            }
        }
    }

    private static Climate.ParameterList<ResourceLocation> climateSource(PlanetWorldDefinition world) {
        var points = new ObjectArrayList<Pair<Climate.ParameterPoint, ResourceLocation>>();
        for (var entry : world.primary()) points.add(Pair.of(entry.climate(), entry.biome()));
        for (var entry : world.secondary()) points.add(Pair.of(entry.climate(), entry.biome()));
        for (var entry : world.subsurface()) points.add(Pair.of(entry.climate(), entry.biome()));
        for (var entry : world.subsurfaceSecondary()) points.add(Pair.of(entry.climate(), entry.biome()));
        return new Climate.ParameterList<>(points);
    }

    @Test
    void rockyMoonSeparatesBothSurfaceRegionsFromTheShallowLayer() {
        var moon = ResourceLocation.parse("gtocore:extrasolar/moon_stone");
        var crystals = ResourceLocation.parse("gtocore:extrasolar/supermatterzonemoon");
        var waste = ResourceLocation.parse("gtocore:extrasolar/wastelandminimoon");
        var rock = ResourceLocation.parse("gtocore:extrasolar/moonstoneunderground");
        var secondary = catalog.biomes(moon, PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertTrue(secondary.complete());
        assertEquals(List.of(crystals, waste), secondary.entries());
        assertEquals(ABSENT, secondary.membership(rock));
        assertEquals(PRESENT, catalog.biomes(moon, PlanetLayer.SURFACE, RegionRole.PRIMARY).membership(moon));
        assertEquals(PRESENT, catalog.biomes(moon, PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(rock));
        assertEquals(PRESENT, catalog.biomes(moon, PlanetLayer.UNDERGROUND_1, RegionRole.PRIMARY).membership(rock));
        assertTrue(catalog.knownHosts(rock).contains(new GalaxyCatalog.BiomeHost(moon, PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)));

        var source = climateSource(ExtrasolarWorlds.ROCKY_MOON);
        for (long erosion : new long[] { -8000, -5701, -5700, 0, 6599, 6600, 8000 }) {
            var expected = erosion < -5700 ? waste : erosion >= 6600 ? crystals : moon;
            assertEquals(expected, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3749, 0)));
            assertEquals(rock, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3750, 0)));
        }
    }

    @Test
    void redDesertPreservesRiverbedsAcrossVegetationAndMineralBoundaries() {
        var source = climateSource(ExtrasolarWorlds.RED_DESERT);
        for (long humidity : new long[] { -7000, 5499, 5500, 7000 }) {
            for (long erosion : new long[] { -7000, -5701, -5700, 0, 6299, 6300, 7000 }) {
                var river = new Climate.TargetPoint(0, humidity, 0, erosion, 0, 850);
                var upland = new Climate.TargetPoint(0, humidity, 0, erosion, 0, 851);
                String expected = humidity >= 5500 ? "cactiplace" : erosion < -5700 ? "calichefield" :
                        erosion >= 6300 ? "crystaldesert" : "desertwastes";
                assertEquals("gtocore:extrasolar/dryriverbed", source.findValue(river).toString());
                assertEquals("gtocore:extrasolar/" + expected, source.findValue(upland).toString());
            }
        }
    }

    @Test
    void desertMoonUsesOneSurfaceAndDoesNotAssertMissingSecondariesAreAbsent() {
        checkLunarSurface(ExtrasolarWorlds.DESERT_MOON, "moondesertunderground");
    }

    @Test
    void volcanicMoonUsesItsOwnHotAirlessSurfaceAndLunarInterior() {
        var moon = ExtrasolarWorlds.VOLCANIC_MOON;
        checkLunarSurface(moon, "moonvolcanicunderground");
        assertFalse(moon.environment().oxygen());
        assertEquals(ExtrasolarWorlds.ROCKY_MOON.environment().gravity(), moon.environment().gravity());
        assertTrue(moon.environment().temperature() > ExtrasolarWorlds.ROCKY_MOON.environment().temperature());
    }

    private void checkLunarSurface(PlanetWorldDefinition moon, String lowerName) {
        var shallow = ResourceLocation.parse("gtocore:extrasolar/" + lowerName);
        var source = climateSource(moon);
        for (long erosion : new long[] { -10000, 0, 10000 }) {
            assertEquals(moon.id(), source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3749, 0)));
            assertEquals(shallow, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3750, 0)));
        }
        assertEquals(PRESENT, catalog.biomes(moon.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(shallow));
        assertEquals(UNKNOWN, catalog.biomes(moon.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY).membership(shallow));
    }

    @Test
    void crystalAndOceanCoastsFollowTheirOwnDepthBoundaries() {
        checkStrata(ExtrasolarWorlds.CRYSTALLINE, -5000, 5000, 3750,
                "crystalswamp", "crystalmoon", "crystalplain", "crystalmoonunderground");
        checkStrata(ExtrasolarWorlds.AETHER_WORLD, 3000, 5000, 0,
                "aethersea", "estuaryaether", "aetherbreakwater", "aetherseafloor");
    }

    private void checkStrata(PlanetWorldDefinition world, long low, long high, long depth,
                             String left, String middle, String right, String shallow) {
        checkStrata(world, low, high, depth, left, middle, right, shallow, false);
    }

    private void checkStrata(PlanetWorldDefinition world, long low, long high, long depth,
                             String left, String middle, String right, String shallow, boolean complete) {
        var source = climateSource(world);
        var lower = ResourceLocation.parse("gtocore:extrasolar/" + shallow);
        for (long erosion : new long[] { low - 1, low, high - 1, high }) {
            var expected = ResourceLocation.parse("gtocore:extrasolar/" + (erosion < low ? left : erosion < high ? middle : right));
            assertEquals(expected, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, depth - 1, 0)));
            assertEquals(lower, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, depth, 0)));
            var role = expected.equals(world.id()) ? RegionRole.PRIMARY : RegionRole.SECONDARY;
            assertEquals(PRESENT, catalog.biomes(world.id(), PlanetLayer.SURFACE, role).membership(expected));
        }
        assertEquals(complete, catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY).complete());
        assertEquals(PRESENT, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(lower));
        boolean shallowComplete = world == ExtrasolarWorlds.AETHER_WORLD || world == ExtrasolarWorlds.ATROPUS ||
                world == ExtrasolarWorlds.NIGHTMARE_ATROPUS || world == ExtrasolarWorlds.CYBER_SPHERE;
        assertEquals(shallowComplete, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY).complete(), world.id().toString());
    }

    @Test
    void frozenVolcanicBeltsDoNotImplyResolvedUndergroundHosts() {
        var planet = ExtrasolarWorlds.FROZEN_VOLCANIC;
        var source = climateSource(planet);
        for (long erosion : new long[] { 3199, 3200, 6599, 6600 }) {
            var name = erosion < 3200 ? "frozenvolcanic" : erosion < 6600 ? "sulphuricplain" : "sulphuricmagma";
            for (long depth : new long[] { -10000, 10000 }) {
                assertEquals("gtocore:extrasolar/" + name, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, depth, 0)).toString());
            }
        }
        assertFalse(catalog.biomes(planet.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY).complete());
        assertEquals(UNKNOWN, catalog.biomes(planet.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/magmaoceanfloor")));
    }

    @Test
    void gasGiantUsesAltitudeAndAnExplicitlyEmptySurfaceSecondaryPool() {
        checkGiant(ExtrasolarWorlds.GAS_GIANT, "fugasgiantunderground");
    }

    @Test
    void protoGiantHasSeparateDepthsAndNoSurfaceSecondaries() {
        checkGiant(ExtrasolarWorlds.PROTO_GIANT, "fugasgiantunderground2");
    }

    @Test
    void flameGiantRetainsTheAltitudeSplitAndRaisesOnlyItsOwnTemperature() {
        var giant = ExtrasolarWorlds.FLAME_GIANT;
        checkGiant(giant, "fugasgiantunderground3");
        assertEquals(850, giant.environment().temperature());
        assertEquals(145, ExtrasolarWorlds.GAS_GIANT.environment().temperature());
        assertEquals(145, ExtrasolarWorlds.PROTO_GIANT.environment().temperature());
    }

    private void checkGiant(PlanetWorldDefinition giant, String lowerName) {
        var lower = ResourceLocation.parse("gtocore:extrasolar/" + lowerName);
        assertEquals(PRESENT, catalog.biomes(giant.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(lower));
        var source = climateSource(giant);
        for (long erosion : new long[] { -10000, 0, 10000 }) {
            assertEquals(giant.id(), source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 0, 0)));
            assertEquals(lower, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, -1, 0)));
        }
        var surface = catalog.biomes(giant.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertTrue(surface.complete());
        assertTrue(surface.entries().isEmpty());
        assertEquals(ABSENT, surface.membership(lower));
        assertEquals(UNKNOWN, catalog.biomes(giant.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY).membership(lower));
    }

    @Test
    void frozenMoonCutsAcrossTwoShallowRegionsIndependentlyOfSurfaceRidges() {
        var world = ExtrasolarWorlds.FROZEN_MOON;
        var source = climateSource(world);
        var crystal = ResourceLocation.parse("gtocore:extrasolar/supermatterzone");
        var clouds = ResourceLocation.parse("gtocore:extrasolar/icecloudsmoonunderground");
        var rock = ResourceLocation.parse("gtocore:extrasolar/icemoonunderground");
        for (long erosion : new long[] { -5001, -5000, 6249, 6250 }) {
            assertEquals(erosion < 6250 ? world.id() : crystal, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3749, 0)));
            assertEquals(erosion < -5000 ? clouds : rock, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3750, 0)));
        }
        var secondary = catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertEquals(PRESENT, secondary.membership(crystal));
        assertEquals(UNKNOWN, secondary.membership(ResourceLocation.parse("gtocore:extrasolar/ice")));
        var shallow = catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY);
        assertTrue(shallow.complete());
        assertEquals(List.of(clouds, rock), shallow.entries());
        assertEquals(UNKNOWN, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY).membership(rock));
    }

    @Test
    void fungalAndInfernusHaveDistinctRidgesAndShareOnlyConfirmedBiomes() {
        checkStrata(ExtrasolarWorlds.FUNGAL, -5000, 5000, 3750, "fieldofbracken", "fungus", "wartfield", "shroomcave");
        checkStrata(ExtrasolarWorlds.INFERNUS, -5000, 5500, 3750, "wastelandmini", "infernus", "sulphuricmagma", "infernusunderground");
        var vents = catalog.knownHosts(ResourceLocation.parse("gtocore:extrasolar/sulphuricmagma"));
        assertTrue(vents.contains(new GalaxyCatalog.BiomeHost(ExtrasolarWorlds.INFERNUS.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)));
        assertTrue(vents.contains(new GalaxyCatalog.BiomeHost(ExtrasolarWorlds.FROZEN_VOLCANIC.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)));
    }

    @Test
    void aethericHasItsOwnUndergroundAndNoConfirmedCoast() {
        var world = ExtrasolarWorlds.AETHERIC;
        var source = climateSource(world);
        var underground = ResourceLocation.parse("gtocore:extrasolar/aetherseaunderground");
        for (long erosion : new long[] { -10000, 3000, 5000, 10000 }) {
            assertEquals(world.id(), source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3749, 0)));
            assertEquals(underground, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3750, 0)));
        }
        assertEquals(PRESENT, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(underground));
        var coast = ResourceLocation.parse("gtocore:extrasolar/aetherbreakwater");
        assertEquals(UNKNOWN, catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY).membership(coast));
        assertEquals(ABSENT, catalog.biomes(ExtrasolarWorlds.AETHER_WORLD.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(underground));
    }

    @Test
    void darkInfernusShiftsTheVentsAndSharesTheInfernusUnderground() {
        var dark = ExtrasolarWorlds.DARK_INFERNUS;
        checkStrata(dark, -5000, 6000, 3750, "wastelandmini", "infernusdark", "sulphuricmagma", "infernusunderground");
        var lower = catalog.knownHosts(ResourceLocation.parse("gtocore:extrasolar/infernusunderground"));
        assertTrue(lower.contains(new GalaxyCatalog.BiomeHost(ExtrasolarWorlds.INFERNUS.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)));
        assertTrue(lower.contains(new GalaxyCatalog.BiomeHost(dark.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)));
        assertTrue(dark.environment().solarPower() < ExtrasolarWorlds.INFERNUS.environment().solarPower());
    }

    @Test
    void bogSeparatesWetLowlandsFromDeadwoodAboveTheSameSubsurface() {
        checkStrata(ExtrasolarWorlds.BOG, -5000, 5000, 3750, "murkyswamp", "bog", "deadwood", "bogunderground");
        assertEquals(PRESENT, catalog.biomes(ExtrasolarWorlds.BOG.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/fieldofbracken")));
    }

    @Test
    void nitrogenSeaKeepsItsIceBeltAndAddsPolarHabitats() {
        var world = ExtrasolarWorlds.NITROGEN_SEA;
        var source = climateSource(world);
        var ice = ResourceLocation.parse("gtocore:extrasolar/magicsnowland");
        var floor = ResourceLocation.parse("gtocore:extrasolar/nitrogenseafloor");
        for (long erosion : new long[] { -10000, 6499, 6500, 10000 }) {
            assertEquals(erosion < 6500 ? world.id() : ice, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, -1, 0)));
            assertEquals(floor, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 0, 0)));
        }
        var secondary = catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertEquals(PRESENT, secondary.membership(ice));
        assertEquals(PRESENT, secondary.membership(ResourceLocation.parse("gtocore:extrasolar/icewaste")));
        assertEquals(PRESENT, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(floor));
        assertFalse(world.environment().oxygen());
        assertEquals(77, world.environment().temperature());
    }

    @Test
    void toxicMoonHasBothAndOnlyTheTwoLunarSecondaryBelts() {
        var world = ExtrasolarWorlds.TOXIC_MOON;
        checkStrata(world, -5000, 6000, 3750, "wastelandminimoon", "moon_toxic", "supermatterzonemoon", "moontoxicunderground", true);
        var belts = catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertEquals(2, belts.entries().size());
        assertEquals(ABSENT, belts.membership(ResourceLocation.parse("gtocore:extrasolar/supermatterzone")));
        assertEquals(ExtrasolarWorlds.ROCKY_MOON.environment().gravity(), world.environment().gravity());
        assertFalse(world.environment().oxygen());
    }

    @Test
    void primevalForestLeavesOtherForestCandidatesUnresolved() {
        var world = ExtrasolarWorlds.PRIMEVAL_FOREST;
        checkStrata(world, -5000, 5000, 3750, "birchforest", "arboreal", "pineforest", "arborealunderground");
        assertTrue(world.environment().oxygen());
        assertEquals(UNKNOWN, catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/deadwood")));
    }

    @Test
    void darkIceWasteSharesTheFrozenMoonCrystalBeltButNotItsLowerLayer() {
        var dark = ExtrasolarWorlds.DARK_ICE_WASTE;
        checkStrata(dark, -5500, 6250, 3750, "crystalswamp", "icewastedark", "supermatterzone", "icewasteunderground");
        var hosts = catalog.knownHosts(ResourceLocation.parse("gtocore:extrasolar/supermatterzone"));
        assertTrue(hosts.contains(new GalaxyCatalog.BiomeHost(dark.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)));
        assertTrue(hosts.contains(new GalaxyCatalog.BiomeHost(ExtrasolarWorlds.FROZEN_MOON.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)));
        assertEquals(ABSENT, catalog.biomes(dark.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/icemoonunderground")));
    }

    @Test
    void strangeSeaLimitsCellFieldsToTheSurfaceAboveTheCommonFloor() {
        var world = ExtrasolarWorlds.STRANGE_SEA;
        var source = climateSource(world);
        var cells = ResourceLocation.parse("gtocore:extrasolar/cellfieldstrange");
        var floor = ResourceLocation.parse("gtocore:extrasolar/strangeseafloor");
        for (long erosion : new long[] { -10000, 4999, 5000, 10000 }) {
            assertEquals(erosion < 5000 ? world.id() : cells, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, -1, 0)));
            assertEquals(floor, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 0, 0)));
        }
        var secondary = catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertEquals(PRESENT, secondary.membership(cells));
        assertFalse(secondary.complete());
        assertEquals(PRESENT, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(floor));
        assertFalse(world.environment().oxygen());
    }

    @Test
    void iceGiantKeepsTheGasGiantAltitudeSplitInAColderAtmosphere() {
        var giant = ExtrasolarWorlds.ICE_GIANT;
        checkGiant(giant, "fugasgiantunderground4");
        assertEquals(65, giant.environment().temperature());
        assertFalse(giant.environment().oxygen());
    }

    @Test
    void shadowMoonIncludesTheElderRegionBeyondTheBaseBelts() {
        var moon = ExtrasolarWorlds.SHADOW_MOON;
        checkStrata(moon, -5000, 6000, 3750, "cellfield", "moon_shadow", "corruptmoon", "moonshadowunderground", true);
        assertEquals(PRESENT, catalog.biomes(moon.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/elder")));
        assertFalse(moon.environment().oxygen());
        assertEquals(ExtrasolarWorlds.ROCKY_MOON.environment().gravity(), moon.environment().gravity());
        assertTrue(moon.environment().solarPower() < ExtrasolarWorlds.ROCKY_MOON.environment().solarPower());
    }

    @Test
    void volcanicPrimevalRetainsBirchLowlandsAndReplacesTheUplandPines() {
        var world = ExtrasolarWorlds.VOLCANIC_PRIMEVAL;
        checkStrata(world, -5000, 5000, 3750, "birchforest", "arboreal2", "wastelandmini", "arboreal2underground");
        var birch = catalog.knownHosts(ResourceLocation.parse("gtocore:extrasolar/birchforest"));
        assertTrue(birch.contains(new GalaxyCatalog.BiomeHost(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)));
        assertTrue(birch.contains(new GalaxyCatalog.BiomeHost(ExtrasolarWorlds.PRIMEVAL_FOREST.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)));
        assertTrue(world.environment().oxygen());
        assertTrue(world.environment().temperature() > ExtrasolarWorlds.PRIMEVAL_FOREST.environment().temperature());
    }

    @Test
    void atropusSeaKeepsVentsInTheShallowSecondaryPoolOnly() {
        var sea = ExtrasolarWorlds.ATROPUS_SEA;
        var source = climateSource(sea);
        var floor = ResourceLocation.parse("gtocore:extrasolar/bloodstoneseafloor");
        var vent = ResourceLocation.parse("gtocore:extrasolar/deepseaventblood");
        for (long erosion : new long[] { -10000, -4501, -4500, 10000 }) {
            assertEquals(sea.id(), source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, -1, 0)));
            assertEquals(erosion < -4500 ? vent : floor, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 0, 0)));
        }
        var primary = catalog.biomes(sea.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY);
        var secondary = catalog.biomes(sea.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY);
        assertEquals(PRESENT, primary.membership(floor));
        assertEquals(ABSENT, primary.membership(vent));
        assertEquals(PRESENT, secondary.membership(vent));
        assertEquals(ABSENT, secondary.membership(floor));
        assertEquals(UNKNOWN, catalog.biomes(sea.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY).membership(vent));
        assertTrue(catalog.knownHosts(vent).contains(new GalaxyCatalog.BiomeHost(sea.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY)));
    }

    @Test
    void aVentBeltCannotStandInForAMissingPrimarySeabed() {
        var sea = ExtrasolarWorlds.ATROPUS_SEA;
        assertThrows(IllegalArgumentException.class, () -> new PlanetWorldDefinition(sea.id(), sea.version(), sea.noiseSettings(),
                sea.environment(), sea.primary(), sea.secondary(), false, new ObjectArrayList<>(), sea.subsurfaceSecondary(), true));
    }

    @Test
    void darkArcticSeparatesTheShoreBoundaryFromTwoPrimarySeabeds() {
        var sea = ExtrasolarWorlds.DARK_ARCTIC;
        var source = climateSource(sea);
        var island = ResourceLocation.parse("gtocore:extrasolar/wastelandmini");
        var deep = ResourceLocation.parse("gtocore:extrasolar/nitrogenseafloor");
        var ice = ResourceLocation.parse("gtocore:extrasolar/icewasteunderground");
        for (long erosion : new long[] { -3501, -3500, 5999, 6000 }) {
            assertEquals(erosion < 6000 ? sea.id() : island, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, -1, 0)));
            assertEquals(erosion < -3500 ? deep : ice, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 0, 0)));
        }
        var floor = catalog.biomes(sea.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY);
        assertTrue(floor.complete());
        assertEquals(List.of(ice, deep), floor.entries());
        assertEquals(UNKNOWN, catalog.biomes(sea.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY).membership(deep));
        var shores = catalog.biomes(sea.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertEquals(PRESENT, shores.membership(island));
        assertEquals(UNKNOWN, shores.membership(ResourceLocation.parse("gtocore:extrasolar/volcanic")));
    }

    @Test
    void toxicGiantKeepsAnEmptySurfaceSecondaryPoolAboveItsOwnDepths() {
        var giant = ExtrasolarWorlds.TOXIC_GIANT;
        checkGiant(giant, "fugasgiantunderground5");
        assertFalse(giant.environment().oxygen());
        assertEquals(295, giant.environment().temperature());
    }

    @Test
    void darkRedDesertChannelsOverrideBothMesaBoundaries() {
        var planet = ExtrasolarWorlds.DARK_RED_DESERT;
        var source = climateSource(planet);
        var sand = ResourceLocation.parse("gtocore:extrasolar/finesand");
        for (long erosion : new long[] { -5001, -5000, 4999, 5000 }) {
            var belt = erosion < -5000 ? "aliendesert" : erosion < 5000 ? "desertwastesdark" : "badlands";
            for (long vegetation : new long[] { -10000, 10000 }) {
                assertEquals(sand, source.findValue(new Climate.TargetPoint(0, vegetation, 0, erosion, 0, 850)));
                assertEquals("gtocore:extrasolar/" + belt, source.findValue(new Climate.TargetPoint(0, vegetation, 0, erosion, 0, 851)).toString());
            }
        }
        var secondary = catalog.biomes(planet.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertEquals(PRESENT, secondary.membership(sand));
        assertEquals(UNKNOWN, secondary.membership(ResourceLocation.parse("gtocore:extrasolar/oasis")));
        assertEquals(PRESENT, catalog.biomes(planet.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/furuinsunderground")));
        assertTrue(planet.environment().solarPower() < ExtrasolarWorlds.RED_DESERT.environment().solarPower());
    }

    @Test
    void darkPrimevalPlacesRuinsUnderDeadwoodAndForestStrataUnderBothLowerBelts() {
        var forest = ExtrasolarWorlds.DARK_PRIMEVAL;
        var source = climateSource(forest);
        var ruins = ResourceLocation.parse("gtocore:extrasolar/furuinsunderground");
        var earth = ResourceLocation.parse("gtocore:extrasolar/arborealunderground");
        for (long erosion : new long[] { -5001, -5000, 4999, 5000 }) {
            var surface = erosion < -5000 ? "crystalswamp" : erosion < 5000 ? "arborealdark" : "deadwood";
            assertEquals("gtocore:extrasolar/" + surface, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3749, 0)).toString());
            assertEquals(erosion < 5000 ? earth : ruins, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3750, 0)));
        }
        var primary = catalog.biomes(forest.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY);
        assertTrue(primary.complete());
        assertEquals(List.of(earth, ruins), primary.entries());
        assertEquals(UNKNOWN, catalog.biomes(forest.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY).membership(ruins));
        assertEquals(ABSENT, catalog.biomes(ExtrasolarWorlds.PRIMEVAL_FOREST.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(ruins));
        assertTrue(forest.environment().oxygen());
    }

    @Test
    void tidewaterUsesIndependentEstuaryAndSeabedBoundaries() {
        var sea = ExtrasolarWorlds.TIDEWATER;
        var source = climateSource(sea);
        for (long erosion : new long[] { -5001, -5000, -1501, -1500, 999, 1000, 4499, 4500, 5999, 6000 }) {
            var upper = erosion < 4500 ? "tidewater" : erosion < 6000 ? "estuarydark" : "breakwater";
            var lower = erosion < -5000 ? "deepseaventdark" : erosion < -1500 ? "kelpforestdark" : erosion < 1000 ? "tidewaterfloor" : "coralreefdark";
            assertEquals("gtocore:extrasolar/" + upper, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, -1, 0)).toString());
            assertEquals("gtocore:extrasolar/" + lower, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 0, 0)).toString());
        }
        var shore = catalog.biomes(sea.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertEquals(PRESENT, shore.membership(ResourceLocation.parse("gtocore:extrasolar/estuarydark")));
        assertEquals(PRESENT, shore.membership(ResourceLocation.parse("gtocore:extrasolar/corruptmoon")));
        var floor = catalog.biomes(sea.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY);
        assertTrue(floor.complete());
        assertEquals(List.of(ResourceLocation.parse("gtocore:extrasolar/coralreefdark"),
                ResourceLocation.parse("gtocore:extrasolar/deepseaventdark"), ResourceLocation.parse("gtocore:extrasolar/kelpforestdark")), floor.entries());
        assertEquals(ABSENT, floor.membership(ResourceLocation.parse("gtocore:extrasolar/tidewaterfloor")));
    }

    @Test
    void irradiatedSeparatesWastePoolsFromSporeUplands() {
        var planet = ExtrasolarWorlds.IRRADIATED;
        checkStrata(planet, -5000, 5000, 3750, "biowastes", "irradiated", "wartfield", "irradiatedunderground");
        assertEquals(UNKNOWN, catalog.biomes(planet.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/swamp")));
        assertFalse(planet.environment().oxygen());
    }

    @Test
    void lightlessSharesCellFieldsWithShadowMoonAndHasNoSolarOutput() {
        var planet = ExtrasolarWorlds.LIGHTLESS;
        checkStrata(planet, -5000, 6000, 3750, "bloodgulch", "lightless", "cellfield", "lightlessunderground");
        var hosts = catalog.knownHosts(ResourceLocation.parse("gtocore:extrasolar/cellfield"));
        assertTrue(hosts.contains(new GalaxyCatalog.BiomeHost(planet.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)));
        assertTrue(hosts.contains(new GalaxyCatalog.BiomeHost(ExtrasolarWorlds.SHADOW_MOON.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)));
        assertEquals(0, planet.environment().solarPower());
        assertFalse(planet.environment().oxygen());
    }

    @Test
    void tabulaRasaUsesOneGardenBiomeAndTheExistingPrimevalStratum() {
        var world = ExtrasolarWorlds.TABULA_RASA;
        var source = climateSource(world);
        var fossil = ResourceLocation.parse("gtocore:extrasolar/arborealunderground");
        for (long erosion : new long[] { -10000, -4000, 0, 4000, 10000 }) {
            assertEquals(world.id(), source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3749, 0)));
            assertEquals(fossil, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3750, 0)));
        }
        assertEquals(PRESENT, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(fossil));
        assertFalse(catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY).complete());
        assertTrue(world.environment().oxygen());
        assertEquals("calm", world.environment().weatherProfile());
    }

    @Test
    void rainforestKeepsItsOwnSubsurfaceUnderBambooAndBracken() {
        var forest = ExtrasolarWorlds.RAINFOREST;
        checkStrata(forest, -5000, 5000, 3750, "fieldofbamboo", "thickjungle", "fieldofbracken", "thickjungleunderground");
        assertEquals(PRESENT, catalog.biomes(forest.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/fieldofbanana")));
        assertTrue(forest.environment().oxygen());
        assertEquals("overworld", forest.environment().weatherProfile());
    }

    @Test
    void gelatinousSharesWartFieldsButKeepsItsOwnCrust() {
        var planet = ExtrasolarWorlds.GELATINOUS;
        checkStrata(planet, -5000, 5000, 3750, "blisterbushfield", "slimeworld", "wartfield", "slimeworldunderground");
        var hosts = catalog.knownHosts(ResourceLocation.parse("gtocore:extrasolar/wartfield"));
        assertTrue(hosts.contains(new GalaxyCatalog.BiomeHost(planet.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)));
        assertTrue(hosts.contains(new GalaxyCatalog.BiomeHost(ExtrasolarWorlds.IRRADIATED.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)));
        assertFalse(planet.environment().oxygen());
    }

    @Test
    void darkMagmaKeepsBothShoreBoundariesWithoutInventingASeabed() {
        var planet = ExtrasolarWorlds.DARK_MAGMA;
        var source = climateSource(planet);
        for (long erosion : new long[] { 4999, 5000, 7499, 7500 }) {
            var expected = "gtocore:extrasolar/" + (erosion < 5000 ? "magmadark" : erosion < 7500 ? "wastelandmini" : "sulphuricmagma");
            for (long depth : new long[] { -1, 0, 10000 }) {
                assertEquals(expected, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, depth, 0)).toString());
            }
        }
        assertEquals(UNKNOWN, catalog.biomes(planet.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/magmaoceanfloor")));
        assertFalse(catalog.biomes(planet.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY).complete());
    }

    @Test
    void atropusLandAndSeaHaveSeparateCandidatePools() {
        var planet = ExtrasolarWorlds.ATROPUS;
        checkStrata(planet, -5000, 5000, 3750, "atropusrot", "atropus", "atropusbone", "atropusunderground", true);
        assertEquals(ABSENT, catalog.biomes(planet.id(), PlanetLayer.SURFACE, RegionRole.PRIMARY).membership(ExtrasolarWorlds.ATROPUS_SEA.id()));
        assertEquals(PRESENT, catalog.biomes(planet.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/atropusbonecaves")));
        assertFalse(planet.environment().oxygen());
    }

    @Test
    void cyberSphereKeepsItsMetallicUndergroundUnderAllThreeDecks() {
        var world = ExtrasolarWorlds.CYBER_SPHERE;
        checkStrata(world, -5000, 5000, 3750, "metalworks", "metallicmoon", "metaljungle", "metallicunderground", true);
        assertEquals(PRESENT, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/metalworksunderground1")));
        assertFalse(world.environment().oxygen());
    }

    @Test
    void edenSharesPrimevalFossilStrataWithTabulaRasa() {
        var world = ExtrasolarWorlds.EDEN;
        checkStrata(world, -5000, 5000, 3750, "flowerforest", "eden", "snowyforest", "arborealunderground");
        var hosts = catalog.knownHosts(ResourceLocation.parse("gtocore:extrasolar/arborealunderground"));
        assertTrue(hosts.contains(new GalaxyCatalog.BiomeHost(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)));
        assertTrue(hosts.contains(new GalaxyCatalog.BiomeHost(ExtrasolarWorlds.TABULA_RASA.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)));
        assertTrue(world.environment().oxygen());
    }

    @Test
    void tarBallUsesTheResolvedTarPitBiomeInsteadOfTheRegionCode() {
        var world = ExtrasolarWorlds.TAR_BALL;
        checkStrata(world, -5500, 5500, 3750, "wastelandmini", "tarball", "sulphuricmagma", "fftarpit");
        assertEquals(ABSENT, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/fftarunderground")));
        assertFalse(world.environment().oxygen());
    }

    @Test
    void darkSnowKeepsTwoConfirmedShallowRegionsAndOneGap() {
        var world = ExtrasolarWorlds.DARK_SNOW;
        var source = climateSource(world);
        for (long erosion : new long[] { -5001, -5000, 5499, 5500 }) {
            var expected = erosion < -5000 ? "energyorbforest" : erosion < 5500 ? "snowdark" : "crystalplain";
            for (long depth : new long[] { -10000, 0, 3750, 10000 }) {
                assertEquals("gtocore:extrasolar/" + expected, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, depth, 0)).toString());
            }
        }
        var primary = catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY);
        assertEquals(PRESENT, primary.membership(ResourceLocation.parse("gtocore:extrasolar/icewasteunderground")));
        assertEquals(PRESENT, primary.membership(ResourceLocation.parse("gtocore:extrasolar/nitrogenseafloor")));
        assertEquals(UNKNOWN, primary.membership(ResourceLocation.parse("gtocore:extrasolar/magmaoceanfloor")));
        assertEquals("glacio", world.environment().weatherProfile());
    }

    @Test
    void nightmareAtropusRetainsTheSharedStrataAndDistinctSurface() {
        var world = ExtrasolarWorlds.NIGHTMARE_ATROPUS;
        checkStrata(world, -5000, 5000, 3750, "atropuswartfield", "atropusdark", "atropuselder", "atropusunderground", true);
        assertEquals(ABSENT, catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.PRIMARY).membership(ExtrasolarWorlds.ATROPUS.id()));
        assertTrue(world.environment().solarPower() < ExtrasolarWorlds.ATROPUS.environment().solarPower());
    }

    @Test
    void newLandTemplatesStayOutOfAllChartSlots() {
        for (var world : List.of(ExtrasolarWorlds.CYBER_SPHERE, ExtrasolarWorlds.EDEN, ExtrasolarWorlds.TAR_BALL,
                ExtrasolarWorlds.DARK_SNOW, ExtrasolarWorlds.NIGHTMARE_ATROPUS)) {
            assertEquals(DimensionTemplate.SpawnPolicy.SURFACE, world.spawnPolicy());
            for (String id : List.of("inner", "outer", "water")) {
                var slot = new OrbitSlot(ResourceLocation.parse("gtocore:extrasolar/" + id), OrbitSlot.BodyRole.PRIMARY);
                for (var star : ExtrasolarChart.Star.values()) assertEquals(ABSENT, catalog.planetCandidate(star.id, slot, world.id()));
            }
        }
    }

    @Test
    void surfaceBandsResolveAtBothSidesOfEveryBoundary() {
        checkSurface(ExtrasolarWorlds.MOUNTAINOUS, new int[] { -5000, -2000, 1200, 4500 },
                "hotsprings", "mountainous", "mountainous2", "mountainous3", "mountainous4");
        checkSurface(ExtrasolarWorlds.FOREST, new int[] { -5000, 2000, 5500 },
                "birchforest", "forest", "autumnforest", "deadwood");
        checkSurface(ExtrasolarWorlds.SULFURIC_OCEAN, new int[0],
                "sulphuricocean");
        checkSurface(ExtrasolarWorlds.DARK_TUNDRA, new int[] { -5500, 5000 },
                "ashgarden", "tundradark", "sulphuricplain");
        checkSurface(ExtrasolarWorlds.PROTO_WORLD, new int[] { -5000, 5000 },
                "blisterbushfield", "protoworld", "primevalforest");
        checkSurface(ExtrasolarWorlds.BARREN, new int[] { 0 },
                "barren2", "barren3");
        checkSurface(ExtrasolarWorlds.GARDEN, new int[] { -5000, 5000 },
                "flowerforest", "garden", "birchforest");
        checkSurface(ExtrasolarWorlds.OCEAN, new int[] { 5000 },
                "ocean", "estuary");
        checkSurface(ExtrasolarWorlds.SULFURIC, new int[] { -5000, 5500 },
                "crystalswamp", "sulphuric", "sulphuricmagma");
        checkSurface(ExtrasolarWorlds.DARK_PROTO_WORLD, new int[] { -5000, 5000 },
                "alienforest", "protoworlddark", "corruptedforest");
        checkSurface(ExtrasolarWorlds.DESERT, new int[] { -5000, 5000 },
                "desertoasis", "desert", "calichefield");
        checkSurface(ExtrasolarWorlds.JUNGLE, new int[] { -5000, 5000 },
                "crystalswamp", "jungle", "irradiatedwaste");
        checkSurface(ExtrasolarWorlds.MAGMA, new int[0],
                "magma");
        checkSurface(ExtrasolarWorlds.DARK_SULFURIC, new int[] { -5500, 6000 },
                "wastelandmini", "sulphuricdark", "sulphuricmagma");
        checkSurface(ExtrasolarWorlds.ALIEN, new int[] { -5000, 5000 },
                "blisterbushfield", "alien", "aliendesert");
    }

    @Test
    void remainingTerrainTemplatesKeepTheirBoundariesAndStayOutsideTheChart() {
        checkSurface(ExtrasolarWorlds.LUNAR, new int[0],
                "moon");
        checkSurface(ExtrasolarWorlds.SAVANNAH, new int[] { -5000, 5000 },
                "meadow", "savannah", "calichefield");
        checkSurface(ExtrasolarWorlds.ARCTIC, new int[0],
                "arctic");
        checkSurface(ExtrasolarWorlds.SNOW, new int[] { -5000, 5500 },
                "snowyforest", "snow", "magicsnowland");
        checkSurface(ExtrasolarWorlds.SHADOW, new int[] { -5000, -2000, 2000, 5000 },
                "atropusdark", "lightless", "arborealdark", "moon_shadow", "metaljungle");

        checkSurface(ExtrasolarWorlds.SCORCHED_CITY, new int[] { -5000, 5000 },
                "wastelandmini", "scorchedcity", "sulphuricmagma");
        checkSurface(ExtrasolarWorlds.TENTACLE, new int[0],
                "tentacle");
        checkSurface(ExtrasolarWorlds.TOXIC, new int[0],
                "toxic");
        checkSurface(ExtrasolarWorlds.TUNDRA, new int[] { -5000, 5500 },
                "pineforest", "tundra", "icepines");
        checkSurface(ExtrasolarWorlds.SUPER_DENSE, new int[] { -5000, 0, 5000 },
                "calichefield", "crystalmoon", "urbanwasteland", "metallicmoon");

        checkSurface(ExtrasolarWorlds.URBAN_WASTELAND, new int[] { -5000, 0, 5000 },
                "wastelandmini", "urbanwasteland", "urbanwasteland2", "deadwood");
        checkSurface(ExtrasolarWorlds.TENTACLE_VARIANT_10, new int[0],
                "futentaclet10");
        checkSurface(ExtrasolarWorlds.BLOODSTONE, new int[] { -5000, 5000 },
                "bloodgulch", "bloodstone", "supermatterzone");
        checkSurface(ExtrasolarWorlds.VOLCANIC, new int[] { -3750, 6250 },
                "wastelandmini", "volcanic", "sulphuricplain");
        checkSurface(ExtrasolarWorlds.MIDNIGHT, new int[0],
                "midnight");

        checkSurface(ExtrasolarWorlds.URBAN_WASTELAND_2, new int[] { -2000, 5000 },
                "urbanwasteland", "urbanwasteland2", "precursorsurface");
        checkSurface(ExtrasolarWorlds.SHOGGOTH, new int[] { -5000, 5000 },
                "energyorbforest", "icewastedark", "supermatterzone");
        checkSurface(ExtrasolarWorlds.UNKNOWN_WORLD, new int[] { -3500, 3500 },
                "arboreal", "protoworld", "urbanwasteland");
    }

    @Test
    void subsurfaceRegionsSwitchAtTheFirstShallowColumn() {
        checkShallow(ExtrasolarWorlds.SHADOW, new int[] { -4000, -1500, 1500, 4000 },
                "atropusunderground", "lightlessunderground", "penumbraunderground", "moonshadowunderground", "metallicunderground");
        checkShallow(ExtrasolarWorlds.SUPER_DENSE, new int[] { 0 },
                "crystalmoonunderground", "metallicunderground");
        checkShallow(ExtrasolarWorlds.URBAN_WASTELAND, new int[0],
                "wastelandunderground");
        checkShallow(ExtrasolarWorlds.BLOODSTONE, new int[0],
                "bloodstoneunderground");
        checkShallow(ExtrasolarWorlds.URBAN_WASTELAND_2, new int[0],
                "wastelandunderground");
        checkShallow(ExtrasolarWorlds.SHOGGOTH, new int[0],
                "atropusunderground");
        checkShallow(ExtrasolarWorlds.UNKNOWN_WORLD, new int[] { 0 },
                "arborealunderground", "ffcrystalrealm");
    }

    private void checkShallow(PlanetWorldDefinition world, int[] boundaries, String... names) {
        var source = climateSource(world);
        var pool = catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY);
        assertEquals(world == ExtrasolarWorlds.UNKNOWN_WORLD ? 95 : names.length, pool.entries().size());
        for (int i = 0; i < names.length; i++) {
            var expected = ResourceLocation.parse("gtocore:extrasolar/" + names[i]);
            assertEquals(PRESENT, pool.membership(expected));
            int low = i == 0 ? -10000 : boundaries[i - 1];
            int high = i == boundaries.length ? 10000 : boundaries[i] - 1;
            for (int erosion : new int[] { low, high }) {
                assertEquals(expected, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 3750, 0)), world.id().toString());
                assertEquals(expected, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, 10000, 0)), world.id().toString());
            }
        }
    }

    @Test
    void partialSurfaceAndShallowMappingsAreIndependent() {
        var missing = ResourceLocation.parse("gtocore:extrasolar/ffcrystalcavern");
        var unknown = ExtrasolarWorlds.UNKNOWN_WORLD.id();
        assertEquals(UNKNOWN, catalog.biomes(unknown, PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(missing));
        for (var world : List.of(ExtrasolarWorlds.SHADOW, ExtrasolarWorlds.SUPER_DENSE)) {
            assertFalse(catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.PRIMARY).complete());
            assertEquals(ABSENT, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(missing));
        }
        for (var world : List.of(ExtrasolarWorlds.URBAN_WASTELAND, ExtrasolarWorlds.URBAN_WASTELAND_2)) {
            var pool = catalog.planet(world.id()).regions(PlanetLayer.SURFACE, RegionRole.PRIMARY);
            assertTrue(pool.complete());
            assertEquals(2, pool.entries().size());
            var primaries = catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.PRIMARY);
            assertEquals(PRESENT, primaries.membership(ExtrasolarWorlds.URBAN_WASTELAND.id()));
            assertEquals(PRESENT, primaries.membership(ExtrasolarWorlds.URBAN_WASTELAND_2.id()));
        }
        var shoggoth = catalog.biomes(ExtrasolarWorlds.SHOGGOTH.id(), PlanetLayer.SURFACE, RegionRole.PRIMARY);
        assertEquals(List.of(ExtrasolarWorlds.DARK_ICE_WASTE.id()), shoggoth.entries());
        assertEquals(ABSENT, shoggoth.membership(ExtrasolarWorlds.SHOGGOTH.id()));
    }

    @Test
    void arcticAndToxicUseDifferentLandingPolicies() {
        assertEquals(DimensionTemplate.SpawnPolicy.WATER_SURFACE, ExtrasolarWorlds.ARCTIC.spawnPolicy());
        assertEquals(DimensionTemplate.SpawnPolicy.GUARDED_SEA, ExtrasolarWorlds.TOXIC.spawnPolicy());
        assertFalse(ExtrasolarWorlds.TOXIC.environment().oxygen());
        assertEquals("mars", ExtrasolarWorlds.VOLCANIC.environment().weatherProfile());
        assertEquals(0, ExtrasolarWorlds.MIDNIGHT.environment().solarPower());
        assertTrue(ExtrasolarWorlds.SUPER_DENSE.environment().gravity() > ExtrasolarWorlds.SAVANNAH.environment().gravity());
    }

    private void checkSurface(PlanetWorldDefinition world, int[] boundaries, String... names) {
        var source = climateSource(world);
        int depth = world.subsurface().isEmpty() ? 10000 :
                world == ExtrasolarWorlds.SULFURIC_OCEAN ? -1 : 3749;
        for (int i = 0; i < names.length; i++) {
            var expected = ResourceLocation.parse("gtocore:extrasolar/" + names[i]);
            long low = i == 0 ? -10000 : boundaries[i - 1];
            long high = i == boundaries.length ? 10000 : boundaries[i] - 1;
            for (long erosion : new long[] { low, high }) {
                assertEquals(expected, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, -10000, 0)), world.id().toString());
                assertEquals(expected, source.findValue(new Climate.TargetPoint(0, 0, 0, erosion, depth, 0)), world.id().toString());
            }
        }
        for (String id : List.of("inner", "outer", "water")) {
            var slot = new OrbitSlot(ResourceLocation.parse("gtocore:extrasolar/" + id), OrbitSlot.BodyRole.PRIMARY);
            var expected = world == ExtrasolarWorlds.OCEAN && id.equals("water") ? PRESENT : ABSENT;
            for (var star : ExtrasolarChart.Star.values()) assertEquals(expected, catalog.planetCandidate(star.id, slot, world.id()));
        }
    }

    @Test
    void oneMountainRegionHasFourConfirmedBiomesAndASeparateSpring() {
        var world = ExtrasolarWorlds.MOUNTAINOUS;
        var pool = catalog.planet(world.id()).regions(PlanetLayer.SURFACE, RegionRole.PRIMARY);
        assertTrue(pool.complete());
        assertEquals(1, pool.entries().size());
        var variants = catalog.region(pool.entries().get(0)).bands().get(0).biomes();
        assertTrue(variants.complete());
        assertEquals(4, variants.entries().size());
        for (var entry : world.primary()) assertEquals(PRESENT, variants.membership(entry.biome()));
        var spring = ResourceLocation.parse("gtocore:extrasolar/hotsprings");
        assertEquals(ABSENT, variants.membership(spring));
        assertEquals(PRESENT, catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY).membership(spring));
        assertEquals(ResourceLocation.parse("gtocore:extrasolar/mountainousunderground"),
                climateSource(world).findValue(new Climate.TargetPoint(0, 0, 0, -5001, 3750, 0)));
    }

    @Test
    void inheritedPrimaryRegionsKeepKnownHostsWithoutRulingOutMissingBiomes() {
        for (var world : List.of(ExtrasolarWorlds.FOREST,
                ExtrasolarWorlds.GARDEN,
                ExtrasolarWorlds.OCEAN,
                ExtrasolarWorlds.DESERT,
                ExtrasolarWorlds.JUNGLE,
                ExtrasolarWorlds.MAGMA,
                ExtrasolarWorlds.ALIEN,
                ExtrasolarWorlds.LUNAR,
                ExtrasolarWorlds.SAVANNAH,
                ExtrasolarWorlds.ARCTIC,
                ExtrasolarWorlds.SNOW,
                ExtrasolarWorlds.SHADOW,
                ExtrasolarWorlds.SCORCHED_CITY,
                ExtrasolarWorlds.TENTACLE,
                ExtrasolarWorlds.TOXIC,
                ExtrasolarWorlds.TUNDRA,
                ExtrasolarWorlds.SUPER_DENSE,
                ExtrasolarWorlds.VOLCANIC,
                ExtrasolarWorlds.MIDNIGHT,
                ExtrasolarWorlds.UNKNOWN_WORLD)) {
            var primaries = catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.PRIMARY);
            assertEquals(world == ExtrasolarWorlds.UNKNOWN_WORLD ? PRESENT : UNKNOWN, primaries.membership(ExtrasolarWorlds.EDEN.id()));
            for (var entry : world.primary()) {
                assertEquals(PRESENT, primaries.membership(entry.biome()));
                var host = new GalaxyCatalog.BiomeHost(world.id(), PlanetLayer.SURFACE, RegionRole.PRIMARY);
                assertTrue(catalog.knownHosts(entry.biome()).contains(host));
            }
        }
        assertEquals(PRESENT, catalog.biomes(ExtrasolarWorlds.FOREST.id(), PlanetLayer.SURFACE, RegionRole.PRIMARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/autumnforest")));
    }

    @Test
    void sulfuricSeafloorVentsHaveTheirOwnDepthAndErosionCutoffs() {
        var world = ExtrasolarWorlds.SULFURIC_OCEAN;
        var source = climateSource(world);
        var vent = ResourceLocation.parse("gtocore:extrasolar/deepseaventsulphur");
        var floor = ResourceLocation.parse("gtocore:extrasolar/sulphuricoceanfloor");
        assertEquals(vent, source.findValue(new Climate.TargetPoint(0, 0, 0, -4501, 0, 0)));
        assertEquals(floor, source.findValue(new Climate.TargetPoint(0, 0, 0, -4500, 0, 0)));
        assertEquals(PRESENT, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY).membership(vent));
        assertEquals(ABSENT, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.SECONDARY).membership(floor));
        assertEquals(UNKNOWN, catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY).membership(vent));
        assertEquals(DimensionTemplate.SpawnPolicy.WATER_SURFACE, world.spawnPolicy());
    }

    @Test
    void barrenHasAnExplicitRegionButOnlyPartialBiomeInformation() {
        var world = ExtrasolarWorlds.BARREN;
        var primary = catalog.planet(world.id()).regions(PlanetLayer.SURFACE, RegionRole.PRIMARY);
        assertTrue(primary.complete());
        assertEquals(1, primary.entries().size());
        assertFalse(catalog.region(primary.entries().get(0)).complete());
        var additions = catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.PRIMARY);
        assertEquals(PRESENT, additions.membership(ResourceLocation.parse("gtocore:extrasolar/barren2")));
        assertEquals(PRESENT, additions.membership(ResourceLocation.parse("gtocore:extrasolar/barren3")));
        assertEquals(UNKNOWN, additions.membership(world.id()));
        assertFalse(catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).complete());
    }

    @Test
    void inheritedOceanKeepsItsExplicitEstuaryAndUnknownFloor() {
        var world = ExtrasolarWorlds.OCEAN;
        var shore = catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY);
        assertTrue(shore.complete());
        assertEquals(PRESENT, shore.membership(ResourceLocation.parse("gtocore:extrasolar/estuary")));
        assertEquals(ABSENT, shore.membership(ExtrasolarWorlds.TIDEWATER.id()));
        assertFalse(catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).complete());
        assertTrue(catalog.biomes(ExtrasolarWorlds.TIDEWATER.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY).complete());
        assertEquals(DimensionTemplate.SpawnPolicy.WATER_SURFACE, world.spawnPolicy());
    }

    @Test
    void protoWorldVariantsShareTheUndergroundAndDifferAboveIt() {
        checkStrata(ExtrasolarWorlds.PROTO_WORLD, -5000, 5000, 3750, "blisterbushfield", "protoworld", "primevalforest", "protoworldunderground");
        checkStrata(ExtrasolarWorlds.DARK_PROTO_WORLD, -5000, 5000, 3750, "alienforest", "protoworlddark", "corruptedforest", "protoworldunderground");
        assertTrue(ExtrasolarWorlds.PROTO_WORLD.environment().oxygen());
        assertFalse(ExtrasolarWorlds.DARK_PROTO_WORLD.environment().oxygen());
    }

    @Test
    void sulfuricVariantsRetainDifferentSlopesAndSharedAcidWeather() {
        checkStrata(ExtrasolarWorlds.SULFURIC, -5000, 5500, 3750, "crystalswamp", "sulphuric", "sulphuricmagma", "sulphuricunderground");
        checkStrata(ExtrasolarWorlds.DARK_SULFURIC, -5500, 6000, 3750, "wastelandmini", "sulphuricdark", "sulphuricmagma", "sulphuricunderground");
        for (var world : List.of(ExtrasolarWorlds.SULFURIC, ExtrasolarWorlds.DARK_SULFURIC)) {
            assertEquals("acid", world.environment().weatherProfile());
            assertFalse(world.environment().oxygen());
        }
        assertTrue(ExtrasolarWorlds.SULFURIC.environment().solarPower() > ExtrasolarWorlds.DARK_SULFURIC.environment().solarPower());
    }

    @Test
    void magmaNeverAdvertisesWaterLandingOrUnverifiedUndergroundBiomes() {
        var world = ExtrasolarWorlds.MAGMA;
        assertNotEquals(DimensionTemplate.SpawnPolicy.WATER_SURFACE, world.spawnPolicy());
        assertEquals(UNKNOWN, catalog.biomes(world.id(), PlanetLayer.SUBSURFACE, RegionRole.PRIMARY)
                .membership(ResourceLocation.parse("gtocore:extrasolar/magmaoceanfloor")));
        assertEquals(UNKNOWN, catalog.biomes(world.id(), PlanetLayer.SURFACE, RegionRole.SECONDARY)
                .membership(ExtrasolarWorlds.DARK_MAGMA.id()));
    }

    @Test
    void newTemplatesStayOutOfBothChartSlots() {
        var worlds = List.of(ExtrasolarWorlds.TOXIC_MOON, ExtrasolarWorlds.PRIMEVAL_FOREST, ExtrasolarWorlds.DARK_ICE_WASTE,
                ExtrasolarWorlds.STRANGE_SEA, ExtrasolarWorlds.ICE_GIANT, ExtrasolarWorlds.SHADOW_MOON,
                ExtrasolarWorlds.VOLCANIC_PRIMEVAL, ExtrasolarWorlds.ATROPUS_SEA, ExtrasolarWorlds.DARK_ARCTIC, ExtrasolarWorlds.TOXIC_GIANT,
                ExtrasolarWorlds.DARK_RED_DESERT, ExtrasolarWorlds.DARK_PRIMEVAL, ExtrasolarWorlds.TIDEWATER, ExtrasolarWorlds.IRRADIATED,
                ExtrasolarWorlds.LIGHTLESS, ExtrasolarWorlds.TABULA_RASA, ExtrasolarWorlds.RAINFOREST, ExtrasolarWorlds.GELATINOUS,
                ExtrasolarWorlds.DARK_MAGMA, ExtrasolarWorlds.ATROPUS);
        for (var star : ExtrasolarChart.Star.values()) {
            for (String slot : List.of("inner", "outer")) {
                var orbit = new OrbitSlot(ResourceLocation.parse("gtocore:extrasolar/" + slot), OrbitSlot.BodyRole.PRIMARY);
                for (var world : worlds) assertEquals(ABSENT, catalog.planetCandidate(star.id, orbit, world.id()));
            }
        }
    }

    @Test
    void registeredWorldsKeepExistingV1SeriesAddresses() {
        String[] inner = { "penumbra", "chromatic", "chromatic", "chromatic", "chromatic", "penumbra" };
        String[] outer = { "icewaste", "icewaste", "penumbra", "icewaste", "penumbra", "icewaste" };
        for (int i = 0; i < inner.length; i++) {
            var system = ExtrasolarChart.generate(42, i + 1);
            assertEquals("gtocore:extrasolar/v1/" + inner[i], system.inner().series.toString());
            assertEquals("gtocore:extrasolar/v1/" + outer[i], system.outer().series.toString());
        }
    }

    @Test
    void extrasolarOrbitsResolveOnlyTheirDeclaredSurfaces() {
        var inner = new OrbitSlot(ResourceLocation.parse("gtocore:extrasolar/inner"), OrbitSlot.BodyRole.PRIMARY);
        var outer = new OrbitSlot(ResourceLocation.parse("gtocore:extrasolar/outer"), OrbitSlot.BodyRole.PRIMARY);
        for (long seed : new long[] { 0, -1, Long.MAX_VALUE, Long.MIN_VALUE, 4269 }) {
            for (int n = 1; n <= ExtrasolarChart.SYSTEMS; n++) {
                var system = ExtrasolarChart.generate(seed, n);
                assertNotEquals(system.inner(), system.outer());
                for (int orbit = 1; orbit <= ExtrasolarChart.ORBITS; orbit++) {
                    var id = system.surface(orbit).id;
                    assertEquals(PRESENT, catalog.biomeCandidate(system.star().id, orbit == 1 ? inner : outer,
                            id, PlanetLayer.SURFACE, RegionRole.PRIMARY, id));
                    assertEquals(ABSENT, catalog.planetCandidate(system.star().id, orbit == 1 ? outer : inner, id));
                    assertFalse(catalog.biomes(id, PlanetLayer.CORE, RegionRole.PRIMARY).complete());
                }
            }
        }
    }

    @Test
    void waterRoutesAreStableAndOnlyUseApprovedWaterTemplates() {
        var worlds = List.of(ExtrasolarWorlds.BOG, ExtrasolarWorlds.STRANGE_SEA, ExtrasolarWorlds.ATROPUS_SEA,
                ExtrasolarWorlds.DARK_ARCTIC, ExtrasolarWorlds.TIDEWATER);
        var slot = new OrbitSlot(ResourceLocation.parse("gtocore:extrasolar/water"), OrbitSlot.BodyRole.PRIMARY);
        for (long seed : new long[] { 42, -1, Long.MIN_VALUE, Long.MAX_VALUE }) {
            for (int i = 0; i < worlds.size(); i++) {
                var chart = ExtrasolarChart.generate(seed, i + 1);
                var world = worlds.get(i);
                assertEquals(6, chart.orbitCount());
                var destination = chart.surface(3);
                assertEquals(world.id(), destination.id);
                assertEquals(i + 1, destination.system);
                assertEquals("gtocore:extrasolar/water/v1/" + world.id().getPath().substring("extrasolar/".length()), destination.series.toString());
                assertEquals(DimensionTemplate.SpawnPolicy.WATER_SURFACE, world.spawnPolicy());
                assertTrue(world.version() > 1, "The test-only v1 template used SURFACE");
                assertEquals(PRESENT, catalog.planetCandidate(chart.star().id, slot, world.id()));
                assertEquals(0, chart.inner().system);
                assertEquals(0, chart.outer().system);
            }
        }
        for (var world : List.of(ExtrasolarWorlds.NITROGEN_SEA, ExtrasolarWorlds.AETHER_WORLD, ExtrasolarWorlds.DARK_MAGMA,
                ExtrasolarWorlds.GAS_GIANT, ExtrasolarWorlds.PROTO_GIANT, ExtrasolarWorlds.FLAME_GIANT,
                ExtrasolarWorlds.ICE_GIANT, ExtrasolarWorlds.TOXIC_GIANT)) {
            assertNotEquals(DimensionTemplate.SpawnPolicy.WATER_SURFACE, world.spawnPolicy());
            for (var star : ExtrasolarChart.Star.values()) assertEquals(ABSENT, catalog.planetCandidate(star.id, slot, world.id()));
        }
    }

    @Test
    void newRocketDestinationsKeepStableSlotsAndLandingPolicies() {
        var sea = DimensionTemplate.SpawnPolicy.GUARDED_SEA;
        var water = DimensionTemplate.SpawnPolicy.WATER_SURFACE;
        var ground = DimensionTemplate.SpawnPolicy.LANDING_PAD;
        var lava = DimensionTemplate.SpawnPolicy.LAVA_PLATFORM;
        var sky = DimensionTemplate.SpawnPolicy.AERIAL_PLATFORM;
        checkRoute(6, 3, ExtrasolarWorlds.OCEAN, water);
        checkRoute(1, 4, ExtrasolarWorlds.ARCTIC, water);
        checkRoute(2, 4, ExtrasolarWorlds.SULFURIC_OCEAN, water);
        checkRoute(3, 4, ExtrasolarWorlds.TENTACLE, ground);
        checkRoute(4, 4, ExtrasolarWorlds.TENTACLE_VARIANT_10, ground);
        checkRoute(5, 4, ExtrasolarWorlds.BLOODSTONE, ground);
        checkRoute(6, 4, ExtrasolarWorlds.URBAN_WASTELAND_2, ground);
        checkRoute(1, 5, ExtrasolarWorlds.SHOGGOTH, ground);
        checkRoute(2, 5, ExtrasolarWorlds.AETHER_WORLD, sea);
        checkRoute(3, 5, ExtrasolarWorlds.NITROGEN_SEA, sea);
        checkRoute(4, 5, ExtrasolarWorlds.TOXIC, sea);
        checkRoute(5, 5, ExtrasolarWorlds.MAGMA, lava);
        checkRoute(6, 5, ExtrasolarWorlds.DARK_MAGMA, lava);
        checkRoute(1, 6, ExtrasolarWorlds.GAS_GIANT, sky);
        checkRoute(2, 6, ExtrasolarWorlds.PROTO_GIANT, sky);
        checkRoute(3, 6, ExtrasolarWorlds.FLAME_GIANT, sky);
        checkRoute(4, 6, ExtrasolarWorlds.ICE_GIANT, sky);
        checkRoute(5, 6, ExtrasolarWorlds.TOXIC_GIANT, sky);
    }

    private void checkRoute(int number, int orbit, PlanetWorldDefinition world, DimensionTemplate.SpawnPolicy policy) {
        assertEquals(policy, world.spawnPolicy());
        if (policy != DimensionTemplate.SpawnPolicy.WATER_SURFACE) assertTrue(world.version() > 1);
        String slot = orbit == 3 ? "water" : orbit == 6 ? "giants" : "expedition/" + orbit;
        var role = orbit == 6 ? OrbitSlot.BodyRole.GIANT : OrbitSlot.BodyRole.PRIMARY;
        var key = new OrbitSlot(ResourceLocation.parse("gtocore:extrasolar/" + slot), role);
        for (long seed : new long[] { 42, -1, Long.MIN_VALUE, Long.MAX_VALUE }) {
            var chart = ExtrasolarChart.generate(seed, number);
            var route = chart.surface(orbit);
            assertEquals(world.id(), route.id);
            assertEquals(number, route.system);
            assertEquals(orbit, route.orbit);
            assertEquals(PRESENT, catalog.planetCandidate(chart.star().id, key, route.id));
            assertEquals("gtocore:extrasolar/" + (orbit == 3 ? "water" : "expedition") + "/v1/" +
                    world.id().getPath().substring("extrasolar/".length()), route.series.toString());
        }
    }

    @Test
    void chartIsIndependentOfDiscoveryOrderAndRejectsUnknownAddresses() {
        var first = ExtrasolarChart.generate(42, 1);
        var last = ExtrasolarChart.generate(42, ExtrasolarChart.SYSTEMS);
        assertEquals(first, ExtrasolarChart.generate(42, 1));
        assertNotEquals(first.position(), ExtrasolarChart.generate(43, 1).position());
        assertNotEquals(first.index(2), last.index(2));
        assertNotEquals(first.index(1), first.index(2));
        assertEquals(0x100000002L, first.index(2));
        assertThrows(IllegalArgumentException.class, () -> ExtrasolarChart.generate(42, 0));
        assertThrows(IllegalArgumentException.class, () -> first.surface(7));
        assertThrows(IllegalArgumentException.class, () -> last.surface(6));
    }

    @Test
    void earthAndMoonHaveDistinctRolesInTheSameZone() {
        assertEquals(PRIMARY.temperatureZone(), SATELLITE.temperatureZone());
        assertEquals(PRESENT, catalog.planetCandidate(SYSTEM, PRIMARY, EARTH));
        assertEquals(PRESENT, catalog.planetCandidate(SYSTEM, SATELLITE, MOON));
        assertEquals(ABSENT, catalog.planetCandidate(SYSTEM, PRIMARY, MOON));
        assertEquals(ABSENT, catalog.planetCandidate(SYSTEM, SATELLITE, EARTH));
    }

    @Test
    void mapDistinguishesIncompleteSurveysFromUncataloguedOrbits() {
        var earth = surfaceCandidates(catalog, SYSTEM, EARTH, false);
        assertNotNull(earth);
        assertFalse(earth.complete());
        assertNull(surfaceCandidates(catalog, SYSTEM, EARTH, true));
        assertNull(surfaceCandidates(catalog, SYSTEM, MOON, false));
        assertNull(surfaceCandidates(catalog, ResourceLocation.parse("gtocore:other_system"), MOON, true));
        assertNull(surfaceCandidates(catalog, SYSTEM, ResourceLocation.parse("ad_astra:venus"), false));
    }

    @Test
    void lunarSurfaceMatchesInstalledDimensionAndDoesNotInferOtherLayers() throws IOException {
        checkSurface(MOON, SATELLITE, 2);
    }

    @Test
    void marsHasItsOwnOrbitAndMatchesAdAstra() throws IOException {
        assertEquals(ABSENT, catalog.planetCandidate(SYSTEM, PRIMARY, MARS));
        assertEquals(ABSENT, catalog.planetCandidate(SYSTEM, MARS_ORBIT, EARTH));
        assertNull(surfaceCandidates(catalog, SYSTEM, MARS, true));
        assertNull(surfaceCandidates(catalog, ResourceLocation.parse("gtocore:other_system"), MARS, false));
        checkSurface(MARS, MARS_ORBIT, 3);
    }

    private void checkSurface(ResourceLocation planet, OrbitSlot slot, int size) throws IOException {
        try (var stream = getClass().getResourceAsStream("/data/ad_astra/dimension/" + planet.getPath() + ".json")) {
            assertNotNull(stream);
            var source = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonObject("generator").getAsJsonObject("biome_source");
            assertEquals("minecraft:multi_noise", source.get("type").getAsString());
            var biomes = source.getAsJsonArray("biomes");
            assertEquals(size, biomes.size());
            var surface = surfaceCandidates(catalog, SYSTEM, planet, slot.bodyRole() == OrbitSlot.BodyRole.SATELLITE);
            assertNotNull(surface);
            assertTrue(surface.complete());
            assertEquals(biomes.size(), surface.entries().size());
            for (int i = 0; i < biomes.size(); i++) {
                var biome = ResourceLocation.parse(biomes.get(i).getAsJsonObject().get("biome").getAsString());
                assertEquals(biome, surface.entries().get(i));
                assertEquals(PRESENT, catalog.biomeCandidate(SYSTEM, slot, planet, PlanetLayer.SURFACE, RegionRole.PRIMARY, biome));
                assertEquals(List.of(new GalaxyCatalog.BiomeHost(planet, PlanetLayer.SURFACE, RegionRole.PRIMARY)), catalog.knownHosts(biome));
                assertEquals(UNKNOWN, catalog.biomes(EARTH, PlanetLayer.SURFACE, RegionRole.PRIMARY).membership(biome));
                assertEquals(UNKNOWN, catalog.biomes(planet, PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(biome));
            }
        }
    }
}

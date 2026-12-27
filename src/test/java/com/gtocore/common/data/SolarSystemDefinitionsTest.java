package com.gtocore.common.data;

import com.gtolib.api.galaxy.ExtrasolarChart;
import com.gtolib.api.galaxy.ExtrasolarWorlds;
import com.gtolib.api.galaxy.GalaxyCatalog;
import com.gtolib.api.galaxy.OrbitSlot;
import com.gtolib.api.galaxy.PlanetLayer;
import com.gtolib.api.galaxy.RegionRole;

import net.minecraft.resources.ResourceLocation;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static com.gtocore.common.data.SolarSystemDefinitions.*;
import static com.gtolib.api.galaxy.CandidatePool.Membership.*;
import static org.junit.jupiter.api.Assertions.*;

class SolarSystemDefinitionsTest {

    private static final ResourceLocation SYSTEM = ResourceLocation.fromNamespaceAndPath("ad_astra", "solar_system");
    private static final ResourceLocation EARTH = ResourceLocation.fromNamespaceAndPath("minecraft", "overworld");
    private static final ResourceLocation MOON = ResourceLocation.fromNamespaceAndPath("ad_astra", "moon");
    private final GalaxyCatalog catalog = SolarSystemDefinitions.create(SYSTEM, EARTH, MOON);

    @Test
    void redDesertSeparatesSurfaceRolesWithoutClaimingAnOrbit() {
        var desert = ResourceLocation.parse("gtocore:extrasolar/desertwastes");
        var river = ResourceLocation.parse("gtocore:extrasolar/dryriverbed");
        assertEquals(desert, ExtrasolarWorlds.RED_DESERT.id());
        assertEquals(List.of(desert), catalog.biomes(desert, PlanetLayer.SURFACE, RegionRole.PRIMARY).entries());
        assertEquals(List.of(river), catalog.biomes(desert, PlanetLayer.SURFACE, RegionRole.SECONDARY).entries());
        assertFalse(catalog.biomes(desert, PlanetLayer.SURFACE, RegionRole.SECONDARY).complete());
        assertEquals(List.of(new GalaxyCatalog.BiomeHost(desert, PlanetLayer.SURFACE, RegionRole.SECONDARY)), catalog.knownHosts(river));
        assertEquals(UNKNOWN, catalog.biomes(desert, PlanetLayer.SUBSURFACE, RegionRole.PRIMARY).membership(river));
        for (var star : ExtrasolarChart.Star.values()) {
            for (String slot : List.of("inner", "outer")) {
                var orbit = new OrbitSlot(ResourceLocation.parse("gtocore:extrasolar/" + slot), OrbitSlot.BodyRole.PRIMARY);
                assertEquals(ABSENT, catalog.planetCandidate(star.id, orbit, desert));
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
    void chartIsIndependentOfDiscoveryOrderAndRejectsUnknownAddresses() {
        var first = ExtrasolarChart.generate(42, 1);
        var last = ExtrasolarChart.generate(42, ExtrasolarChart.SYSTEMS);
        assertEquals(first, ExtrasolarChart.generate(42, 1));
        assertNotEquals(first.position(), ExtrasolarChart.generate(43, 1).position());
        assertNotEquals(first.index(2), last.index(2));
        assertNotEquals(first.index(1), first.index(2));
        assertEquals(0x100000002L, first.index(2));
        assertThrows(IllegalArgumentException.class, () -> ExtrasolarChart.generate(42, 0));
        assertThrows(IllegalArgumentException.class, () -> first.surface(3));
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

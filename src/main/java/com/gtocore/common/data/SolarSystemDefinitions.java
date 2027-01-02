package com.gtocore.common.data;

import com.gtolib.GTOCore;
import com.gtolib.api.galaxy.*;

import net.minecraft.resources.ResourceLocation;

import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;

public final class SolarSystemDefinitions {

    private static final ResourceLocation EARTH_ZONE = ResourceLocation.fromNamespaceAndPath(GTOCore.MOD_ID, "earth_orbit");
    static final OrbitSlot PRIMARY = new OrbitSlot(EARTH_ZONE, OrbitSlot.BodyRole.PRIMARY);
    static final OrbitSlot SATELLITE = new OrbitSlot(EARTH_ZONE, OrbitSlot.BodyRole.SATELLITE);
    static final OrbitSlot MARS_ORBIT = new OrbitSlot(ResourceLocation.fromNamespaceAndPath(GTOCore.MOD_ID, "mars_orbit"), OrbitSlot.BodyRole.PRIMARY);
    static final ResourceLocation MARS = ResourceLocation.fromNamespaceAndPath("ad_astra", "mars");
    public static final ResourceLocation MARTIAN_WASTELANDS = ResourceLocation.fromNamespaceAndPath("ad_astra", "martian_wastelands");
    public static final ResourceLocation MARTIAN_CANYON = ResourceLocation.fromNamespaceAndPath("ad_astra", "martian_canyon_creek");
    public static final ResourceLocation MARTIAN_POLAR_CAPS = ResourceLocation.fromNamespaceAndPath("ad_astra", "martian_polar_caps");

    private SolarSystemDefinitions() {}

    /** 未收录的轨道返回 null，已收录但地表资料不全的天体保留原候选池。 */
    @Nullable
    public static CandidatePool<ResourceLocation> surfaceCandidates(GalaxyCatalog catalog, ResourceLocation system, ResourceLocation dimension, boolean satellite) {
        var slot = satellite ? SATELLITE : MARS.equals(dimension) ? MARS_ORBIT : PRIMARY;
        if (catalog.planetCandidate(system, slot, dimension) != CandidatePool.Membership.PRESENT) return null;
        return catalog.biomes(dimension, PlanetLayer.SURFACE, RegionRole.PRIMARY);
    }

    static GalaxyCatalog create(ResourceLocation system, ResourceLocation earth, ResourceLocation moon) {
        var orbits = new O2OOpenCacheHashMap<OrbitSlot, CandidatePool<ResourceLocation>>(3);
        orbits.put(PRIMARY, CandidatePool.complete("CelestialBody.EARTH", earth));
        orbits.put(SATELLITE, CandidatePool.complete("CelestialBody.MOON", moon));
        orbits.put(MARS_ORBIT, CandidatePool.complete("CelestialBody.MARS", MARS));
        var solar = new StarTypeDefinition(system, CandidatePool.unknown(), orbits);

        var lunar = ResourceLocation.fromNamespaceAndPath(GTOCore.MOD_ID, "lunar_surface");
        var wastelands = ResourceLocation.fromNamespaceAndPath("ad_astra", "lunar_wastelands");
        var highlands = ResourceLocation.fromNamespaceAndPath(GTOCore.MOD_ID, "lunar_highlands");
        String source = "data/ad_astra/dimension/moon.json#generator/biome_source";
        var region = new RegionDefinition(lunar, true, ObjectArrayList.of(
                new RegionDefinition.BiomeBand(0, CandidatePool.complete(source, wastelands, highlands))), source);
        var martian = ResourceLocation.fromNamespaceAndPath(GTOCore.MOD_ID, "martian_surface");
        String marsSource = "data/ad_astra/dimension/mars.json#generator/biome_source";
        var marsRegion = new RegionDefinition(martian, true, ObjectArrayList.of(
                new RegionDefinition.BiomeBand(0, CandidatePool.complete(marsSource, MARTIAN_WASTELANDS, MARTIAN_CANYON, MARTIAN_POLAR_CAPS))), marsSource);
        var stars = ObjectArrayList.of(solar);
        var planets = ObjectArrayList.of(new PlanetTypeDefinition(earth, new EnumMap<>(PlanetLayer.class)),
                planet(moon, region), planet(MARS, marsRegion));
        var regions = ObjectArrayList.of(region, marsRegion);
        ExtrasolarChart.define(stars, planets, regions);
        return new GalaxyCatalog(stars, planets, regions);
    }

    private static PlanetTypeDefinition planet(ResourceLocation id, RegionDefinition surface) {
        var roles = new EnumMap<RegionRole, CandidatePool<ResourceLocation>>(RegionRole.class);
        roles.put(RegionRole.PRIMARY, CandidatePool.complete(surface.source(), surface.id()));
        var layers = new EnumMap<PlanetLayer, EnumMap<RegionRole, CandidatePool<ResourceLocation>>>(PlanetLayer.class);
        layers.put(PlanetLayer.SURFACE, roles);
        return new PlanetTypeDefinition(id, layers);
    }
}

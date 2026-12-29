package com.gtocore.common.data;

import com.gtocore.common.worldgen.feature.MeteoriteFeature;
import com.gtocore.common.worldgen.feature.SolarSurfaceBlobFeature;

import com.gtolib.GTOCore;
import com.gtolib.api.galaxy.PlanetBiomeSource;
import com.gtolib.mc.world.DeepFluidLayerFeature;
import com.gtolib.mc.world.HangingColumnClusterFeature;
import com.gtolib.mc.world.MultiblockRuinFeature;
import com.gtolib.mc.world.NativeHabitatFilter;
import com.gtolib.mc.world.NoiseSettingsFeature;
import com.gtolib.mc.world.OutsideOriginFilter;
import com.gtolib.mc.world.SteppedBasinFeature;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import com.mojang.serialization.Codec;

public final class GTOFeatures {

    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, GTOCore.MOD_ID);
    private static final DeferredRegister<Codec<? extends BiomeSource>> SOURCES = DeferredRegister.create(Registries.BIOME_SOURCE, GTOCore.MOD_ID);
    private static final DeferredRegister<PlacementModifierType<?>> PLACEMENTS = DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, GTOCore.MOD_ID);

    public static final RegistryObject<MeteoriteFeature> METEORITE = FEATURES.register("meteorite", MeteoriteFeature::new);
    public static final RegistryObject<SolarSurfaceBlobFeature> SOLAR_SURFACE_BLOB = FEATURES.register("solar_surface_blob", SolarSurfaceBlobFeature::new);
    public static final RegistryObject<HangingColumnClusterFeature> HANGING_COLUMN_CLUSTER = FEATURES.register("hanging_column_cluster", HangingColumnClusterFeature::new);
    public static final RegistryObject<MultiblockRuinFeature> MULTIBLOCK_RUIN = FEATURES.register("multiblock_ruin", MultiblockRuinFeature::new);
    public static final RegistryObject<DeepFluidLayerFeature> DEEP_FLUID_LAYER = FEATURES.register("deep_fluid_layer", DeepFluidLayerFeature::new);
    public static final RegistryObject<NoiseSettingsFeature> NOISE_SETTINGS_FEATURE = FEATURES.register("noise_settings_selector", NoiseSettingsFeature::new);
    public static final RegistryObject<SteppedBasinFeature> STEPPED_BASIN = FEATURES.register("stepped_basin", SteppedBasinFeature::new);

    private GTOFeatures() {}

    public static void init(IEventBus eventBus) {
        SOURCES.register("planet_regions", () -> PlanetBiomeSource.CODEC);
        SOURCES.register(eventBus);
        PLACEMENTS.register("outside_origin", () -> OutsideOriginFilter.TYPE);
        PLACEMENTS.register("native_habitat", () -> NativeHabitatFilter.TYPE);
        PLACEMENTS.register(eventBus);
        FEATURES.register(eventBus);
    }
}

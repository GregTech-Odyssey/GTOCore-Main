package com.gtocore.common.data;

import com.gtocore.common.fluid.BlazingPyrotheumFluid;
import com.gtocore.common.fluid.GelidCryotheumFluid;
import com.gtocore.common.fluid.types.BlazingPyrotheumFluidType;
import com.gtocore.common.fluid.types.GelidCryotheumFluidType;

import com.gtolib.GTOCore;
import com.gtolib.api.registries.GTORegistration;
import com.gtolib.mc.world.DenseFluidSource;

import com.gregtechceu.gtceu.GTCEu;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.model.generators.ItemModelBuilder;
import net.minecraftforge.client.model.generators.loaders.DynamicFluidContainerModelBuilder;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.versions.forge.ForgeVersion;

import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;
import com.gto.registrate.Registrate;
import com.gto.registrate.builders.FluidBuilder;
import com.gto.registrate.providers.DataGenContext;
import com.gto.registrate.providers.RegistrateItemModelProvider;
import com.gto.registrate.util.entry.FluidEntry;
import com.gto.registrate.util.nullness.NonNullFunction;

import java.util.Map;

import static com.gtocore.data.tag.Tags.XP_JUICE_TAG;

public final class GTOFluids {

    public static final Map<String, String> LANG = GTCEu.isDataGen() ? new O2OOpenCacheHashMap<>() : null;

    public static final DeferredRegister<FluidType> FLUID_TYPE = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, GTOCore.MOD_ID);
    public static final RegistryObject<FluidType> GELID_CRYOTHEUM_TYPE = FLUID_TYPE.register("gelid_cryotheum", GelidCryotheumFluidType::new);
    public static final RegistryObject<FluidType> BLAZING_PYROTHEUM_TYPE = FLUID_TYPE.register("blazing_pyrotheum", BlazingPyrotheumFluidType::new);

    public static final DeferredRegister<Fluid> FLUID = DeferredRegister.create(ForgeRegistries.FLUIDS, GTOCore.MOD_ID);
    public static final RegistryObject<FlowingFluid> GELID_CRYOTHEUM = FLUID.register("gelid_cryotheum", GelidCryotheumFluid.Source::new);
    public static final RegistryObject<FlowingFluid> BLAZING_PYROTHEUM = FLUID.register("blazing_pyrotheum", BlazingPyrotheumFluid.Source::new);
    public static final RegistryObject<FlowingFluid> FLOWING_GELID_CRYOTHEUM = FLUID.register("flowing_gelid_cryotheum", GelidCryotheumFluid.Flowing::new);
    public static final RegistryObject<FlowingFluid> FLOWING_BLAZING_PYROTHEUM = FLUID.register("flowing_blazing_pyrotheum", BlazingPyrotheumFluid.Flowing::new);

    public static final FluidEntry<? extends ForgeFlowingFluid> LUNAR_EFFLUENT = planetFluid("lunar_effluent", "月岩污液", 295);
    public static final FluidEntry<? extends ForgeFlowingFluid> IRRADIATED_LEACHATE = planetFluid("irradiated_leachate", "辐照浸出液", 304);
    public static final FluidEntry<? extends ForgeFlowingFluid> ATROPUS_ICHOR = planetFluid("atropus_ichor", "血肉星脓液", 305);
    public static final FluidEntry<? extends ForgeFlowingFluid> CELLULAR_BRINE = planetFluid("cellular_brine", "细胞盐卤", 295);
    public static final FluidEntry<? extends ForgeFlowingFluid> ATROPUS_SERUM = planetFluid("atropus_serum", "血肉海浆液", 305);
    public static final FluidEntry<? extends ForgeFlowingFluid> SULFURIC_BRINE = planetFluid("sulfuric_brine", "硫酸盐卤水", 320);
    public static final FluidEntry<? extends ForgeFlowingFluid> ABYSSAL_ICHOR = planetFluid("abyssal_ichor", "深海血浆", 305, DenseFluidSource::new);

    public static final FluidEntry<? extends ForgeFlowingFluid> NUTRIENT_DISTILLATION = fluid("nutrient_distillation", "营养精华液")
            .properties(p -> p.density(1500).viscosity(3000))
            .register();

    public static final FluidEntry<? extends ForgeFlowingFluid> DEW_OF_THE_VOID = fluid("dew_of_the_void", "虚空露水")
            .properties(p -> p.density(200).viscosity(1000).temperature(175))
            .lang("Fluid of the Void")
            .register();

    public static final FluidEntry<? extends ForgeFlowingFluid> VAPOR_OF_LEVITY = gasFluid("vapor_of_levity", "轻盈之气")
            .properties(p -> p.density(-10).viscosity(100).temperature(5))
            .register();

    public static final FluidEntry<? extends ForgeFlowingFluid> HOOTCH = fluid("hootch", "烈酒")
            .properties(p -> p.density(900).viscosity(1000))
            .register();

    public static final FluidEntry<? extends ForgeFlowingFluid> FIRE_WATER = fluid("fire_water", "火焰水")
            .properties(p -> p.density(900).viscosity(1000).temperature(2000))
            .register();

    public static final FluidEntry<? extends ForgeFlowingFluid> XP_JUICE = fluid("xp_juice", "经验汁")
            .properties(p -> p.lightLevel(10).density(800).viscosity(1500))
            .lang("XP Juice")
            .tag(XP_JUICE_TAG)
            .register();

    public static final FluidEntry<? extends ForgeFlowingFluid> LIQUID_SUNSHINE = fluid("liquid_sunshine", "液态阳光")
            .properties(p -> p.density(200).viscosity(400))
            .register();

    public static final FluidEntry<? extends ForgeFlowingFluid> CLOUD_SEED = fluid("cloud_seed", "云之精华")
            .properties(p -> p.density(500).viscosity(800))
            .register();

    public static final FluidEntry<? extends ForgeFlowingFluid> CLOUD_SEED_CONCENTRATED = fluid("cloud_seed_concentrated", "浓缩云之精华")
            .properties(p -> p.density(1000).viscosity(1200))
            .register();

    private static FluidEntry<? extends ForgeFlowingFluid> planetFluid(String name, String cn, int temperature) {
        return planetFluid(name, cn, temperature, ForgeFlowingFluid.Source::new);
    }

    private static FluidEntry<? extends ForgeFlowingFluid> planetFluid(String name, String cn, int temperature,
                                                                       NonNullFunction<ForgeFlowingFluid.Properties, ? extends ForgeFlowingFluid> source) {
        return withBucket(baseFluid(name, cn, source))
                .properties(p -> p.temperature(temperature))
                .register();
    }

    private static FluidBuilder<? extends ForgeFlowingFluid, Registrate> fluid(String name, String cn) {
        return withBucket(baseFluid(name, cn));
    }

    private static FluidBuilder<? extends ForgeFlowingFluid, Registrate> withBucket(FluidBuilder<? extends ForgeFlowingFluid, Registrate> builder) {
        return builder.bucket()
                .model(GTOFluids::bucketModel)
                .tab(GTOCreativeModeTabs.GTO_MATERIAL_FLUID.getKey())
                .build();
    }

    private static FluidBuilder<? extends ForgeFlowingFluid, Registrate> gasFluid(String name, String cn) {
        return baseFluid(name, cn)
                .bucket()
                .model((ctx, prov) -> bucketModel(ctx, prov).flipGas(true))
                .tab(GTOCreativeModeTabs.GTO_MATERIAL_FLUID.getKey())
                .build();
    }

    private static FluidBuilder<? extends ForgeFlowingFluid, Registrate> baseFluid(String name, String cn) {
        return baseFluid(name, cn, ForgeFlowingFluid.Source::new);
    }

    private static FluidBuilder<? extends ForgeFlowingFluid, Registrate> baseFluid(String name, String cn,
                                                                                   NonNullFunction<ForgeFlowingFluid.Properties, ? extends ForgeFlowingFluid> source) {
        var thing = GTORegistration.GTO.fluid(name, GTOCore.id("block/fluid/fluid_" + name + "_still"),
                GTOCore.id("block/fluid/fluid_" + name + "_flowing"));
        if (FMLEnvironment.dist.isClient()) {
            thing.renderType(RenderType::translucent);
        }
        if (LANG != null) LANG.put(name, cn);
        return thing.source(source)
                .block()
                .build();
    }

    public static DynamicFluidContainerModelBuilder<ItemModelBuilder> bucketModel(DataGenContext<Item, BucketItem> ctx, RegistrateItemModelProvider prov) {
        return prov.withExistingParent(ctx.getName(), ResourceLocation.fromNamespaceAndPath(ForgeVersion.MOD_ID, "item/bucket"))
                .customLoader(DynamicFluidContainerModelBuilder::begin)
                .fluid(ctx.get().getFluid());
    }
}

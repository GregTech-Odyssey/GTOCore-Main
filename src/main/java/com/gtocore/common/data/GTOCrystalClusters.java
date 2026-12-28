package com.gtocore.common.data;

import com.gtocore.api.data.material.MaterialType;

import com.gtolib.GTOCore;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.item.ITagPrefixItem;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTBlocks;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;

import com.gto.registrate.providers.ProviderType;
import com.gto.registrate.util.nullness.NonNullBiConsumer;

import static com.gtocore.api.data.tag.GTOTagPrefix.CRYSTAL_CLUSTER;
import static com.gtolib.api.registries.GTORegistration.GTO;

final class GTOCrystalClusters {

    private GTOCrystalClusters() {}

    static void init() {
        for (Material material : GTRegistries.MATERIALS) {
            // ForEachMaterial caches the type later, during recipe registration.
            if (MaterialType.classify(material) == MaterialType.GEM && !CRYSTAL_CLUSTER.isIgnored(material)) {
                register(material, cut(material));
            }
        }
    }

    private enum Cut {

        PRISM("prism", 12),
        NEEDLE("needle", 12),
        BLADE("blade", 11),
        CROWN("crown", 10);

        final String model;
        final int height;

        Cut(String model, int height) {
            this.model = model;
            this.height = height;
        }
    }

    private static Cut cut(Material material) {
        var icons = material.getMaterialIconSet();
        if (icons == MaterialIconSet.GEM_HORIZONTAL || icons == MaterialIconSet.LAPIS ||
                icons == MaterialIconSet.FLINT || icons == MaterialIconSet.LIGNITE || material == GTOMaterials.ChromaticGlass)
            return Cut.BLADE;
        if (icons == MaterialIconSet.QUARTZ || icons == MaterialIconSet.FINE || icons == MaterialIconSet.BRIGHT) return Cut.NEEDLE;
        if (icons == MaterialIconSet.GEM_VERTICAL || icons == MaterialIconSet.GLASS ||
                icons == MaterialIconSet.EMERALD || icons == MaterialIconSet.OPAL)
            return Cut.PRISM;
        return Cut.CROWN;
    }

    private static void register(Material material, Cut cut) {
        final class CrystalClusterBlock extends AmethystClusterBlock {

            CrystalClusterBlock(Properties properties) {
                super(cut.height, 2, properties);
            }

            @Override
            public MutableComponent getName() {
                return CRYSTAL_CLUSTER.getLocalizedName(material);
            }
        }

        final class CrystalClusterItem extends BlockItem {

            CrystalClusterItem(CrystalClusterBlock block, Properties properties) {
                super(block, properties);
            }

            @Override
            public Component getDescription() {
                return getBlock().getName();
            }

            @Override
            public Component getName(ItemStack stack) {
                return getDescription();
            }
        }

        var model = GTOCore.id("block/crystal/" + cut.model + "_cluster");
        GTO.block(CRYSTAL_CLUSTER.idPattern().formatted(material.getName()), CrystalClusterBlock::new)
                .initialProperties(() -> Blocks.AMETHYST_CLUSTER)
                .properties(p -> p.requiresCorrectToolForDrops())
                .transform(GTBlocks.unificationBlock(CRYSTAL_CLUSTER, material))
                .tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .setData(ProviderType.LANG, NonNullBiConsumer.noop())
                .color(() -> () -> (state, level, pos, tint) -> material.getLayerARGB(tint))
                .blockstate((ctx, provider) -> provider.directionalBlock(ctx.get(), provider.models().getExistingFile(model)))
                .loot((tables, block) -> tables.add(block, tables.createOreDrop(block, ChemicalHelper.getItem(TagPrefix.gem, material))))
                .item(CrystalClusterItem::new)
                .color(() -> () -> ITagPrefixItem.tintColor(material))
                .model((ctx, provider) -> provider.withExistingParent(ctx.getName(), model))
                .build()
                .register();
    }
}

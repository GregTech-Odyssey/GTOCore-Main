package com.gtocore.integration.apotheosis;

import com.gtolib.GTOCore;

import com.gregtechceu.gtceu.api.block.OreBlock;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.tag.TagUtil;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.common.Tags;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.adventure.affix.Affix;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.bonus.GemBonus;
import dev.shadowsoffire.placebo.util.StepFunction;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public final class OreByproductGemBonus extends GemBonus {

    private static final ResourceLocation ID = GTOCore.id("ore_byproduct");
    private static final Codec<OreByproductGemBonus> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            gemClass(),
            VALUES_CODEC.fieldOf("values").forGetter(bonus -> bonus.values)).apply(instance, OreByproductGemBonus::new));

    private final Map<LootRarity, StepFunction> values;

    private OreByproductGemBonus(GemClass gemClass, Map<LootRarity, StepFunction> values) {
        super(ID, gemClass);
        this.values = values;
    }

    public static void init() {
        GemBonus.CODEC.register(ID, CODEC);
    }

    @Override
    public Codec<OreByproductGemBonus> getCodec() {
        return CODEC;
    }

    @Override
    public GemBonus validate() {
        return this;
    }

    @Override
    public boolean supports(LootRarity rarity) {
        return values.containsKey(rarity);
    }

    @Override
    public int getNumberOfUUIDs() {
        return 0;
    }

    @Override
    public Component getSocketBonusTooltip(ItemStack gem, LootRarity rarity) {
        return Component.translatable("gtocore.gem.royalty.ore_byproduct", Affix.fmt(values.get(rarity).min() * 100))
                .withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public void modifyLoot(ItemStack gem, LootRarity rarity, ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state == null || loot.isEmpty()) return;
        Material material = getOreMaterial(state);
        if (material == null) return;
        var property = material.getProperty(PropertyKey.ORE);
        if (property == null || property.getOreByProducts().isEmpty()) return;

        var random = context.getRandom();
        if (random.nextFloat() >= values.get(rarity).min()) return;
        var byproducts = property.getOreByProducts();
        var result = ChemicalHelper.getItem(TagPrefix.dust, byproducts.get(random.nextInt(byproducts.size())));
        if (result == Items.AIR) return;

        for (int i = 0; i < loot.size(); i++) {
            ItemStack drop = loot.get(i);
            if (drop.is(state.getBlock().asItem()) || drop.is(Tags.Items.ORES)) continue;
            var entry = ChemicalHelper.getMaterialEntry(drop.getItem());
            if (entry != null && entry.material() == material) {
                loot.set(i, new ItemStack(result, drop.getCount()));
            }
        }
    }

    private static @Nullable Material getOreMaterial(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof OreBlock ore) return ore.material;
        Material tagged = OreBlocks.BY_TAG.get(block);
        if (tagged != null || !state.is(Tags.Blocks.ORES)) return tagged;
        var entry = ChemicalHelper.getMaterialEntry(block);
        return entry == null ? null : entry.material();
    }

    private static final class OreBlocks {

        // Resolve vanilla and modded ore blocks that GTM associates through its ore tags.
        private static final Reference2ReferenceOpenHashMap<Block, Material> BY_TAG = build();

        private static Reference2ReferenceOpenHashMap<Block, Material> build() {
            var ores = new Reference2ReferenceOpenHashMap<Block, Material>();
            for (Material material : GTRegistries.MATERIALS.values()) {
                if (!material.hasProperty(PropertyKey.ORE)) continue;
                for (var tag : TagPrefix.ore.getBlockTags(material)) {
                    addTag(ores, tag, material);
                    addTag(ores, TagUtil.createBlockTag(tag.location().getPath()), material);
                }
            }
            addTag(ores, TagUtil.createBlockTag("ores/quartz"), GTMaterials.NetherQuartz);
            return ores;
        }

        private static void addTag(Reference2ReferenceOpenHashMap<Block, Material> ores, TagKey<Block> tag, Material material) {
            for (var block : BuiltInRegistries.BLOCK.getTagOrEmpty(tag)) {
                ores.putIfAbsent(block.value(), material);
            }
        }
    }
}

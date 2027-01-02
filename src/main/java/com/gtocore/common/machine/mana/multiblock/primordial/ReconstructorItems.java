package com.gtocore.common.machine.mana.multiblock.primordial;

import com.gtolib.api.recipe.RecipeBuilder;

import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.IntersectionIngredient;
import net.minecraftforge.common.crafting.StrictNBTIngredient;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyLongMap;

import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;

import java.util.*;

final class ReconstructorItems {

    private ReconstructorItems() {}

    private static final String DEFAULT_RARITY = "apotheosis:common";

    static RecipeBuilder batchRecipe(AEKeyLongMap<AEItemKey> inputs) {
        RecipeBuilder builder = RecipeBuilder.ofRaw();
        inputs.fastForEach((key, count) -> builder.inputItems(KeyIngredient.exact(key), count));
        return builder;
    }

    static void addTargetInput(RecipeBuilder builder, ItemStack input) {
        if (input.hasTag()) {
            builder.inputItems(input);
        } else {
            // GTM normally matches an untagged ingredient by item type alone.
            builder.inputItems(IntersectionIngredient.of(Ingredient.of(input.getItem()), StrictNBTIngredient.of(input)));
        }
    }

    static DynamicHolder<LootRarity> ensureApotheosisRarity(ItemStack stack) {
        DynamicHolder<LootRarity> rarity = AffixHelper.getRarity(stack);
        if (rarity.isBound()) return rarity;

        rarity = getDefaultRarity();
        if (rarity.isBound()) AffixHelper.setRarity(stack, rarity.get());
        return rarity;
    }

    static DynamicHolder<LootRarity> getDefaultRarity() {
        DynamicHolder<LootRarity> rarity = RarityRegistry.byLegacyId(DEFAULT_RARITY);
        if (rarity.isBound()) return rarity;

        List<DynamicHolder<LootRarity>> orderedRarities = RarityRegistry.INSTANCE.getOrderedRarities();
        return orderedRarities.isEmpty() ? RarityRegistry.INSTANCE.emptyHolder() : orderedRarities.getFirst();
    }

    static boolean isRarityMaterial(Item item) {
        return item == Adventure.Items.COMMON_MATERIAL.get() || item == Adventure.Items.UNCOMMON_MATERIAL.get() ||
                item == Adventure.Items.RARE_MATERIAL.get() || item == Adventure.Items.EPIC_MATERIAL.get() ||
                item == Adventure.Items.MYTHIC_MATERIAL.get() || item == Adventure.Items.ANCIENT_MATERIAL.get();
    }
}

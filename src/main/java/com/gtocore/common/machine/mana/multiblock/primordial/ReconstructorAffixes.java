package com.gtocore.common.machine.mana.multiblock.primordial;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.item.AffixCanvas;

import com.gtolib.api.recipe.RecipeBuilder;

import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.common.data.GTItems;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyTypes;

import com.gto.datasynclib.util.holder.ObjHolder;

import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.adventure.loot.LootCategory;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import it.unimi.dsi.fastutil.objects.*;

import java.util.List;

import static com.gtocore.common.machine.mana.multiblock.primordial.ReconstructorItems.*;
import static com.gtocore.data.record.ApotheosisAffixRecord.AFFIX_ITEM_MAP;

final class ReconstructorAffixes {

    private ReconstructorAffixes() {}

    private static final int MAX_AFFIXES_PER_CANVAS = 9;
    private static final int MAX_AFFIXES_PER_ITEM = 9;

    /**
     * 刻印精粹合成铭刻之布配方
     */
    static GTRecipeDefinition makeCanvas(RecipeHandlerUnit unit) {
        RecipeBuilder builder = RecipeBuilder.ofRaw();

        var uniqueItems = new ReferenceOpenHashSet<Item>(MAX_AFFIXES_PER_CANVAS);
        var affixIds = new ObjectArrayList<ResourceLocation>(MAX_AFFIXES_PER_CANVAS);
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            Item stackItem = ((AEItemKey) key).getItem();
            var affix = AFFIX_ITEM_MAP.get(stackItem);
            if (affix == null || !uniqueItems.add(stackItem)) return false;

            ResourceLocation affixId = ResourceLocation.tryParse(affix.affixId());
            if (affixId == null || AffixRegistry.INSTANCE.getValue(affixId) == null) return false;
            affixIds.add(affixId);
            builder.inputItems(stackItem);
            return affixIds.size() >= MAX_AFFIXES_PER_CANVAS;
        });
        if (affixIds.isEmpty()) return null;

        addTargetInput(builder, new ItemStack(GTOItems.AFFIX_CANVAS));
        builder.outputItems(AffixCanvas.createWithAffixes(affixIds));
        builder.duration(20);
        builder.MANAt(512);

        return builder.build();
    }

    /**
     * 强行为物品添加刻印
     */
    static GTRecipeDefinition apply(RecipeHandlerUnit unit) {
        ObjHolder<ItemStack> affixCanvas = new ObjHolder<>();
        ObjHolder<ItemStack> nonAffixItem = new ObjHolder<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            Item item = itemKey.getItem();
            if (amount <= 0 || item == GTItems.PROGRAMMED_CIRCUIT.asItem()) return false;
            if (item == GTOItems.AFFIX_CANVAS.asItem()) {
                if (affixCanvas.value == null && itemKey.hasTag()) {
                    var stack = itemKey.toStack(1);
                    if (AffixCanvas.hasAffixes(stack)) affixCanvas.value = stack;
                }
            } else if (nonAffixItem.value == null) {
                nonAffixItem.value = itemKey.toStack(1);
            }
            return affixCanvas.value != null && nonAffixItem.value != null;
        });
        if (affixCanvas.value == null || nonAffixItem.value == null) return null;

        ItemStack inputAffixCanvas = affixCanvas.value;
        ItemStack output = nonAffixItem.value.copy();
        DynamicHolder<LootRarity> rarity = ensureApotheosisRarity(output);
        if (!rarity.isBound()) return null;

        List<ResourceLocation> affixIds = AffixCanvas.readAffixes(inputAffixCanvas);
        if (affixIds.isEmpty()) return null;

        // 神化读取时会过滤当前不生效的刻印，直接在输出副本上追加，保留旧刻印及其等级。
        var data = output.getOrCreateTagElement(AffixHelper.AFFIX_DATA);
        var affixes = data.getCompound(AffixHelper.AFFIXES);
        if (affixes.size() >= MAX_AFFIXES_PER_ITEM) return null;
        var category = LootCategory.forItem(output);
        var remaining = new ObjectArrayList<ResourceLocation>(affixIds.size());
        for (ResourceLocation affixId : affixIds) {
            var affix = AffixRegistry.INSTANCE.getValue(affixId);
            String id = affixId.toString();
            if (affixes.size() >= MAX_AFFIXES_PER_ITEM || affix == null || affixes.contains(id) ||
                    !affix.canApplyTo(output, category, rarity.get())) {
                remaining.add(affixId);
                continue;
            }
            affixes.putFloat(id, 1.0f);
        }
        if (remaining.size() == affixIds.size()) return null;
        data.put(AffixHelper.AFFIXES, affixes);

        RecipeBuilder builder = RecipeBuilder.ofRaw();
        builder.inputItems(inputAffixCanvas);
        addTargetInput(builder, nonAffixItem.value);
        builder.outputItems(output);
        if (remaining.isEmpty()) {
            builder.outputItems(GTOItems.AFFIX_CANVAS);
        } else {
            ItemStack canvas = inputAffixCanvas.copy();
            AffixCanvas.putAffixes(canvas, remaining);
            builder.outputItems(canvas);
        }
        builder.duration(5);
        builder.MANAt(512);

        return builder.build();
    }

    /**
     * 强行为物品更改稀有度等级
     */
    static GTRecipeDefinition upgradeRarity(RecipeHandlerUnit unit) {
        ObjHolder<ItemStack> target = new ObjHolder<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            Item item = itemKey.getItem();
            if (amount <= 0 || item == GTItems.PROGRAMMED_CIRCUIT.asItem() || item == Adventure.Items.GEM.get() ||
                    item == Adventure.Items.SIGIL_OF_REBIRTH.get() || isRarityMaterial(item))
                return false;
            target.value = itemKey.toStack(1);
            return true;
        });
        if (target.value == null) return null;

        ItemStack output = target.value.copy();
        DynamicHolder<LootRarity> currentRarity = ensureApotheosisRarity(output);
        if (!currentRarity.isBound()) return null;

        // 多档材料共存时，选能支付的最高档，不消耗中间档材料。
        var rarities = RarityRegistry.INSTANCE.getOrderedRarities();
        for (int i = rarities.size() - 1; i > currentRarity.get().ordinal(); i--) {
            var rarity = rarities.get(i).get();
            var material = KeyIngredient.item(rarity.getMaterial());
            if (unit.count(material, true) < 2) continue;

            RecipeBuilder builder = RecipeBuilder.ofRaw();
            addTargetInput(builder, target.value);
            builder.inputItems(material, 2L);
            builder.inputItems(Adventure.Items.SIGIL_OF_REBIRTH.get());
            AffixHelper.setRarity(output, rarity);
            builder.outputItems(output);
            builder.duration(5);
            builder.MANAt(512);
            return builder.build();
        }
        return null;
    }
}

package com.gtocore.common.machine.mana.multiblock.primordial;

import com.gtocore.data.record.EnchantmentRecord;

import com.gtolib.api.recipe.RecipeBuilder;
import com.gtolib.utils.RLUtils;

import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.transfer.key.Keys;
import com.gregtechceu.gtceu.common.data.GTItems;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyTypes;

import com.gto.datasynclib.util.holder.IntHolder;
import com.gto.datasynclib.util.holder.LongHolder;
import com.gto.datasynclib.util.holder.ObjHolder;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.*;

import java.util.*;

import static com.gtocore.common.machine.mana.multiblock.primordial.ReconstructorItems.*;
import static com.gtocore.common.machine.mana.multiblock.primordial.ThePrimordialReconstructor.*;
import static com.gtocore.data.record.EnchantmentRecord.ENCHANTMENT_ITEM_MAP;

final class ReconstructorEnchantments {

    private ReconstructorEnchantments() {}

    private static final int MAX_ENCHANTED_BOOKS_PER_MERGE = 16;

    /**
     * 附魔精粹合成附魔书配方
     */
    static GTRecipeDefinition makeBook(RecipeHandlerUnit unit) {
        ObjHolder<Item> essence = new ObjHolder<>();
        LongHolder count = new LongHolder();

        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            Item stackItem = ((AEItemKey) key).getItem();
            if (amount <= 0) return false;
            if (essence.value == null) {
                var enchantment = ENCHANTMENT_ITEM_MAP.get(stackItem);
                if (enchantment != null && ForgeRegistries.ENCHANTMENTS.containsKey(RLUtils.parse(enchantment.enchantmentId()))) {
                    essence.value = stackItem;
                }
            }
            if (essence.value != null && essence.value == stackItem)
                count.value = Keys.add(count.value, amount);
            return false;
        });

        var enchantment = essence.value == null ? null : ENCHANTMENT_ITEM_MAP.get(essence.value);
        if (enchantment == null) return null;

        int maxLevel = enchantment.maxLevels() == 0 ? 1 : getEssenceLevelCap();
        int lvl = Math.min(64 - Long.numberOfLeadingZeros(count.value), maxLevel);
        if (lvl <= 0) return null;

        RecipeBuilder builder = RecipeBuilder.ofRaw();
        builder.inputItems(Items.BOOK);
        builder.inputItems(KeyIngredient.item(essence.value), getEnchantmentEssenceCount(lvl));
        builder.outputItems(EnchantmentRecord.getEnchantedBookByEnchantmentId(enchantment.enchantmentId(), lvl));
        builder.duration(20);
        builder.MANAt(256);
        return builder.build();
    }

    /**
     * 构建附魔书合并配方
     */
    static GTRecipeDefinition mergeBooks(RecipeHandlerUnit unit) {
        RecipeBuilder builder = RecipeBuilder.ofRaw();
        int maxLevel = getEnchantmentLevelCap();
        var counts = new Reference2ReferenceOpenHashMap<Enchantment, Int2IntOpenHashMap>();
        IntHolder totalBooks = new IntHolder(0);
        IntHolder inputEntries = new IntHolder();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            if (itemKey.getItem() != Items.ENCHANTED_BOOK || amount <= 0) return false;
            int count = (int) Math.min(amount, MAX_ENCHANTED_BOOKS_PER_MERGE - totalBooks.value);
            ItemStack stack = itemKey.toStack(count);
            var enchantments = EnchantmentHelper.getEnchantments(stack);
            if (enchantments.isEmpty()) return false;
            totalBooks.value += count;
            inputEntries.value += count * enchantments.size();
            enchantments.forEach((enchantment, level) -> {
                var levels = counts.computeIfAbsent(enchantment, ignored -> new Int2IntOpenHashMap(4));
                addLevels(levels, level, count, maxLevel);
            });
            builder.inputItems(stack);
            return totalBooks.value >= MAX_ENCHANTED_BOOKS_PER_MERGE;
        });
        if (totalBooks.value < 2) return null;

        // 同一附魔的不同副本分在不同的书上，各种附魔共用这批书。
        var books = new ObjectArrayList<LinkedHashMap<Enchantment, Integer>>();
        for (var it = counts.reference2ReferenceEntrySet().fastIterator(); it.hasNext();) {
            var entry = it.next();
            int index = 0;
            for (var levels = entry.getValue().int2IntEntrySet().fastIterator(); levels.hasNext();) {
                var level = levels.next();
                for (int i = 0; i < level.getIntValue(); i++) {
                    if (index == books.size()) books.add(new LinkedHashMap<>());
                    books.get(index++).put(entry.getKey(), level.getIntKey());
                }
            }
        }
        // 同级进位会减少附魔条目，合并不同附魔会减少书本。仅重排时停止。
        if (books.size() == totalBooks.value) {
            int outputEntries = 0;
            for (var book : books) outputEntries += book.size();
            if (outputEntries == inputEntries.value) return null;
        }
        for (var enchantments : books) {
            ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
            EnchantmentHelper.setEnchantments(enchantments, book);
            builder.outputItems(book);
        }
        int remainingBooks = totalBooks.value - books.size();
        if (remainingBooks > 0) builder.outputItems(Items.BOOK, remainingBooks);
        builder.duration(20);
        builder.MANAt(512);

        return builder.build();
    }

    // 每两个同级附魔进一位，达到上限后保留所有副本。
    private static void addLevels(Int2IntOpenHashMap levels, int level, int count, int maxLevel) {
        level = Math.max(1, level);
        while (level < maxLevel) {
            count += levels.get(level);
            levels.put(level, count & 1);
            count >>= 1;
            if (count == 0) return;
            level++;
        }
        levels.addTo(level, count);
    }

    /**
     * 强行为物品添加附魔
     */
    static GTRecipeDefinition apply(RecipeHandlerUnit unit) {
        ObjHolder<ItemStack> enchantedBook = new ObjHolder<>();
        var remaining = new LinkedHashMap<Enchantment, Integer>();
        ObjHolder<ItemStack> target = new ObjHolder<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            Item item = itemKey.getItem();
            if (amount <= 0 || item == GTItems.PROGRAMMED_CIRCUIT.asItem()) return false;
            if (item == Items.ENCHANTED_BOOK) {
                if (enchantedBook.value == null) {
                    ItemStack book = itemKey.toStack(1);
                    remaining.putAll(EnchantmentHelper.getEnchantments(book));
                    if (!remaining.isEmpty()) enchantedBook.value = book;
                }
            } else if (target.value == null) {
                target.value = itemKey.toStack(1);
            }
            return enchantedBook.value != null && target.value != null;
        });
        if (enchantedBook.value == null || target.value == null) return null;

        ItemStack output = target.value.copy();
        if (!mergeEnchantments(output, remaining)) return null;

        RecipeBuilder builder = RecipeBuilder.ofRaw();
        builder.inputItems(enchantedBook.value);
        addTargetInput(builder, target.value);
        builder.outputItems(output);
        if (remaining.isEmpty()) {
            builder.outputItems(Items.BOOK);
        } else {
            ItemStack book = enchantedBook.value.copy();
            book.removeTagKey("StoredEnchantments");
            EnchantmentHelper.setEnchantments(remaining, book);
            builder.outputItems(book);
        }
        builder.duration(5);
        builder.MANAt(512);
        return builder.build();
    }

    /**
     * 只移除实际写入装备的附魔，保留未使用的条目及等级。
     */
    private static boolean mergeEnchantments(ItemStack targetStack, LinkedHashMap<Enchantment, Integer> remaining) {
        int maxTypes = getEnchantmentTypeLimit();
        Map<Enchantment, Integer> mergedEnchantments = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(targetStack));
        boolean changed = false;
        for (var it = remaining.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            Enchantment enchantment = entry.getKey();
            int currentLevel = mergedEnchantments.getOrDefault(enchantment, 0);
            if (maxTypes >= 0 && currentLevel == 0 && mergedEnchantments.size() >= maxTypes) continue;
            int newLevel = entry.getValue();
            if (newLevel > currentLevel) {
                mergedEnchantments.put(enchantment, newLevel);
                it.remove();
                changed = true;
            }
        }
        if (!changed) return false;

        EnchantmentHelper.setEnchantments(mergedEnchantments, targetStack);
        return true;
    }
}

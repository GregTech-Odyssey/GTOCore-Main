package com.gtocore.common.machine.mana.multiblock.primordial;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.item.AffixCanvas;
import com.gtocore.common.item.ApothItem;

import com.gtolib.api.recipe.RecipeBuilder;

import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.transfer.key.Keys;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyLongMap;
import appeng.api.stacks.AEKeyTypes;

import com.gto.registrate.util.entry.ItemEntry;

import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketHelper;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.Arrays;
import java.util.Map;

import static com.gtocore.common.data.GTOItems.AFFIX_ESSENCE;
import static com.gtocore.common.data.GTOItems.ENCHANTMENT_ESSENCE;
import static com.gtocore.common.machine.mana.multiblock.primordial.ReconstructorItems.*;
import static com.gtocore.common.machine.mana.multiblock.primordial.ThePrimordialReconstructor.*;

final class ReconstructorDisassembly {

    private static final int SCAN_LIMIT = 256;
    private final Item canvas = GTOItems.AFFIX_CANVAS.asItem();
    private final Item sigil = Adventure.Items.SIGIL_OF_WITHDRAWAL.get();
    private final ObjectArrayList<ItemStack> inputs = new ObjectArrayList<>();
    private final AEKeyLongMap<AEItemKey> outputs = new AEKeyLongMap<>();
    private final AEItemKey[] candidates = new AEItemKey[SCAN_LIMIT];
    private final long[] amounts = new long[SCAN_LIMIT];
    private int scanned;
    private int size;
    private boolean produced;
    private boolean crushEnchantments;
    private boolean crushAffixes;
    private boolean destroy;
    private long books;
    private long canvases;
    private long sigils;

    GTRecipeDefinition disassemble(RecipeHandlerUnit unit, int circuit) {
        crushEnchantments = circuit == 2 || circuit == 4;
        crushAffixes = circuit == 3 || circuit == 4;
        destroy = circuit == 4;
        try {
            return collect(unit);
        } finally {
            Arrays.fill(candidates, 0, size, null);
            inputs.clear();
            outputs.clear();
            scanned = size = 0;
            books = canvases = sigils = 0;
            produced = false;
        }
    }

    private GTRecipeDefinition collect(RecipeHandlerUnit unit) {
        // 同一次扫描缓存候选项与材料，后置的辅助材料也可供前面的装备使用。
        Item gemItem = Adventure.Items.GEM.get();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            Item item = itemKey.getItem();
            if (amount > 0 && item != gemItem) {
                if (itemKey.hasTag()) {
                    candidates[size] = itemKey;
                    amounts[size++] = amount;
                } else if (item == Items.BOOK) books = Keys.add(books, amount);
                else if (item == canvas) canvases = Keys.add(canvases, amount);
                else if (item == sigil) sigils = Keys.add(sigils, amount);
            }
            return ++scanned >= SCAN_LIMIT;
        });
        for (int i = 0; i < size; i++) {
            var itemKey = candidates[i];
            produced = false;
            var stack = itemKey.toStack(1);
            var enchantments = EnchantmentHelper.getEnchantments(stack);
            if (hasApotheosisData(stack) || (!stack.is(Items.ENCHANTED_BOOK) && !enchantments.isEmpty())) {
                disassembleEquipment(stack, enchantments);
            } else if (destroy && stack.isDamaged()) {
                inputs.add(Keys.toStack(itemKey, amounts[i]));
            } else if (crushEnchantments && stack.is(Items.ENCHANTED_BOOK) && outputEnchantmentEssence(enchantments)) {
                inputs.add(stack);
                output(new ItemStack(Items.BOOK));
            } else if (crushAffixes && stack.is(canvas) && outputAffixEssence(AffixCanvas.readAffixes(stack))) {
                inputs.add(stack);
                output(new ItemStack(canvas));
            }
        }
        if (inputs.isEmpty()) return null;
        RecipeBuilder builder = RecipeBuilder.ofRaw();
        for (var input : inputs) addTargetInput(builder, input);
        for (var it = outputs.reference2LongEntrySet().fastIterator(); it.hasNext();) {
            var entry = it.next();
            builder.outputItems(KeyIngredient.exact(entry.getKey()), entry.getLongValue());
        }
        builder.duration(20);
        return builder.build();
    }

    private void output(ItemStack stack) {
        output(AEItemKey.of(stack), stack.getCount());
    }

    private void output(AEItemKey key, long amount) {
        outputs.insert(key, amount);
        // 数量增加时缓存大小可能不变，仍必须消耗该输入。
        produced = true;
    }

    private void disassembleEquipment(ItemStack stack, Map<Enchantment, Integer> enchantments) {
        boolean needBook = !crushEnchantments && !enchantments.isEmpty();
        if (needBook && books == 0) return;
        var affixes = AffixHelper.getAffixes(stack);
        boolean needCanvas = !crushAffixes && !affixes.isEmpty();
        if (needCanvas && canvases == 0) return;

        // 先确认材料充足，再向本批配方写入任何输入和输出。
        boolean extractedGems = false;
        for (var gem : SocketHelper.getGems(stack).gems()) {
            if (!gem.isValid()) continue;
            if (sigils == 0) {
                if (!destroy) return;
                break;
            }
            output(gem.gemStack());
            extractedGems = true;
        }
        if (extractedGems) {
            sigils--;
            inputs.add(new ItemStack(sigil));
        }
        if (needBook) {
            books--;
            inputs.add(new ItemStack(Items.BOOK));
            var book = new ItemStack(Items.ENCHANTED_BOOK);
            EnchantmentHelper.setEnchantments(enchantments, book);
            output(book);
        } else if (crushEnchantments) {
            outputEnchantmentEssence(enchantments);
        }
        if (needCanvas) {
            canvases--;
            inputs.add(new ItemStack(canvas));
            var ids = new ObjectArrayList<ResourceLocation>(affixes.size());
            for (var affix : affixes.keySet()) ids.add(affix.getId());
            output(AffixCanvas.createWithAffixes(ids));
        } else if (crushAffixes) {
            for (var affix : affixes.keySet()) addAffixEssence(affix.getId());
        }
        var rarity = AffixHelper.getRarity(stack);
        if (rarity.isBound()) output(new ItemStack(rarity.get().getMaterial(), 2));
        if (destroy || produced) inputs.add(stack);
    }

    private boolean outputAffixEssence(Iterable<ResourceLocation> ids) {
        for (var id : ids) addAffixEssence(id);
        return produced;
    }

    private void addAffixEssence(ResourceLocation id) {
        var essence = AFFIX_ESSENCE.get(id.toString());
        if (essence != null) output(AEItemKey.of(essence.asItem(), null), 1);
    }

    private boolean outputEnchantmentEssence(Map<Enchantment, Integer> enchantments) {
        if (enchantments.isEmpty()) return false;
        int maxLevel = getEssenceLevelCap();
        boolean found = false;
        for (Map.Entry<Enchantment, Integer> entry : enchantments.entrySet()) {
            ResourceLocation enchantmentId = EnchantmentHelper.getEnchantmentId(entry.getKey());
            if (enchantmentId == null) continue;
            int level = Math.min(entry.getValue(), maxLevel);
            if (level <= 0) continue;
            ItemEntry<ApothItem> essence = ENCHANTMENT_ESSENCE.get(enchantmentId.toString());
            if (essence == null) essence = ENCHANTMENT_ESSENCE.get("original");
            if (essence == null) continue;
            output(AEItemKey.of(essence.asItem(), null), getEnchantmentEssenceCount(level));
            found = true;
        }
        return found;
    }

    private static boolean hasApotheosisData(ItemStack stack) {
        return AffixHelper.hasAffixes(stack) || AffixHelper.getRarity(stack).isBound() || SocketHelper.getSockets(stack) > 0;
    }
}

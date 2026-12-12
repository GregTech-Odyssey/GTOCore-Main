package com.gtocore.common.machine.mana.multiblock;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.item.AffixCanvas;
import com.gtocore.common.item.ApothItem;
import com.gtocore.data.IdleReason;
import com.gtocore.data.record.EnchantmentRecord;

import com.gtolib.api.recipe.RecipeBuilder;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.handler.ICustomRecipeLogicHolder;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.transfer.key.Keys;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyTypes;

import com.gto.datasynclib.util.holder.IntHolder;
import com.gto.datasynclib.util.holder.LongHolder;
import com.gto.datasynclib.util.holder.ObjHolder;
import com.gto.fastcollection.fastutil.O2IOpenCacheHashMap;
import com.gto.registrate.util.entry.ItemEntry;

import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.affix.Affix;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixInstance;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketedGems;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import it.unimi.dsi.fastutil.ints.Int2IntMaps;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.*;
import org.jetbrains.annotations.NotNull;

import java.util.*;

import static com.gtocore.common.data.GTOItems.AFFIX_ESSENCE;
import static com.gtocore.common.data.GTOItems.ENCHANTMENT_ESSENCE;
import static com.gtocore.data.record.ApotheosisAffixRecord.AFFIX_ITEM_MAP;
import static com.gtocore.data.record.EnchantmentRecord.ENCHANTMENT_ITEM_MAP;

public class ThePrimordialReconstructor extends ManaMultiblockMachine implements ICustomRecipeLogicHolder {

    private static final String DEFAULT_RARITY = "apotheosis:common";
    private static final int MAX_ENCHANTED_BOOKS_PER_MERGE = 16;
    private static final int MAX_ENCHANTMENT_LEVEL = 5;
    private static final int MAX_ENCHANTMENTS_PER_ITEM = 5;
    private static final int MAX_AFFIXES_PER_ITEM = 3;
    private static final int MAX_GEMS_PER_SYNTHESIS = 16;
    private static final int MAX_GEMS_PER_CRUSHING = 64;
    private static final int MAX_GEMS_PER_INSERTION = 3;
    private static final List<ResourceLocation> APOTHEOSIS_RARITY_IDS = List.of(
            ResourceLocation.fromNamespaceAndPath("apotheosis", "common"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "uncommon"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "rare"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "epic"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "mythic"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "ancient"));

    private record GemKey(ResourceLocation gem, ResourceLocation rarity) {}

    private record EnchantmentLevel(Enchantment enchantment, int level) {}

    public ThePrimordialReconstructor(MetaMachineBlockEntity holder) {
        super(holder);
    }

    /**
     * 通过电路判断运行逻辑
     * 1 物品解构
     * 2 物品解构 + 附魔粉碎
     * 3 物品解构 + 刻印粉碎
     * 4 完全粉碎
     * 5 附魔书制作
     * 6 附魔书合并
     * 7 铭刻之布合成
     * 8 宝石合成
     * 9 宝石粉碎
     * 10 强行附魔给予
     * 11 强行刻印给予
     * 12 强行修改稀有度
     * 13 强行打孔（每件物品最多通过本模式增加一个镶孔）
     * 14 强行镶嵌宝石
     */
    private int circuit = 0;

    @Override
    public void customText(@NotNull List<Component> textList) {
        super.customText(textList);
        if (!MultiblockPage.isScreenText()) textList.add(Component.translatable("gtocore.machine.model", circuit));
        textList.add(Component.translatable("gtocore.machine.the_primordial_reconstructor.mode." + circuit));
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addReading("gtocore.machine.model", MultiblockPage.numberText(() -> circuit, ""));
    }

    /**
     * 构建物品解构配方
     */
    private GTRecipeDefinition getDisassembleRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder disassembleRecipeBuilder = getRecipeBuilder();
        List<ItemStack> inputsItems = new ArrayList<>();
        List<ItemStack> outputsItems = new ArrayList<>();
        Item canvas = GTOItems.AFFIX_CANVAS.asItem();
        Item sigil = Adventure.Items.SIGIL_OF_WITHDRAWAL.get();
        Object2LongOpenHashMap<Item> budget = new Object2LongOpenHashMap<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            Item item = itemKey.getItem();
            if (!itemKey.hasTag() && (item == Items.BOOK || item == canvas || item == sigil)) budget.addTo(item, amount);
            return false;
        });
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var stack = Keys.toStack((AEItemKey) key, 1);
            if (hasApotheosisData(stack) || hasEquipmentEnchantments(stack)) {
                if (disassembleEquipment(stack, inputsItems, outputsItems, budget)) {
                    inputsItems.add(stack);
                }
            } else if (circuit == 4 && stack.isDamaged()) {
                inputsItems.add(Keys.toStack((AEItemKey) key, amount));
            }
            if (circuit == 2 || circuit == 4)
                if (stack.is(Items.ENCHANTED_BOOK))
                    if (disassembleEnchantments(stack, outputsItems)) {
                        inputsItems.add(stack);
                        outputsItems.add(new ItemStack(Items.BOOK));
                    }
            if (circuit == 3 || circuit == 4)
                if (stack.getItem() == canvas)
                    if (disassembleAffixCanvas(stack, outputsItems)) {
                        inputsItems.add(stack);
                        outputsItems.add(new ItemStack(canvas));
                    }
            return false;
        });
        if (!inputsItems.isEmpty() || !outputsItems.isEmpty()) {
            inputsItems.forEach(disassembleRecipeBuilder::inputItems);
            outputsItems.forEach(disassembleRecipeBuilder::outputItems);
            disassembleRecipeBuilder.duration(20);
            return disassembleRecipeBuilder.build();
        }
        return null;
    }

    private static boolean takeBudget(Object2LongOpenHashMap<Item> budget, Item item) {
        long left = budget.getLong(item);
        if (left <= 0) return false;
        budget.put(item, left - 1);
        return true;
    }

    /**
     * 将物品解构为宝石、附魔书和材料
     *
     * @param inputsItems  输入列表
     * @param outputsItems 输出列表
     */
    private boolean disassembleEquipment(ItemStack stack, List<ItemStack> inputsItems, List<ItemStack> outputsItems, Object2LongOpenHashMap<Item> budget) {
        List<ItemStack> outputs = new ArrayList<>();
        boolean needBook = false;
        boolean needCanvas = false;
        boolean find = false;

        if (circuit == 1 || circuit == 3) {
            needBook = extractEnchantmentsToBook(stack, outputs);
        } else if (circuit == 2 || circuit == 4) {
            find = extractEnchantmentsToEssence(stack, outputs);
        }

        if (circuit == 1 || circuit == 2) {
            needCanvas = extractAffix1(stack, outputs);
        } else if (circuit == 3 || circuit == 4) {
            if (extractAffix2(stack, outputs)) find = true;
        }

        List<ItemStack> gems = new ArrayList<>();
        boolean needSigil = extractGems(stack, gems);

        Item book = Items.BOOK;
        Item canvas = GTOItems.AFFIX_CANVAS.asItem();
        Item sigil = Adventure.Items.SIGIL_OF_WITHDRAWAL.get();
        if (needBook && budget.getLong(book) <= 0) return false;
        if (needCanvas && budget.getLong(canvas) <= 0) return false;
        if (needSigil && budget.getLong(sigil) <= 0) {
            if (circuit != 4) return false;
            needSigil = false;
            gems.clear();
        }

        if (needBook && takeBudget(budget, book)) inputsItems.add(new ItemStack(book));
        if (needCanvas && takeBudget(budget, canvas)) inputsItems.add(new ItemStack(canvas));
        if (needSigil && takeBudget(budget, sigil)) inputsItems.add(new ItemStack(sigil));
        outputsItems.addAll(outputs);
        outputsItems.addAll(gems);

        if (circuit == 4) find = true;

        return generateMaterials(stack, outputsItems) || find || needBook || needCanvas || needSigil;
    }

    /**
     * Reads all enchantments from an item and creates one enchanted book containing them.
     *
     * @param stack        装备物品
     * @param outputsItems 输出列表
     * @return 是否成功提取
     */
    private static boolean extractEnchantmentsToBook(ItemStack stack, List<ItemStack> outputsItems) {
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(stack);
        if (enchantments.isEmpty()) return false;

        ItemStack enchantedBook = new ItemStack(Items.ENCHANTED_BOOK);
        EnchantmentHelper.setEnchantments(enchantments, enchantedBook);
        outputsItems.add(enchantedBook);
        return true;
    }

    /**
     * Reads all enchantments from an item and outputs matching enchantment essence.
     *
     * @param stack        装备物品
     * @param outputsItems 输出列表
     * @return 是否成功提取
     */
    private static boolean extractEnchantmentsToEssence(ItemStack stack, List<ItemStack> outputsItems) {
        return outputEnchantmentEssence(EnchantmentHelper.getEnchantments(stack), outputsItems);
    }

    /**
     * 从NBT中提取宝石
     *
     * @param stack        装备物品
     * @param outputsItems 输出列表
     * @return 提取的宝石数量
     */
    private static boolean extractGems(ItemStack stack, List<ItemStack> outputsItems) {
        List<ItemStack> gems = SocketHelper.getGems(stack).stream()
                .filter(GemInstance::isValid)
                .map(GemInstance::gemStack)
                .map(ItemStack::copy)
                .toList();
        outputsItems.addAll(gems);
        return !gems.isEmpty();
    }

    /**
     * 从NBT中提取词缀并应用到铭刻之布
     *
     * @param stack        完整的物品堆
     * @param outputsItems 接收词缀的物品列表
     * @return 是否成功提取
     */
    private static boolean extractAffix1(ItemStack stack, List<ItemStack> outputsItems) {
        Map<DynamicHolder<? extends Affix>, AffixInstance> affixes = AffixHelper.getAffixes(stack);
        if (affixes.isEmpty()) return false;

        List<ResourceLocation> affixIds = new ArrayList<>(affixes.size());
        for (DynamicHolder<? extends Affix> affix : affixes.keySet()) {
            affixIds.add(affix.getId());
        }

        outputsItems.add(AffixCanvas.createWithAffixes(affixIds));

        return true;
    }

    /**
     * 从NBT中提取词缀并输出为刻印精粹
     *
     * @param stack        完整的物品堆
     * @param outputsItems 接收词缀的物品列表
     * @return 是否成功提取
     */
    private static boolean extractAffix2(ItemStack stack, List<ItemStack> outputsItems) {
        Map<DynamicHolder<? extends Affix>, AffixInstance> affixes = AffixHelper.getAffixes(stack);
        if (affixes.isEmpty()) return false;

        boolean found = false;
        for (DynamicHolder<? extends Affix> affix : affixes.keySet()) {
            ItemEntry<ApothItem> essence = AFFIX_ESSENCE.get(affix.getId().toString());
            if (essence != null) {
                outputsItems.add(new ItemStack(essence));
                found = true;
            }
        }
        return found;
    }

    /**
     * 根据稀有度生成材料
     *
     * @param stack        装备物品
     * @param outputsItems 输出列表
     */
    private static boolean generateMaterials(ItemStack stack, List<ItemStack> outputsItems) {
        DynamicHolder<LootRarity> rarity = AffixHelper.getRarity(stack);
        if (rarity.isBound()) {
            outputsItems.add(new ItemStack(rarity.get().getMaterial(), 2));
            return true;
        }
        return false;
    }

    /**
     * 将附魔书分解为附魔精粹
     *
     * @param stack        要分解的附魔书
     * @param outputsItems 输出列表
     */
    private static boolean disassembleEnchantments(ItemStack stack, List<ItemStack> outputsItems) {
        return outputEnchantmentEssence(EnchantmentHelper.getEnchantments(stack), outputsItems);
    }

    /**
     * 将铭刻之布分解为刻印精粹
     *
     * @param stack        要分解的铭刻之布
     * @param outputsItems 输出列表
     */
    private static boolean disassembleAffixCanvas(ItemStack stack, List<ItemStack> outputsItems) {
        boolean found = false;
        for (ResourceLocation affixId : AffixCanvas.readAffixes(stack)) {
            ItemEntry<ApothItem> essence = AFFIX_ESSENCE.get(affixId.toString());
            if (essence == null) continue;
            outputsItems.add(new ItemStack(essence));
            found = true;
        }
        return found;
    }

    /**
     * Converts enchantment levels to essence counts with the original power-of-two cost curve.
     */
    private static boolean outputEnchantmentEssence(Map<Enchantment, Integer> enchantments, List<ItemStack> outputsItems) {
        boolean found = false;
        for (Map.Entry<Enchantment, Integer> entry : enchantments.entrySet()) {
            ResourceLocation enchantmentId = EnchantmentHelper.getEnchantmentId(entry.getKey());
            if (enchantmentId == null) continue;
            int count = getEnchantmentEssenceCount(entry.getValue());
            if (count <= 0) continue;
            ItemEntry<ApothItem> essence = ENCHANTMENT_ESSENCE.get(enchantmentId.toString());
            if (essence == null) essence = ENCHANTMENT_ESSENCE.get("original");
            if (essence == null) continue;
            outputsItems.add(new ItemStack(essence, count));
            found = true;
        }
        return found;
    }

    private static int getEnchantmentEssenceCount(int level) {
        if (level <= 0) return 0;
        return 1 << (Math.min(level, MAX_ENCHANTMENT_LEVEL) - 1);
    }

    /**
     * 附魔精粹合成附魔书配方
     */
    private GTRecipeDefinition getEnchantmentsLoadRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder enchantmentsLoadRecipeBuilder = getRecipeBuilder();
        ObjHolder<Item> essence = new ObjHolder<>();
        LongHolder count = new LongHolder();

        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            Item stackItem = ((AEItemKey) key).getItem();
            if (essence.value == null) {
                var enchantment = ENCHANTMENT_ITEM_MAP.get(stackItem);
                if (enchantment != null)
                    essence.value = stackItem;
            }
            if (essence.value != null && essence.value == stackItem)
                count.value += amount;
            return false;
        });

        var enchantment = essence.value == null ? null : ENCHANTMENT_ITEM_MAP.get(essence.value);
        int maxLevel = enchantment == null ? 0 : Math.max(1, Math.min(enchantment.maxLevels(), MAX_ENCHANTMENT_LEVEL));
        int lvl = Math.min(64 - Long.numberOfLeadingZeros(count.value), maxLevel);
        if (enchantment != null && lvl > 0) {
            enchantmentsLoadRecipeBuilder.inputItems(Items.BOOK);
            enchantmentsLoadRecipeBuilder.inputItems(essence.value, 1 << (lvl - 1));
            enchantmentsLoadRecipeBuilder.outputItems(EnchantmentRecord.getEnchantedBookByEnchantmentId(enchantment.enchantmentId(), (short) lvl));
            enchantmentsLoadRecipeBuilder.duration(20);
            enchantmentsLoadRecipeBuilder.MANAt(256);
            return enchantmentsLoadRecipeBuilder.build();
        }

        return null;
    }

    /**
     * 构建附魔书合并配方
     */
    private GTRecipeDefinition getEnchantedBooksMergeRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder mergeRecipeBuilder = getRecipeBuilder();
        List<EnchantmentLevel> allEnchantments = new ArrayList<>();
        IntHolder totalBooks = new IntHolder(0);
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            if (totalBooks.value >= MAX_ENCHANTED_BOOKS_PER_MERGE) return true;
            ItemStack stack = Keys.toStack((AEItemKey) key, amount);
            if (!stack.is(Items.ENCHANTED_BOOK)) return false;
            Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(stack);
            if (enchantments.isEmpty()) return false;

            int count = Math.min(stack.getCount(), MAX_ENCHANTED_BOOKS_PER_MERGE - totalBooks.value);
            totalBooks.value += count;
            for (int i = 0; i < count; i++)
                enchantments.forEach((enchantment, level) -> allEnchantments.add(new EnchantmentLevel(enchantment, level)));
            mergeRecipeBuilder.inputItems(stack.copyWithCount(count));
            return totalBooks.value >= MAX_ENCHANTED_BOOKS_PER_MERGE;
        });

        if (totalBooks.value < 2 || allEnchantments.isEmpty()) return null;

        mergeMatchingEnchantments(allEnchantments);
        List<ItemStack> outputBooks = createEnchantedBooks(allEnchantments);

        for (ItemStack outputBookItem : outputBooks) {
            mergeRecipeBuilder.outputItems(outputBookItem);
        }

        int remainingBooks = totalBooks.value - outputBooks.size();
        if (remainingBooks > 0) {
            mergeRecipeBuilder.outputItems(Items.BOOK, remainingBooks);
        } else if (remainingBooks < 0) {
            mergeRecipeBuilder.inputItems(Items.BOOK, -remainingBooks);
        }

        mergeRecipeBuilder.duration(20);
        mergeRecipeBuilder.MANAt(512);

        return mergeRecipeBuilder.build();
    }

    /**
     * Repeatedly upgrades pairs of equal enchantments at the same level.
     */
    private static void mergeMatchingEnchantments(List<EnchantmentLevel> enchantments) {
        boolean changed;
        do {
            changed = false;
            var enchantmentLevelCounts = new Reference2ReferenceOpenHashMap<Enchantment, Int2IntOpenHashMap>();
            for (EnchantmentLevel enchantment : enchantments) {
                var levelCounts = enchantmentLevelCounts.computeIfAbsent(enchantment.enchantment(), k -> new Int2IntOpenHashMap());
                levelCounts.put(enchantment.level(), levelCounts.getOrDefault(enchantment.level(), 0) + 1);
            }

            enchantments.clear();
            for (var iter = enchantmentLevelCounts.reference2ReferenceEntrySet().fastIterator(); iter.hasNext();) {
                var enchantEntry = iter.next();
                Enchantment enchantment = enchantEntry.getKey();
                for (var it = Int2IntMaps.fastIterator(enchantEntry.getValue()); it.hasNext();) {
                    var levelEntry = it.next();
                    int maxLevel = Math.max(1, Math.min(enchantment.getMaxLevel(), MAX_ENCHANTMENT_LEVEL));
                    int level = Math.max(1, Math.min(levelEntry.getIntKey(), maxLevel));
                    int count = levelEntry.getIntValue();
                    if (level >= maxLevel) {
                        for (int i = 0; i < count; i++) enchantments.add(new EnchantmentLevel(enchantment, maxLevel));
                        continue;
                    }
                    int upgraded = count / 2;
                    int remainder = count % 2;

                    for (int i = 0; i < upgraded; i++) {
                        enchantments.add(new EnchantmentLevel(enchantment, level + 1));
                        changed = true;
                    }
                    if (remainder > 0) {
                        enchantments.add(new EnchantmentLevel(enchantment, level));
                    }
                }
            }
        } while (changed);
    }

    private static @NotNull List<ItemStack> createEnchantedBooks(List<EnchantmentLevel> allEnchantments) {
        List<ItemStack> outputBooks = new ArrayList<>();
        List<EnchantmentLevel> remainingEnchantments = new ArrayList<>(allEnchantments);

        while (!remainingEnchantments.isEmpty()) {
            ItemStack outputBook = new ItemStack(Items.ENCHANTED_BOOK);
            Map<Enchantment, Integer> bookEnchantments = new LinkedHashMap<>();
            Set<Enchantment> addedEnchantments = new ReferenceOpenHashSet<>();
            Iterator<EnchantmentLevel> iterator = remainingEnchantments.iterator();
            while (iterator.hasNext()) {
                EnchantmentLevel enchantment = iterator.next();
                if (addedEnchantments.add(enchantment.enchantment())) {
                    bookEnchantments.put(enchantment.enchantment(), enchantment.level());
                    iterator.remove();
                }
            }

            EnchantmentHelper.setEnchantments(bookEnchantments, outputBook);
            outputBooks.add(outputBook);
        }
        return outputBooks;
    }

    /**
     * 刻印精粹合成铭刻之布配方
     */
    private GTRecipeDefinition getAffixCanvasLoadRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder affixCanvasLoadRecipeBuilder = getRecipeBuilder();

        Set<Item> uniqueItems = new ReferenceOpenHashSet<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            Item stackItem = ((AEItemKey) key).getItem();
            var affix = AFFIX_ITEM_MAP.get(stackItem);
            if (affix != null && uniqueItems.size() < MAX_AFFIXES_PER_ITEM) uniqueItems.add(stackItem);
            return uniqueItems.size() >= MAX_AFFIXES_PER_ITEM;
        });
        if (uniqueItems.isEmpty()) return null;

        List<ResourceLocation> affixIds = new ArrayList<>(uniqueItems.size());
        for (Item item : uniqueItems) {
            ResourceLocation affixId = ResourceLocation.tryParse(AFFIX_ITEM_MAP.get(item).affixId());
            if (affixId == null) continue;
            affixIds.add(affixId);
            affixCanvasLoadRecipeBuilder.inputItems(item);
        }
        if (affixIds.isEmpty()) return null;

        affixCanvasLoadRecipeBuilder.inputItems(GTOItems.AFFIX_CANVAS);
        affixCanvasLoadRecipeBuilder.outputItems(AffixCanvas.createWithAffixes(affixIds));
        affixCanvasLoadRecipeBuilder.duration(20);
        affixCanvasLoadRecipeBuilder.MANAt(512);

        return affixCanvasLoadRecipeBuilder.build();
    }

    /**
     * 宝石合成
     */
    private GTRecipeDefinition getGemSynthesisRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder gemSynthesisRecipeBuilder = getRecipeBuilder();

        Object2IntOpenHashMap<GemKey> gemCounts = new O2IOpenCacheHashMap<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var stack = Keys.toStack((AEItemKey) key, amount);
            if (stack.getItem() == Adventure.Items.GEM.get()) {
                GemInstance gem = GemInstance.unsocketed(stack);
                if (gem.isValidUnsocketed()) {
                    gemCounts.addTo(new GemKey(gem.gem().getId(), gem.rarity().getId()), stack.getCount());
                }
            }
            return false;
        });
        if (gemCounts.isEmpty()) return null;

        boolean hasRecipe = false;
        int remainingOutput = MAX_GEMS_PER_SYNTHESIS;
        for (var it = gemCounts.object2IntEntrySet().fastIterator(); it.hasNext() && remainingOutput > 0;) {
            var entry = it.next();
            int pairCount = Math.min(entry.getIntValue() / 2, remainingOutput);
            if (pairCount <= 0) continue;

            DynamicHolder<Gem> gem = GemRegistry.INSTANCE.holder(entry.getKey().gem());
            DynamicHolder<LootRarity> rarity = RarityRegistry.INSTANCE.holder(entry.getKey().rarity());
            if (!gem.isBound() || !rarity.isBound()) continue;

            DynamicHolder<LootRarity> upgradedRarity = RarityRegistry.next(rarity);
            if (!upgradedRarity.isBound() || upgradedRarity.get() == rarity.get()) continue;

            gemSynthesisRecipeBuilder.inputItems(createGemStack(gem, rarity, pairCount << 1));
            gemSynthesisRecipeBuilder.inputItems(rarity.get().getMaterial(), pairCount * 3);
            gemSynthesisRecipeBuilder.inputItems(Adventure.Items.GEM_DUST.get(), pairCount * getUpgradeDustCost(rarity));
            gemSynthesisRecipeBuilder.outputItems(createGemStack(gem, upgradedRarity, 1), pairCount);
            remainingOutput -= pairCount;
            hasRecipe = true;
        }
        if (!hasRecipe) return null;

        gemSynthesisRecipeBuilder.duration(20);
        return gemSynthesisRecipeBuilder.build();
    }

    private static final Map<String, Integer> RARITY_TO_DUST_COUNT = Map.of(
            "apotheosis:common", 2,
            "apotheosis:uncommon", 3,
            "apotheosis:rare", 4,
            "apotheosis:epic", 5,
            "apotheosis:mythic", 6,
            "apotheosis:ancient", 10);

    /**
     * 宝石合成
     */
    private GTRecipeDefinition getGemCrushingRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder gemCrushingRecipeBuilder = getRecipeBuilder();

        List<ItemStack> inputsItems = new ArrayList<>();
        LongHolder totalDustCount = new LongHolder(0);
        IntHolder remainingGems = new IntHolder(MAX_GEMS_PER_CRUSHING);

        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            ItemStack stack = Keys.toStack((AEItemKey) key, amount);
            if (stack.getItem() != Adventure.Items.GEM.get()) return false;
            int count = Math.min(stack.getCount(), remainingGems.value);
            if (count <= 0) return true;
            int dustPerGem = RARITY_TO_DUST_COUNT.getOrDefault(getRarityId(getGemRarity(stack)), 1);
            inputsItems.add(stack.copyWithCount(count));
            totalDustCount.value += (long) count * dustPerGem;
            remainingGems.value -= count;
            return remainingGems.value == 0;
        });

        if (inputsItems.isEmpty() || totalDustCount.value <= 0) return null;
        inputsItems.forEach(gemCrushingRecipeBuilder::inputItems);
        gemCrushingRecipeBuilder.outputItems(Adventure.Items.GEM_DUST.get(), (int) totalDustCount.value);

        gemCrushingRecipeBuilder.duration(10);
        return gemCrushingRecipeBuilder.build();
    }

    /**
     * 强行为物品添加附魔
     */
    private GTRecipeDefinition getForcedEnchantmentRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder forcedEnchantmentRecipeBuilder = getRecipeBuilder();

        ObjHolder<ItemStack> enchantedBook = new ObjHolder<>();
        ObjHolder<ItemStack> nonEnchantedItem = new ObjHolder<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var stack = Keys.toStack((AEItemKey) key, amount);
            Item stackItem = stack.getItem();
            if (stackItem == GTItems.PROGRAMMED_CIRCUIT.asItem()) return false;
            if (enchantedBook.value == null && stack.is(Items.ENCHANTED_BOOK)) {
                if (!EnchantmentHelper.getEnchantments(stack).isEmpty()) enchantedBook.value = stack;
                return false;
            }
            if (nonEnchantedItem.value == null && stackItem != Items.ENCHANTED_BOOK) {
                nonEnchantedItem.value = stack;
                return false;
            }
            return enchantedBook.value != null && nonEnchantedItem.value != null;
        });
        if (enchantedBook.value == null || nonEnchantedItem.value == null) return null;

        ItemStack inputBook = enchantedBook.value.copy();
        ItemStack inputItem = nonEnchantedItem.value.copy();

        forcedEnchantmentRecipeBuilder.inputItems(inputBook, 1);
        forcedEnchantmentRecipeBuilder.inputItems(inputItem, 1);

        if (!mergeEnchantments(inputItem, EnchantmentHelper.getEnchantments(inputBook))) return null;

        forcedEnchantmentRecipeBuilder.outputItems(inputItem, 1);
        forcedEnchantmentRecipeBuilder.outputItems(Items.BOOK);
        forcedEnchantmentRecipeBuilder.duration(5);
        forcedEnchantmentRecipeBuilder.MANAt(512);

        return forcedEnchantmentRecipeBuilder.build();
    }

    /**
     * Applies book enchantments to a target stack, keeping the highest level for duplicates.
     */
    private static boolean mergeEnchantments(ItemStack targetStack, Map<Enchantment, Integer> enchantmentsToAdd) {
        if (enchantmentsToAdd.isEmpty()) return false;

        Map<Enchantment, Integer> mergedEnchantments = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(targetStack));
        boolean changed = false;
        for (Map.Entry<Enchantment, Integer> entry : enchantmentsToAdd.entrySet()) {
            Enchantment enchantment = entry.getKey();
            int currentLevel = mergedEnchantments.getOrDefault(enchantment, 0);
            if (currentLevel == 0) {
                if (mergedEnchantments.size() >= MAX_ENCHANTMENTS_PER_ITEM || !enchantment.canEnchant(targetStack)
                        || !EnchantmentHelper.isEnchantmentCompatible(mergedEnchantments.keySet(), enchantment)) continue;
            }
            int newLevel = Math.min(entry.getValue(), Math.min(MAX_ENCHANTMENT_LEVEL, Math.max(1, enchantment.getMaxLevel())));
            if (newLevel > currentLevel) {
                mergedEnchantments.put(enchantment, newLevel);
                changed = true;
            }
        }
        if (!changed) return false;

        EnchantmentHelper.setEnchantments(mergedEnchantments, targetStack);
        return true;
    }

    /**
     * 强行为物品添加刻印
     */
    private GTRecipeDefinition getForcedAffixRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder forcedAffixRecipeBuilder = getRecipeBuilder();

        ObjHolder<ItemStack> affixCanvas = new ObjHolder<>();
        ObjHolder<ItemStack> nonAffixItem = new ObjHolder<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var stack = Keys.toStack((AEItemKey) key, amount);
            Item stackItem = stack.getItem();
            if (stackItem == GTItems.PROGRAMMED_CIRCUIT.asItem()) return false;
            if (affixCanvas.value == null && stackItem == GTOItems.AFFIX_CANVAS.asItem()) {
                if (AffixCanvas.hasAffixes(stack)) affixCanvas.value = stack;
                return false;
            }
            if (nonAffixItem.value == null && stackItem != GTOItems.AFFIX_CANVAS.asItem()) {
                nonAffixItem.value = stack;
                return false;
            }
            return affixCanvas.value != null && nonAffixItem.value != null;
        });
        if (affixCanvas.value == null || nonAffixItem.value == null) return null;

        ItemStack inputAffixCanvas = affixCanvas.value.copy();
        ItemStack inputItem = nonAffixItem.value.copy();

        forcedAffixRecipeBuilder.inputItems(inputAffixCanvas, 1);
        forcedAffixRecipeBuilder.inputItems(inputItem, 1);

        DynamicHolder<LootRarity> rarity = ensureApotheosisRarity(inputItem);
        if (!rarity.isBound()) return null;

        List<ResourceLocation> affixIds = AffixCanvas.readAffixes(inputAffixCanvas);
        if (affixIds.isEmpty()) return null;

        Map<DynamicHolder<? extends Affix>, AffixInstance> affixes = new HashMap<>(AffixHelper.getAffixes(inputItem));
        boolean addedAffix = false;
        for (ResourceLocation affixId : affixIds) {
            DynamicHolder<Affix> affix = AffixRegistry.INSTANCE.holder(affixId);
            if (!affix.isBound() || affixes.containsKey(affix)) continue;
            if (affixes.size() >= MAX_AFFIXES_PER_ITEM) break;
            affixes.put(affix, new AffixInstance(affix, inputItem, rarity, 1.0f));
            addedAffix = true;
        }
        if (!addedAffix) return null;
        AffixHelper.setAffixes(inputItem, affixes);

        forcedAffixRecipeBuilder.outputItems(inputItem, 1);
        forcedAffixRecipeBuilder.outputItems(GTOItems.AFFIX_CANVAS);
        forcedAffixRecipeBuilder.duration(5);
        forcedAffixRecipeBuilder.MANAt(512);

        return forcedAffixRecipeBuilder.build();
    }

    /**
     * 强行为物品更改稀有度等级
     */
    private GTRecipeDefinition getForcedRarityUpRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder forcedRarityUpRecipeBuilder = getRecipeBuilder();

        ObjHolder<ItemStack> rarityUpItem = new ObjHolder<>();
        ObjHolder<ItemStack> materialItem = new ObjHolder<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var stack = Keys.toStack((AEItemKey) key, amount);
            Item stackItem = stack.getItem();
            if (stackItem == GTItems.PROGRAMMED_CIRCUIT.asItem() || stackItem == Adventure.Items.SIGIL_OF_REBIRTH.get())
                return false;
            if (rarityUpItem.value == null)
                if (stackItem != Adventure.Items.COMMON_MATERIAL.get() && stackItem != Adventure.Items.UNCOMMON_MATERIAL.get() && stackItem != Adventure.Items.RARE_MATERIAL.get() && stackItem != Adventure.Items.EPIC_MATERIAL.get() && stackItem != Adventure.Items.MYTHIC_MATERIAL.get() && stackItem != Adventure.Items.ANCIENT_MATERIAL.get()) {
                    rarityUpItem.value = stack;
                }
            if (materialItem.value == null)
                if (stackItem == Adventure.Items.COMMON_MATERIAL.get() || stackItem == Adventure.Items.UNCOMMON_MATERIAL.get() || stackItem == Adventure.Items.RARE_MATERIAL.get() || stackItem == Adventure.Items.EPIC_MATERIAL.get() || stackItem == Adventure.Items.MYTHIC_MATERIAL.get() || stackItem == Adventure.Items.ANCIENT_MATERIAL.get()) {
                    materialItem.value = stack;
                }
            return rarityUpItem.value != null && materialItem.value != null;
        });
        if (rarityUpItem.value == null || materialItem.value == null) return null;

        DynamicHolder<LootRarity> rarity = RarityRegistry.getMaterialRarity(materialItem.value.getItem());
        if (!rarity.isBound()) return null;

        ItemStack inputRarityUpItem = rarityUpItem.value.copy();
        ItemStack inputMaterialItem = materialItem.value.copy();
        DynamicHolder<LootRarity> currentRarity = ensureApotheosisRarity(inputRarityUpItem);
        if (!currentRarity.isBound()) return null;
        DynamicHolder<LootRarity> nextRarity = RarityRegistry.next(currentRarity);
        if (!nextRarity.isBound() || nextRarity.get().getId().equals(currentRarity.get().getId())
                || !nextRarity.get().getId().equals(rarity.get().getId())) return null;

        forcedRarityUpRecipeBuilder.inputItems(inputRarityUpItem, 1);
        forcedRarityUpRecipeBuilder.inputItems(inputMaterialItem, 2);
        forcedRarityUpRecipeBuilder.inputItems(Adventure.Items.SIGIL_OF_REBIRTH.get());

        AffixHelper.setRarity(inputRarityUpItem, nextRarity.get());

        forcedRarityUpRecipeBuilder.outputItems(inputRarityUpItem, 1);
        forcedRarityUpRecipeBuilder.duration(5);
        forcedRarityUpRecipeBuilder.MANAt(512);

        return forcedRarityUpRecipeBuilder.build();
    }

    /**
     * 强行为物品添加一个镶孔。重构仪每件物品最多打一个孔，防止镶孔数和 NBT 无限膨胀。
     */
    private GTRecipeDefinition getForcedAddSocketRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder builder = getRecipeBuilder();
        ObjHolder<ItemStack> target = new ObjHolder<>();
        IntHolder sigilCount = new IntHolder();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            ItemStack stack = Keys.toStack((AEItemKey) key, amount);
            Item item = stack.getItem();
            if (item == GTItems.PROGRAMMED_CIRCUIT.asItem()) return false;
            if (item == Adventure.Items.SIGIL_OF_SOCKETING.get()) {
                sigilCount.value += (int) amount;
                return target.value != null && sigilCount.value > 0;
            }
            if (target.value == null && item != Adventure.Items.COMMON_MATERIAL.get() && item != Adventure.Items.UNCOMMON_MATERIAL.get() && item != Adventure.Items.RARE_MATERIAL.get() && item != Adventure.Items.EPIC_MATERIAL.get() && item != Adventure.Items.MYTHIC_MATERIAL.get() && item != Adventure.Items.ANCIENT_MATERIAL.get()) {
                target.value = stack;
            }
            return target.value != null && sigilCount.value > 0;
        });
        if (target.value == null || sigilCount.value == 0) return null;

        ItemStack output = target.value.copyWithCount(1);
        ensureApotheosisRarity(output);
        if (SocketHelper.getSockets(output) >= 1) return null;

        SocketHelper.setSockets(output, 1);
        builder.inputItems(target.value, 1);
        builder.inputItems(Adventure.Items.SIGIL_OF_SOCKETING.get(), 1);
        builder.outputItems(output, 1);
        builder.duration(5);
        builder.MANAt(512);
        return builder.build();
    }

    /**
     * 强行为物品镶嵌宝石
     */
    private GTRecipeDefinition getForcedMosaicGemRecipe(RecipeHandlerUnit unit) {
        RecipeBuilder forcedMosaicGemRecipeBuilder = getRecipeBuilder();

        ObjHolder<ItemStack> addGemItem = new ObjHolder<>();
        List<ItemStack> gemItems = new ArrayList<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var stack = Keys.toStack((AEItemKey) key, amount);
            Item stackItem = stack.getItem();
            if (stackItem == GTItems.PROGRAMMED_CIRCUIT.asItem()) return false;
            if (addGemItem.value == null && stackItem != Adventure.Items.GEM.get())
                addGemItem.value = stack;
            if (gemItems.size() < MAX_GEMS_PER_INSERTION && stackItem == Adventure.Items.GEM.get())
                gemItems.add(stack.copy());
            return addGemItem.value != null && gemItems.size() >= MAX_GEMS_PER_INSERTION;
        });
        if (addGemItem.value == null || gemItems.isEmpty()) return null;

        ItemStack inputAddGemItem = addGemItem.value.copy();
        forcedMosaicGemRecipeBuilder.inputItems(inputAddGemItem, 1);

        ensureApotheosisRarity(inputAddGemItem);
        int socketCount = SocketHelper.getSockets(inputAddGemItem);
        if (socketCount <= 0) return null;

        List<GemInstance> socketedGems = new ArrayList<>(SocketHelper.getGems(inputAddGemItem).gems());
        while (socketedGems.size() < socketCount) socketedGems.add(GemInstance.EMPTY);
        while (socketedGems.size() > socketCount) socketedGems.removeLast();

        List<ItemStack> inputGemItems = new ArrayList<>();
        boolean full = false;
        for (ItemStack inputGemItem : gemItems) {
            int stackCount = inputGemItem.getCount();
            for (int i = 0; i < stackCount; i++) {
                if (inputGemItems.size() >= MAX_GEMS_PER_INSERTION) {
                    full = true;
                    break;
                }
                // 查找第一个空位
                int emptySlot = -1;
                for (int k = 0; k < socketedGems.size(); k++) {
                    if (!socketedGems.get(k).isValid()) {
                        emptySlot = k;
                        break;
                    }
                }
                if (emptySlot == -1) {
                    full = true;
                    break;
                }
                ItemStack gemToInsert = inputGemItem.copyWithCount(1);
                socketedGems.set(emptySlot, GemInstance.socketed(inputAddGemItem, gemToInsert));
                inputGemItems.add(gemToInsert);
            }
            if (full) break;
        }
        if (inputGemItems.isEmpty()) return null;
        SocketHelper.setGems(inputAddGemItem, new SocketedGems(socketedGems));

        for (ItemStack inputGemItem : inputGemItems) forcedMosaicGemRecipeBuilder.inputItems(inputGemItem, 1);

        forcedMosaicGemRecipeBuilder.outputItems(inputAddGemItem, 1);
        forcedMosaicGemRecipeBuilder.duration(5);
        forcedMosaicGemRecipeBuilder.MANAt(512);

        return forcedMosaicGemRecipeBuilder.build();
    }

    private static boolean hasApotheosisData(ItemStack stack) {
        return AffixHelper.hasAffixes(stack) || AffixHelper.getRarity(stack).isBound() || SocketHelper.getSockets(stack) > 0;
    }

    private static boolean hasEquipmentEnchantments(ItemStack stack) {
        return !stack.is(Items.ENCHANTED_BOOK) && !EnchantmentHelper.getEnchantments(stack).isEmpty();
    }

    private static DynamicHolder<LootRarity> ensureApotheosisRarity(ItemStack stack) {
        DynamicHolder<LootRarity> rarity = AffixHelper.getRarity(stack);
        if (rarity.isBound()) return rarity;

        rarity = getDefaultRarity();
        if (rarity.isBound()) AffixHelper.setRarity(stack, rarity.get());
        return rarity;
    }

    private static DynamicHolder<LootRarity> getDefaultRarity() {
        DynamicHolder<LootRarity> rarity = RarityRegistry.byLegacyId(DEFAULT_RARITY);
        if (rarity.isBound()) return rarity;

        List<DynamicHolder<LootRarity>> orderedRarities = RarityRegistry.INSTANCE.getOrderedRarities();
        return orderedRarities.isEmpty() ? RarityRegistry.INSTANCE.emptyHolder() : orderedRarities.getFirst();
    }

    private static DynamicHolder<LootRarity> getGemRarity(ItemStack gemStack) {
        GemInstance gem = GemInstance.unsocketed(gemStack);
        return gem.isValidUnsocketed() ? gem.rarity() : getDefaultRarity();
    }

    private static String getRarityId(DynamicHolder<LootRarity> rarity) {
        return rarity.isBound() ? rarity.getId().toString() : DEFAULT_RARITY;
    }

    private static int getUpgradeDustCost(DynamicHolder<LootRarity> rarity) {
        return rarity.isBound() ? Math.max(1, (rarity.get().ordinal() << 1) + 1) : 1;
    }

    private static ItemStack createGemStack(DynamicHolder<Gem> gem, DynamicHolder<LootRarity> rarity, int count) {
        if (!gem.isBound() || !rarity.isBound()) return ItemStack.EMPTY;
        ItemStack gemStack = new ItemStack(Adventure.Items.GEM.get(), count);
        GemItem.setGem(gemStack, gem.get());
        AffixHelper.setRarity(gemStack, rarity.get());
        return gemStack;
    }

    private static ItemStack createUnboundGemStack(ResourceLocation gemId, ResourceLocation rarityId, int count) {
        ItemStack gemStack = new ItemStack(Adventure.Items.GEM.get(), count);
        gemStack.getOrCreateTag().putString(GemItem.GEM, gemId.toString());
        CompoundTag affixData = gemStack.getOrCreateTagElement(AffixHelper.AFFIX_DATA);
        affixData.putString(AffixHelper.RARITY, rarityId.toString());
        return gemStack;
    }

    private static ResourceLocation getRarityIdByOrdinal(int rarity) {
        if (rarity < 0 || rarity >= APOTHEOSIS_RARITY_IDS.size()) return APOTHEOSIS_RARITY_IDS.getFirst();
        return APOTHEOSIS_RARITY_IDS.get(rarity);
    }

    /**
     * 通过字符串获取宝石
     */
    public static ItemStack getGem(int rarity, String gem) {
        ResourceLocation gemId = ResourceLocation.tryParse(gem);
        if (gemId == null) throw new IllegalArgumentException("Invalid Apotheosis gem id: " + gem);

        ResourceLocation rarityId = getRarityIdByOrdinal(rarity);
        DynamicHolder<Gem> gemHolder = GemRegistry.INSTANCE.holder(gemId);
        DynamicHolder<LootRarity> rarityHolder = RarityRegistry.INSTANCE.holder(rarityId);
        if (gemHolder.isBound() && rarityHolder.isBound())
            return GemRegistry.createGemStack(gemHolder.get(), rarityHolder.get());

        return createUnboundGemStack(gemId, rarityId, 1);
    }

    @Override
    public GTRecipeDefinition createCustomRecipe(RecipeHandlerUnit unit) {
        circuit = unit.getCircuit(false);
        GTRecipeDefinition recipe = null;
        switch (circuit) {
            case 1, 2, 3, 4 -> recipe = getDisassembleRecipe(unit);
            case 5 -> recipe = getEnchantmentsLoadRecipe(unit);
            case 6 -> recipe = getEnchantedBooksMergeRecipe(unit);
            case 7 -> recipe = getAffixCanvasLoadRecipe(unit);
            case 8 -> recipe = getGemSynthesisRecipe(unit);
            case 9 -> recipe = getGemCrushingRecipe(unit);
            case 10 -> recipe = getForcedEnchantmentRecipe(unit);
            case 11 -> recipe = getForcedAffixRecipe(unit);
            case 12 -> recipe = getForcedRarityUpRecipe(unit);
            case 13 -> recipe = getForcedAddSocketRecipe(unit);
            case 14 -> recipe = getForcedMosaicGemRecipe(unit);
            default -> IdleReason.SET_CIRCUIT.setReason(this);
        }
        return recipe;
    }
}

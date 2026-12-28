package com.gtocore.common.machine.mana.multiblock.primordial;

import com.gtolib.api.recipe.RecipeBuilder;

import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.transfer.key.Keys;
import com.gregtechceu.gtceu.common.data.GTItems;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyLongMap;
import appeng.api.stacks.AEKeyTypes;

import com.gto.datasynclib.util.holder.BooleanHolder;
import com.gto.datasynclib.util.holder.IntHolder;
import com.gto.datasynclib.util.holder.LongHolder;
import com.gto.datasynclib.util.holder.ObjHolder;

import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketedGems;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import it.unimi.dsi.fastutil.objects.*;

import java.util.*;

import static com.gtocore.common.machine.mana.multiblock.primordial.ReconstructorItems.*;
import static com.gtocore.common.machine.mana.multiblock.primordial.ThePrimordialReconstructor.*;

final class ReconstructorGems {

    private ReconstructorGems() {}

    private static final int SYNTHESIS_SCAN_LIMIT = 16;
    private static final int CRUSHING_SCAN_LIMIT = 64;
    private static final List<ResourceLocation> APOTHEOSIS_RARITY_IDS = List.of(
            ResourceLocation.fromNamespaceAndPath("apotheosis", "common"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "uncommon"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "rare"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "epic"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "mythic"),
            ResourceLocation.fromNamespaceAndPath("apotheosis", "ancient"));

    private record GemKey(ResourceLocation gem, ResourceLocation rarity) {}

    private static final class GemGroup {

        final AEKeyLongMap<AEItemKey> inputs = new AEKeyLongMap<>(2);
        long count;

        void consume(RecipeBuilder builder, long required) {
            for (var it = inputs.reference2LongEntrySet().fastIterator(); it.hasNext() && required > 0;) {
                var entry = it.next();
                long used = Math.min(required, entry.getLongValue());
                builder.inputItems(KeyIngredient.exact(entry.getKey()), used);
                required -= used;
            }
        }
    }

    static final class SynthesisCache {

        private final Object2ObjectLinkedOpenHashMap<GemKey, GemGroup> groups = new Object2ObjectLinkedOpenHashMap<>(SYNTHESIS_SCAN_LIMIT);
        private final Reference2LongOpenHashMap<Item> materials = new Reference2LongOpenHashMap<>(6);
        private final GemGroup[] pool = new GemGroup[SYNTHESIS_SCAN_LIMIT];
        private int scanned;

        GTRecipeDefinition synthesize(RecipeHandlerUnit unit) {
            try {
                return collect(unit);
            } finally {
                // 按首次出现顺序复用分组，不能将库存或物品键保留到下一批。
                for (int i = 0; i < groups.size(); i++) {
                    pool[i].inputs.clear();
                    pool[i].count = 0;
                }
                groups.clear();
                materials.clear();
                scanned = 0;
            }
        }

        private GTRecipeDefinition collect(RecipeHandlerUnit unit) {
            // 按首次出现的顺序分配共享材料。相同宝石的不同 NBT 可配对，扣料保留原始键。
            unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
                var itemKey = (AEItemKey) key;
                if (amount > 0 && itemKey.getItem() == Adventure.Items.GEM.get()) {
                    var gem = GemInstance.unsocketed(itemKey.toStack(1));
                    if (gem.isValidUnsocketed()) {
                        var id = new GemKey(gem.gem().getId(), gem.rarity().getId());
                        var group = groups.get(id);
                        if (group == null) {
                            int index = groups.size();
                            if (pool[index] == null) pool[index] = new GemGroup();
                            group = pool[index];
                            groups.put(id, group);
                        }
                        group.count = Keys.add(group.count, amount);
                        group.inputs.insert(itemKey, amount);
                    }
                }
                return ++scanned >= SYNTHESIS_SCAN_LIMIT;
            });
            if (groups.isEmpty()) return null;

            var dust = KeyIngredient.item(Adventure.Items.GEM_DUST.get());
            long availableDust = unit.count(dust, true);
            if (availableDust <= 0) return null;
            long remainingDust = availableDust;
            RecipeBuilder builder = RecipeBuilder.ofRaw();
            for (var it = groups.object2ObjectEntrySet().fastIterator(); it.hasNext();) {
                var entry = it.next();
                if (remainingDust == 0) break;
                var group = entry.getValue();
                if (group.count < 2) continue;
                var gem = GemRegistry.INSTANCE.holder(entry.getKey().gem());
                var rarity = RarityRegistry.INSTANCE.holder(entry.getKey().rarity());
                if (!gem.isBound() || !rarity.isBound()) continue;
                var next = RarityRegistry.next(rarity);
                if (!next.isBound() || next.get() == rarity.get()) continue;

                Item material = rarity.get().getMaterial().asItem();
                long remaining = materials.getOrDefault(material, -1L);
                if (remaining < 0) {
                    remaining = unit.count(KeyIngredient.item(material), true);
                    materials.put(material, remaining);
                }
                int cost = getUpgradeDustCost(rarity);
                long pairs = Math.min(group.count / 2, Math.min(remaining / 3, remainingDust / cost));
                if (pairs <= 0) continue;
                group.consume(builder, pairs * 2);
                builder.inputItems(KeyIngredient.item(material), pairs * 3);
                builder.outputItems(KeyIngredient.of(createGemStack(gem, next, 1)), pairs);
                materials.put(material, remaining - pairs * 3);
                remainingDust -= pairs * cost;
            }
            if (availableDust == remainingDust) return null;
            builder.inputItems(dust, availableDust - remainingDust);
            builder.duration(20);
            return builder.build();
        }
    }

    private static final Map<String, Integer> RARITY_TO_DUST_COUNT = Map.of(
            "apotheosis:common", 2,
            "apotheosis:uncommon", 3,
            "apotheosis:rare", 4,
            "apotheosis:epic", 5,
            "apotheosis:mythic", 6,
            "apotheosis:ancient", 10);

    /**
     * 宝石粉碎
     */
    static GTRecipeDefinition crush(RecipeHandlerUnit unit) {
        RecipeBuilder builder = RecipeBuilder.ofRaw();

        LongHolder totalDust = new LongHolder(0);
        IntHolder scanned = new IntHolder();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            if (amount > 0 && itemKey.getItem() == Adventure.Items.GEM.get()) {
                int dust = RARITY_TO_DUST_COUNT.getOrDefault(getRarityId(getGemRarity(itemKey.toStack(1))), 1);
                long count = Math.min(amount, (Long.MAX_VALUE - totalDust.value) / dust);
                if (count > 0) {
                    builder.inputItems(KeyIngredient.exact(itemKey), count);
                    totalDust.value += count * dust;
                }
            }
            return ++scanned.value >= CRUSHING_SCAN_LIMIT;
        });
        if (totalDust.value == 0) return null;
        builder.outputItems(KeyIngredient.item(Adventure.Items.GEM_DUST.get()), totalDust.value);
        builder.duration(10);
        return builder.build();
    }

    /**
     * 为未达到世界规则上限的物品添加一个镶孔。
     */
    static GTRecipeDefinition addSocket(RecipeHandlerUnit unit) {
        int maxSockets = getSocketLimit();
        if (maxSockets == 0) return null;

        Item sigil = Adventure.Items.SIGIL_OF_SOCKETING.get();
        ObjHolder<ItemStack> target = new ObjHolder<>();
        IntHolder nextSocketCount = new IntHolder();
        BooleanHolder hasSigil = new BooleanHolder();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            Item item = itemKey.getItem();
            if (item == GTItems.PROGRAMMED_CIRCUIT.asItem()) return false;
            if (item == sigil) {
                if (amount > 0) hasSigil.set(true);
                return target.value != null && hasSigil.get();
            }
            if (amount > 0 && target.value == null && !isRarityMaterial(item)) {
                ItemStack stack = itemKey.toStack(1);
                int currentSockets = Math.max(0, SocketHelper.getSockets(stack));
                if (currentSockets >= maxSockets) return false;
                target.value = stack;
                nextSocketCount.value = currentSockets + 1;
            }
            return target.value != null && hasSigil.get();
        });
        if (target.value == null || !hasSigil.get()) return null;

        ItemStack output = target.value.copy();
        ensureApotheosisRarity(output);
        SocketHelper.setSockets(output, nextSocketCount.value);

        RecipeBuilder builder = RecipeBuilder.ofRaw();
        addTargetInput(builder, target.value);
        builder.inputItems(sigil);
        builder.outputItems(output);
        builder.duration(5);
        builder.MANAt(512);
        return builder.build();
    }

    /**
     * 强行为物品镶嵌宝石
     */
    static GTRecipeDefinition insert(RecipeHandlerUnit unit) {
        ObjHolder<ItemStack> target = new ObjHolder<>();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            Item item = itemKey.getItem();
            if (amount <= 0 || item == GTItems.PROGRAMMED_CIRCUIT.asItem() || item == Adventure.Items.GEM.get()) return false;
            target.value = itemKey.toStack(1);
            return true;
        });
        if (target.value == null) return null;
        ItemStack output = target.value.copy();
        ensureApotheosisRarity(output);
        int sockets = SocketHelper.getSockets(output);
        if (sockets <= 0) return null;
        var gems = new ObjectArrayList<>(SocketHelper.getGems(output).gems());
        while (gems.size() < sockets) gems.add(GemInstance.EMPTY);
        while (gems.size() > sockets) gems.removeLast();

        RecipeBuilder builder = RecipeBuilder.ofRaw();
        IntHolder slot = new IntHolder();
        BooleanHolder changed = new BooleanHolder();
        unit.forEachKey(AEKeyTypes.ITEMS, true, (key, amount) -> {
            var itemKey = (AEItemKey) key;
            if (amount <= 0 || itemKey.getItem() != Adventure.Items.GEM.get()) return false;
            long used = 0;
            while (used < amount && slot.value < sockets) {
                if (gems.get(slot.value).isValid()) {
                    slot.value++;
                    continue;
                }
                var gem = GemInstance.socketed(output, itemKey.toStack(1));
                if (!gem.isValid()) break;
                gems.set(slot.value++, gem);
                used++;
            }
            if (used > 0) {
                builder.inputItems(KeyIngredient.exact(itemKey), used);
                changed.set(true);
            }
            return slot.value >= sockets;
        });
        if (!changed.get()) return null;
        SocketHelper.setGems(output, new SocketedGems(gems));
        addTargetInput(builder, target.value);
        builder.outputItems(output);
        builder.duration(5);
        builder.MANAt(512);

        return builder.build();
    }

    private static DynamicHolder<LootRarity> getGemRarity(ItemStack gemStack) {
        GemInstance gem = GemInstance.unsocketed(gemStack);
        return gem.isValidUnsocketed() ? gem.rarity() : getDefaultRarity();
    }

    private static String getRarityId(DynamicHolder<LootRarity> rarity) {
        return rarity.isBound() ? rarity.getId().toString() : APOTHEOSIS_RARITY_IDS.getFirst().toString();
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
    static ItemStack getGem(int rarity, String gem) {
        ResourceLocation gemId = ResourceLocation.tryParse(gem);
        if (gemId == null) throw new IllegalArgumentException("Invalid Apotheosis gem id: " + gem);

        ResourceLocation rarityId = getRarityIdByOrdinal(rarity);
        DynamicHolder<Gem> gemHolder = GemRegistry.INSTANCE.holder(gemId);
        DynamicHolder<LootRarity> rarityHolder = RarityRegistry.INSTANCE.holder(rarityId);
        if (gemHolder.isBound() && rarityHolder.isBound())
            return GemRegistry.createGemStack(gemHolder.get(), rarityHolder.get());

        return createUnboundGemStack(gemId, rarityId, 1);
    }
}

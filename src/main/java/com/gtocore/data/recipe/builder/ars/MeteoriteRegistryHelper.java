package com.gtocore.data.recipe.builder.ars;

import com.gtocore.api.report.OreStatistics.PlanetOres;

import com.gtolib.GTOCore;
import com.gtolib.utils.RegistriesUtils;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.data.GTRecipes;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import org.jetbrains.annotations.NotNull;

import static com.arsmeteorites.arsmeteorites.common.recipe.builder.MeteoriteRegistryHelper.build;
import static com.arsmeteorites.arsmeteorites.common.recipe.builder.MeteoriteRegistryHelper.generateNormalizedId;

public final class MeteoriteRegistryHelper {

    public static void registerMeteoriteType(String inputItemId, double source, int model, Item consumeitem, String[] blockIds, int[] weights) {
        if (model == 3 || model == 4) {
            GTOCore.LOGGER.error("无法注册陨石类型: 输入物品 {}, 陨石模型 {} 需要层信息", inputItemId, model);
            return;
        }
        int[] layer = { 0 };
        registerMeteoriteType(inputItemId, source, model, consumeitem, blockIds, weights, layer);
    }

    public static void registerMeteoriteType(String inputItemId, double source, int model, Item consumeitem, String[] blockIds, int[] weights, int[] layer) {
        Item input = RegistriesUtils.getItem(inputItemId);
        if (input == Items.AIR) {
            GTOCore.LOGGER.error("无法注册陨石类型 {}: 物品不存在", inputItemId);
            return;
        }

        Block[] blocks = new Block[blockIds.length];
        for (int i = 0; i < blockIds.length; i++) {
            blocks[i] = RegistriesUtils.getBlock(blockIds[i]);
            if (blocks[i] == Blocks.AIR) {
                GTOCore.LOGGER.error("无法注册陨石类型 {}: 方块 {} 不存在", inputItemId, blockIds[i]);
                return;
            }
        }

        if (weights.length != blockIds.length) {
            GTOCore.LOGGER.error("无法注册陨石类型 {}: 权重数组长度不匹配", inputItemId);
            return;
        }

        registerMeteoriteType(input, source, model, consumeitem, blocks, weights, layer);
    }

    public static void registerMeteoriteType(Item input, double source, int model, Item catalysts, Block[] meteorites, int[] weights) {
        if (model == 3 || model == 4) {
            GTOCore.LOGGER.error("无法注册陨石类型 {}: 陨石模型 {} 需要层信息", input, model);
            return;
        }
        int[] layer = { 0 };
        registerMeteoriteType(input, source, model, catalysts, meteorites, weights, layer);
    }

    public static void registerPlanet(PlanetOres selection, TagPrefix prefix, Item input, Item rareInput,
                                      int source, int rareSource, Item catalyst, Block[] stones, int[] stoneWeights) {
        if (selection == null) return;
        Block[] ores = new Block[selection.materials().length];
        int[] weights = new int[ores.length];
        int count = 0;
        int rareCount = 0;
        for (int i = 0; i < ores.length; i++) {
            var material = selection.materials()[i];
            Block block = ChemicalHelper.getBlock(prefix, material);
            if (block == null || block == Blocks.AIR) continue;
            ores[count] = block;
            weights[count++] = selection.weights()[i];
            if (i < selection.rareCount()) rareCount++;
        }
        registerLayered(input, source, catalyst, stones, stoneWeights, ores, weights, count);
        registerLayered(rareInput, rareSource, catalyst, stones, stoneWeights, ores, weights, rareCount);
    }

    private static void registerLayered(Item input, int source, Item catalyst, Block[] stones, int[] stoneWeights,
                                        Block[] ores, int[] oreWeights, int count) {
        if (count == 0) return;
        int inner = stones.length + count;
        Block[] blocks = new Block[inner + stones.length];
        int[] weights = new int[blocks.length];
        System.arraycopy(stones, 0, blocks, 0, stones.length);
        System.arraycopy(stoneWeights, 0, weights, 0, stones.length);
        System.arraycopy(ores, 0, blocks, stones.length, count);
        System.arraycopy(oreWeights, 0, weights, stones.length, count);
        System.arraycopy(stones, 0, blocks, inner, stones.length);
        System.arraycopy(stoneWeights, 0, weights, inner, stones.length);
        registerMeteoriteType(input, source, 3, catalyst, blocks, weights, new int[] { inner, stones.length, 60, 10 });
    }

    public static void registerMeteoriteType(@NotNull Item input, double source, int model, Item consumeitem, Block[] meteorites, int[] weights, int[] layer) {
        var recipe = build(generateNormalizedId(input), input, source, model, consumeitem, meteorites, weights, layer);
        GTRecipes.RECIPE_MAP.put(recipe.getId(), recipe);
    }
}

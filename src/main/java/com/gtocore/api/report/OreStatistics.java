package com.gtocore.api.report;

import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.worldgen.bedrockore.WeightedMaterial;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.resources.ResourceLocation;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;

import java.util.Arrays;
import java.util.Comparator;

import javax.annotation.Nullable;

/** 在矿脉注册完成后统计各维度的联合权重，供陨星、凝矿兰配方和矿石报告共用。 */
public final class OreStatistics {

    private OreStatistics() {}

    static final class OreData {

        final Material material;
        final float density;
        double totalOreWeight;
        int veinWeightSum;
        int combinedWeight;

        OreData(Material material, float density) {
            this.material = material;
            this.density = density;
        }
    }

    public static Object2ObjectOpenHashMap<ResourceLocation, PlanetOres> collect() {
        var result = new Object2ObjectOpenHashMap<ResourceLocation, PlanetOres>();
        collectByDimension(null).forEach((id, ores) -> result.put(id, planetOres(ores)));
        return result;
    }

    static Object2ObjectOpenHashMap<ResourceLocation, Reference2ReferenceOpenHashMap<Material, OreData>> collectByDimension(
                                                                                                                            @Nullable Object2IntOpenHashMap<ResourceLocation> veinTotals) {
        var dimensions = new Object2ObjectOpenHashMap<ResourceLocation, Reference2ReferenceOpenHashMap<Material, OreData>>();
        var weights = new Reference2IntOpenHashMap<Material>();
        GTRegistries.BEDROCK_ORE_DEFINITIONS.forEachKeyValue((id, vein) -> {
            weights.clear();
            int total = 0;
            // 沿用报告对同一矿脉重复材料的处理：分母累加所有条目，分子取最后一次的权重。
            for (WeightedMaterial entry : vein.materials()) {
                total += entry.weight();
                weights.put(entry.material(), entry.weight());
            }
            if (total <= 0) return;

            var definition = GTRegistries.ORE_VEINS.get(id);
            float density = definition == null ? 1.0f : definition.density();
            for (var key : vein.dimensionFilter()) {
                var ores = dimensions.computeIfAbsent(key.location(), ignored -> new Reference2ReferenceOpenHashMap<>());
                if (veinTotals != null) veinTotals.addTo(key.location(), vein.weight());
                for (WeightedMaterial entry : vein.materials()) {
                    Material material = entry.material();
                    double percent = (double) weights.getInt(material) / total * 100.0;
                    int combined = (int) (percent * vein.weight() * density);
                    var data = ores.get(material);
                    if (data == null) {
                        data = new OreData(material, density);
                        ores.put(material, data);
                    }
                    data.totalOreWeight += percent;
                    data.veinWeightSum += vein.weight();
                    data.combinedWeight += combined;
                }
            }
        });
        return dimensions;
    }

    public record PlanetOres(Material[] materials, int[] weights, int rareCount) {}

    static PlanetOres planetOres(Reference2ReferenceOpenHashMap<Material, OreData> ores) {
        // 按材料 ID 打破平局，保证两端配方次序一致。配方只接受正权重。
        OreData[] sorted = ores.values().toArray(new OreData[0]);
        Arrays.sort(sorted, Comparator.comparingInt((OreData ore) -> ore.combinedWeight)
                .thenComparing(ore -> ore.material.getResourceLocation()));
        int start = 0;
        while (start < sorted.length && sorted[start].combinedWeight <= 0) start++;
        int size = sorted.length - start;
        Material[] materials = new Material[size];
        int[] weights = new int[size];
        for (int i = 0; i < size; i++) {
            OreData data = sorted[start + i];
            materials[i] = data.material;
            weights[i] = data.combinedWeight;
        }
        // 取排序后下标 size / 2 的权重，严格排除与中位数同权的矿石。
        int rareCount = 0;
        while (rareCount < size && weights[rareCount] < weights[size / 2]) rareCount++;
        return new PlanetOres(materials, weights, rareCount);
    }
}

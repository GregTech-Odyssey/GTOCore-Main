package com.gtocore.api.research.scanning;

import com.gtocore.api.data.material.GTOMaterialFlags;
import com.gtocore.api.research.ResearchPoints;
import com.gtocore.api.research.ResearchRequirements;
import com.gtocore.api.research.ResearchTag;
import com.gtocore.api.research.TeamResearchContext;
import com.gtocore.api.research.TeamResearchSavedData;
import com.gtocore.api.research.techtree.TechNode;
import com.gtocore.api.research.techtree.TechTreeSavedData;
import com.gtocore.client.Message;
import com.gtocore.common.data.GTORecipeTypes;
import com.gtocore.config.GTORules;

import com.gtolib.GTOCore;
import com.gtolib.api.machine.MultiblockDefinition;
import com.gtolib.api.recipe.RecipeType;
import com.gtolib.api.scope.GTOScopes;
import com.gtolib.utils.AEChemicalHelper;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.item.MetaMachineItem;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.server.ServerLifecycleHooks;

import appeng.api.identity.IdentityKeyObjectMap;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.hooks.IUnique;

import com.suried.gtoutils.schedule.ScopeKey;
import it.unimi.dsi.fastutil.objects.*;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class DataScanningManager {

    private static final Reference2ObjectOpenCustomHashMap<AEKey, ResearchPoints> dataScanningMap = new Reference2ObjectOpenCustomHashMap<>(ResearchRequirements.AE_KEY_STRATEGY);
    private static final Reference2ObjectOpenHashMap<Material, ResearchPoints> materialDataScanningMap = new Reference2ObjectOpenHashMap<>();
    private static final Reference2ObjectOpenHashMap<Material, AEKey> eurekaMaterialExamples = new Reference2ObjectOpenHashMap<>();
    private static final IdentityKeyObjectMap<ResearchTag, ObjectOpenCustomHashSet<AEKey>> dataScanningSources = new IdentityKeyObjectMap<>();
    private static ObjectArrayList<DataScanningEntry> dataScanningEntries = new ObjectArrayList<>();

    private static Reference2ObjectOpenCustomHashMap<AEKey, ResearchPoints> regMap = new Reference2ObjectOpenCustomHashMap<>(ResearchRequirements.AE_KEY_STRATEGY);
    private static Reference2ObjectOpenHashMap<Material, ResearchPoints> materialRegMap = new Reference2ObjectOpenHashMap<>();

    private static boolean frozen = false;

    public static synchronized void registerDataScanning(AEKey key, ResearchPoints points) {
        if (frozen) {
            throw new IllegalStateException("Data scanning registration is frozen");
        }
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(points, "points");

        var material = getScanningMaterial(key);
        if (material != null) {
            registerDataScanning(material, points);
            return;
        }

        var previous = regMap.put(key, points);
        if (previous != null) {
            throw new IllegalStateException("Data scanning for key " + key + " is already registered with points: " + previous);
        }
    }

    public static synchronized void registerDataScanning(Material material, ResearchPoints points) {
        if (frozen) {
            throw new IllegalStateException("Data scanning registration is frozen");
        }
        Objects.requireNonNull(material, "material");
        Objects.requireNonNull(points, "points");
        if (material == null) {
            throw new IllegalArgumentException("Cannot register data scanning for the null material");
        }

        var previous = materialRegMap.putIfAbsent(material, points);
        if (previous != null) {
            throw new IllegalStateException("Data scanning for material " + material + " is already registered with points: " + previous);
        }
    }

    public static List<DataScanningEntry> getDataScanningEntries() {
        return dataScanningEntries;
    }

    public static Set<AEKey> getDataScanningSources(ResearchTag tag) {
        var sources = dataScanningSources.get(tag);
        return sources == null ? Collections.emptySet() : sources;
    }

    @Nullable
    public static Material getScanningMaterial(AEKey key) {
        var material = AEChemicalHelper.getMaterial(key);
        return material == null && key instanceof AEFluidKey fluid ? ResearchRequirements.getEurekaFluidMaterial(fluid.getFluid()) : material;
    }

    @Nullable
    public static AEKey getEurekaMaterialExample(Material material) {
        return eurekaMaterialExamples.get(material);
    }

    public static boolean isUnscannable(AEKey key, UUID team) {
        var teamUnscanned = Unscannable.of(team);
        if (teamUnscanned != null && teamUnscanned.contains(key)) {
            return true;
        }
        long occupy = DataScanningManager.scanData(key, team, true).countBytes();
        if (occupy <= 0 && !hasPendingEureka(key, team)) {
            if (teamUnscanned != null) teamUnscanned.add(key);
            return true;
        }
        return false;
    }

    public static final class Unscannable {

        private static final ScopeKey<Object2ObjectOpenHashMap<UUID, Set<AEKey>>> KEY = ScopeKey.of("research_unscannable");

        private Unscannable() {}

        public static void install() {
            GTOScopes.SERVER.install("research_unscannable", (scope, server) -> scope.provide(KEY, new Object2ObjectOpenHashMap<>()));
        }

        @Nullable
        private static Set<AEKey> of(UUID team) {
            var server = ServerLifecycleHooks.getCurrentServer();
            if (server == null || !server.isSameThread()) return null;
            var teams = GTOScopes.SERVER.lookup(server, KEY);
            return teams == null ? null : teams.computeIfAbsent(team, ignored -> new ReferenceOpenHashSet<>());
        }
    }

    public static ResearchPoints scanData(AEKey key, UUID team, boolean simulate) {
        var teamContext = TeamResearchSavedData.getOrCreateContext(team);
        var mat = getScanningMaterial(key);
        boolean hasScanned = teamContext.scannedItems().contains(key) || (mat != null && teamContext.scannedMaterials().contains(mat));
        var penalty = hasScanned ? getRepeatedScanPenalty() : 1f;
        if (!simulate) {
            completeScan(key, mat, teamContext, team);
        }
        return scanDataRaw(key, mat, penalty);
    }

    public static ResearchPoints scanData(AEKey key, UUID team, long times, boolean simulate) {
        var teamContext = TeamResearchSavedData.getOrCreateContext(team);
        var mat = getScanningMaterial(key);
        boolean hasScanned = teamContext.scannedItems().contains(key) || (mat != null && teamContext.scannedMaterials().contains(mat));
        var penalty = hasScanned ? getRepeatedScanPenalty() : 1f;
        var effectiveTimes = hasScanned ? times * penalty : 1f + (times - 1) * penalty;
        if (!simulate) {
            completeScan(key, mat, teamContext, team);
        }
        return scanDataRaw(key, mat, effectiveTimes);
    }

    private static void completeScan(AEKey key, @Nullable Material material, TeamResearchContext context, UUID team) {
        boolean newKey = context.addScannedItem(key);
        boolean newMaterial = material != null && context.addScannedMaterial(material);
        finishEurekas(ResearchRequirements.getKeyEurekaRequirements(key), team, newKey);
        if (material != null) finishEurekas(ResearchRequirements.getMaterialEurekaRequirements(material), team, newMaterial);
    }

    private static void finishEurekas(ReferenceSet<TechNode> nodes, UUID team, boolean firstScan) {
        for (var node : nodes) {
            TechTreeSavedData.unlock(team, node);
            if (firstScan) Message.sendResearchToast(team, node, false);
        }
    }

    public static ResearchPoints scanDataRaw(AEKey key, float penalty) {
        return scanDataRaw(key, getScanningMaterial(key), penalty);
    }

    private static ResearchPoints scanDataRaw(AEKey key, Material material, float penalty) {
        var override = material == null ? dataScanningMap.get(key) : materialDataScanningMap.get(material);
        if (override != null) {
            return override.copyWithWeight(penalty);
        }
        return new ResearchPoints();
    }

    public static float getRepeatedScanPenalty() {
        return GTORules.SCAN_PENALTY.get();
    }

    public static ResearchPoints scanData(ItemLike item, UUID team, boolean simulate) {
        return scanData(AEItemKey.of(item), team, simulate);
    }

    public static ResearchPoints scanData(Fluid fluid, UUID team, boolean simulate) {
        return scanData(AEFluidKey.of(fluid), team, simulate);
    }

    public static synchronized void registerDataScanning(ItemLike item, ResearchPoints points) {
        registerDataScanning(AEItemKey.of(item), points);
    }

    public static synchronized void registerDataScanning(Fluid fluid, ResearchPoints points) {
        registerDataScanning(AEFluidKey.of(fluid), points);
    }

    public static boolean hasScanned(AEKey entry, UUID ownerId) {
        var context = TeamResearchSavedData.getOrCreateContext(ownerId);
        return context.scannedItems().contains(entry) ||
                (ResearchRequirements.getKeyEurekaRequirements(entry).isEmpty() && context.scannedMaterials().contains(getScanningMaterial(entry)));
    }

    public static boolean hasPendingKeyEureka(AEKey key, TeamResearchContext context) {
        return !ResearchRequirements.getKeyEurekaRequirements(key).isEmpty() && !context.scannedItems().contains(key);
    }

    public static boolean hasPendingEureka(AEKey key, UUID team) {
        var context = TeamResearchSavedData.getOrCreateContext(team);
        if (hasPendingKeyEureka(key, context)) return true;
        var material = getScanningMaterial(key);
        return !ResearchRequirements.getMaterialEurekaRequirements(material).isEmpty() && !context.scannedMaterials().contains(material);
    }

    public static boolean isEurekaTarget(AEKey key) {
        return !ResearchRequirements.getKeyEurekaRequirements(key).isEmpty() ||
                !ResearchRequirements.getMaterialEurekaRequirements(getScanningMaterial(key)).isEmpty();
    }

    public static boolean canScanUnscanned(AEKey key) {
        var material = getScanningMaterial(key);
        if (!ResearchRequirements.getKeyEurekaRequirements(key).isEmpty() || !ResearchRequirements.getMaterialEurekaRequirements(material).isEmpty()) return true;
        var points = material == null ? dataScanningMap.get(key) : materialDataScanningMap.get(material);
        if (points == null) return false;
        long bytes = 0;
        for (var entry : points) {
            if (entry.getLongValue() > 0) bytes += entry.getKey().getBytePerPoint() * entry.getLongValue();
        }
        return bytes > 0;
    }

    public record DataScanningEntry(AEKey key, ResearchPoints points) {}

    public static void freeze() {
        frozen = true;
        var prof = System.nanoTime();
        dataScanningMap.putAll(regMap);
        materialDataScanningMap.putAll(materialRegMap);
        dataScanningEntries = new ObjectArrayList<>(dataScanningMap.size() + BuiltInRegistries.ITEM.size() + BuiltInRegistries.FLUID.size());
        for (var it = dataScanningMap.reference2ObjectEntrySet().fastIterator(); it.hasNext();) {
            var entry = it.next();
            dataScanningEntries.add(new DataScanningEntry(entry.getKey(), entry.getValue()));
        }
        var generatedMaterialPoints = new Reference2ObjectOpenHashMap<Material, ResearchPoints>();
        BuiltInRegistries.ITEM.forEach(key -> {
            var aeKey = AEItemKey.of(key);
            if (aeKey == null) return;
            var material = getScanningMaterial(aeKey);
            if (material != null) {
                if (!ResearchRequirements.getMaterialEurekaRequirements(material).isEmpty()) eurekaMaterialExamples.putIfAbsent(material, aeKey);
                var points = materialDataScanningMap.get(material);
                if (points == null) {
                    points = mergeGeneratedMaterialPoints(generatedMaterialPoints, material, scanDataRaw(key));
                }
                dataScanningEntries.add(new DataScanningEntry(aeKey, points));
            } else if (!dataScanningMap.containsKey(aeKey)) {
                var points = scanDataRaw(key);
                if (!points.isEmpty()) {
                    dataScanningMap.put(aeKey, points);
                    dataScanningEntries.add(new DataScanningEntry(aeKey, points));
                }
            }
        });
        BuiltInRegistries.FLUID.forEach(key -> {
            var aeKey = AEFluidKey.of(key);
            if (aeKey == null) return;
            var material = getScanningMaterial(aeKey);
            if (material != null) {
                if (!ResearchRequirements.getMaterialEurekaRequirements(material).isEmpty()) eurekaMaterialExamples.putIfAbsent(material, aeKey);
                var points = materialDataScanningMap.get(material);
                if (points == null) {
                    points = mergeGeneratedMaterialPoints(generatedMaterialPoints, material, scanDataRaw(material));
                }
                dataScanningEntries.add(new DataScanningEntry(aeKey, points));
            } else if (!dataScanningMap.containsKey(aeKey)) {
                var points = scanDataRaw(ChemicalHelper.getMaterial(key));
                if (!points.isEmpty()) {
                    dataScanningMap.put(aeKey, points);
                    dataScanningEntries.add(new DataScanningEntry(aeKey, points));
                }
            }
        });
        materialDataScanningMap.putAll(generatedMaterialPoints);
        // dataScanningEntries.sort(Comparator.comparing((DataScanningEntry entry) ->
        // entry.key().getType().getId().toString())
        // .thenComparing(entry -> entry.key().getId().toString()));
        rebuildDataScanningSources();
        regMap = null;
        materialRegMap = null;
        GTOCore.LOGGER.info("Data scanning freeze took {}ms", (System.nanoTime() - prof) / 1_000_000);
    }

    private static ResearchPoints mergeGeneratedMaterialPoints(Reference2ObjectOpenHashMap<Material, ResearchPoints> generatedMaterialPoints,
                                                               Material material, ResearchPoints points) {
        var materialPoints = generatedMaterialPoints.get(material);
        if (materialPoints == null) {
            generatedMaterialPoints.put(material, points);
            return points;
        }
        // Alternate forms are equivalent targets; retain each domain's best yield without summing forms.
        mergeMaximumPoints(materialPoints, points);
        return materialPoints;
    }

    private static void mergeMaximumPoints(ResearchPoints target, ResearchPoints source) {
        for (var it = source.reference2LongEntrySet().fastIterator(); it.hasNext();) {
            var entry = it.next();
            if (entry.getLongValue() > target.getLong(entry.getKey())) {
                target.put(entry.getKey(), entry.getLongValue());
            }
        }
    }

    private static void rebuildDataScanningSources() {
        dataScanningSources.clear();
        for (DataScanningEntry entry : dataScanningEntries) {
            addDataScanningSource(entry.key(), entry.points());
        }
    }

    private static void addDataScanningSource(AEKey key, ResearchPoints points) {
        for (var pointIt = points.reference2LongEntrySet().fastIterator(); pointIt.hasNext();) {
            var pointEntry = pointIt.next();
            if (pointEntry.getLongValue() > 0L) {
                dataScanningSources.computeIfAbsent(pointEntry.getKey(), ignored -> new ObjectOpenCustomHashSet<>(ResearchRequirements.AE_KEY_STRATEGY)).add(key);
            }
        }
    }

    private static ResearchPoints scanDataRaw(Item key) {
        var entry = ChemicalHelper.getMaterialEntry(key);
        var mat = entry == null ? null : entry.material();
        boolean isMaterial = mat != null;
        var points = new ResearchPoints();
        if (isMaterial) {
            points.addTo(ResearchTag.MATERIAL, 32);
            if (mat.hasFlags(MaterialFlags.MAGICAL)) {
                points.addTo(ResearchTag.ALFHEIMY, 8);
            }
            if (mat.hasFlags(GTOMaterialFlags.GENERATE_CATALYST)) {
                points.addTo(ResearchTag.CATALYSIS, 3);
            }
        }
        if (key instanceof MetaMachineItem mmi && mmi.getDefinition() instanceof MultiblockDefinition d) {
            points.addTo(ResearchTag.MECHANICS, 1);
            if (d.isCanWorkInSpaceIndependently()) {
                points.addTo(ResearchTag.INTERSTELLAR_ENGINEERING, 3);
            }
        }
        for (var rt : new RecipeType[] { GTORecipeTypes.ASSEMBLER_RECIPES, GTORecipeTypes.ASSEMBLY_LINE_RECIPES, GTORecipeTypes.CIRCUIT_ASSEMBLER_RECIPES, GTORecipeTypes.ASSEMBLER_MODULE_RECIPES }) {
            if (rt.itemsCanBeProduced.contains(((IUnique) key).ae2$getUid())) {
                points.addTo(ResearchTag.ASSEMBLY, 4);
                break;
            }
        }
        return points;
    }

    private static ResearchPoints scanDataRaw(@Nullable Material mat) {
        boolean isMaterial = mat != null;
        var points = new ResearchPoints();
        if (isMaterial) {
            points.addTo(ResearchTag.MATERIAL, (long) (32 * (float) 1.0));
            if (mat.hasFlags(MaterialFlags.MAGICAL)) {
                points.addTo(ResearchTag.ALFHEIMY, (long) (8 * (float) 1.0));
            }
        }
        return points;
    }
}

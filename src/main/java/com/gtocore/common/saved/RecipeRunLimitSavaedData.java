package com.gtocore.common.saved;

import com.gtolib.utils.RLUtils;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedData;

import com.gto.fastcollection.fastutil.O2IOpenCacheHashMap;
import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class RecipeRunLimitSavaedData extends SavedData {

    public static RecipeRunLimitSavaedData INSTANCE = new RecipeRunLimitSavaedData();
    private final O2OOpenCacheHashMap<UUID, O2IOpenCacheHashMap<ResourceLocation>> recipeRunLimit = new O2OOpenCacheHashMap<>();

    public static void increment(UUID uuid, ResourceLocation recipe) {
        INSTANCE.recipeRunLimit.computeIfAbsent(uuid, k -> new O2IOpenCacheHashMap<>()).addTo(recipe, 1);
        INSTANCE.setDirty();
    }

    public static int get(UUID uuid, ResourceLocation recipe) {
        var map = INSTANCE.recipeRunLimit.get(uuid);
        if (map == null) return 0;
        return map.getOrDefault(recipe, 0);
    }

    public RecipeRunLimitSavaedData(CompoundTag compoundTag) {
        ListTag uuid = compoundTag.getList("l", 10);
        for (int i = 0; i < uuid.size(); i++) {
            CompoundTag uuidTag = uuid.getCompound(i);
            UUID uuid1 = uuidTag.getUUID("u");
            ListTag list = uuidTag.getList("r", 10);
            var map = new O2IOpenCacheHashMap<ResourceLocation>(list.size());
            for (int j = 0; j < list.size(); j++) {
                CompoundTag id = list.getCompound(j);
                map.put(RLUtils.parse(id.getString("i")), id.getInt("c"));
            }
            recipeRunLimit.put(uuid1, map);
        }
    }

    @Override
    @NotNull
    public CompoundTag save(@NotNull CompoundTag compoundTag) {
        ListTag uuid = new ListTag();
        for (var owners = recipeRunLimit.object2ObjectEntrySet().fastIterator(); owners.hasNext();) {
            var uuidEntry = owners.next();
            ListTag list = new ListTag();
            for (var it = uuidEntry.getValue().object2IntEntrySet().fastIterator(); it.hasNext();) {
                var recipeEntry = it.next();
                CompoundTag id = new CompoundTag();
                id.putString("i", recipeEntry.getKey().toString());
                id.putInt("c", recipeEntry.getIntValue());
                list.add(id);
            }
            CompoundTag uuidTag = new CompoundTag();
            uuidTag.putUUID("u", uuidEntry.getKey());
            uuidTag.put("r", list);
            uuid.add(uuidTag);
        }
        compoundTag.put("l", uuid);
        return compoundTag;
    }

    public RecipeRunLimitSavaedData() {}
}

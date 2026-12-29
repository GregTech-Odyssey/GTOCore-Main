package com.gtocore.eio_travel.logic;

import com.gtocore.eio_travel.api.ITravelTarget;
import com.gtocore.eio_travel.api.TravelRegistry;
import com.gtocore.eio_travel.network.TravelNetworks;

import com.gtolib.GTOCore;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import com.suried.gtoutils.spatial.BlockIndex;
import com.suried.gtoutils.spatial.BlockRange;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

public class TravelSavedData extends SavedData {

    private static final TravelSavedData CLIENT_INSTANCE = new TravelSavedData();
    private static WeakReference<Level> syncedClientLevel = new WeakReference<>(null);
    public static final String TARGETS = "targets";
    private final Map<BlockPos, ITravelTarget> travelTargets = new HashMap<>();
    private BlockIndex<ITravelTarget> targetIndex = new BlockIndex<>();
    private long revision;

    public TravelSavedData() {}

    public TravelSavedData(CompoundTag nbt) {
        this.loadNBT(nbt);
    }

    public static TravelSavedData getTravelData(Level level) {
        if (level instanceof ServerLevel serverLevel) {
            return serverLevel.getDataStorage().computeIfAbsent(TravelSavedData::new, TravelSavedData::new, "enderio_traveldata");
        } else {
            return CLIENT_INSTANCE;
        }
    }

    public static void syncClient(@Nullable Level level, CompoundTag nbt) {
        CLIENT_INSTANCE.clearTargets();
        CLIENT_INSTANCE.loadNBT(nbt);
        syncedClientLevel = new WeakReference<>(level);
    }

    public static void clearClientInstance() {
        CLIENT_INSTANCE.clearTargets();
        syncedClientLevel = new WeakReference<>(null);
    }

    private void clearTargets() {
        travelTargets.clear();
        // GTOUtils 26.12.2 的 BlockIndex.clear() 仍保留上次范围查询命中的区域。
        targetIndex = new BlockIndex<>();
    }

    @Nullable
    public static TravelSavedData getSyncedClientData(Level level) {
        return syncedClientLevel.get() == level ? CLIENT_INSTANCE : null;
    }

    public long revision() {
        return revision;
    }

    public Collection<ITravelTarget> targets() {
        return travelTargets.values();
    }

    private void loadNBT(CompoundTag nbt) {
        ListTag targets = nbt.getList(TARGETS, Tag.TAG_COMPOUND);
        targets.stream().map(anchorData -> (CompoundTag) anchorData)
                .map(TravelRegistry::deserialize)
                .flatMap(Optional::stream)
                .forEach(this::putTarget);
        revision++;
    }

    public Optional<ITravelTarget> getTravelTarget(BlockPos pos) {
        return Optional.ofNullable(travelTargets.get(pos));
    }

    public Stream<ITravelTarget> getTravelTargetsInItemRange(BlockPos center) {
        return getTravelTargetsWithin(center, BlockRange.sphere(TravelHandler.maxTargetRange())).stream()
                .filter(target -> center.distSqr(target.getPos()) < (long) target.getItem2BlockRange() * target.getItem2BlockRange());
    }

    public List<ITravelTarget> getTravelTargetsWithin(BlockPos center, BlockRange range) {
        if (targetIndex.isEmpty()) return Collections.emptyList();
        List<ITravelTarget> found = new ArrayList<>();
        targetIndex.query(center, range, null, found);
        return found;
    }

    private void putTarget(ITravelTarget target) {
        travelTargets.put(target.getPos(), target);
        targetIndex.put(target.getPos(), target);
    }

    public void addTravelTarget(Level level, ITravelTarget target) {
        if (level instanceof ServerLevel serverLevel) {
            TravelNetworks.onServerTravelAdded(serverLevel, target);
        }
        if (TravelRegistry.isRegistered(target)) {
            putTarget(target);
            revision++;
        } else {
            GTOCore.LOGGER.warn("Tried to add a not registered TravelTarget to the TravelSavedData with name {}", target);
        }
    }

    public void removeTravelTargetAt(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            TravelNetworks.onServerTravelRemoved(serverLevel, pos);
        }
        if (travelTargets.remove(pos) != null) {
            targetIndex.remove(pos);
            revision++;
        }
    }

    @Override
    public @NotNull CompoundTag save(CompoundTag nbt) {
        ListTag tag = new ListTag();
        tag.addAll(travelTargets.values().stream().map(TravelRegistry::serialize).toList());
        nbt.put(TARGETS, tag);
        return nbt;
    }

    @Override
    public boolean isDirty() {
        return true;
    }
}

package com.gtocore.api.research;

import com.gtolib.api.misc.FastSavedData;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import com.gto.datasynclib.datastream.codec.StreamCodec;
import com.gto.datasynclib.util.ByteBufCodecExtends;
import com.gto.datasynclib.util.VersionedFriendlyByteBuf;
import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import com.hepdd.gtmthings.utils.TeamUtil;
import io.netty.handler.codec.DecoderException;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 每支 FTB 队伍自动绑定的科研数据中心坐标表，供科技树右侧研究队列读取。
 */
public final class TeamDataCenterSavedData extends FastSavedData {

    public static final String DATA_NAME = "team_data_centers";
    public static final int VERSION = 1;
    public static TeamDataCenterSavedData INSTANCE = new TeamDataCenterSavedData();

    private static final AtomicInteger MOD_COUNT = new AtomicInteger();

    public static final StreamCodec<FriendlyByteBuf, DataCenterPos> POS_CODEC = new StreamCodec<>() {

        @Override
        public void encode(FriendlyByteBuf buf, DataCenterPos value) {
            ByteBufCodecExtends.RESOURCE_LOCATION_CODEC.encode(buf, value.dimension().location());
            ByteBufCodecExtends.BLOCK_POS_CODEC.encode(buf, value.pos());
        }

        @Override
        public DataCenterPos decode(FriendlyByteBuf buf) {
            var dim = ResourceKey.create(Registries.DIMENSION, ByteBufCodecExtends.RESOURCE_LOCATION_CODEC.decode(buf));
            var pos = ByteBufCodecExtends.BLOCK_POS_CODEC.decode(buf);
            return new DataCenterPos(dim, pos);
        }
    };

    private final O2OOpenCacheHashMap<UUID, List<DataCenterPos>> teamDataCenters = new O2OOpenCacheHashMap<>();

    public record DataCenterPos(ResourceKey<Level> dimension, BlockPos pos) {}

    public static int getModCount() {
        return MOD_COUNT.get();
    }

    public static List<DataCenterPos> getTeamDataCenters(UUID playerOrTeamId) {
        UUID teamId = TeamUtil.getTeamUUID(playerOrTeamId);
        var list = INSTANCE.teamDataCenters.get(teamId);
        return list == null || list.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(list);
    }

    public static void register(UUID playerOrTeamId, ResourceKey<Level> dimension, BlockPos pos) {
        UUID teamId = TeamUtil.getTeamUUID(playerOrTeamId);
        var entry = new DataCenterPos(dimension, pos.immutable());
        boolean changed = false;
        var it = Object2ObjectMaps.fastIterator(INSTANCE.teamDataCenters);
        while (it.hasNext()) {
            var mapEntry = it.next();
            if (!mapEntry.getKey().equals(teamId) && mapEntry.getValue().remove(entry)) {
                changed = true;
                if (mapEntry.getValue().isEmpty()) it.remove();
            }
        }
        var list = INSTANCE.teamDataCenters.computeIfAbsent(teamId, ignored -> new ArrayList<>());
        if (!list.contains(entry)) {
            list.add(entry);
            changed = true;
        }
        if (changed) markChanged();
    }

    public static void registerIfAbsent(UUID playerOrTeamId, ResourceKey<Level> dimension, BlockPos pos) {
        var entry = new DataCenterPos(dimension, pos.immutable());
        for (var list : INSTANCE.teamDataCenters.values()) {
            if (list.contains(entry)) return;
        }
        register(playerOrTeamId, dimension, pos);
    }

    public static boolean unregister(ResourceKey<Level> dimension, BlockPos pos) {
        var entry = new DataCenterPos(dimension, pos.immutable());
        boolean removed = false;
        var it = Object2ObjectMaps.fastIterator(INSTANCE.teamDataCenters);
        while (it.hasNext()) {
            var list = it.next().getValue();
            if (list.remove(entry)) {
                removed = true;
                if (list.isEmpty()) it.remove();
            }
        }
        if (removed) markChanged();
        return removed;
    }

    public static boolean unregister(UUID playerOrTeamId, DataCenterPos entry) {
        UUID teamId = TeamUtil.getTeamUUID(playerOrTeamId);
        var list = INSTANCE.teamDataCenters.get(teamId);
        if (list == null || !list.remove(entry)) return false;
        if (list.isEmpty()) INSTANCE.teamDataCenters.remove(teamId);
        markChanged();
        return true;
    }

    public static void reset() {
        INSTANCE = new TeamDataCenterSavedData();
        MOD_COUNT.incrementAndGet();
    }

    private static void markChanged() {
        INSTANCE.setDirty(true);
        MOD_COUNT.incrementAndGet();
    }

    @Override
    public int version() {
        return VERSION;
    }

    @Override
    public void save(FriendlyByteBuf buf) {
        buf.writeVarInt(teamDataCenters.size());
        for (var entry : Object2ObjectMaps.fastIterable(teamDataCenters)) {
            buf.writeUUID(entry.getKey());
            var list = entry.getValue();
            buf.writeVarInt(list.size());
            for (var pos : list) POS_CODEC.encode(buf, pos);
        }
    }

    public static TeamDataCenterSavedData load(VersionedFriendlyByteBuf stream) {
        int fileVersion = stream.version();
        if (fileVersion != VERSION) {
            throw new DecoderException("team_data_centers declares version " + fileVersion + ", this build reads " + VERSION);
        }
        var data = new TeamDataCenterSavedData();
        int teamCount = stream.readVarInt();
        for (int i = 0; i < teamCount; i++) {
            UUID teamId = stream.readUUID();
            int count = stream.readVarInt();
            var list = new ArrayList<DataCenterPos>(count);
            for (int j = 0; j < count; j++) {
                var pos = POS_CODEC.decode(stream);
                if (!list.contains(pos)) list.add(pos);
            }
            if (!list.isEmpty()) data.teamDataCenters.put(teamId, list);
        }
        if (stream.isReadable()) {
            throw new DecoderException("team_data_centers has trailing bytes");
        }
        MOD_COUNT.incrementAndGet();
        return data;
    }
}

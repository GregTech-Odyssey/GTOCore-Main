package com.gtocore.api.research;

import com.gtolib.GTOCore;
import com.gtolib.api.misc.FastSavedData;
import com.gtolib.api.network.NetworkPack;
import com.gtolib.utils.FileUtils;

import com.gregtechceu.gtceu.GTCEu;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.DimensionDataStorage;

import com.gto.datasynclib.util.VersionedFriendlyByteBuf;
import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import io.netty.handler.codec.DecoderException;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import org.jetbrains.annotations.ApiStatus;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.UUID;

import static com.hepdd.gtmthings.utils.TeamUtil.getTeamUUID;

public class TeamResearchSavedData extends FastSavedData {

    public static final String DATA_NAME = "team_research_data";
    public static final int DATA_VERSION = 4;
    public static final int VERSION = 1;
    public static TeamResearchSavedData INSTANCE = new TeamResearchSavedData();
    public static TeamResearchSavedData CLIENT_INSTANCE = new TeamResearchSavedData();

    private static boolean syncPending;

    private static final NetworkPack CLIENT_INSTANCE_SYNC = NetworkPack.registerS2C("teamResearchSavedDataSyncS2C",
            (objs, buf) -> INSTANCE.save(buf),
            (player, buf) -> CLIENT_INSTANCE = new TeamResearchSavedData().read(buf, false));

    private final O2OOpenCacheHashMap<UUID, TeamResearchContext> teamResearchContexts = new O2OOpenCacheHashMap<>();
    private boolean readOnly;

    public static void init() {}

    public static TeamResearchSavedData get() {
        return GTCEu.isClientThread() ? CLIENT_INSTANCE : INSTANCE;
    }

    public static TeamResearchSavedData get(DimensionDataStorage storage) {
        var cached = storage.cache.get(DATA_NAME);
        if (cached != null) return (TeamResearchSavedData) cached;
        var data = new TeamResearchSavedData();
        var file = storage.getDataFile(DATA_NAME);
        if (!Files.notExists(file.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            try {
                FileUtils.loadVersionedFromFile(file, data::load, data::loadLegacy);
            } catch (RuntimeException e) {
                // 记录没有长度前缀，损坏后只能使用此前完整读出的队伍。即使备份失败也不能写回。
                data.readOnly = true;
                GTOCore.LOGGER.error("无法完整读取 {}，已读取 {} 支队伍。本次运行的研究进度不会保存，请停服后检查并恢复原文件", file, data.teamResearchContexts.size(), e);
            }
        }
        storage.cache.put(DATA_NAME, data);
        return data;
    }

    @Override
    public boolean isDirty() {
        return !readOnly && super.isDirty();
    }

    @Override
    public int version() {
        return VERSION;
    }

    @Override
    public void save(FriendlyByteBuf buf) {
        buf.writeInt(teamResearchContexts.size());
        for (var entry : Object2ObjectMaps.fastIterable(teamResearchContexts)) {
            buf.writeUUID(entry.getKey());
            TeamResearchContext.writeContext(buf, entry.getValue());
        }
    }

    private TeamResearchSavedData load(VersionedFriendlyByteBuf stream) {
        if (stream.version() != VERSION) throw new DecoderException("Unsupported team research version " + stream.version());
        return read(stream, false);
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private TeamResearchSavedData loadLegacy(FriendlyByteBuf buf) {
        // 旧格式以大端 int 队伍数开头，不能把损坏的版本头 01 当成 16,777,216 支队伍继续读。
        if (buf.getByte(buf.readerIndex()) != 0) throw new DecoderException("Not a legacy team research file");
        return read(buf, true);
    }

    private TeamResearchSavedData read(FriendlyByteBuf buf, boolean legacy) {
        int teamCount = TeamResearchContext.checkedCount(buf.readInt());
        for (int i = 0; i < teamCount; i++) {
            var team = buf.readUUID();
            var context = legacy ? TeamResearchContext.readLegacyContext(buf) : TeamResearchContext.readContext(buf);
            if (teamResearchContexts.putIfAbsent(team, context) != null) throw new DecoderException("Duplicate research team " + team);
        }
        if (buf.isReadable()) throw new DecoderException("Trailing team research data");
        return this;
    }

    public static TeamResearchContext getOrCreateContext(Player player) {
        return getOrCreateContext(player.getUUID());
    }

    public static TeamResearchContext getOrCreateContext(UUID uuid) {
        return get().teamResearchContexts.computeIfAbsent(getTeamUUID(uuid), ignored -> new TeamResearchContext());
    }

    public static void sync(ServerPlayer player) {
        sendSnapshot(player);
    }

    public static void syncIfNeeded(MinecraftServer server) {
        if (!syncPending || server.getPlayerList().getPlayerCount() == 0) return;
        syncPending = false;
        sendSnapshot(server);
    }

    public static void clearClientInstance() {
        CLIENT_INSTANCE = new TeamResearchSavedData();
    }

    @Override
    public void setDirty(boolean dirty) {
        super.setDirty(dirty);
        if (dirty && this == INSTANCE) {
            syncPending = true;
        }
    }

    private static void sendSnapshot(Object recipient) {
        CLIENT_INSTANCE_SYNC.send(recipient);
    }
}

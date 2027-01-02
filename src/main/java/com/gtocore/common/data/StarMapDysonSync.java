package com.gtocore.common.data;

import com.gtocore.common.saved.DysonSphereSavaedData;
import com.gtocore.config.GTOConfig.DysonSphereMode;

import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.data.Galaxy;
import com.gtolib.api.network.NetworkPack;
import com.gtolib.api.scope.GTOScopes;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import com.gto.datasynclib.util.ByteBufCodecExtends;

import com.suried.gtoutils.level.LevelStore;
import com.suried.gtoutils.schedule.Cadence;

import java.util.UUID;

/** 星图显示本队建设量，天空显示本队展开量，逻辑昼夜由整个维度共享。 */
public final class StarMapDysonSync {

    public static final int COMPLETE = 100_000;
    private static final LevelStore<Progress> CLIENT = LevelStore.create(() -> null);
    private static final NetworkPack PROGRESS = NetworkPack.registerS2C("gtocoreStarMapDysonProgress", (player, buf) -> {
        var dimension = ByteBufCodecExtends.RESOURCE_LOCATION_CODEC.decode(buf);
        var level = player.level();
        if (!level.dimension().location().equals(dimension)) return;
        // 保留旧包的维度和逻辑遮光量。三者相同时，仍只发这两个字段。
        int logical = buf.readVarInt();
        int launched = logical;
        int visible = logical;
        if (buf.isReadable()) {
            launched = buf.readVarInt();
            visible = buf.readBoolean() ? launched : 0;
        }
        CLIENT.set(level, new Progress(launched, visible, logical));
        level.updateSkyBrightness();
    });

    private StarMapDysonSync() {}

    public static void install() {
        GTOScopes.PRESENCE.install("dyson_sky", (scope, player) -> {
            var level = player.serverLevel();
            var galaxy = GTODimensions.getGalaxy(level.dimension());
            if (galaxy == null) return;
            scope.select(() -> DysonSphereSavaedData.team(player.getUUID()), (stay, team) -> {
                var sync = new Sync(player, level, galaxy, team);
                sync.run();
                stay.repeat(Cadence.every(20), sync);
            });
        });
    }

    private record Progress(int launched, int visible, int logical) {}

    private static final class Sync implements Runnable {

        private final ServerPlayer player;
        private final Level level;
        private final Galaxy galaxy;
        private final UUID team;
        private Progress previous;

        private Sync(ServerPlayer player, Level level, Galaxy galaxy, UUID team) {
            this.player = player;
            this.level = level;
            this.galaxy = galaxy;
            this.team = team;
        }

        @Override
        public void run() {
            var sphere = DysonSphereSavaedData.find(team, galaxy);
            int launched = sphere == null ? 0 : Math.clamp(sphere.count(), 0, COMPLETE);
            int visible = sphere != null && sphere.deployed() > 0 && DysonSphereEffects.serverMode(level) != DysonSphereMode.OFF ? launched : 0;
            int logical = Math.clamp(DysonSphereEffects.logicalModules(level), 0, COMPLETE);
            if (previous != null && previous.launched == launched && previous.visible == visible && previous.logical == logical) return;
            PROGRESS.send(out -> {
                ByteBufCodecExtends.RESOURCE_LOCATION_CODEC.encode(out, level.dimension().location());
                out.writeVarInt(logical);
                if (launched != logical || visible != logical) {
                    out.writeVarInt(launched);
                    out.writeBoolean(visible > 0);
                }
            }, player);
            previous = new Progress(launched, visible, logical);
        }
    }

    public static int launched(Level level) {
        var progress = CLIENT.getIfPresent(level);
        return progress == null ? 0 : progress.launched;
    }

    public static int visible(Level level) {
        var progress = CLIENT.getIfPresent(level);
        return progress == null ? 0 : progress.visible;
    }

    static int logical(Level level) {
        var progress = CLIENT.getIfPresent(level);
        return progress == null ? 0 : progress.logical;
    }
}

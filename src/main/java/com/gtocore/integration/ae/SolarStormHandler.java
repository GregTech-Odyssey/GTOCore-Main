package com.gtocore.integration.ae;

import com.gtocore.common.machine.multiblock.electric.SolarStormAggregationReactor;

import com.gtolib.api.weather.WeatherSystem;
import com.gtolib.api.weather.WeatherTypes;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.me.GridConnection;

import com.gto.ae.hooks.IWirelessSignalBlocker;
import com.gto.ae.hooks.WirelessSignalHooks;

import com.suried.gtoutils.level.LevelStore;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jetbrains.annotations.Nullable;

/** Runtime-only solar storm state for boundary AE links and aggregation reactors. */
public final class SolarStormHandler {

    public static final ResourceKey<Level> SOLAR_SURFACE = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("gtocore:solar_surface"));
    private static final LevelStore<SolarStormHandler> STATES = LevelStore.createWithLevel(SolarStormHandler::new);

    /** Keep the original connection object: QNB and addons retain its handle. */
    public interface Suspendable {

        boolean gto$isStormSuspended();

        void gto$setStormSuspended(boolean suspended);

        void gto$retireStormConnection();
    }

    // Each endpoint is indexed on its own Level. The solar Level also owns the unique edge set.
    private final Reference2ObjectOpenHashMap<IGridNode, ReferenceOpenHashSet<GridConnection>> connectionsByNode = new Reference2ObjectOpenHashMap<>();
    private final ReferenceOpenHashSet<GridConnection> connections = new ReferenceOpenHashSet<>();
    private final ReferenceOpenHashSet<SolarStormAggregationReactor> reactors = new ReferenceOpenHashSet<>();
    private boolean storm;
    private long revision;

    private SolarStormHandler(Level level) {
        storm = WeatherSystem.current(level) == WeatherTypes.SOLAR_STORM;
    }

    public static void init() {
        WirelessSignalHooks.setBlocker(new IWirelessSignalBlocker() {

            @Override
            public long revision(Level level) {
                return SolarStormHandler.revision(level);
            }

            @Override
            public boolean isBlocked(Level level, @Nullable IGridNode target) {
                return SolarStormHandler.isBlocked(level, target);
            }

            @Override
            public boolean isGridBlocked(Level level, @Nullable IGrid grid) {
                return SolarStormHandler.isGridBlocked(level, grid);
            }
        });
    }

    private static SolarStormHandler get(Level level) {
        return STATES.get(level);
    }

    @Nullable
    private static ServerLevel solarLevel(@Nullable Level level) {
        if (level == null || level.isClientSide()) return null;
        if (isSolarSurface(level)) return (ServerLevel) level;
        return level.getServer().getLevel(SOLAR_SURFACE);
    }

    public static long revision(Level level) {
        var solar = solarLevel(level);
        return solar == null ? 0 : get(solar).revision;
    }

    public static boolean isSolarSurface(@Nullable Level level) {
        return level != null && level.dimension() == SOLAR_SURFACE;
    }

    public static boolean isStormActive(@Nullable Level level) {
        var solar = solarLevel(level);
        return solar != null && WeatherSystem.current(solar) == WeatherTypes.SOLAR_STORM;
    }

    private static boolean crossesSolarBoundary(IGridNode a, IGridNode b) {
        return a.getLevel() != b.getLevel() && (isSolarSurface(a.getLevel()) || isSolarSurface(b.getLevel()));
    }

    public static boolean isBlocked(Level level, @Nullable IGridNode target) {
        return target != null && level != target.getLevel() &&
                (isSolarSurface(level) || isSolarSurface(target.getLevel())) && isStormActive(level);
    }

    /** Also protect consumers of a terminal's cached storage/grid, without a range check. */
    public static boolean isGridBlocked(Level level, @Nullable IGrid grid) {
        if (grid == null || !isStormActive(level)) return false;
        // Suspended boundary edges keep grids on one side. Inspect the pivot, not every node.
        var pivot = grid.getPivot();
        return pivot == null ? isSolarSurface(level) : isBlocked(level, pivot);
    }

    public static void track(GridConnection connection) {
        var a = connection.a();
        var b = connection.b();
        if (!crossesSolarBoundary(a, b)) return;
        get(a.getLevel()).connectionsByNode.computeIfAbsent(a, key -> new ReferenceOpenHashSet<>(1)).add(connection);
        get(b.getLevel()).connectionsByNode.computeIfAbsent(b, key -> new ReferenceOpenHashSet<>(1)).add(connection);
        get(isSolarSurface(a.getLevel()) ? a.getLevel() : b.getLevel()).connections.add(connection);
    }

    public static void track(SolarStormAggregationReactor reactor) {
        get(reactor.getLevel()).reactors.add(reactor);
    }

    public static void forget(SolarStormAggregationReactor reactor) {
        var state = STATES.getIfPresent(reactor.getLevel());
        if (state != null) state.reactors.remove(reactor);
    }

    /** A retry during a storm reuses the pending handle instead of creating a duplicate edge. */
    @Nullable
    public static GridConnection findPending(IGridNode a, IGridNode b) {
        var state = STATES.getIfPresent(a.getLevel());
        if (state == null) return null;
        var connections = state.connectionsByNode.get(a);
        if (connections == null) return null;
        for (var connection : connections) {
            if (connection.getOtherSide(a) == b && ((Suspendable) connection).gto$isStormSuspended()) return connection;
        }
        return null;
    }

    public static void forget(GridConnection connection) {
        var a = connection.a();
        var b = connection.b();
        if (!crossesSolarBoundary(a, b)) return;
        forget(a, connection);
        forget(b, connection);
        var state = STATES.getIfPresent(isSolarSurface(a.getLevel()) ? a.getLevel() : b.getLevel());
        if (state != null) state.connections.remove(connection);
    }

    private static void forget(IGridNode node, GridConnection connection) {
        var state = STATES.getIfPresent(node.getLevel());
        if (state == null) return;
        var connections = state.connectionsByNode.get(node);
        if (connections != null && connections.remove(connection) && connections.isEmpty()) state.connectionsByNode.remove(node);
    }

    /** GridNode.destroy skips connection.destroy, and suspended edges are absent from its list. */
    public static void forgetNode(IGridNode node) {
        var state = STATES.getIfPresent(node.getLevel());
        if (state == null) return;
        var connections = state.connectionsByNode.get(node);
        if (connections == null) return;
        // AE callbacks may destroy other endpoints, so iterate an independent snapshot.
        for (var connection : connections.clone()) {
            forget(connection);
            ((Suspendable) connection).gto$retireStormConnection();
        }
    }

    /** Called only when the solar Level's WeatherSystem state changes. */
    public static void update(ServerLevel solar) {
        var state = STATES.getIfPresent(solar);
        if (state == null) return;
        boolean active = WeatherSystem.current(solar) == WeatherTypes.SOLAR_STORM;
        if (state.storm == active) return;
        state.storm = active;
        // Detach/merge callbacks can retire edges and mutate the live registry.
        for (var connection : state.connections.clone()) {
            ((Suspendable) connection).gto$setStormSuspended(active);
        }
        state.revision++;
        for (var reactor : state.reactors) {
            reactor.getRecipeLogic().updateTickSubscription();
        }
    }
}

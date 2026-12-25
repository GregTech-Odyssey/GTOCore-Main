package com.gtocore.common.wireless.energy.map;

import com.gtocore.common.machine.multiblock.storage.WirelessDimensionRepeaterMachine;

import com.gtolib.api.scope.GTOScopes;
import com.gtolib.api.wireless.energy.account.GridAccount;
import com.gtolib.api.wireless.energy.account.GridRegistry;
import com.gtolib.api.wireless.energy.equipment.GridEquipmentNetwork;
import com.gtolib.api.wireless.energy.scheduling.GridClock;
import com.gtolib.api.wireless.energy.telemetry.GridSampler;
import com.gtolib.api.wireless.energy.view.GridView;
import com.gtolib.api.wireless.energy.view.NodeDetail;

import com.gregtechceu.gtceu.api.gui.factory.MachineSubWindowFactory;
import com.gregtechceu.gtceu.api.machine.MetaMachine;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import com.suried.gtoutils.scope.OwnedScope;
import org.jetbrains.annotations.Nullable;

/**
 * 每次打开电网星图建一份的界面上下文：服务端持有账户、共享采样器、时间窗与卡片详情缓存；客户端持有导航回调与卡片悬停线路。
 */
public final class GridMapContext {

    private final Player player;
    @Nullable
    private final MetaMachine machine;
    private final int focusDimRef;
    private final GridMapMode mode;
    private int window;
    @Nullable
    private OwnedScope scope;
    private boolean opened;
    @Nullable
    private GridSampler sampler;
    @Nullable
    private ResourceKey<Level> detailDimension;
    private NodeDetail detail = NodeDetail.EMPTY;
    private int detailAt;
    @Nullable
    private GridMapNavigator navigator;
    private int hoveredLine = -1, pendingHoveredLine = -1;

    public GridMapContext(Player player, @Nullable MetaMachine machine, int focusDimRef, GridMapMode mode) {
        this.player = player;
        this.machine = machine;
        this.focusDimRef = focusDimRef;
        this.mode = mode;
    }

    public Player player() {
        return player;
    }

    @Nullable
    public MetaMachine machine() {
        return machine;
    }

    public int focusDimRef() {
        return focusDimRef;
    }

    public GridMapMode mode() {
        return mode;
    }

    public int getWindow() {
        return window;
    }

    public void setWindow(int window) {
        this.window = GridView.clampWindow(window);
    }

    public void tick() {
        if (!opened) {
            opened = true;
            var host = player instanceof ServerPlayer serverPlayer ? GTOScopes.PLAYER.get(serverPlayer) : null;
            if (host != null) {
                var child = host.child("grid_map");
                scope = child;
                child.effect(this::account, this::borrow, this::giveBack);
            }
        }
        if (sampler != null) sampler.sample(GridClock.tick());
    }

    @Nullable
    private GridAccount account() {
        var account = GridRegistry.trackedAccount(player.getUUID());
        return account.isNone() ? null : account;
    }

    private void borrow(GridAccount account) {
        sampler = GridSampler.acquire(account);
    }

    private void giveBack(GridAccount account) {
        detail = NodeDetail.EMPTY;
        detailDimension = null;
        var held = sampler;
        sampler = null;
        if (held != null) held.release();
    }

    public void close() {
        opened = true;
        var held = scope;
        scope = null;
        if (held != null) held.dispose();
        detail = NodeDetail.EMPTY;
        detailDimension = null;
    }

    public GridView.TopologyView topology() {
        return sampler == null ? GridView.TopologyView.EMPTY : sampler.topology();
    }

    public GridView.LiveView live() {
        return sampler == null ? GridView.LiveView.EMPTY : sampler.live();
    }

    public GridView.Summary summary() {
        return sampler == null ? GridView.Summary.EMPTY : sampler.summary();
    }

    public NodeDetail detail(@Nullable ResourceKey<Level> dimension) {
        if (dimension == null || sampler == null) return NodeDetail.EMPTY;
        int now = GridClock.tick();
        if (dimension != detailDimension || now != detailAt) {
            detailDimension = dimension;
            detailAt = now;
            detail = sampler.detail(dimension);
        }
        return detail;
    }

    public boolean isInPlayerDimension(ResourceKey<Level> dimension) {
        return player.level().dimension() == dimension;
    }

    void handlePick(Player sender, int dimRef) {
        if (mode != GridMapMode.PICK || sender != player || !(sender instanceof ServerPlayer serverPlayer)) return;
        if (!(machine instanceof WirelessDimensionRepeaterMachine repeater) || repeater.isRemoved()) return;
        var target = GridView.dimension(dimRef);
        if (target != null && repeater.pickTarget(serverPlayer, target)) {
            MachineSubWindowFactory.openMachine(serverPlayer, repeater);
            return;
        }
        serverPlayer.displayClientMessage(GridMapLang.PICK_REJECTED, true);
    }

    void handleBack(Player sender) {
        if (sender != player || machine == null || machine.isRemoved() || !(sender instanceof ServerPlayer serverPlayer)) return;
        MachineSubWindowFactory.openMachine(serverPlayer, machine);
    }

    void handleEquipment(Player sender, ResourceKey<Level> dimension) {
        if (sender != player || mode != GridMapMode.VIEW || !(sender instanceof ServerPlayer serverPlayer)) return;
        if (serverPlayer.server.getLevel(dimension) != null) GridEquipmentNetwork.open(serverPlayer, dimension);
    }

    @Nullable
    GridMapNavigator navigator() {
        return navigator;
    }

    void setNavigator(@Nullable GridMapNavigator navigator) {
        this.navigator = navigator;
    }

    int hoveredLine() {
        return hoveredLine;
    }

    void hoverLine(int line) {
        pendingHoveredLine = line;
    }

    void beginFrame() {
        hoveredLine = pendingHoveredLine;
        pendingHoveredLine = -1;
    }
}

package com.gtocore.common.blockentity;

import com.gtocore.common.pipe.mana.*;
import com.gtocore.utils.ManaUnification;

import com.gregtechceu.gtceu.api.blockentity.PipeBlockEntity;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;

import com.gto.fastcollection.LoopIterator;

import com.hollingsworth.arsnouveau.api.source.ISourceTile;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import vazkii.botania.api.BotaniaForgeCapabilities;
import vazkii.botania.api.mana.ManaContainer;

import java.lang.ref.WeakReference;

public final class ManaPipeBlockEntity extends PipeBlockEntity<ManaPipeType, ManaPipeProperties> implements ManaContainer, ISourceTile {

    private WeakReference<ManaPipeNet> currentPipeNet = new WeakReference<>(null);
    private final SideReceiver[] sideReceivers = new SideReceiver[GTUtil.DIRECTIONS.length];

    private long transferredMana;
    private int transferTimer;

    public ManaPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    @Override
    @NotNull
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == BotaniaForgeCapabilities.MANA_CONTAINER) {
            if ((side == null || isConnected(side)) && isWorkingEnabled() && getManaPipeNet() != null) {
                ManaContainer receiver = side == null ? this : sideReceiver(side);
                return BotaniaForgeCapabilities.MANA_CONTAINER.orEmpty(cap, LazyOptional.of(() -> receiver));
            }
            return LazyOptional.empty();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        updateAutoTransferTick();
    }

    @Override
    protected void blockedChanged(boolean isBlocked) {
        updateAutoTransferTick();
    }

    @Override
    protected void updateNetworkConnection(@NotNull Direction side, boolean connected) {
        super.updateNetworkConnection(side, connected);
        this.updateAutoTransferTick();
    }

    @Override
    public void onNeighborChanged() {
        super.onNeighborChanged();
        updateAutoTransferTick();
    }

    @Override
    protected void onWorkingEnabledChanged() {
        updateAutoTransferTick();
    }

    private void updateAutoTransferTick() {
        updateTransferTick(isWorkingEnabled() && blockedSide != null && isBlocked(blockedSide), this::autoTransfer);
    }

    private void autoTransfer() {
        if (!isWorkingEnabled()) {
            // a paused pipe releases its tick, it is restarted once the pipe is resumed
            updateTransferTick(false, this::autoTransfer);
            return;
        }
        if (getManaPipeNet() == null) return;
        boolean hasHandler = false;
        autoTransfer = true;
        for (var facing : GTUtil.DIRECTIONS) {
            if (facing == blockedSide || !isConnected(facing)) continue;
            var be = getNeighborBlockEntity(facing);
            if (be == null || be instanceof PipeBlockEntity<?, ?>) continue;
            var opposite = facing.getOpposite();
            var pool = ManaRoutePath.receiverOf(be, opposite);
            if (pool != null && pool.canAutoExtractMana()) {
                hasHandler = true;
                ManaContainer.transfer(pool, this, availableMana());
            } else if (be instanceof ISourceTile sourceTile) {
                hasHandler = true;
                long available = ManaUnification.manaToSource(availableMana());
                if (available > 0 && sourceTile.getSourceLong() > 0) {
                    ISourceTile.transfer(sourceTile, this, available);
                }
            }
        }
        autoTransfer = false;
        if (!hasHandler) {
            transferSubs.cancel();
            transferSubs = null;
        }
    }

    private ManaPipeNet getManaPipeNet() {
        if (level == null || level.isClientSide) return null;
        var currentPipeNet = this.currentPipeNet.get();
        if (currentPipeNet != null && currentPipeNet.isValid() && currentPipeNet.containsNode(longPos)) return currentPipeNet;
        var worldNet = (LevelManaPipeNet) getPipeBlock().getWorldPipeNet((ServerLevel) getLevel());
        currentPipeNet = worldNet.getNetFromPos(getPipePos(), longPos);
        if (currentPipeNet != null) {
            this.currentPipeNet = new WeakReference<>(currentPipeNet);
        }
        return currentPipeNet;
    }

    @Override
    public long getMaxIORate() {
        return getNodeData().manaPerSecond();
    }

    @Override
    public long getMaxMana() {
        return getMaxMana(null);
    }

    private long getMaxMana(@Nullable Direction entry) {
        var net = getManaPipeNet();
        return net == null ? 0 : saturatedAdd(getCurrentMana(entry), acceptableMana(net, entry));
    }

    @Override
    public long getCurrentMana() {
        return getCurrentMana(null);
    }

    private long getCurrentMana(@Nullable Direction entry) {
        var net = getManaPipeNet();
        if (net == null) return 0;
        long mana = 0;
        for (var path : net.getNetData(longPos, worldPosition)) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null) continue;
            mana = saturatedAdd(mana, handler.getCurrentMana());
        }
        for (var path : net.getSourceNetData(longPos, worldPosition)) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null) continue;
            mana = saturatedAdd(mana, ManaUnification.sourceToMana(handler.getSourceLong()));
        }
        return mana;
    }

    @Override
    public boolean isFull() {
        return isFull(null);
    }

    private boolean isFull(@Nullable Direction entry) {
        var net = getManaPipeNet();
        return net == null || acceptableMana(net, entry) <= 0;
    }

    @Override
    public long addMana(long amount, boolean simulate) {
        return addMana(amount, simulate, null);
    }

    @Override
    public long removeMana(long amount, boolean simulate) {
        return 0;
    }

    private long addMana(long amount, boolean simulate, @Nullable Direction entry) {
        if (amount <= 0 || !isWorkingEnabled()) return 0;
        var net = getManaPipeNet();
        if (net == null) return 0;
        long limit = Math.min(amount, availableMana());
        if (limit <= 0) return 0;
        if (simulate) return Math.min(limit, acceptableMana(net, entry));
        long remaining = routeMana(net.getNetData(longPos, worldPosition), limit, entry);
        long delivered = limit - remaining;
        if (remaining > 0) {
            for (var path : net.getSourceNetData(longPos, worldPosition)) {
                if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
                var handler = path.getHandler(level);
                if (handler == null || !canAcceptSource(handler)) continue;
                delivered += ManaUnification.addMana(handler, limit - delivered, false);
                if (delivered >= limit) break;
            }
        }
        addTransferredMana(delivered);
        return delivered;
    }

    @Override
    public boolean canReceiveManaFromBursts() {
        return canReceiveManaFromBursts(null);
    }

    private boolean canReceiveManaFromBursts(@Nullable Direction entry) {
        var net = getManaPipeNet();
        if (net == null || !isWorkingEnabled()) return false;
        for (var path : net.getNetData(longPos, worldPosition)) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler != null && handler.canReceiveManaFromBursts()) return true;
        }
        for (var path : net.getSourceNetData(longPos, worldPosition)) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler != null && canAcceptSource(handler)) return true;
        }
        return false;
    }

    @Override
    public long getTransferRateLong() {
        return ManaUnification.manaToSource(getNodeData().manaPerSecond());
    }

    @Override
    public int getTransferRate() {
        return ISourceTile.clampToInt(getTransferRateLong());
    }

    @Override
    public boolean canAcceptSource() {
        var net = getManaPipeNet();
        return isWorkingEnabled() && net != null && acceptableSource(net) > 0;
    }

    @Override
    public int getSource() {
        return ISourceTile.clampToInt(getSourceLong());
    }

    @Override
    public long getSourceLong() {
        var net = getManaPipeNet();
        if (net == null) return 0;
        long source = 0;
        for (var path : net.getSourceNetData(longPos, worldPosition)) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), null)) continue;
            var handler = path.getHandler(level);
            if (handler == null) continue;
            source += handler.getSourceLong();
        }
        return source;
    }

    @Override
    public int getMaxSource() {
        return ISourceTile.clampToInt(getMaxSourceLong());
    }

    @Override
    public long getMaxSourceLong() {
        var net = getManaPipeNet();
        if (net == null) return 0;
        return saturatedAdd(getSourceLong(), acceptableSource(net));
    }

    @Override
    public void setMaxSource(int maxSource) {}

    @Override
    public int setSource(int source) {
        return ISourceTile.clampToInt(setSourceLong(source));
    }

    @Override
    public long setSourceLong(long source) {
        var current = getSourceLong();
        if (source > current) addSourceLong(source - current);
        return getSourceLong();
    }

    @Override
    public int addSource(int source) {
        return ISourceTile.clampToInt(addSourceLong(source));
    }

    @Override
    public long addSource(long amount, boolean simulate) {
        if (amount <= 0 || !isWorkingEnabled()) return 0;
        var net = getManaPipeNet();
        if (net == null) return 0;
        long affordable = ManaUnification.manaToSource(availableMana());
        if (affordable <= 0) return 0;
        long toDeliver = Math.min(amount, affordable);
        if (simulate) {
            return Math.min(toDeliver, acceptableSource(net));
        }
        long undelivered = routeSource(net.getSourceNetData(longPos, worldPosition), toDeliver, null);
        long delivered = toDeliver - undelivered;
        if (undelivered > 0) {
            long mana = ManaUnification.sourceToMana(undelivered);
            if (mana > 0) {
                long deliveredMana = mana - routeMana(net.getNetData(longPos, worldPosition), mana, null);
                delivered += ManaUnification.manaToSource(deliveredMana);
            }
        }
        addTransferredMana(ManaUnification.sourceToMana(delivered));
        return delivered;
    }

    @Override
    public long addSourceLong(long source) {
        addSource(source, false);
        return getSourceLong();
    }

    @Override
    public int removeSource(int amount) {
        return ISourceTile.clampToInt(removeSourceLong(amount));
    }

    @Override
    public long removeSource(long amount, boolean simulate) {
        if (amount <= 0) return 0;
        var net = getManaPipeNet();
        if (net == null) return 0;
        var routes = net.getSourceNetData(longPos, worldPosition);
        if (simulate) {
            var seen = routes.size > 1 ? new ReferenceOpenHashSet<ISourceTile>(routes.size) : null;
            long total = 0;
            for (var path : routes) {
                if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), null)) continue;
                var handler = path.getHandler(level);
                if (handler == null) continue;
                if (seen != null && !seen.add(handler)) continue;
                total += handler.removeSource(amount - total, true);
                if (total >= amount) return amount;
            }
            return total;
        }
        long left = amount;
        for (var path : routes) {
            if (left <= 0) break;
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), null)) continue;
            var handler = path.getHandler(level);
            if (handler == null) continue;
            left -= handler.removeSource(left, false);
        }
        return amount - left;
    }

    @Override
    public long removeSourceLong(long amount) {
        removeSource(amount, false);
        return getSourceLong();
    }

    private long acceptableMana(ManaPipeNet net, @Nullable Direction entry) {
        long space = saturatedAdd(manaRouteSpace(net, entry), sourceRouteSpace(net, entry, true));
        return Math.max(0, Math.min(availableMana(), space));
    }

    private long acceptableSource(ManaPipeNet net) {
        long space = saturatedAdd(sourceRouteSpace(net, null, false), ManaUnification.manaToSource(manaRouteSpace(net, null)));
        return Math.max(0, Math.min(ManaUnification.manaToSource(Math.max(0, availableMana())), space));
    }

    private long manaRouteSpace(ManaPipeNet net, @Nullable Direction entry) {
        var routes = net.getNetData(longPos, worldPosition);
        var seen = routes.size > 1 ? new ReferenceOpenHashSet<ManaContainer>(routes.size) : null;
        long space = 0;
        for (var path : routes) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null || handler.isFull() || !handler.canReceiveManaFromBursts()) continue;
            if (seen != null && !seen.add(handler)) continue;
            space = saturatedAdd(space, handler.addMana(Long.MAX_VALUE, true));
        }
        return space;
    }

    private long sourceRouteSpace(ManaPipeNet net, @Nullable Direction entry, boolean asMana) {
        var routes = net.getSourceNetData(longPos, worldPosition);
        var seen = routes.size > 1 ? new ReferenceOpenHashSet<ISourceTile>(routes.size) : null;
        long space = 0;
        for (var path : routes) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null || !canAcceptSource(handler)) continue;
            if (seen != null && !seen.add(handler)) continue;
            long accepted = handler.addSource(Long.MAX_VALUE, true);
            space = saturatedAdd(space, asMana ? ManaUnification.sourceToMana(accepted) : accepted);
        }
        return space;
    }

    private static long saturatedAdd(long a, long b) {
        long r = a + b;
        return r < 0 ? Long.MAX_VALUE : r;
    }

    private long routeMana(LoopIterator<ManaRoutePath> routes, long mana, @Nullable Direction entry) {
        for (var path : routes) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null || handler.isFull() || !handler.canReceiveManaFromBursts()) continue;
            mana -= handler.addMana(mana, false);
            if (mana <= 0) return 0;
        }
        return Math.max(0, mana);
    }

    private long routeSource(LoopIterator<SourceRoutePath> routes, long source, @Nullable Direction entry) {
        for (var path : routes) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null || !canAcceptSource(handler)) continue;
            var canReceive = Math.min(source, handler.getMaxSourceLong() - handler.getSourceLong());
            if (canReceive > 0) {
                source -= handler.addSource(canReceive, false);
                if (source <= 0) return 0;
            }
        }
        return Math.max(0, source);
    }

    private boolean skipRoute(ManaPipeBlockEntity targetPipe, Direction targetFacing, @Nullable Direction entry) {
        if (targetPipe != this) return false;
        return this.autoTransfer ? this.blockedSide != targetFacing : targetFacing == entry;
    }

    private SideReceiver sideReceiver(Direction side) {
        var receiver = sideReceivers[side.ordinal()];
        if (receiver == null) {
            receiver = new SideReceiver(side);
            sideReceivers[side.ordinal()] = receiver;
        }
        return receiver;
    }

    /// 从某一面送进来的魔力不再从同一面送回去，避免送出方（如超级魔力缸）把魔力绕一圈送回自己
    private final class SideReceiver implements ManaContainer {

        private final Direction side;

        private SideReceiver(Direction side) {
            this.side = side;
        }

        @Override
        public long getMaxIORate() {
            return ManaPipeBlockEntity.this.getMaxIORate();
        }

        @Override
        public long getMaxMana() {
            return ManaPipeBlockEntity.this.getMaxMana(side);
        }

        @Override
        public long getCurrentMana() {
            return ManaPipeBlockEntity.this.getCurrentMana(side);
        }

        @Override
        public boolean isFull() {
            return ManaPipeBlockEntity.this.isFull(side);
        }

        @Override
        public long addMana(long amount, boolean simulate) {
            return ManaPipeBlockEntity.this.addMana(amount, simulate, side);
        }

        @Override
        public long removeMana(long amount, boolean simulate) {
            return 0;
        }

        @Override
        public boolean canReceiveManaFromBursts() {
            return ManaPipeBlockEntity.this.canReceiveManaFromBursts(side);
        }
    }

    private static boolean canAcceptSource(ISourceTile sourceTile) {
        return sourceTile.canAcceptSource() && sourceTile.getSourceLong() < sourceTile.getMaxSourceLong();
    }

    private void updateTransferredState() {
        int time = getOffsetTimer();
        int dif = time - transferTimer;
        if (dif >= 20 || dif < 0) {
            transferredMana = 0;
            transferTimer = time;
        }
    }

    private long availableMana() {
        updateTransferredState();
        return getNodeData().manaPerSecond() - transferredMana;
    }

    private void addTransferredMana(long amount) {
        updateTransferredState();
        transferredMana += amount;
    }
}

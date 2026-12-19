package com.gtocore.common.blockentity;

import com.gtocore.common.pipe.mana.*;
import com.gtocore.utils.ManaUnification;

import com.gtolib.api.machine.mana.feature.IManaMachine;
import com.gtolib.utils.MathUtil;

import com.gregtechceu.gtceu.api.blockentity.PipeBlockEntity;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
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
import vazkii.botania.api.internal.ManaBurst;
import vazkii.botania.api.mana.ManaCollector;
import vazkii.botania.api.mana.ManaEndpoint;
import vazkii.botania.api.mana.ManaPool;
import vazkii.botania.api.mana.ManaReceiver;
import vazkii.botania.api.mana.spark.SparkAttachable;

import java.lang.ref.WeakReference;

public final class ManaPipeBlockEntity extends PipeBlockEntity<ManaPipeType, ManaPipeProperties> implements ManaCollector, ISourceTile {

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
        if (cap == BotaniaForgeCapabilities.MANA_RECEIVER) {
            if ((side == null || isConnected(side)) && isWorkingEnabled() && getManaPipeNet() != null) {
                ManaReceiver receiver = side == null ? this : sideReceiver(side);
                return BotaniaForgeCapabilities.MANA_RECEIVER.orEmpty(cap, LazyOptional.of(() -> receiver));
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
            if (ManaRoutePath.receiverOf(be, opposite) instanceof ManaPool pool) {
                hasHandler = true;
                long available = availableMana();
                if (available > 0 && pool.getCurrentManaLong() > 0 && !isFull()) {
                    ManaEndpoint.transfer(pool, this, available);
                }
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
    public void onClientDisplayTick() {}

    @Override
    public float getManaYieldMultiplier(ManaBurst burst) {
        return 1;
    }

    @Override
    public Level getManaReceiverLevel() {
        return level;
    }

    @Override
    public BlockPos getManaReceiverPos() {
        return worldPosition;
    }

    @Override
    public int getCurrentMana() {
        return getCurrentMana(null);
    }

    @Override
    public long getCurrentManaLong() {
        var net = getManaPipeNet();
        return net == null ? 0 : currentManaLong(net, null);
    }

    private long getCurrentManaLong(@Nullable Direction entry) {
        var net = getManaPipeNet();
        return net == null ? 0 : currentManaLong(net, entry);
    }

    private long currentManaLong(ManaPipeNet net, @Nullable Direction entry) {
        long mana = 0;
        for (var path : net.getNetData(longPos, worldPosition)) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null) continue;
            mana = saturatedAdd(mana, getCurrentManaLong(handler));
        }
        for (var path : net.getSourceNetData(longPos, worldPosition)) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null) continue;
            mana = saturatedAdd(mana, ManaUnification.sourceToMana(handler.getSourceLong()));
        }
        return mana;
    }

    private int getCurrentMana(@Nullable Direction entry) {
        var net = getManaPipeNet();
        if (net == null) return 0;
        return currentMana(net, MathUtil.saturatedCast(acceptableMana(net, entry)), entry);
    }

    private int currentMana(ManaPipeNet net, int acceptable, @Nullable Direction entry) {
        return (int) Math.min(currentManaLong(net, entry), Integer.MAX_VALUE - acceptable);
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
    public void receiveMana(int mana) {
        addMana(mana, null, false);
    }

    @Override
    public long addMana(long amount, boolean simulate) {
        return addMana(amount, null, simulate);
    }

    @Override
    public long removeMana(long amount, boolean simulate) {
        return 0;
    }

    private long addMana(long amount, @Nullable Direction entry, boolean simulate) {
        if (amount <= 0 || !isWorkingEnabled()) return 0;
        var net = getManaPipeNet();
        if (net == null) return 0;
        long left = availableMana();
        if (left <= 0) return 0;
        long toDeliver = Math.min(amount, left);
        if (simulate) {
            return Math.min(toDeliver, acceptableMana(net, entry));
        }
        long undelivered = routeMana(net.getNetData(longPos, worldPosition), toDeliver, entry);
        long delivered = toDeliver - undelivered;
        if (undelivered > 0) {
            delivered += routeManaAsSource(net.getSourceNetData(longPos, worldPosition), undelivered, entry);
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
    public int getMaxMana() {
        return getMaxMana((Direction) null);
    }

    private int getMaxMana(@Nullable Direction entry) {
        var net = getManaPipeNet();
        if (net == null) return 0;
        int acceptable = MathUtil.saturatedCast(acceptableMana(net, entry));
        return currentMana(net, acceptable, entry) + acceptable;
    }

    private static long getCurrentManaLong(ManaReceiver receiver) {
        if (receiver instanceof IManaMachine manaMachine) return manaMachine.getManaContainer().getCurrentMana();
        return receiver.getCurrentManaLong();
    }

    private static long getAvailableSpace(@Nullable ManaReceiver receiver) {
        if (receiver == null || receiver.isFull() || !receiver.canReceiveManaFromBursts()) return 0L;
        if (receiver instanceof IManaMachine manaMachine) {
            var container = manaMachine.getManaContainer();
            return Math.max(0L, container.getMaxMana() - Math.max(0L, container.getCurrentMana()));
        }
        if (receiver instanceof ManaPool pool) {
            return Math.max(0L, pool.getMaxManaLong() - Math.max(0L, pool.getCurrentManaLong()));
        }
        if (receiver instanceof ManaCollector collector) {
            return Math.max(0L, (long) collector.getMaxMana() - Math.max(0L, collector.getCurrentManaLong()));
        }
        if (receiver instanceof SparkAttachable attachable) {
            return Math.max(0L, attachable.getAvailableSpaceForMana());
        }
        return 10_000_000L;
    }

    private static long addManaToReceiver(ManaReceiver receiver, long amount) {
        if (receiver instanceof IManaMachine manaMachine && !(receiver instanceof ManaPool)) {
            return manaMachine.getManaContainer().addManaUnrestricted(amount, false);
        }
        return receiver.addMana(amount, false);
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
            source = saturatedAdd(source, handler.getSourceLong());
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
        long space = saturatedAdd(manaRouteSpace(net, entry), sourceRouteSpaceAsMana(net, entry));
        return Math.max(0, Math.min(availableMana(), space));
    }

    private long acceptableSource(ManaPipeNet net) {
        long space = saturatedAdd(sourceRouteSpace(net, null), ManaUnification.manaToSource(manaRouteSpace(net, null)));
        return Math.max(0, Math.min(ManaUnification.manaToSource(Math.max(0, availableMana())), space));
    }

    private long manaRouteSpace(ManaPipeNet net, @Nullable Direction entry) {
        var routes = net.getNetData(longPos, worldPosition);
        var seen = routes.size > 1 ? new ReferenceOpenHashSet<ManaReceiver>(routes.size) : null;
        long space = 0;
        for (var path : routes) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null) continue;
            long available = getAvailableSpace(handler);
            if (available <= 0) continue;
            if (seen != null && !seen.add(handler)) continue;
            space = saturatedAdd(space, available);
        }
        return space;
    }

    private long sourceRouteSpaceAsMana(ManaPipeNet net, @Nullable Direction entry) {
        var routes = net.getSourceNetData(longPos, worldPosition);
        var seen = routes.size > 1 ? new ReferenceOpenHashSet<ISourceTile>(routes.size) : null;
        long space = 0;
        for (var path : routes) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null || !canAcceptSource(handler)) continue;
            if (seen != null && !seen.add(handler)) continue;
            space = saturatedAdd(space, ManaUnification.sourceToMana(Math.max(0L, handler.getMaxSourceLong() - handler.getSourceLong())));
        }
        return space;
    }

    private long sourceRouteSpace(ManaPipeNet net, @Nullable Direction entry) {
        var routes = net.getSourceNetData(longPos, worldPosition);
        var seen = routes.size > 1 ? new ReferenceOpenHashSet<ISourceTile>(routes.size) : null;
        long space = 0;
        for (var path : routes) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null || !canAcceptSource(handler)) continue;
            if (seen != null && !seen.add(handler)) continue;
            space = saturatedAdd(space, Math.max(0L, handler.getMaxSourceLong() - handler.getSourceLong()));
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
            long available = getAvailableSpace(handler);
            if (available <= 0) continue;
            long canReceive = Math.min(mana, available);
            if (canReceive > 0) {
                mana -= addManaToReceiver(handler, canReceive);
                if (mana <= 0) return 0;
            }
        }
        return Math.max(0, mana);
    }

    private long routeManaAsSource(LoopIterator<SourceRoutePath> routes, long mana, @Nullable Direction entry) {
        long deliveredMana = 0;
        for (var path : routes) {
            if (skipRoute(path.getTargetPipe(), path.getTargetFacing(), entry)) continue;
            var handler = path.getHandler(level);
            if (handler == null || !canAcceptSource(handler)) continue;
            long spaceMana = ManaUnification.sourceToMana(Math.max(0L, handler.getMaxSourceLong() - handler.getSourceLong()));
            long toSendMana = Math.min(mana - deliveredMana, spaceMana);
            if (toSendMana > 0) {
                long addedSource = handler.addSource(ManaUnification.manaToSource(toSendMana), false);
                long extraSource = addedSource % ManaUnification.SOURCE_PER_MANA;
                if (extraSource != 0) {
                    handler.removeSource(extraSource, false);
                }
                deliveredMana += ManaUnification.sourceToMana(addedSource);
                if (deliveredMana >= mana) return mana;
            }
        }
        return deliveredMana;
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
    private final class SideReceiver implements ManaCollector {

        private final Direction side;

        private SideReceiver(Direction side) {
            this.side = side;
        }

        @Override
        public Level getManaReceiverLevel() {
            return level;
        }

        @Override
        public BlockPos getManaReceiverPos() {
            return worldPosition;
        }

        @Override
        public int getCurrentMana() {
            return ManaPipeBlockEntity.this.getCurrentMana(side);
        }

        @Override
        public long getCurrentManaLong() {
            return ManaPipeBlockEntity.this.getCurrentManaLong(side);
        }

        @Override
        public boolean isFull() {
            return ManaPipeBlockEntity.this.isFull(side);
        }

        @Override
        public void receiveMana(int mana) {
            ManaPipeBlockEntity.this.addMana(mana, side, false);
        }

        @Override
        public long addMana(long amount, boolean simulate) {
            return ManaPipeBlockEntity.this.addMana(amount, side, simulate);
        }

        @Override
        public long removeMana(long amount, boolean simulate) {
            return 0;
        }

        @Override
        public boolean canReceiveManaFromBursts() {
            return ManaPipeBlockEntity.this.canReceiveManaFromBursts(side);
        }

        @Override
        public void onClientDisplayTick() {}

        @Override
        public float getManaYieldMultiplier(ManaBurst burst) {
            return 1;
        }

        @Override
        public int getMaxMana() {
            return ManaPipeBlockEntity.this.getMaxMana(side);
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
        return Math.max(0L, getNodeData().manaPerSecond() - transferredMana);
    }

    private void addTransferredMana(long amount) {
        if (amount <= 0) return;
        updateTransferredState();
        transferredMana += amount;
    }
}

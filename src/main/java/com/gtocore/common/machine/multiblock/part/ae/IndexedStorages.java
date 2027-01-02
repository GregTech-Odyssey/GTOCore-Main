package com.gtocore.common.machine.multiblock.part.ae;

import com.gtolib.api.ae2.storage.CellUsage;

import net.minecraft.world.level.material.Fluids;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jetbrains.annotations.Nullable;

/**
 * 按数据索引存储（存储访问仓、ME 磁盘箱子）共用的字节计算与存储转移。
 * 转移只从网络里真实的存储搬，跳过报告为无限的存储。
 */
public final class IndexedStorages {

    private IndexedStorages() {}

    public static long limitByBytes(long amount, double freeBytes, int perByte) {
        if (freeBytes <= 0) return 0;
        return Math.min(amount, (long) (freeBytes * perByte));
    }

    /** 存储转移的目标机器负责随存档和拆机物品保存未能退回的资源。 */
    public interface TransferTarget extends MEStorage {

        @Nullable
        GenericStack getPendingTransfer();

        void setPendingTransfer(@Nullable GenericStack stack);

        /** 只有所有存储通道都放不下一个单位时才能停止转移。 */
        default boolean isTransferFull() {
            return false;
        }
    }

    // 首次转移时 AE 已完成通道注册。若附属支持比 1 mB 更小的存储单位，继续逐键模拟。
    private static final class CapacityProbe {

        private static final AEFluidKey WATER = AEFluidKey.of(Fluids.WATER);
        private static final boolean FLUID_IS_SMALLEST = isFluidSmallest();

        private static boolean isFluidSmallest() {
            for (var type : AEKeyTypes.getAll()) {
                if (type.getAmountPerByte() > WATER.getAmountPerByte()) return false;
            }
            return true;
        }
    }

    public static boolean isFull(CellUsage storage, double capacity) {
        return CapacityProbe.FLUID_IS_SMALLEST && storage.limitByCapacity(CapacityProbe.WATER, 1, capacity) == 0;
    }

    /** 旧调用方若没有暂存槽，必须接管双方都拒收的余量。 */
    public static final class UnreturnedStackException extends IllegalStateException {

        public final GenericStack remainder;

        private UnreturnedStackException(GenericStack remainder) {
            super("Storage transfer requires a recovery slot for " + remainder);
            this.remainder = remainder;
        }
    }

    public static void transferFromNetwork(IGrid grid, IStorageProvider self, MEStorage target, IActionSource source) {
        // 访问仓和磁盘箱的模拟插入已精确限容，避免用两个 double 相减再限一次。
        transferFromNetwork(grid, self, target, Double.POSITIVE_INFINITY, source);
    }

    public static void transferFromNetwork(IGrid grid, IStorageProvider self, MEStorage target, double freeBytes, IActionSource source) {
        var buffer = target instanceof TransferTarget machine ? machine : null;
        // 先处理旧余量。未清空前不再提取，保证一个暂存槽足够。
        if (buffer != null && buffer.getPendingTransfer() != null) {
            var pending = buffer.getPendingTransfer();
            var key = pending.what();
            long request = limitByBytes(pending.amount(), freeBytes, key.getAmountPerByte());
            if (request < 1) return;
            long accepted = target.insert(key, request, Actionable.MODULATE, source);
            if (accepted == 0) return;
            if (accepted < pending.amount()) {
                buffer.setPendingTransfer(new GenericStack(key, pending.amount() - accepted));
                return;
            }
            buffer.setPendingTransfer(null);
            freeBytes -= (double) accepted / key.getAmountPerByte();
        }
        if (freeBytes <= 0 || buffer != null && buffer.isTransferFull()) return;
        var identities = new ReferenceOpenHashSet<>();
        var own = target.getResourceIdentity();
        if (own != null) identities.add(own);
        var sources = new ObjectArrayList<MEStorage>();
        IStorageMounts mounts = (storage, priority) -> {
            if (storage.isInfinite()) return;
            var identity = storage.getResourceIdentity();
            if (identity != null && !identities.add(identity)) return;
            sources.add(storage);
        };
        for (var node : grid.getNodes()) {
            if (!node.isActive()) continue;
            var provider = node.getService(IStorageProvider.class);
            if (provider != null && provider != self) provider.mountInventories(mounts);
        }
        boolean limited = freeBytes != Double.POSITIVE_INFINITY;
        double usedBytes = 0;
        var content = new KeyCounter();
        for (var storage : sources) {
            content.clear();
            storage.getAvailableStacks(content);
            for (var entry : content) {
                var what = entry.getKey();
                long want = entry.getLongValue();
                if (limited) want = limitByBytes(want, freeBytes - usedBytes, what.getAmountPerByte());
                if (want < 1) continue;
                long possible = target.insert(what, want, Actionable.SIMULATE, source);
                if (possible < 1) continue;
                long extracted = storage.extract(what, possible, Actionable.MODULATE, source);
                if (extracted < 1) continue;
                long inserted = target.insert(what, extracted, Actionable.MODULATE, source);
                if (inserted < extracted) {
                    long remaining = extracted - inserted;
                    long returned = storage.insert(what, remaining, Actionable.MODULATE, source);
                    if (returned < remaining) {
                        var pending = new GenericStack(what, remaining - returned);
                        if (buffer == null) throw new UnreturnedStackException(pending);
                        buffer.setPendingTransfer(pending);
                        return;
                    }
                }
                if (limited) {
                    usedBytes += (double) inserted / what.getAmountPerByte();
                    if (usedBytes >= freeBytes) return;
                }
                if (buffer != null && buffer.isTransferFull()) return;
            }
        }
    }
}

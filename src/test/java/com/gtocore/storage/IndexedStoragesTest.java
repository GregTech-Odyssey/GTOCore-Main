package com.gtocore.storage;

import com.gtocore.common.machine.multiblock.part.ae.IndexedStorages;

import com.gtolib.api.ae2.storage.CellDataStorage;

import net.minecraft.network.chat.Component;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static com.gtocore.storage.CellUsageTest.FLUID;
import static com.gtocore.storage.CellUsageTest.ITEM;
import static org.junit.jupiter.api.Assertions.*;

class IndexedStoragesTest {

    private static final IActionSource SOURCE = IActionSource.empty();

    @Test
    void itemRejectionStillAllowsTheLastMillibucketThenStopsScanning() {
        var cell = new CellDataStorage();
        cell.addBytes(FLUID, 7999);
        var target = new BufferedStore(0, Long.MAX_VALUE) {
            @Override
            public boolean isTransferFull() {
                return cell.limitByCapacity(FLUID, 1, 1) == 0;
            }

            @Override
            public long insert(AEKey key, long requested, Actionable mode, IActionSource source) {
                long accepted = cell.limitByCapacity(key, requested, 1);
                if (mode == Actionable.MODULATE) cell.addBytes(key, accepted);
                return accepted;
            }
        };
        var items = new Store(1, 0) {
            @Override
            public void getAvailableStacks(KeyCounter out) {
                out.add(ITEM, amount);
            }
        };
        var fluid = new Store(2, 0);
        IndexedStorages.transferFromNetwork(grid(items, fluid, unreadStore()), null, target, SOURCE);
        assertEquals(1, items.amount);
        assertEquals(1, fluid.amount);
        assertEquals(1, cell.getBytes());
        assertNull(target.pending);
    }

    @Test
    void pendingTransferCanFillTargetBeforeScanningTheNetwork() {
        var target = new BufferedStore(0, 1) {
            @Override
            public boolean isTransferFull() {
                return amount == 1;
            }
        };
        target.pending = new GenericStack(FLUID, 1);
        IndexedStorages.transferFromNetwork(grid(unreadStore()), null, target, SOURCE);
        assertNull(target.pending);
        assertEquals(1, target.amount);
    }

    @Test
    void legacyByteLimitStopsScanningWhenExhausted() {
        var target = new Store(0, Long.MAX_VALUE);
        IndexedStorages.transferFromNetwork(grid(unreadStore()), null, target, 0, SOURCE);
        var fluid = new Store(8001, 0);
        IndexedStorages.transferFromNetwork(grid(fluid, unreadStore()), null, target, 1, SOURCE);
        assertEquals(8000, target.amount);
        assertEquals(1, fluid.amount);
    }

    private static Store unreadStore() {
        return new Store(1, 0) {
            @Override
            public void getAvailableStacks(KeyCounter out) {
                fail("Target already full");
            }
        };
    }

    @Test
    void rejectedReturnIsRetriedBeforeAnyNewExtraction() {
        var origin = new Store(8192, 0);
        var target = new BufferedStore(0, 1024);
        var next = new Store(1, 1);
        var grid = grid(origin, next);
        IndexedStorages.transferFromNetwork(grid, null, target, SOURCE);
        var pending = target.pending;
        assertEquals(new GenericStack(FLUID, 7168), pending);
        assertEquals(8192, origin.amount + target.amount + pending.amount());
        assertEquals(1, next.amount);

        target.limit = 0;
        IndexedStorages.transferFromNetwork(grid, null, target, SOURCE);
        assertSame(pending, target.pending);
        target.limit = 7;
        IndexedStorages.transferFromNetwork(grid, null, target, SOURCE);
        assertEquals(7161, target.pending.amount());
        assertEquals(1, next.amount);

        target.limit = Long.MAX_VALUE;
        IndexedStorages.transferFromNetwork(grid, null, target, SOURCE);
        assertNull(target.pending);
        assertEquals(8193, target.amount);
        assertEquals(0, next.amount);
    }

    @Test
    void onlyUnreturnedPartIsBufferedWhenExtractionFillsTheTarget() {
        var target = new BufferedStore(0, 3);
        var origin = new Store(3, 2) {
            @Override
            public long extract(AEKey key, long amount, Actionable mode, IActionSource source) {
                target.limit = 0;
                return super.extract(key, amount, mode, source);
            }
        };
        IndexedStorages.transferFromNetwork(grid(origin), null, target, SOURCE);
        assertEquals(2, origin.amount);
        assertEquals(0, target.amount);
        assertEquals(new GenericStack(FLUID, 1), target.pending);
    }

    @Test
    void legacyTargetExposesUnreturnedStackToCaller() {
        var origin = new Store(10, 2);
        var target = new Store(0, 3);
        var failure = assertThrows(IndexedStorages.UnreturnedStackException.class,
                () -> IndexedStorages.transferFromNetwork(grid(origin), null, target, 1.0, SOURCE));
        assertEquals(new GenericStack(FLUID, 5), failure.remainder);
        assertEquals(10, origin.amount + target.amount + failure.remainder.amount());
    }

    private static IGrid grid(Store... stores) {
        IStorageProvider provider = mounts -> {
            for (var store : stores) mounts.mount(store);
        };
        var loader = IndexedStoragesTest.class.getClassLoader();
        var node = (IGridNode) Proxy.newProxyInstance(loader, new Class<?>[] { IGridNode.class }, (obj, method, args) -> switch (method.getName()) {
            case "isActive" -> true;
            case "getService" -> provider;
            default -> throw new AssertionError(method);
        });
        return (IGrid) Proxy.newProxyInstance(loader, new Class<?>[] { IGrid.class }, (obj, method, args) -> {
            if (method.getName().equals("getNodes")) return List.of(node);
            throw new AssertionError(method);
        });
    }

    private static class BufferedStore extends Store implements IndexedStorages.TransferTarget {
        GenericStack pending;

        BufferedStore(long amount, long limit) {
            super(amount, limit);
        }

        @Override
        public GenericStack getPendingTransfer() {
            return pending;
        }

        @Override
        public void setPendingTransfer(GenericStack stack) {
            pending = stack;
        }
    }

    private static class Store implements MEStorage {
        long amount;
        long limit;

        Store(long amount, long limit) {
            this.amount = amount;
            this.limit = limit;
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            out.add(FLUID, amount);
        }

        @Override
        public long extract(AEKey key, long requested, Actionable mode, IActionSource source) {
            assertSame(FLUID, key);
            assertEquals(Actionable.MODULATE, mode);
            assertTrue(requested <= amount);
            amount -= requested;
            return requested;
        }

        @Override
        public long insert(AEKey key, long requested, Actionable mode, IActionSource source) {
            assertSame(FLUID, key);
            if (mode == Actionable.SIMULATE) return requested;
            long accepted = Math.min(limit, requested);
            amount += accepted;
            return accepted;
        }

        @Override
        public boolean supportsKeyType(AEKeyType<?> type) {
            return true;
        }

        @Override
        public int operationTime() {
            return 1;
        }

        @Override
        public Component getDescription() {
            throw new UnsupportedOperationException();
        }
    }
}

package com.gtocore.storage;

import com.gtolib.api.ae2.storage.BigCellDataStorage;
import com.gtolib.api.ae2.storage.CellDataStorage;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyBigMap;
import appeng.api.stacks.AEKeyType;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CellUsageTest {

    private static final Key ITEM = new Key(8);
    private static final Key FLUID = new Key(8000);

    @Test
    void borrowsAcrossLowLimbWithoutLosingFluid() {
        var cell = new BigCellDataStorage();
        cell.addBytes(FLUID, Long.MAX_VALUE);
        cell.addBytes(ITEM, 1);
        cell.addBytes(FLUID, -Long.MAX_VALUE);
        assertEquals(0.125, cell.getBytes());
        assertEquals(7000, cell.limitByCapacity(FLUID, Long.MAX_VALUE, 1));
        cell.addBytes(ITEM, -1);
        assertEquals(0, cell.getBytes());
    }

    @Test
    void limitsFractionalAndVeryLargeCellsBeforeRounding() {
        var cell = new CellDataStorage();
        cell.addBytes(FLUID, 139);
        assertEquals(3861, cell.limitByCapacity(FLUID, Long.MAX_VALUE, 0.5));
        cell.setBytes(0.5);
        cell.addBytes(FLUID, -1001);
        assertEquals(1001, cell.limitByCapacity(FLUID, Long.MAX_VALUE, 0.5));
        cell.setBytes(0);
        for (int i = 0; i < 8; i++) cell.addBytes(ITEM, Long.MAX_VALUE);
        assertEquals(8, cell.limitByCapacity(ITEM, Long.MAX_VALUE, 0x1.0p63));
        assertEquals(Long.MAX_VALUE, cell.limitByCapacity(ITEM, Long.MAX_VALUE, 0x1.0p64));
    }

    @Test
    void nonDivisorChannelPreservesTheLastUnit() {
        var cell = new BigCellDataStorage();
        var thirds = new Key(3);
        cell.addBytes(thirds, Long.MAX_VALUE);
        cell.addBytes(thirds, 1);
        cell.addBytes(thirds, -Long.MAX_VALUE);
        assertEquals(2, cell.limitByCapacity(thirds, Long.MAX_VALUE, 1));
        assertEquals(5333, cell.limitByCapacity(FLUID, Long.MAX_VALUE, 1));
        cell.addBytes(thirds, -1);
        assertEquals(0, cell.getBytes());
    }

    @Test
    void replacingMapRebuildsPanelAndInvalidatesChanges() {
        var cell = new BigCellDataStorage();
        var map = new AEKeyBigMap<AEKey>();
        map.set(ITEM, Long.MAX_VALUE);
        map.addTo(ITEM, 1);
        cell.setStoredMap(map);
        var keys = cell.aboveLongKeys();
        assertEquals(1, keys.size());
        assertSame(ITEM, keys.getFirst());
        assertSame(keys, cell.aboveLongKeys());
        cell.setBytes(0);
        assertSame(ITEM, cell.aboveLongKeys().getFirst());
        cell.recalculateBytes();
        cell.onAmountChanged(ITEM, -map.extractLong(ITEM, 1));
        assertTrue(cell.aboveLongKeys().isEmpty());
        var reader = new Object();
        assertFalse(cell.cache.drainChanges(reader, key -> fail()));
        assertTrue(cell.cache.drainChanges(reader, key -> fail()));
        cell.setStoredMap(null);
        assertFalse(cell.cache.drainChanges(reader, key -> fail()));
        assertEquals(0, cell.getBytes());
    }

    private static final class Key extends AEKey {

        private final AEKeyType<Key> type;

        private Key(int perByte) {
            type = new AEKeyType<>(null, Key.class, null) {

                @Override
                public int getAmountPerByte() {
                    return perByte;
                }

                @Override
                public Key readFromPacket(FriendlyByteBuf input) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public Key loadKeyFromTag(CompoundTag tag) {
                    throw new UnsupportedOperationException();
                }
            };
        }

        @Override
        public AEKeyType<Key> getType() {
            return type;
        }

        @Override
        public Object getPrimaryKey() {
            return this;
        }

        @Override
        public AEKey dropSecondary() {
            return this;
        }

        @Override
        public CompoundTag toTag() {
            throw new UnsupportedOperationException();
        }

        @Override
        public ResourceLocation getId() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void writeToPacket(FriendlyByteBuf data) {
            throw new UnsupportedOperationException();
        }

        @Override
        protected Component computeDisplayName() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void addDrops(long amount, List<ItemStack> drops, Level level, BlockPos pos) {
            throw new UnsupportedOperationException();
        }
    }
}

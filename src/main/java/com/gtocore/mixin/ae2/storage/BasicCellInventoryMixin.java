package com.gtocore.mixin.ae2.storage;

import com.gtolib.api.ae2.storage.CellDataStorage;

import com.gregtechceu.gtceu.GTCEu;

import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.config.IncludeExclude;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyLongMap;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.cells.IBasicCellItem;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.core.definitions.AEItems;
import appeng.me.cells.BasicCellInventory;
import appeng.util.ConfigInventory;
import appeng.util.prioritylist.IPartitionList;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;
import java.util.function.ObjLongConsumer;

import static com.gtolib.api.GTOValues.CELL_UUID;

@Mixin(BasicCellInventory.class)
public abstract class BasicCellInventoryMixin implements StorageCell {

    @Unique
    private static final String USED_BYTE = "byte";

    @Unique
    private static final String USED_TYPE = "type";

    @Unique
    private CellDataStorage gtolib$cache;

    @Unique
    private UUID gtolib$uuid;

    @Unique
    private int gtolib$totalbytes;

    @Unique
    private long gtolib$totalAmount;

    @Shadow(remap = false)
    @Final
    private ItemStack i;

    @Shadow(remap = false)
    @Final
    private ISaveProvider container;

    @Shadow(remap = false)
    @Final
    private IBasicCellItem cellType;

    @Shadow(remap = false)
    @Final
    private AEKeyType keyType;

    @Shadow(remap = false)
    @Final
    private boolean hasVoidUpgrade;

    @Shadow(remap = false)
    @Final
    private IPartitionList partitionList;

    @Shadow(remap = false)
    @Final
    private IncludeExclude partitionListMode;

    @Mutable
    @Shadow(remap = false)
    @Final
    private long maxItemsPerType;

    @Shadow(remap = false)
    public abstract IUpgradeInventory getUpgradesInventory();

    @Shadow(remap = false)
    public abstract ConfigInventory getConfigInventory();

    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void gtolib$init(IBasicCellItem cellType, ItemStack o, ISaveProvider container, CallbackInfo ci) {
        gtolib$totalbytes = Math.min(262144, cellType.getBytes(o));
        gtolib$totalAmount = (long) gtolib$totalbytes * keyType.getAmountPerByte();
        var upgrades = getUpgradesInventory();
        if (upgrades.isInstalled(AEItems.EQUAL_DISTRIBUTION_CARD)) {
            long maxTypes;
            boolean isFuzzy = upgrades.isInstalled(AEItems.FUZZY_CARD);
            var config = getConfigInventory();
            if (!isFuzzy && partitionListMode == IncludeExclude.WHITELIST && !config.keySet().isEmpty()) {
                maxTypes = config.keySet().size();
            } else {
                return;
            }
            long totalStorage = (long) (gtolib$totalbytes) * keyType.getAmountPerByte();
            this.maxItemsPerType = Math.max(0, (totalStorage + maxTypes - 1) / maxTypes);
        } else {
            this.maxItemsPerType = gtolib$totalAmount;
        }
    }

    @Unique
    @Nullable
    private UUID gtolib$getUUID() {
        if (this.gtolib$uuid == null) {
            var tag = i.getTag();
            if (tag != null) {
                var uuid = tag.get(CELL_UUID);
                if (uuid != null && uuid.getType() == IntArrayTag.TYPE && ((IntArrayTag) uuid).getAsIntArray().length == 4) {
                    this.gtolib$uuid = NbtUtils.loadUUID(uuid);
                }
            }
        }
        return this.gtolib$uuid;
    }

    @Unique
    @NotNull
    private AEKeyLongMap<AEKey> gtolib$getCellStoredMap() {
        // 迁移可能清空或替换表。只缓存存储对象，不能继续操作迁移前的表。
        var map = gtolib$getCellStorage().getStoredMap();
        return map == null ? AEKeyLongMap.EMPTY : map;
    }

    @Unique
    @NotNull
    private CellDataStorage gtolib$getCellStorage() {
        if (gtolib$cache != null) return gtolib$cache;
        if (GTCEu.isClientThread()) return CellDataStorage.EMPTY;
        UUID uuid = gtolib$getUUID();
        if (uuid == null) return gtolib$cache = CellDataStorage.EMPTY;
        gtolib$cache = CellDataStorage.get(uuid);
        var map = gtolib$cache.getStoredMap();
        var tag = i.getTag();
        if (map != null && tag != null) {
            tag.putLong(USED_BYTE, (long) gtolib$cache.getBytes());
            tag.putInt(USED_TYPE, map.size());
        }
        return gtolib$cache;
    }

    @Override
    public Object getResourceIdentity() {
        var storage = gtolib$getCellStorage();
        return storage == CellDataStorage.EMPTY ? null : storage;
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public long getTotalBytes() {
        return gtolib$totalbytes;
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public boolean canHoldNewItem() {
        var data = gtolib$getCellStorage();
        return data.getBytes() <= gtolib$totalbytes;
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public long getUsedBytes() {
        if (GTCEu.isClientThread()) {
            var tag = i.getTag();
            if (tag == null) return 0;
            return tag.getLong(USED_BYTE);
        }
        return (long) gtolib$getCellStorage().getBytes();
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public long getStoredItemCount() {
        return (long) gtolib$getCellStorage().getBytes();
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public long getStoredItemTypes() {
        if (GTCEu.isClientThread()) {
            var tag = i.getTag();
            if (tag == null) return 0;
            return tag.getLong(USED_TYPE);
        }
        return gtolib$getCellStoredMap().size();
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public void persist() {
        var storage = gtolib$getCellStorage();
        var map = gtolib$getCellStoredMap();
        var tag = i.getTag();
        if (tag != null) {
            tag.putLong(USED_BYTE, (long) storage.getBytes());
            tag.putInt(USED_TYPE, map.size());
        }
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    private void saveChanges() {
        if (container != null) {
            container.saveChanges();
        } else {
            persist();
        }
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public long getChangeVersion() {
        return gtolib$getCellStorage().cache.getVersion();
    }

    @Override
    public boolean drainChanges(Object reader, ObjLongConsumer<AEKey> changed) {
        var data = gtolib$getCellStorage();
        var map = gtolib$getCellStoredMap();
        return data.cache.drainChanges(reader, key -> changed.accept(key, map.getAmount(key)));
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public void getAvailableStacks(KeyCounter out) {
        var data = gtolib$getCellStorage();
        if (data == CellDataStorage.EMPTY) return;
        out.addAll(data.cache.getAvailableStacksCache());
    }

    @Override
    public KeyCounter getAvailableStacks() {
        var data = gtolib$getCellStorage();
        if (data == CellDataStorage.EMPTY) return KeyCounter.empty();
        return data.cache.getAvailableStacksCache();
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount < 1 || !keyType.contains(what)) return 0;
        if (!this.partitionList.matchesFilter(what, this.partitionListMode)) return 0;
        if (this.cellType.isBlackListed(this.i, what)) return 0;
        long inserted = innerInsert(what, amount, mode);
        return hasVoidUpgrade ? amount : inserted;
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    private long innerInsert(AEKey what, long amount, Actionable mode) {
        if (gtolib$getUUID() == null) {
            if (mode == Actionable.SIMULATE) {
                return Math.min(amount, Math.min(gtolib$totalAmount, maxItemsPerType));
            }
            UUID uuid = UUID.randomUUID();
            i.getOrCreateTag().putUUID(CELL_UUID, uuid);
            gtolib$cache = CellDataStorage.get(uuid);
        }
        var data = gtolib$getCellStorage();
        if (data == CellDataStorage.EMPTY) return 0;
        amount = data.limitByCapacity(what, amount, gtolib$totalbytes);
        if (amount < 1) return 0;
        var map = data.getStoredMap();
        if (mode == Actionable.MODULATE) {
            if (map == null) {
                map = new AEKeyLongMap<>();
                data.setStoredMap(map);
            }
            amount = map.insert(what, amount, maxItemsPerType);
            if (amount > 0) {
                data.addBytes(what, amount);
                data.markDirty(what);
                saveChanges();
            }
        } else if (maxItemsPerType < gtolib$totalAmount) {
            amount = Math.max(0L, Math.min(amount, maxItemsPerType - (map == null ? 0 : map.getAmount(what))));
        }
        return amount;
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount < 1) return 0;
        var storage = gtolib$getCellStorage();
        var map = storage.getStoredMap();
        if (map == null || map.isEmpty()) return 0;
        if (mode == Actionable.MODULATE) {
            var extract = map.extract(what, amount);
            if (extract > 0) {
                storage.addBytes(what, -extract);
                storage.markDirty(what);
                this.saveChanges();
            }
            return extract;
        } else {
            return Math.min(amount, map.getAmount(what));
        }
    }
}

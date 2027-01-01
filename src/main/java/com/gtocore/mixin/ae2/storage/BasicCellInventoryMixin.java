package com.gtocore.mixin.ae2.storage;

import com.gtolib.api.ae2.storage.CellDataStorage;

import com.gregtechceu.gtceu.GTCEu;

import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.config.IncludeExclude;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyLongMap;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.KeyCounter;
import appeng.api.stacks.KeyVisitor;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.IBasicCellItem;
import appeng.api.storage.cells.ICellWorkbenchItem;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.core.definitions.AEItems;
import appeng.items.storage.CreativeCellItem;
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
    private AEKeyLongMap<AEKey> gtocore$aeKeyMap;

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

    @Mutable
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
        // 黑名单不完整时只允许实际存入，破坏面板预检也读取同一销毁开关。
        if (hasVoidUpgrade && partitionListMode == IncludeExclude.BLACKLIST && getConfigInventory().hasUnresolvedStacks()) {
            hasVoidUpgrade = false;
        }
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
        if (gtocore$aeKeyMap == null) {
            CellDataStorage storage = gtolib$getCellStorage();
            if (storage == CellDataStorage.EMPTY) return AEKeyLongMap.EMPTY;
            gtocore$aeKeyMap = storage.getStoredMap();
            if (gtocore$aeKeyMap == null) {
                gtocore$aeKeyMap = new AEKeyLongMap<>();
                storage.setStoredMap(gtocore$aeKeyMap);
            } else {
                // 已用字节在 CellDataStorage 加载时算好，之后随插入/取出增量维护，这里直接取用，不再全表求和
                var tag = i.getTag();
                if (tag != null) {
                    tag.putLong(USED_BYTE, (long) storage.getBytes());
                    tag.putInt(USED_TYPE, storage.getStoredTypes());
                }
            }
        }
        return gtocore$aeKeyMap;
    }

    @Unique
    @NotNull
    private CellDataStorage gtolib$getCellStorage() {
        if (gtolib$cache != null) return gtolib$cache;
        if (GTCEu.isClientThread()) return CellDataStorage.EMPTY;
        UUID uuid = gtolib$getUUID();
        if (uuid == null) return gtolib$cache = CellDataStorage.EMPTY;
        return gtolib$cache = CellDataStorage.get(uuid);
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
        return !data.hasUnresolved() && data.getBytes() < gtolib$totalbytes;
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
     * @author GTO
     * @reason 多掉落预检与实际插入共用精确余量，避免先截断已用字节的小数部分。
     */
    @Overwrite(remap = false)
    public long getRemainingItemCount() {
        double usedBytes = GTCEu.isClientThread() ? getUsedBytes() : gtolib$getCellStorage().getBytes();
        return Math.max(0L, gtolib$totalAmount - (long) (usedBytes * keyType.getAmountPerByte()));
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
        gtolib$getCellStoredMap();
        return gtolib$getCellStorage().getStoredTypes();
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public void persist() {
        var storage = gtolib$getCellStorage();
        var tag = i.getTag();
        if (tag != null) {
            tag.putLong(USED_BYTE, (long) storage.getBytes());
            tag.putInt(USED_TYPE, storage.getStoredTypes());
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
        return data.cache.drainChanges(reader, key -> changed.accept(key, map == null ? 0 : map.getAmount(key)));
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
     * @author GTO
     * @reason 遍历实际存储，避免从物品 NBT 初始化另一份库存并干扰破坏面板的容量预检。
     */
    @Overwrite(remap = false)
    public boolean forEachKey(KeyVisitor visitor) {
        return gtolib$getCellStoredMap().forEachKey(visitor);
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount == 0 || !keyType.contains(what)) return 0;
        if (!this.partitionList.matchesFilter(what, this.partitionListMode)) return 0;
        if (this.cellType.isBlackListed(this.i, what)) return 0;
        // 缺失资源的字节倍率未知，恢复前只允许取出，也不能让销毁卡吞掉输入。
        if (gtolib$getCellStorage().hasUnresolved()) return 0;
        if (what instanceof AEItemKey item && item.getItem() instanceof ICellWorkbenchItem cell && item.hasTag()) {
            var stack = item.toStack();
            if (cell instanceof CreativeCellItem) {
                // 创造元件的库存只列出可解析的键，配置中暂时缺失的资源也要阻止嵌套。
                if (!cell.getConfigInventory(stack).isEmpty()) return 0;
            } else {
                var nested = StorageCells.getCellInventory(stack, null);
                if (nested != null && !nested.canFitInsideCell()) return 0;
            }
        }
        long inserted = innerInsert(what, amount, mode);
        if (!hasVoidUpgrade) return inserted;
        if (inserted == 0 && partitionList.isEmpty() && gtolib$getCellStoredMap().getAmount(what) == 0) return 0;
        return amount;
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    private long innerInsert(AEKey what, long amount, Actionable mode) {
        if (gtolib$getUUID() == null) {
            if (GTCEu.isClientThread()) return 0;
            if (mode == Actionable.SIMULATE) {
                return Math.min(amount, Math.min(gtolib$totalAmount, maxItemsPerType));
            }
            UUID uuid = UUID.randomUUID();
            i.getOrCreateTag().putUUID(CELL_UUID, uuid);
            gtolib$cache = CellDataStorage.get(uuid);
        }
        var data = gtolib$getCellStorage();
        if (data == CellDataStorage.EMPTY) return 0;
        var map = gtolib$getCellStoredMap();
        amount = Math.min(getRemainingItemCount(), amount);
        if (amount < 1) return 0;
        if (mode == Actionable.MODULATE) {
            amount = map.insert(what, amount, maxItemsPerType);
            if (amount > 0) {
                data.addBytes(what, amount);
                data.markDirty(what);
                saveChanges();
            }
        } else if (maxItemsPerType < gtolib$totalAmount) {
            amount = Math.max(0L, Math.min(amount, maxItemsPerType - map.getAmount(what)));
        }
        return amount;
    }

    /**
     * @author .
     * @reason .
     */
    @Overwrite(remap = false)
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        var map = gtolib$getCellStoredMap();
        if (mode == Actionable.MODULATE) {
            var extract = map.extract(what, amount);
            if (extract > 0) {
                var storage = gtolib$getCellStorage();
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

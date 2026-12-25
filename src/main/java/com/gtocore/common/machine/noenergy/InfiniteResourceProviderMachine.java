package com.gtocore.common.machine.noenergy;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.feature.multiblock.IParallelMachine;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IFancyUIMachine;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableInventory;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.transfer.forge.ForgeFluidAdapter;
import com.gregtechceu.gtceu.api.transfer.key.MEStorageProvider;
import com.gregtechceu.gtceu.api.transfer.key.MEStorageProviderIndex;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.trait.GridNodeHolder;
import com.gregtechceu.gtceu.uipro.LayoutStyle;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.data.SyncValue;
import com.gregtechceu.gtceu.uipro.elements.FluidSlot;
import com.gregtechceu.gtceu.uipro.elements.Form;
import com.gregtechceu.gtceu.uipro.elements.ItemSlot;
import com.gregtechceu.gtceu.uipro.elements.NumberField;
import com.gregtechceu.gtceu.uipro.elements.ScrollerView;
import com.gregtechceu.gtceu.uipro.elements.ServerList;
import com.gregtechceu.gtceu.uipro.elements.Switch;
import com.gregtechceu.gtceu.uipro.elements.ae.AEKeySlot;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;

import net.minecraft.network.chat.Component;

import appeng.api.config.Actionable;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.storage.IStorageService;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeySet;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;
import com.gto.datasynclib.blockentity.SaveToItem;
import com.gto.datasynclib.datastream.codec.StreamCodec;

import com.glodblock.github.extendedae.common.items.InfinityCell;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.function.IntFunction;

/**
 * 无限资源供应器：把已解锁的资源挂到 ME 网络当存储供应，取多少给多少、永不耗尽。
 * <p>
 * 装入 ME 无限元件解锁其中记录的物品或流体，取出最后一个对应元件后停止供应。
 */
@DataGeneratorScanned
public final class InfiniteResourceProviderMachine extends MetaMachine implements IGridConnectedMachine, MEStorage, IStorageProvider, MEStorageProvider, IFancyUIMachine {

    private static final long SUPPLY_AMOUNT = IParallelMachine.MAX_PARALLEL;
    private static final int CELL_SLOTS = UISizes.SLOTS_PER_ROW << 1;
    private static final int LEGACY_TANKS = UISizes.SLOTS_PER_ROW << 1;
    private static final int LEGACY_TANK_CAPACITY = 1000;
    private static final String PAGE_SCROLLER = "infinite_resource_provider.page";

    private static final int PRIORITY_MIN = Integer.MIN_VALUE + 1;
    private static final int PRIORITY_MAX = Integer.MAX_VALUE - 1;

    private static final Component PRIORITY = Component.translatable("gui.ae2.Priority");
    private static final Component PRIORITY_EXTRACTION_HINT = Component.translatable("gui.ae2.PriorityExtractionHint");
    private static final Component PRIORITY_INSERTION_HINT = Component.translatable("gui.ae2.PriorityInsertionHint");

    @RegisterLanguage(cn = "解锁资源", en = "Unlock Resources")
    private static final Component UNLOCK = Component.translatable("gtocore.machine.infinite_resource_provider.unlock");
    private static final Component INFINITY_CELLS = Component.translatable("item.expatternprovider.infinity_cell");
    @RegisterLanguage(cn = "取回旧版流体样机", en = "Recover Legacy Fluid Samples")
    private static final Component LEGACY_FLUIDS = Component.translatable("gtocore.machine.infinite_resource_provider.legacy_fluids");
    @RegisterLanguage(cn = "无限资源", en = "Infinite Resources")
    private static final Component RESOURCES = Component.translatable("gtocore.machine.infinite_resource_provider.resources");
    @RegisterLanguage(cn = "尚未解锁资源", en = "No resources unlocked")
    private static final Component NO_RESOURCES = Component.translatable("gtocore.machine.infinite_resource_provider.empty");

    @SaveToDisk
    @SaveToItem
    private final AEKeySet<AEKey> disabled = new AEKeySet<>();

    @SaveToDisk(defaultValue = "2147483646")
    @SaveToItem
    private int priority = PRIORITY_MAX;
    // 保留旧存档的槽位和字段名，方便取回已存入的样机。
    @SaveToDisk
    @SaveToItem
    private final NotifiableInventory<AEItemKey> itemSample;
    @SaveToDisk
    @SaveToItem
    private final NotifiableInventory<AEFluidKey> fluidSample;
    @SaveToDisk
    private final GridNodeHolder nodeHolder;
    @SyncToClient
    private boolean isOnline;
    private final MEStorage.AvailableStacksCache cache;
    private final AEKeySet<AEKey> unlockedKeys = new AEKeySet<>();
    private final AEKeySet<AEKey> suppliedKeys = new AEKeySet<>();
    private final ObjectArrayList<AEKey> suppliedOrder = new ObjectArrayList<>();
    private final ObjectArrayList<AEKey> resourceOrder = new ObjectArrayList<>();
    private int resourceRevision;

    public InfiniteResourceProviderMachine(MetaMachineBlockEntity holder) {
        super(holder);
        this.cache = new MEStorage.AvailableStacksCache(this::addSupplied);
        this.cache.setTickUpdate(false);
        this.nodeHolder = new GridNodeHolder(this);
        this.itemSample = NotifiableInventory.items(this, CELL_SLOTS, IO.NONE, IO.BOTH)
                .setFilter(key -> key instanceof AEItemKey item && item.getItem() instanceof InfinityCell);
        this.fluidSample = NotifiableInventory.fluids(this, LEGACY_TANKS, LEGACY_TANK_CAPACITY, IO.NONE, IO.OUT)
                .setFilter(key -> false);
        this.itemSample.addChangedListener(this::onSuppliedChanged);
        getMainNode().addService(IStorageProvider.class, this);
    }

    @Override
    public MEStorage getStorageCap(net.minecraft.core.Direction side) {
        return this;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (isRemote()) return;
        rebuildSupplied();
        MEStorageProviderIndex.add(getLevel(), this);
    }

    @Override
    public void onUnload() {
        MEStorageProviderIndex.remove(getLevel(), this);
        super.onUnload();
    }

    private void onSuppliedChanged() {
        if (isRemote()) return;
        rebuildSupplied();
        var grid = getMainNode().getGrid();
        if (grid != null) {
            IStorageService storage = grid.getStorageService();
            if (storage != null) storage.invalidateCache();
        }
        onChanged();
    }

    private void rebuildSupplied() {
        resourceOrder.clear();
        unlockedKeys.clear();
        suppliedKeys.clear();
        suppliedOrder.clear();
        var storage = itemSample.storage;
        for (int i = 0; i < storage.size(); i++) {
            var item = storage.keyAt(i);
            if (item == null || storage.amountAt(i) <= 0 || !(item.getItem() instanceof InfinityCell cell)) continue;
            var resource = cell.getRecord(item.getReadOnlyStack());
            if (!supportsKeyType(resource.getType()) || !unlockedKeys.add(resource)) continue;
            resourceOrder.add(resource);
            if (disabled.containKey(resource)) continue;
            suppliedKeys.add(resource);
            suppliedOrder.add(resource);
        }
        resourceRevision++;
        cache.markAsDirty();
    }

    private void setSupplied(AEKey key, boolean supplied) {
        if (isRemote() || !unlockedKeys.containKey(key)) return;
        if (supplied ? !disabled.remove(key) : !disabled.add(key)) return;
        onSuppliedChanged();
    }

    private int getPriority() {
        return priority;
    }

    /// 换优先级要重新挂一次存储
    private void setPriority(int value) {
        if (value == priority) return;
        priority = value;
        if (!isRemote()) IStorageProvider.requestUpdate(getMainNode());
        onChanged();
    }

    private void addSupplied(KeyCounter out) {
        for (int i = 0; i < suppliedOrder.size(); i++) {
            out.add(suppliedOrder.get(i), SUPPLY_AMOUNT);
        }
    }

    // ==================== ME 网络 ====================

    @Override
    public IManagedGridNode getMainNode() {
        return nodeHolder.getMainNode();
    }

    @Override
    public boolean isOnline() {
        return isOnline;
    }

    @Override
    public void setOnline(boolean online) {
        isOnline = online;
    }

    @Override
    public void mountInventories(IStorageMounts storageMounts) {
        storageMounts.mount(this, priority);
    }

    @Override
    public Component getDescription() {
        return getDefinition().asItem().getDescription();
    }

    @Override
    public boolean isInfinite() {
        return true;
    }

    @Override
    public boolean supportsKeyType(AEKeyType<?> aeKeyType) {
        return aeKeyType == AEKeyTypes.ITEMS || aeKeyType == AEKeyTypes.FLUIDS;
    }

    @Override
    public int operationTime() {
        return 1;
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        return amount > 0 && suppliedKeys.containKey(what) ? amount : 0;
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        return amount > 0 && suppliedKeys.containKey(what) ? amount : 0;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        out.addAll(cache.getAvailableStacksCache());
    }

    @Override
    public KeyCounter getAvailableStacks() {
        return cache.getAvailableStacksCache();
    }

    @Override
    public Widget createUIWidget() {
        var page = Form.page();
        page.addChild(Form.numberRow(PRIORITY, NumberField.ofInt(LayoutStyle.AUTO, this::getPriority, this::setPriority, PRIORITY_MIN, PRIORITY_MAX),
                PRIORITY_EXTRACTION_HINT, PRIORITY_INSERTION_HINT));
        var unlock = Form.section(UNLOCK);
        unlock.addChild(Form.label(INFINITY_CELLS));
        addSlots(unlock, CELL_SLOTS, i -> ItemSlot.of(itemSample.storage, i));
        var legacyFluids = Form.section(LEGACY_FLUIDS);
        var tanks = new ForgeFluidAdapter(fluidSample.storage);
        addSlots(legacyFluids, LEGACY_TANKS, i -> FluidSlot.of(tanks, i, true, false));
        legacyFluids.setDisplay(!isRemote() && !fluidSample.storage.isEmpty());
        page.addSyncValue(SyncValue.ofBool(() -> !fluidSample.storage.isEmpty()).onChanged(legacyFluids::setDisplay));
        var resources = Form.section(RESOURCES);
        resources.addChild(ServerList.of(StreamCodec.of(AEKey::writeKey, AEKey::readKey), () -> resourceOrder, this::resourceRow)
                .version(() -> resourceRevision)
                .emptyText(NO_RESOURCES));
        page.addChildren(unlock, resources, legacyFluids);
        var scroller = ScrollerView.page(PAGE_SCROLLER, UISizes.CONTENT_WIDTH).adaptiveWidth();
        scroller.addScrollViewChild(page);
        // Let the machine window reposition the player inventory when the scroll viewport resizes.
        return Form.page().addChild(scroller);
    }

    private static void addSlots(UIElement section, int count, IntFunction<Widget> factory) {
        for (int start = 0; start < count; start += UISizes.SLOTS_PER_ROW) {
            var row = UIElement.row(UISizes.SLOT_SIZE);
            for (int i = start; i < Math.min(count, start + UISizes.SLOTS_PER_ROW); i++) {
                row.addChild(factory.apply(i));
            }
            section.addChild(row);
        }
    }

    private UIElement resourceRow(AEKey key) {
        var toggle = Switch.of(() -> suppliedKeys.containKey(key), supplied -> setSupplied(key, supplied));
        return UIElement.centeredRow(UISizes.SLOT_SIZE).addChildren(
                AEKeySlot.display(() -> key),
                Form.label(key::getDisplayName),
                toggle);
    }
}

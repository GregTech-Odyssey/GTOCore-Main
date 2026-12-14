package com.gtocore.common.machine.noenergy;

import com.gtolib.api.ae2.storage.CellDataStorage;
import com.gtolib.api.machine.feature.multiblock.IParallelMachine;
import com.gtolib.utils.RegistriesUtils;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.fancyconfigurator.ButtonConfigurator;
import com.gregtechceu.gtceu.api.machine.feature.IDropSaveMachine;
import com.gregtechceu.gtceu.api.machine.feature.IFancyUIMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableInventory;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.transfer.forge.ForgeFluidAdapter;
import com.gregtechceu.gtceu.api.transfer.key.KeyInventory;
import com.gregtechceu.gtceu.api.transfer.key.Keys;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.trait.GridNodeHolder;
import com.gregtechceu.gtceu.uipro.LayoutStyle;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.elements.FluidSlot;
import com.gregtechceu.gtceu.uipro.elements.Form;
import com.gregtechceu.gtceu.uipro.elements.ItemSlot;
import com.gregtechceu.gtceu.uipro.elements.NumberField;
import com.gregtechceu.gtceu.uipro.elements.ScrollerView;
import com.gregtechceu.gtceu.uipro.elements.StatusPanel;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.window.MachineWindow;
import com.gregtechceu.gtceu.uiwidgets.icon.WidgetIcons;
import com.gregtechceu.gtceu.uiwidgets.inventory.HatchViews;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fluids.FluidStack;

import appeng.api.config.Actionable;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.*;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import com.hepdd.gtmthings.common.item.VirtualFluidProviderBehavior;
import com.hepdd.gtmthings.common.item.VirtualItemProviderBehavior;
import com.hepdd.gtmthings.common.item.VirtualProviderData;
import com.hepdd.gtmthings.data.CustomItems;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import it.unimi.dsi.fastutil.objects.Reference2LongLinkedOpenHashMap;
import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public final class VirtualIngredientProviderMachine extends MetaMachine implements IFancyUIMachine, IDropSaveMachine, IMachineLife, MEStorage, IGridConnectedMachine, IStorageProvider {

    private static final String INVENTORY_TAG = "inventory";
    private static final String FLUID_INVENTORY_TAG = "fluid_inventory";
    private static final String SLOT_TAG = "slot";
    private static final String FLUID_TAG = "fluid";
    private static final int SLOT_COUNT = 288;
    private static final int FLUID_CAPACITY = 64000;
    private static final Component CONFIGURED = Component.translatable("gtocore.machine.virtual_ingredient_provider.configured");

    private static final int PRIORITY_MIN = Integer.MIN_VALUE + 1;
    private static final int PRIORITY_MAX = Integer.MAX_VALUE - 1;
    private static final Component PRIORITY = Component.translatable("gui.ae2.Priority");
    private static final Component PRIORITY_EXTRACTION_HINT = Component.translatable("gui.ae2.PriorityExtractionHint");
    private static final Component PRIORITY_INSERTION_HINT = Component.translatable("gui.ae2.PriorityInsertionHint");
    public static final int SUPPLY_SHIFT = 32;
    public static final long SUPPLY_SCALE = 1L << SUPPLY_SHIFT;
    private static final long MAX_REAL_SUPPLY = Long.MAX_VALUE >>> SUPPLY_SHIFT;
    private static final Item VIRTUAL_ITEM_PROVIDER = CustomItems.VIRTUAL_ITEM_PROVIDER.asItem();
    private static final Item VIRTUAL_FLUID_PROVIDER = CustomItems.VIRTUAL_FLUID_PROVIDER.asItem();
    private static final AEItemKey EMPTY_ITEM_PROVIDER = createEmptyProvider(VIRTUAL_ITEM_PROVIDER);
    private static final AEItemKey EMPTY_FLUID_PROVIDER = createEmptyProvider(VIRTUAL_FLUID_PROVIDER);

    private static AEItemKey createEmptyProvider(Item provider) {
        ItemStack stack = new ItemStack(provider);
        VirtualProviderData.setLocked(stack, true);
        return AEItemKey.of(stack);
    }

    private final CellDataStorage storage = new CellDataStorage();
    @SaveToDisk
    private final NotifiableInventory<AEItemKey> inventory;
    @SaveToDisk
    private final NotifiableInventory<AEFluidKey> fluidInventory;
    @SaveToDisk
    private final GridNodeHolder nodeHolder;
    @SaveToDisk(defaultValue = "2147483646")
    private int priority = PRIORITY_MAX;
    @SyncToClient
    private boolean isOnline;
    private int configuredSlotCount;

    public VirtualIngredientProviderMachine(MetaMachineBlockEntity holder) {
        super(holder);
        this.inventory = NotifiableInventory.items(this, SLOT_COUNT, IO.NONE, IO.BOTH);
        this.fluidInventory = NotifiableInventory.fluids(this, SLOT_COUNT, FLUID_CAPACITY, IO.NONE, IO.BOTH);
        this.nodeHolder = new GridNodeHolder(this);
        getMainNode().addService(IStorageProvider.class, this);
        storage.setStoredMap(new AEKeyLongMap<>());
        inventory.addChangedListener(this::rebuildStorage);
        fluidInventory.addChangedListener(this::rebuildStorage);
    }

    private void rebuildStorage() {
        storage.cache.markAsDirty();
        storage.getStoredMap().clear();
        storage.getStoredMap().insert(EMPTY_ITEM_PROVIDER, IParallelMachine.MAX_PARALLEL << 6);
        storage.getStoredMap().insert(EMPTY_FLUID_PROVIDER, IParallelMachine.MAX_PARALLEL << 6);
        int configured = 0;
        var items = inventory.storage;
        for (int i = 0; i < items.size(); i++) {
            var key = items.keyAt(i);
            if (key == null) continue;
            configured++;
            long count = items.amountAt(i);
            Item item = key.getItem();
            ItemStack stack;
            long realAmount;
            if (item == VIRTUAL_ITEM_PROVIDER || item == VIRTUAL_FLUID_PROVIDER) {
                if (!hasValidContent(key.getReadOnlyStack())) continue;
                stack = key.toStack(1);
                realAmount = item == VIRTUAL_FLUID_PROVIDER ? count * 1000L : count;
            } else {
                stack = VirtualItemProviderBehavior.setVirtualItem(new ItemStack(VIRTUAL_ITEM_PROVIDER), key.getReadOnlyStack());
                stack = stack.copyWithCount(1);
                realAmount = count;
            }
            VirtualProviderData.setLocked(stack, true);
            storage.getStoredMap().insert(AEItemKey.of(stack), scaleSupply(realAmount));
        }
        var fluids = fluidInventory.storage;
        for (int i = 0; i < fluids.size(); i++) {
            var key = fluids.keyAt(i);
            if (key == null) continue;
            configured++;
            ItemStack provider = VirtualFluidProviderBehavior.setVirtualFluid(
                    new ItemStack(VIRTUAL_FLUID_PROVIDER), key.getReadOnlyStack());
            VirtualProviderData.setLocked(provider, true);
            storage.getStoredMap().insert(AEItemKey.of(provider), scaleSupply(fluids.amountAt(i)));
        }
        configuredSlotCount = configured;
    }

    public static long scaleSupply(long realAmount) {
        if (realAmount <= 0) return 0;
        return realAmount >= MAX_REAL_SUPPLY ? Long.MAX_VALUE : realAmount << SUPPLY_SHIFT;
    }

    public static long realSupply(AEItemKey providerKey, long aeAmount) {
        if (aeAmount <= 0) return 0;
        if (aeAmount == Long.MAX_VALUE) return Long.MAX_VALUE;
        long fromProviders = aeAmount >>> SUPPLY_SHIFT;
        long directItems = aeAmount & (SUPPLY_SCALE - 1);
        if (directItems > 0 && providerKey.getItem() == VIRTUAL_FLUID_PROVIDER) {
            directItems = directItems > Long.MAX_VALUE / 1000L ? Long.MAX_VALUE : directItems * 1000L;
        }
        return fromProviders > Long.MAX_VALUE - directItems ? Long.MAX_VALUE : fromProviders + directItems;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        rebuildStorage();
    }

    @Override
    public Widget createMainPage(FancyMachineUIWidget widget) {
        if (widget instanceof MachineWindow window) window.setInventoryGutter(ScrollerView.SCROLL_BAR_SPACE);
        return createUIWidget();
    }

    @Override
    public Widget createUIWidget() {
        var tanks = new ForgeFluidAdapter(fluidInventory.storage);
        var grid = UIElement.column(UISizes.SLOTS_PER_ROW * UISizes.SLOT_SIZE);
        for (int start = 0; start < SLOT_COUNT; start += UISizes.SLOTS_PER_ROW) {
            var items = UIElement.row(UISizes.SLOT_SIZE);
            var fluids = UIElement.row(UISizes.SLOT_SIZE);
            for (int i = start; i < Math.min(SLOT_COUNT, start + UISizes.SLOTS_PER_ROW); i++) {
                items.addChild(ItemSlot.of(inventory.storage, i));
                fluids.addChild(FluidSlot.of(tanks, i, true, true));
            }
            grid.addChild(items);
            grid.addChild(fluids);
        }
        int height = HatchViews.MAX_GRID_ROWS * UISizes.SLOT_SIZE;
        var scroller = new ScrollerView("virtual_ingredient_provider.slots", UISizes.CONTENT_WIDTH, height).adaptiveWidth().setAdaptiveHeight(height);
        scroller.addScrollViewChild(grid);
        var status = new StatusPanel();
        status.addLine(CONFIGURED, new ConfiguredText());
        var page = HatchViews.page(scroller, status);
        page.addChild(Form.numberRow(PRIORITY, NumberField.ofInt(LayoutStyle.AUTO, this::getPriority, this::setPriority, PRIORITY_MIN, PRIORITY_MAX),
                PRIORITY_EXTRACTION_HINT, PRIORITY_INSERTION_HINT));
        return page;
    }

    private int getPriority() {
        return priority;
    }

    private void setPriority(int value) {
        if (value == priority) return;
        priority = value;
        if (!isRemote()) IStorageProvider.requestUpdate(getMainNode());
        onChanged();
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        IFancyUIMachine.super.attachConfigurators(configuratorPanel);
        configuratorPanel.attachConfigurators(new ButtonConfigurator(WidgetIcons.SORT, clickData -> {
            if (!clickData.isRemote) sortInventory(inventory.storage);
        }).setTooltips(List.of(Component.translatable("gtceu.gui.inventory.sort"))));
    }

    private static void sortInventory(KeyInventory<AEItemKey> storage) {
        var totals = new Reference2LongLinkedOpenHashMap<AEItemKey>();
        int size = storage.size();
        for (int i = 0; i < size; i++) {
            var key = storage.keyAt(i);
            if (key != null) totals.addTo(key, storage.amountAt(i));
        }
        var keys = new ArrayList<>(totals.keySet());
        keys.sort(Comparator.comparing((AEItemKey key) -> RegistriesUtils.getIdLocation(key.getItem()))
                .thenComparing(key -> Objects.toString(key.getTag(), "")));
        int slot = 0;
        for (var key : keys) {
            long left = totals.getLong(key);
            long limit = Math.max(1, storage.limitFor(key));
            while (left > 0 && slot < size) {
                long n = Math.min(left, limit);
                storage.set(slot++, key, n);
                left -= n;
            }
        }
        while (slot < size) {
            storage.set(slot++, null, 0);
        }
    }

    void addMigratedProviders() {
        for (var provider : new ItemStack[] { new ItemStack(VIRTUAL_ITEM_PROVIDER), new ItemStack(VIRTUAL_FLUID_PROVIDER) }) {
            var key = AEItemKey.of(provider);
            if (inventory.storage.insert(key, 1, false) == 0) Block.popResource(getLevel(), getPos(), provider);
        }
    }

    private final class ConfiguredText implements Supplier<Component> {

        private int count = -1;
        private Component text = Component.empty();

        @Override
        public Component get() {
            if (configuredSlotCount != count) {
                count = configuredSlotCount;
                text = Component.literal(count + " / " + (SLOT_COUNT << 1));
            }
            return text;
        }
    }

    @Override
    public void onMachineRemoved() {
        clearInventory(inventory.storage);
    }

    @Override
    public boolean saveBreak() {
        return !fluidInventory.isEmpty();
    }

    @Override
    public boolean savePickClone() {
        return false;
    }

    @Override
    public void loadFromItem(CompoundTag tag) {
        loadLegacyInventory(tag);
        ListTag fluids = tag.getList(FLUID_INVENTORY_TAG, Tag.TAG_COMPOUND);
        var tanks = fluidInventory.storage;
        for (int i = 0; i < fluids.size(); i++) {
            CompoundTag entry = fluids.getCompound(i);
            int slot = entry.getInt(SLOT_TAG);
            if (slot >= 0 && slot < tanks.size() && entry.get(FLUID_TAG) instanceof CompoundTag fluidTag) {
                var fluid = FluidStack.loadFluidStackFromNBT(fluidTag);
                tanks.set(slot, Keys.fluid(fluid), fluid.getAmount());
            }
        }
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private void loadLegacyInventory(CompoundTag tag) {
        var inventoryTag = tag.get(INVENTORY_TAG);
        if (inventoryTag == null) return;
        inventory.storage.deserializeNBT(inventoryTag);
        inventory.storage.notifyChanged();
    }

    @Override
    public void saveToItem(CompoundTag tag) {
        if (!fluidInventory.isEmpty()) {
            ListTag fluids = new ListTag();
            var tanks = fluidInventory.storage;
            for (int i = 0; i < tanks.size(); i++) {
                var key = tanks.keyAt(i);
                if (key == null) continue;
                CompoundTag entry = new CompoundTag();
                entry.putInt(SLOT_TAG, i);
                entry.put(FLUID_TAG, Keys.toFluidStack(key, tanks.amountAt(i)).writeToNBT(new CompoundTag()));
                fluids.add(entry);
            }
            tag.put(FLUID_INVENTORY_TAG, fluids);
        }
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
    public boolean isInfinite() {
        return true;
    }

    @Override
    public boolean supportsKeyType(AEKeyType<?> aeKeyType) {
        return aeKeyType == AEKeyTypes.ITEMS;
    }

    @Override
    public int operationTime() {
        return 1;
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount > 0 && what instanceof AEItemKey itemKey && isVirtualProvider(itemKey)) {
            ItemStack stack = itemKey.getReadOnlyStack();
            if (!hasValidContent(stack)) return 0;
            if (VirtualProviderData.isLocked(stack)) return amount;
            int offeredAmount = (int) Math.min(amount, Integer.MAX_VALUE);
            return inventory.storage.insert(itemKey, offeredAmount, mode.isSimulate());
        }
        return 0;
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (amount > 0 && what instanceof AEItemKey itemKey && isVirtualProvider(itemKey)) {
            long stored = storage.getStoredMap().getLong(itemKey);
            if (stored > 0) return Math.min(amount, stored);
        }
        return 0;
    }

    private static boolean isVirtualProvider(AEItemKey key) {
        Item item = key.getItem();
        return item == VIRTUAL_ITEM_PROVIDER || item == VIRTUAL_FLUID_PROVIDER;
    }

    private static boolean hasValidContent(ItemStack stack) {
        Item item = stack.getItem();
        if (item == VIRTUAL_ITEM_PROVIDER) {
            return !VirtualItemProviderBehavior.getVirtualItem(stack).isEmpty();
        } else if (item == VIRTUAL_FLUID_PROVIDER) {
            return !VirtualFluidProviderBehavior.getVirtualFluid(stack).isEmpty();
        }
        return false;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        out.addAll(storage.cache.getAvailableStacksCache());
    }

    @Override
    public KeyCounter getAvailableStacks() {
        return storage.cache.getAvailableStacksCache();
    }
}

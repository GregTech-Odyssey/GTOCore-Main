package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.api.data.Algae;
import com.gtocore.common.data.GTOTickTimeMonitors;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEFluidList;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEItemList;
import com.gtocore.common.machine.multiblock.part.ae.widget.AELimitFluidConfigWidget;
import com.gtocore.common.machine.multiblock.part.ae.widget.AELimitItemConfigWidget;

import com.gtolib.api.ae2.storage.BigCellDataStorage;
import com.gtolib.api.ae2.storage.CellDataStorage;
import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.part.AmountConfigurationPartMachine;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfiguratorButton;
import com.gregtechceu.gtceu.api.machine.ConditionalSubscriptionHandler;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.misc.TickTimeMonitor;
import com.gregtechceu.gtceu.api.transfer.key.MEStorageProvider;
import com.gregtechceu.gtceu.api.transfer.key.MEStorageProviderIndex;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.IGridConnectedMachine;
import com.gregtechceu.gtceu.integration.ae2.machine.trait.GridNodeHolder;
import com.gregtechceu.gtceu.integration.ae2.slot.IConfigurableSlot;
import com.gregtechceu.gtceu.uipro.LayoutStyle;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.elements.Button;
import com.gregtechceu.gtceu.uipro.elements.Form;
import com.gregtechceu.gtceu.uipro.elements.NumberField;
import com.gregtechceu.gtceu.uipro.elements.Switch;
import com.gregtechceu.gtceu.uipro.elements.TextLine;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uipro.window.MachineWindow;
import com.gregtechceu.gtceu.uipro.window.Popup;
import com.gregtechceu.gtceu.uiwidgets.icon.WidgetIcons;

import net.minecraft.network.chat.Component;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.*;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import com.lowdragmc.lowdraglib.gui.widget.Widget;
import lombok.Getter;
import lombok.Setter;

import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.function.ObjLongConsumer;

@DataGeneratorScanned
public abstract class StorageAccessPartMachine extends AmountConfigurationPartMachine implements IMachineLife, MEStorage, IGridConnectedMachine, IStorageProvider, MEStorageProvider {

    /** tick 耗时监控（只有被 Jade 查看时才计时）。 */
    private TickTimeMonitor meStorageMonitor = holder.monitorTick(GTOTickTimeMonitors.ME_STORAGE, this::tickUpdate);

    public static StorageAccessPartMachine create(MetaMachineBlockEntity holder) {
        return new StorageAccessPartMachine.LONG(holder);
    }

    public static StorageAccessPartMachine createBig(MetaMachineBlockEntity holder) {
        return new StorageAccessPartMachine.Big(holder);
    }

    public static StorageAccessPartMachine createIO(MetaMachineBlockEntity holder) {
        return new StorageAccessPartMachine.IO(holder);
    }

    public static StorageAccessPartMachine createAlgae(MetaMachineBlockEntity holder) {
        return new StorageAccessPartMachine.AlgaeAccessHatch(holder);
    }

    public static StorageAccessPartMachine createConfigurable(MetaMachineBlockEntity holder) {
        return new StorageAccessPartMachine.Configurable(holder);
    }

    /// 存储转移（文案与 ME 磁盘箱子共用，注册在 MachineLang）
    private static final Component LANG_TRANSFER = Component.translatable("gtocore.machine.storage_transfer");
    private static final Component LANG_TRANSFER_TOOLTIP = Component.translatable("gtocore.machine.storage_transfer.tooltip");

    private static final Component PRIORITY = Component.translatable("gui.ae2.Priority");
    private static final Component PRIORITY_EXTRACTION_HINT = Component.translatable("gui.ae2.PriorityExtractionHint");
    private static final Component PRIORITY_INSERTION_HINT = Component.translatable("gui.ae2.PriorityInsertionHint");

    int counter;
    @Setter
    boolean check;
    boolean dirty = false;

    @Setter
    @Getter
    @SaveToDisk
    double capacity;
    @Setter
    @SaveToDisk
    boolean isInfinite;
    @SyncToClient
    boolean isOnline;
    @SaveToDisk
    public UUID uuid;

    @SaveToDisk
    private final GridNodeHolder nodeHolder;
    private final ConditionalSubscriptionHandler tickSubs;

    StorageAccessPartMachine(MetaMachineBlockEntity holder) {
        super(holder, GTValues.HV, Integer.MIN_VALUE + 1, Integer.MAX_VALUE - 1);
        this.nodeHolder = new GridNodeHolder(this);
        getMainNode().addService(IStorageProvider.class, this);
        tickSubs = new ConditionalSubscriptionHandler(this, meStorageMonitor, 0, () -> true);
        current = 0;
    }

    private static final long PRIORITY_MIN = Integer.MIN_VALUE + 1L;
    private static final long PRIORITY_MAX = Integer.MAX_VALUE - 1L;

    @Override
    public MEStorage getStorageCap(net.minecraft.core.Direction side) {
        return this;
    }

    @Override
    public Widget createMainPage(FancyMachineUIWidget widget) {
        if (widget instanceof MachineWindow window) registerPopups(window);
        return MEPartUI.mainPage(this::isOnline, getTitle(), widget, buildPage());
    }

    /** 注册本仓用到的弹出面板；外壳是 {@link MachineWindow} 时才会调用，覆写时先调用 super。 */
    protected void registerPopups(MachineWindow window) {}

    @Override
    public Widget createUIWidget() {
        return buildPage();
    }

    UIElement buildPage() {
        var section = UIElement.section();
        section.addChild(Form.numberRow(PRIORITY, NumberField.ofLong(LayoutStyle.AUTO, this::getCurrent, this::setPriority, PRIORITY_MIN, PRIORITY_MAX),
                PRIORITY_EXTRACTION_HINT, PRIORITY_INSERTION_HINT));
        addTransferButton(section);
        return Form.page().addChild(section);
    }

    final void addTransferButton(UIElement section) {
        var button = Button.text(UISizes.BUTTON_WIDTH, LANG_TRANSFER)
                .setOnServerClick(this::transferFromNetwork);
        button.tooltips(LANG_TRANSFER_TOOLTIP);
        section.addChild(button);
    }

    private void transferFromNetwork() {
        if (isRemote() || uuid == null || !isOnline) return;
        var grid = getMainNode().getGrid();
        if (grid == null) return;
        IndexedStorages.transferFromNetwork(grid, this, this, isInfinite ? Double.POSITIVE_INFINITY : capacity - getBytes(), IActionSource.ofMachine(this));
        onChanged();
    }

    private void setPriority(long priority) {
        current = Math.clamp(priority, PRIORITY_MIN, PRIORITY_MAX);
        onAmountChange(current);
        onChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        tickSubs.initialize(getLevel());
        MEStorageProviderIndex.add(getLevel(), this);
    }

    @Override
    public void onUnload() {
        flushPendingChanges();
        MEStorageProviderIndex.remove(getLevel(), this);
        super.onUnload();
        tickSubs.unsubscribe();
    }

    @Override
    protected long getCurrent() {
        return current;
    }

    @Override
    protected void onAmountChange(long amount) {
        IStorageProvider.requestUpdate(getMainNode());
    }

    abstract void flushPendingChanges();

    abstract void tickUpdate();

    public abstract void setUUID(UUID uuid);

    public abstract int getTypes();

    public abstract double getBytes();

    public boolean hasUnlimitedCapacity() {
        return isInfinite;
    }

    @Override
    public boolean supportsKeyType(AEKeyType<?> aeKeyType) {
        return true;
    }

    @Override
    public void mountInventories(IStorageMounts storageMounts) {
        if (uuid == null) return;
        storageMounts.mount(this, (int) current);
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
    public void setOnline(final boolean isOnline) {
        this.isOnline = isOnline;
    }

    @Override
    public boolean isOnline() {
        return this.isOnline;
    }

    private static class LONG extends StorageAccessPartMachine {

        private CellDataStorage dataStorage;

        private LONG(MetaMachineBlockEntity holder) {
            super(holder);
        }

        @Override
        public Object getResourceIdentity() {
            return getCellStorage();
        }

        @Override
        public void setUUID(UUID uuid) {
            flushPendingChanges();
            this.uuid = uuid;
            dataStorage = null;
            IStorageProvider.requestUpdate(getMainNode());
        }

        @Override
        public int getTypes() {
            return dataStorage == null ? 0 : dataStorage.getStoredTypes();
        }

        @Override
        public double getBytes() {
            if (dataStorage == null) return 0;
            return dataStorage.getBytes();
        }

        @Override
        void flushPendingChanges() {
            if (dirty) {
                dataStorage.setSaveDirty();
                dirty = false;
            }
        }

        void tickUpdate() {
            flushPendingChanges();
            if (uuid == null || capacity == 0 || !isOnline) return;
            if (!check) {
                counter++;
                if (counter > 600) {
                    counter = 0;
                    capacity = 0;
                    setUUID(null);
                    isInfinite = false;
                }
            }
        }

        @Override
        public long getSharedItemCapacity() {
            var data = getCellStorage();
            if (data == CellDataStorage.EMPTY) return 0;
            if (isInfinite) return Long.MAX_VALUE;
            if (data.hasUnresolved()) return 0;
            return IndexedStorages.limitByBytes(Long.MAX_VALUE, capacity - data.getBytes(), AEKeyTypes.ITEMS.getAmountPerByte());
        }

        protected CellDataStorage getCellStorage() {
            if (dataStorage != null) return dataStorage;
            if (uuid == null || isRemote()) return CellDataStorage.EMPTY;
            dataStorage = CellDataStorage.get(uuid);
            return dataStorage;
        }

        @Override
        public long getChangeVersion() {
            return getCellStorage().cache.getVersion();
        }

        @Override
        public boolean drainChanges(Object reader, ObjLongConsumer<AEKey> changed) {
            var data = getCellStorage();
            var map = data.getStoredMap();
            return data.cache.drainChanges(reader, key -> changed.accept(key, map == null ? 0 : map.getAmount(key)));
        }

        @Override
        public int operationTime() {
            return 1;
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            return insertLimited(what, amount, mode, Long.MAX_VALUE);
        }

        final long insertLimited(AEKey what, long amount, Actionable mode, long limit) {
            if (amount == 0 || uuid == null) return 0;
            var data = getCellStorage();
            if (data == CellDataStorage.EMPTY) return 0;
            if (!isInfinite) {
                if (data.hasUnresolved()) return 0;
                double free = capacity - data.getBytes();
                if (amount > free) amount = IndexedStorages.limitByBytes(amount, free, what.getAmountPerByte());
            }
            if (amount < 1) return 0;
            var map = data.getStoredMap();
            if (mode == Actionable.SIMULATE) {
                long stored = map == null ? 0 : map.getAmount(what);
                return stored >= limit ? 0 : Math.min(amount, limit - stored);
            }
            if (map == null) {
                map = new AEKeyLongMap<>();
                data.setStoredMap(map);
            }
            long inserted = map.insert(what, amount, limit);
            if (inserted > 0) {
                data.addBytes(what, inserted);
                data.markChanged(what);
                dirty = true;
            }
            return inserted;
        }

        void rollbackExtract(AEKey what, long amount) {
            if (amount <= 0 || uuid == null) return;
            var data = getCellStorage();
            if (data == CellDataStorage.EMPTY) return;
            var map = data.getStoredMap();
            if (map == null) {
                map = new AEKeyLongMap<>();
                data.setStoredMap(map);
            }
            map.insert(what, amount);
            data.addBytes(what, amount);
            data.markChanged(what);
            dirty = true;
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            var data = getCellStorage();
            if (data == CellDataStorage.EMPTY) return 0;
            var map = data.getStoredMap();
            if (map == null) return 0;
            if (mode == Actionable.MODULATE) {
                var extract = map.extract(what, amount);
                if (extract > 0) {
                    data.addBytes(what, -extract);
                    data.markChanged(what);
                    dirty = true;
                }
                return extract;
            } else {
                return Math.min(amount, map.getAmount(what));
            }
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            var data = getCellStorage();
            if (data == CellDataStorage.EMPTY) return;
            out.addAll(data.cache.getAvailableStacksCache());
        }

        @Override
        public KeyCounter getAvailableStacks() {
            var data = getCellStorage();
            if (data == CellDataStorage.EMPTY) return KeyCounter.empty();
            return data.cache.getAvailableStacksCache();
        }
    }

    private static class IO extends LONG implements IControllable {

        @SaveToDisk(defaultValue = "false")
        private boolean isWorkingEnabled;
        @SaveToDisk(defaultValue = "false")
        private boolean export;
        @SaveToDisk(defaultValue = "33554432")
        private long rate = 33554432L;

        private final IActionSource mySrc;
        IFancyConfiguratorButton.Toggle toggle;

        private IO(MetaMachineBlockEntity holder) {
            super(holder);
            mySrc = IActionSource.ofMachine(this);
        }

        /** 页面：传输速率（每次最多搬运多少）。 */
        @Override
        UIElement buildPage() {
            var section = UIElement.section();
            section.addChild(Form.numberRow(LANG_RATE_SETTING, MEPatternPartUI.longField(0, () -> rate, value -> {
                rate = value;
                onChanged();
            }, 0L)));
            addTransferButton(section);
            return Form.page().addChild(section);
        }

        @Override
        public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
            super.attachConfigurators(configuratorPanel);
            configuratorPanel.attachConfigurators(toggle = new IFancyConfiguratorButton.Toggle(
                    WidgetIcons.IMPORT,

                    WidgetIcons.EXPORT,
                    () -> export,
                    (cd, b) -> export = b

            ));
            if (isRemote()) {
                toggle.setTooltipsSupplier((export) -> Collections.singletonList(export ?
                        Component.translatable(LANG_EXPORT) :
                        Component.translatable(LANG_IMPORT)));
            }
        }

        @Override
        public boolean isWorkingEnabled() {
            return isWorkingEnabled;
        }

        @Override
        public void setWorkingEnabled(boolean isWorkingAllowed) {
            isWorkingEnabled = isWorkingAllowed;
        }

        /// do not allow insertion when exporting and working enabled
        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            return (export && isWorkingEnabled) ? 0 : super.insert(what, amount, mode, source);
        }

        /// do not allow extraction when importing and working enabled
        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            return (!export && isWorkingEnabled) ? 0 : super.extract(what, amount, mode, source);
        }

        @Override
        void tickUpdate() {
            super.tickUpdate();
            if (!this.getMainNode().isActive() || !isWorkingEnabled) {
                return;
            }

            // check if the controller has any other storage parts than this one
            if (this.controllers.isEmpty() || Arrays.stream(getController().getParts(StorageAccessPartMachine.class)).anyMatch(
                    p -> p != this)) {
                isWorkingEnabled = false;
                return;
            }

            var grid = getMainNode().getGrid();
            if (grid == null) {
                isWorkingEnabled = false;
                return;
            }

            transferContents(grid);
        }

        private void transferContents(IGrid grid) {
            if (rate <= 0) return;
            var networkInv = grid.getStorageService().getInventory();
            long operationsLeft = rate;

            KeyCounter srcList;
            MEStorage src, destination;
            if (export) {
                src = this;
                srcList = this.getAvailableStacks();
                destination = networkInv;
            } else {
                src = networkInv;
                srcList = grid.getStorageService().getCachedInventory();
                destination = this;
            }

            var energy = grid.getEnergyService();
            boolean didStuff;

            do {
                didStuff = false;

                for (var srcEntry : srcList) {
                    var totalStackSize = srcEntry.getLongValue();
                    if (totalStackSize > 0) {
                        var what = srcEntry.getKey();
                        int perOperation = what.getAmountPerOperation();
                        long requested = operationsLeft > Long.MAX_VALUE / perOperation ? totalStackSize : Math.min(totalStackSize, operationsLeft * perOperation);
                        var possible = destination.insert(what, requested, Actionable.SIMULATE, this.mySrc);

                        if (possible > 0) {
                            possible = src.extract(what, possible, Actionable.MODULATE, this.mySrc);
                            if (possible > 0) {
                                var inserted = StorageHelper.poweredInsert(energy, destination, what, possible, this.mySrc);

                                if (inserted < possible) {
                                    if (export) {
                                        rollbackExtract(what, possible - inserted);
                                    } else {
                                        src.insert(what, possible - inserted, Actionable.MODULATE, this.mySrc);
                                    }
                                }

                                if (inserted > 0) {
                                    operationsLeft -= Math.ceilDiv(inserted, perOperation);
                                    didStuff = true;
                                }

                                break;
                            }
                        }
                    }
                }
            } while (operationsLeft > 0 && didStuff);
            isWorkingEnabled = didStuff;
        }
    }

    public static final class Big extends StorageAccessPartMachine {

        private BigCellDataStorage dataStorage;

        private Big(MetaMachineBlockEntity holder) {
            super(holder);
        }

        @Override
        public Object getResourceIdentity() {
            return getCellStorage();
        }

        @Override
        public void setUUID(UUID uuid) {
            flushPendingChanges();
            this.uuid = uuid;
            dataStorage = null;
            IStorageProvider.requestUpdate(getMainNode());
        }

        @Override
        public int getTypes() {
            return dataStorage == null ? 0 : dataStorage.getStoredTypes();
        }

        @Override
        public double getBytes() {
            if (dataStorage == null) return 0;
            return dataStorage.getBytes();
        }

        @Override
        void flushPendingChanges() {
            if (dirty) {
                dataStorage.setSaveDirty();
                dirty = false;
            }
        }

        void tickUpdate() {
            flushPendingChanges();
            if (uuid == null || capacity == 0 || !isOnline) return;
            if (!check) {
                counter++;
                if (counter > 600) {
                    counter = 0;
                    capacity = 0;
                    setUUID(null);
                    isInfinite = false;
                }
            }
        }

        @Override
        public long getSharedItemCapacity() {
            var data = getCellStorage();
            if (data == BigCellDataStorage.EMPTY) return 0;
            if (isInfinite) return Long.MAX_VALUE;
            if (data.hasUnresolved()) return 0;
            return IndexedStorages.limitByBytes(Long.MAX_VALUE, capacity - data.getBytes(), AEKeyTypes.ITEMS.getAmountPerByte());
        }

        public BigCellDataStorage getCellStorage() {
            if (dataStorage != null) return dataStorage;
            if (uuid == null || isRemote()) return BigCellDataStorage.EMPTY;
            dataStorage = BigCellDataStorage.get(uuid);
            return dataStorage;
        }

        @Override
        public int operationTime() {
            return 2;
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            if (amount == 0 || uuid == null) return 0;
            var data = getCellStorage();
            if (data == BigCellDataStorage.EMPTY) return 0;
            if (!isInfinite) {
                if (data.hasUnresolved()) return 0;
                double free = capacity - data.getBytes();
                if (amount > free) amount = IndexedStorages.limitByBytes(amount, free, what.getAmountPerByte());
            }
            if (amount < 1) return 0;
            if (mode == Actionable.MODULATE) {
                var map = data.getStoredMap();
                if (map == null) {
                    map = new AEKeyBigMap<>();
                    data.setStoredMap(map);
                }
                amount = map.addTo(what, amount);
                if (amount > 0) data.addBytes(what, amount);
                data.markChanged(what);
                dirty = true;
            }
            return amount;
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            var data = getCellStorage();
            if (data == BigCellDataStorage.EMPTY) return 0;
            var map = data.getStoredMap();
            if (map == null) return 0;
            if (mode == Actionable.MODULATE) {
                amount = map.extractLong(what, amount);
                if (amount > 0) {
                    data.addBytes(what, -amount);
                    data.markChanged(what);
                    dirty = true;
                }
                return amount;
            } else {
                return Math.min(amount, map.getLongAmount(what));
            }
        }

        @Override
        public long getChangeVersion() {
            return getCellStorage().cache.getVersion();
        }

        @Override
        public boolean drainChanges(Object reader, ObjLongConsumer<AEKey> changed) {
            var data = getCellStorage();
            var map = data.getStoredMap();
            return data.cache.drainChanges(reader, key -> changed.accept(key, map == null ? 0 : map.getLongAmount(key)));
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            var data = getCellStorage();
            if (data == BigCellDataStorage.EMPTY) return;
            out.addAll(data.cache.getAvailableStacksCache());
        }

        @Override
        public KeyCounter getAvailableStacks() {
            var data = getCellStorage();
            if (data == BigCellDataStorage.EMPTY) return KeyCounter.empty();
            return data.cache.getAvailableStacksCache();
        }
    }

    public static final class AlgaeAccessHatch extends LONG {

        private AlgaeAccessHatch(MetaMachineBlockEntity holder) {
            super(holder);
            uuid = UUID.randomUUID();
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            if (!(what instanceof AEItemKey i && Algae.isAlgae(i))) {
                return 0;
            }
            return super.insert(what, amount, mode, source);
        }
    }

    @RegisterLanguage(cn = "从ME存储器导出", en = "Export from ME Storage")
    private static final String LANG_EXPORT = "gtocore.machine.part.ae.storage_access.export";
    @RegisterLanguage(cn = "导入到ME存储器", en = "Import to ME Storage")
    private static final String LANG_IMPORT = "gtocore.machine.part.ae.storage_access.import";
    @RegisterLanguage(cn = "导入/导出速率设置", en = "Import/Export Rate Setting")
    private static final Component LANG_RATE_SETTING = Component.translatable("gtocore.machine.part.ae.storage_access.rate_setting");

    /**
     * 可配置存储访问仓：在普通访问仓之上加两张按 AEKey 记的表——
     * 输入上限（insert 时按它卡，未配置=不限、-1=禁止存入、N=最多 N）与
     * 输出下限（extract 时按它卡，未配置=不限、-1=不设下限、N=至少保留 N）。
     * <p>
     * 两张表各有一个启用开关，互不影响；都没开时这个仓就是个普通访问仓，一次表查询都不做。
     * 配置面板是弹出面板，用 81 个物品 + 81 个流体虚拟格：点格子选中数量输入框（网格中央）改数量，
     * 「配置」按钮决定改的是哪张表（点按钮同时打开面板）；数量写 0 会按 -1（禁止）记录。
     */
    @DataGeneratorScanned
    static final class Configurable extends LONG {

        static final int CONFIG_SLOTS = 81;
        static final int CONFIG_COLUMNS = 9;
        static final long FORBIDDEN = -1;
        static final String CONFIG_POPUP = "configurable_storage_limits";
        static final int OUTPUT_ARGUMENT = 1;

        @RegisterLanguage(cn = "输入限制", en = "Input Limit")
        private static final Component LANG_INPUT_LIMIT = Component.translatable("gtocore.machine.configurable_storage_access_hatch.input_limit");
        @RegisterLanguage(cn = "按输入表决定每种存量上限（0 = 禁止存入）", en = "Limits insertion by the input table: the most of each key that may be stored (0 = forbidden)")
        private static final Component LANG_INPUT_LIMIT_TOOLTIP = Component.translatable("gtocore.machine.configurable_storage_access_hatch.input_limit_tooltip");
        @RegisterLanguage(cn = "开启时将读取输入表限制", en = "Switch: the input table is read while on")
        private static final String LANG_INPUT_SWITCH_TOOLTIP = "gtocore.machine.configurable_storage_access_hatch.input_switch_tooltip";
        @RegisterLanguage(cn = "输出限制", en = "Output Limit")
        private static final Component LANG_OUTPUT_LIMIT = Component.translatable("gtocore.machine.configurable_storage_access_hatch.output_limit");
        @RegisterLanguage(cn = "按输出表决定每种存量下限：（0 = 不设下限）", en = "Limits extraction by the output table: the least of each key to keep (0 = no floor)")
        private static final Component LANG_OUTPUT_LIMIT_TOOLTIP = Component.translatable("gtocore.machine.configurable_storage_access_hatch.output_limit_tooltip");
        @RegisterLanguage(cn = "开启时将读取输出表限制", en = "Switch: the output table is read while on")
        private static final String LANG_OUTPUT_SWITCH_TOOLTIP = "gtocore.machine.configurable_storage_access_hatch.output_switch_tooltip";
        @RegisterLanguage(cn = "配置", en = "Configure")
        private static final Component LANG_CONFIG = Component.translatable("gtocore.machine.configurable_storage_access_hatch.config");
        @RegisterLanguage(cn = "编辑...", en = "Edit...")
        private static final Component LANG_CONFIG_TOOLTIP = Component.translatable("gtocore.machine.configurable_storage_access_hatch.config_tooltip");
        @RegisterLanguage(cn = "点击设置配置与数量，右键清除", en = "Click to set configuration and amount, right click to clear")
        private static final Component LANG_CONFIG_HINT = Component.translatable("gtocore.machine.configurable_storage_access_hatch.config_hint");
        @RegisterLanguage(cn = "物品格", en = "Item Slots")
        private static final Component LANG_CONFIG_ITEMS = Component.translatable("gtocore.machine.configurable_storage_access_hatch.config_items");
        @RegisterLanguage(cn = "流体格", en = "Fluid Slots")
        private static final Component LANG_CONFIG_FLUIDS = Component.translatable("gtocore.machine.configurable_storage_access_hatch.config_fluids");

        @SaveToDisk
        private final AEKeyLongMap<AEKey> inputLimits = new AEKeyLongMap<>();
        @SaveToDisk
        private final AEKeyLongMap<AEKey> outputLimits = new AEKeyLongMap<>();
        @SaveToDisk(defaultValue = "false")
        @SyncToClient
        private boolean inputLimitEnabled;
        @SaveToDisk(defaultValue = "false")
        @SyncToClient
        private boolean outputLimitEnabled;
        @SaveToDisk(defaultValue = "false")
        @SyncToClient
        private boolean editingOutput;
        @SaveToDisk
        private final ExportOnlyAEItemList itemConfig;
        @SaveToDisk
        private final ExportOnlyAEFluidList fluidConfig;
        private boolean loadingConfig;

        private Configurable(MetaMachineBlockEntity holder) {
            super(holder);
            itemConfig = new ExportOnlyAEItemList(this, CONFIG_SLOTS);
            fluidConfig = new ExportOnlyAEFluidList(this, CONFIG_SLOTS);
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            long limit = insertLimit(what);
            if (limit == 0) return 0; // 0：禁止存入，连表都不用查
            return insertLimited(what, amount, mode, limit);
        }

        private long insertLimit(AEKey what) {
            if (!inputLimitEnabled) return Long.MAX_VALUE;
            long limit = inputLimits.getAmount(what);
            if (limit == FORBIDDEN) return 0;
            return limit > 0 ? limit : Long.MAX_VALUE;
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            if (!outputLimitEnabled) return super.extract(what, amount, mode, source);
            long limit = outputLimits.getAmount(what);
            if (limit == FORBIDDEN) return super.extract(what, amount, mode, source);
            var data = getCellStorage();
            if (data == CellDataStorage.EMPTY) return 0;
            var map = data.getStoredMap();
            if (map == null) return 0;
            if (mode == Actionable.MODULATE) {
                var extract = map.extract(what, amount, limit);
                if (extract > 0) {
                    data.addBytes(what, -extract);
                    data.markChanged(what);
                    dirty = true;
                }
                return extract;
            } else {
                return Math.clamp(map.getAmount(what) - limit, 0L, amount);
            }
        }

        private AEKeyLongMap<AEKey> editingLimits() {
            return editingOutput ? outputLimits : inputLimits;
        }

        private void onConfigChanged() {
            if (isRemote() || loadingConfig) return;
            saveConfigToLimits();
            onChanged();
        }

        private void saveConfigToLimits() {
            var limits = editingLimits();
            limits.clear();
            collectConfig(limits, itemConfig.getInventory());
            collectConfig(limits, fluidConfig.getInventory());
        }

        private static void collectConfig(AEKeyLongMap<AEKey> limits, IConfigurableSlot[] slots) {
            for (var slot : slots) {
                var config = slot.getConfig();
                if (config == null || config.what() == null) continue;
                limits.put(config.what(), config.amount() == 0 ? FORBIDDEN : config.amount());
            }
        }

        private void loadConfigFromLimits() {
            loadingConfig = true;
            try {
                int itemIndex = 0;
                int fluidIndex = 0;
                var itemSlots = itemConfig.getInventory();
                var fluidSlots = fluidConfig.getInventory();
                for (var entry : editingLimits()) {
                    // 表里禁止记的是 -1，格子显示成 0（"0 = 禁止"），写回去时还会记回 -1
                    long amount = Math.max(0, entry.getLongValue());
                    var config = new GenericStack(entry.getKey(), amount);
                    if (entry.getKey() instanceof AEItemKey) {
                        if (itemIndex < itemSlots.length) itemSlots[itemIndex++].setConfig(config);
                    } else if (fluidIndex < fluidSlots.length) {
                        fluidSlots[fluidIndex++].setConfig(config);
                    }
                }
                for (int i = itemIndex; i < itemSlots.length; i++) itemSlots[i].setConfig(null);
                for (int i = fluidIndex; i < fluidSlots.length; i++) fluidSlots[i].setConfig(null);
            } finally {
                loadingConfig = false;
            }
        }

        private void switchLimitMode(boolean output) {
            if (isRemote() || editingOutput == output) return;
            saveConfigToLimits();
            editingOutput = output;
            loadConfigFromLimits();
            onChanged();
        }

        @Override
        UIElement buildPage() {
            var page = super.buildPage();
            var section = UIElement.section();
            section.addChildren(limitRow(false), limitRow(true));
            return page.addChild(section);
        }

        private UIElement limitRow(boolean output) {
            var controls = UIElement.centeredRow(UISizes.CONTROL_HEIGHT)
                    .addChildren(limitSwitch(output), configButton(output));
            return Form.controlRow(output ? LANG_OUTPUT_LIMIT : LANG_INPUT_LIMIT, controls,
                    output ? LANG_OUTPUT_LIMIT_TOOLTIP : LANG_INPUT_LIMIT_TOOLTIP);
        }

        private Widget limitSwitch(boolean output) {
            return Switch.of(() -> output ? outputLimitEnabled : inputLimitEnabled, value -> {
                if (output) outputLimitEnabled = value;
                else inputLimitEnabled = value;
                onChanged();
            }).bindTooltip(() -> Component.translatable(output ? LANG_OUTPUT_SWITCH_TOOLTIP : LANG_INPUT_SWITCH_TOOLTIP));
        }

        @Override
        protected void registerPopups(MachineWindow window) {
            window.registerPopup(CONFIG_POPUP, argument -> Popup.of(
                    () -> argument == OUTPUT_ARGUMENT ? LANG_OUTPUT_LIMIT : LANG_INPUT_LIMIT,
                    this::buildConfigPanel));
        }

        /**
         * 弹出面板内容：和仓库里已有的单槽配置面板一样，每片网格各放一个面板区块
         * （区块标题「物品格」「流体格」，说明行放最前面）。
         */
        private void buildConfigPanel(UIElement column) {
            var hint = MEPatternPartUI.section(column, LANG_CONFIG);
            hint.addChild(TextLine.constant(LayoutStyle.AUTO, LANG_CONFIG_HINT).bindClientColor(UITheme::panelText));
            MEPatternPartUI.section(column, LANG_CONFIG_ITEMS).addChild(configGrid(true));
            MEPatternPartUI.section(column, LANG_CONFIG_FLUIDS).addChild(configGrid(false));
        }

        /** 一片配置格：物品或流体，每行 {@link #CONFIG_COLUMNS} 格（只有配置槽，没有库存半格）。 */
        private Widget configGrid(boolean item) {
            if (item) {
                return new AELimitItemConfigWidget(0, 0, itemConfig, CONFIG_COLUMNS, this::onConfigChanged);
            }
            return new AELimitFluidConfigWidget(0, 0, fluidConfig, CONFIG_COLUMNS, this::onConfigChanged);
        }

        /** 配置按钮：服务端切到这张表，客户端打开配置面板（已打开时原地换成新表的界面）。 */
        private Button configButton(boolean output) {
            var button = Button.text(UISizes.BUTTON_WIDTH, LANG_CONFIG)
                    .setSelected(() -> editingOutput == output)
                    .setOnServerClick(() -> switchLimitMode(output));
            button.tooltips(LANG_CONFIG_TOOLTIP);
            // 用按钮自己（一定挂在窗口里）反查窗口，别用建界面时抓的元素：那个可能已经不在树上
            button.setOnClientClick(() -> {
                var window = MachineWindow.of(button);
                if (window != null) window.openPopup(CONFIG_POPUP, output ? OUTPUT_ARGUMENT : 0);
            });
            return button;
        }
    }
}

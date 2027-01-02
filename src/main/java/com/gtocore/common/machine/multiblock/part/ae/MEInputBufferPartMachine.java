package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.common.data.GTOTickTimeMonitors;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEFluidList;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEItemList;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAESlot;
import com.gtocore.common.machine.multiblock.part.ae.widget.MEInputBufferPartMachineUI;
import com.gtocore.common.machine.multiblock.part.ae.widget.slot.MEPatternViewSlotWidget;
import com.gtocore.common.machine.trait.InternalSlotRecipeHandler;

import com.gtolib.GTOCore;
import com.gtolib.api.ae2.MEHatchCapacity;
import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.trait.NotifiableNotConsumableFluidHandler;
import com.gtolib.api.machine.trait.NotifiableNotConsumableItemHandler;
import com.gtolib.utils.LegacyIO;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.trait.CircuitHandler;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableInventory;
import com.gregtechceu.gtceu.api.misc.TickTimeMonitor;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Circuits;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.IRecipeHandler;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.uipro.UIElement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandlerModifiable;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IStackWatcher;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingWatcherNode;
import appeng.api.stacks.*;
import appeng.api.storage.AEKeyFilter;
import appeng.api.storage.MEStorage;
import appeng.client.gui.me.common.StackSizeRenderer;
import appeng.core.definitions.AEItems;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.crafting.pattern.EncodedPatternItem;
import appeng.crafting.pattern.ProcessingPatternItem;

import com.gto.datasynclib.FieldDataManager;
import com.gto.datasynclib.IFieldDataHolder;
import com.gto.datasynclib.LazyFieldDataManager;
import com.gto.datasynclib.LogicalSide;
import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;
import com.gto.datasynclib.datastream.codec.JavaValueOps;
import com.gto.datasynclib.datastream.codec.ValueOps;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Multimap;
import com.google.common.collect.Multimaps;
import com.google.common.math.LongMath;
import com.suried.gtoutils.schedule.Task;
import it.unimi.dsi.fastutil.objects.*;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.Future;
import java.util.function.BiPredicate;

@DataGeneratorScanned
public class MEInputBufferPartMachine extends MEPatternPartMachine<MEInputBufferPartMachine.InternalSlot> {

    private IStackWatcher craftingWatcher;

    private final List<RecipeHandlerUnit> recipeHandlers;

    @SyncToClient
    final boolean[] disconnectStates = new boolean[getMaxPatternCount()];

    private final Multimap<AEKey, InternalSlot> watcher2SlotMap = Multimaps.newSetMultimap(new AEKeyObjectMap<>(), ReferenceOpenHashSet::new);
    private final Reference2ReferenceMap<InternalSlot, AEKey> slot2WatcherMap = new Reference2ReferenceOpenHashMap<>();

    @SuppressWarnings("FieldCanBeLocal")
    private final ICraftingWatcherNode craftingWatcherNode = new ICraftingWatcherNode() {

        @Override
        public void updateWatcher(IStackWatcher newWatcher) {
            craftingWatcher = newWatcher;
            configureWatchers();
        }

        @Override
        public void onRequestChange(AEKey what) {
            updateState();
        }

        @Override
        public void onCraftableChange(AEKey what) {}
    };

    @Nullable
    private Task autoIOSubs;

    @Nullable
    private MEHatchCapacity.Tracker capacityTracker;

    public MEHatchCapacity.Tracker capacityTracker() {
        if (capacityTracker == null) capacityTracker = MEHatchCapacity.track(this);
        return capacityTracker;
    }

    /** tick 耗时监控（只有被 Jade 查看时才计时）。 */
    private TickTimeMonitor meInputMonitor = holder.monitorTick(GTOTickTimeMonitors.ME_INPUT, this::autoIO);

    public MEInputBufferPartMachine(MetaMachineBlockEntity holder) {
        super(holder, 9);
        getMainNode().addService(ICraftingWatcherNode.class, craftingWatcherNode);
        this.recipeHandlers = Arrays.stream(getInternalInventory())
                .map(s -> (RecipeHandlerUnit) new SlotRHL(s, this)).toList();
    }

    void autoIO() {
        if (this.updateMEStatus()) {
            IGrid grid = getMainNode().getGrid();
            if (grid == null) {
                return;
            }
            for (InternalSlot slot : getInternalInventory()) {
                slot.syncME(grid);
            }
            this.updateSubscription();
        }
    }

    private void updateSubscription() {
        if (isWorkingEnabled() && getOnlineField()) {
            autoIOSubs = subscribeServerTick(autoIOSubs, meInputMonitor, 40);
        } else if (autoIOSubs != null) {
            autoIOSubs.cancel();
            autoIOSubs = null;
        }
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.@NotNull State reason) {
        super.onMainNodeStateChanged(reason);
        this.updateSubscription();
    }

    @Override
    public void onDetailsPostInit() {
        for (InternalSlot slot : getInternalInventory()) {
            slot.reloadConfig(false);
        }
        configureWatchers();
    }

    @Override
    public @NotNull InternalSlot createInternalSlot(int i) {
        return new InternalSlot(this, i);
    }

    @Override
    public InternalSlot @NotNull [] createInternalSlotArray() {
        return new InternalSlot[getMaxPatternCount()];
    }

    @Override
    public @NotNull List<RecipeHandlerUnit> getRecipeHandlers() {
        return recipeHandlers;
    }

    @Override
    public @NotNull List<IPatternDetails> getAvailablePatterns() {
        return Collections.emptyList();
    }

    @Override
    public boolean pushPattern(@NotNull IPatternDetails patternDetails, KeyCounter @NotNull [] inputHolder) {
        return false;
    }

    @Override
    public boolean supportsSlotConfig() {
        return true;
    }

    @Override
    protected boolean supportsPatternEditor() {
        return true;
    }

    @Override
    protected void buildSlotConfig(@NotNull UIElement column, int index) {
        MEInputBufferPartMachineUI.buildSlotConfig(column, this, index);
    }

    @Override
    public boolean isBusy() {
        return true;
    }

    @Override
    public void onMachineRemoved() {
        super.onMachineRemoved();
        for (InternalSlot slot : getInternalInventory()) {
            slot.clearVirtualInputs();
            slot.cancelRequests();
        }
    }

    @Override
    public @Nullable IPatternDetails decodePattern(ItemStack stack, int index) {
        var pattern = super.decodePattern(stack, index);
        if (pattern == null) return null;
        MEPatternVirtualInputHelper.readRecipeTag(stack, getInternalInventory()[index]::setRecipe);
        return pattern;
    }

    @Override
    public @NotNull IPatternDetails convertPattern(@NotNull IPatternDetails pattern, int index) {
        var slot = getInternalInventory()[index];
        return MEPatternVirtualInputHelper.convertPattern(pattern, this::getGrid, this::getActionSource,
                slot.circuitInventory, slot.notConsumableItem.storage, slot.notConsumableFluid.storage,
                null, null, slot.virtualInputState,
                slot.virtualInputAvailability, true, false, () -> true);
    }

    @Override
    MEVirtualInputAvailability virtualInputAvailability(int index) {
        return getInternalInventory()[index].virtualInputAvailability;
    }

    @Override
    public Set<AEKey> getEmitableItems() {
        return slot2WatcherMap.entrySet().stream()
                .filter(e -> e.getKey().isEmitterMode)
                .filter(e -> e.getValue() != null)
                .map(Map.Entry::getValue)
                .collect(AEKeySet::new, Set::add, Set::addAll);
    }

    @Override
    public void onPatternChange(int index) {
        if (!isRemote()) {
            getInternalInventory()[index].clearVirtualInputs();
        }
        super.onPatternChange(index);
    }

    private void configureWatchers() {
        if (this.craftingWatcher != null) {
            this.craftingWatcher.reset();
        }

        ICraftingProvider.requestUpdate(getMainNode());

        collectWatcherValues();

        updateState();
        onChanged();
    }

    private void updateState() {
        if (getController() instanceof WorkableMultiblockMachine w) {
            w.recipeLogic.updateTickSubscription();
        }
    }

    private void collectWatcherValues() {
        var slots = getInternalInventory();
        slot2WatcherMap.clear();
        watcher2SlotMap.clear();
        for (InternalSlot slot : slots) {
            if (slot == null || slot.reportingKey == null) continue;
            if (slot.isEmitterMode && craftingWatcher != null) {
                craftingWatcher.add(slot.reportingKey);
            }
            slot2WatcherMap.put(slot, slot.reportingKey);
            watcher2SlotMap.put(slot.reportingKey, slot);
        }
    }

    @Override
    public boolean patternFilter(@NotNull ItemStack stack) {
        return stack.is(AEItems.BLANK_PATTERN.asItem()) || stack.getItem() instanceof ProcessingPatternItem &&
                checkDuplicatedPattern(this, stack);
    }

    @Override
    public @NotNull MEPatternViewSlotWidget createPatternSlotWidget(int index) {
        return new MEPatternViewSlotWidget(index, getPatternInventory(), SLOT_CONFIG_POPUP) {

            @Override
            public void drawInBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
                super.drawInBackground(graphics, mouseX, mouseY, partialTicks);

                if (getInner().getItem().isEmpty()) {
                    return;
                }
                var state = disconnectStates[index];
                var text = state ? Component.translatable(STOPPED) : Component.translatable(RESTOCKING);
                StackSizeRenderer.renderSizeLabel(
                        graphics, Minecraft.getInstance().font,
                        getPositionX() + 1,
                        getPositionY() + 17 - Minecraft.getInstance().font.lineHeight * 0.5f,
                        text, 0.5f, true, true

                );
            }
        };
    }

    public enum RestockMode {
        ALWAYS,
        LOW,
        HIGH,
        EMITTER
    }

    public static final class InternalSlot extends AbstractRecipeInternalSlot implements ICraftingRequester, IFieldDataHolder {

        /// 每个样板的物品、流体配置各几格（界面每行 9 格排两行）。
        /// 旧存档是 16 格：存档按下标读入、多出的格子忽略/留空（DataSyncLib 数组与旧 NBT 路径都取两者较短的长度），
        /// 所以旧的 16 格库存原样落在前 16 格，无需额外迁移；配置每次由样板重新生成
        public static final int CONFIG_SLOTS = 18;
        private static final AEKeyFilter NOT_ENCODED_PATTERN = key -> !(key instanceof AEItemKey itemKey && itemKey.getItem() instanceof EncodedPatternItem);

        public final MEInputBufferPartMachine machine;
        public final int index;

        @SaveToDisk
        public final NotifiableNotConsumableItemHandler notConsumableItem;
        @SaveToDisk
        public final NotifiableNotConsumableFluidHandler notConsumableFluid;
        @SaveToDisk
        public final ExportOnlyAEItemList exportOnlyItemList;
        @SaveToDisk
        public final ExportOnlyAEFluidList exportOnlyFluidList;
        @SaveToDisk
        public final NotifiableInventory<AEItemKey> circuitInventory;

        @Getter
        public final IItemHandlerModifiable[] itemUiHandlers;

        public AEKey reportingKey = null;
        @Getter
        @SaveToDisk(defaultValue = "-1")
        public long minThreshold = -1;
        @SaveToDisk(defaultValue = "1")
        public long multiplier = 1;
        @SaveToDisk(defaultValue = "false")
        private boolean isEmitterMode = false;
        @SaveToDisk(defaultValue = "false")
        private boolean highStock;
        @Getter
        @SaveToDisk(defaultValue = "false")
        private boolean keepStock;
        @Getter
        @SaveToDisk
        private @Nullable AEKey monitorKey;
        @SaveToDisk(defaultValue = "false")
        private boolean refundPending;
        @SaveToDisk(defaultValue = "false")
        public boolean useRequest = false;
        @Setter
        @SaveToDisk
        public GTRecipeDefinition recipe;

        private final ObjectArrayList<Input> inputs = new ObjectArrayList<>();
        private boolean configured;
        private @Nullable AEItemKey patternKey;

        @SaveToDisk(defaultValue = "0")
        private int virtualItemSlots;
        @SaveToDisk(defaultValue = "0")
        private int virtualFluidSlots;
        @SaveToDisk(defaultValue = "false")
        private boolean virtualCircuit;

        private final MEVirtualInputState virtualInputState;
        private final MEVirtualInputAvailability virtualInputAvailability = new MEVirtualInputAvailability();
        private final LazyFieldDataManager fieldDataManager = new LazyFieldDataManager(this);

        private InternalSlot(MEInputBufferPartMachine machine, int index) {
            this.machine = machine;
            this.index = index;
            this.notConsumableItem = createShareInventory();
            this.notConsumableFluid = new NotifiableNotConsumableFluidHandler(machine, 9, 64000);

            this.exportOnlyItemList = new ExportOnlyAEItemList(machine, CONFIG_SLOTS) {

                @Override
                public boolean isStocking() {
                    return true;
                }

                @Override
                public boolean isAutoPull() {
                    return true;
                }
            };
            this.exportOnlyFluidList = new ExportOnlyAEFluidList(machine, CONFIG_SLOTS) {

                @Override
                public boolean isStocking() {
                    return true;
                }

                @Override
                public boolean isAutoPull() {
                    return true;
                }
            };

            var tracker = machine.capacityTracker();
            for (var slot : this.exportOnlyItemList.getInventory()) {
                slot.setCapacity(tracker::itemLimit);
            }
            for (var slot : this.exportOnlyFluidList.getInventory()) {
                slot.setCapacity(tracker::fluidLimit);
            }

            this.circuitInventory = CircuitHandler.create(machine);
            this.virtualInputState = new MEVirtualInputState(notConsumableItem.storage, notConsumableFluid.storage, circuitInventory.storage);
            this.itemUiHandlers = virtualInputState.getItemUiHandlers();
            Runnable onSlotShareChanged = () -> machine.markVirtualInputStale(index);
            this.notConsumableItem.addChangedListener(onSlotShareChanged);
            this.notConsumableFluid.addChangedListener(onSlotShareChanged);
        }

        private NotifiableNotConsumableItemHandler createShareInventory() {
            var h = new NotifiableNotConsumableItemHandler(machine, 9, IO.NONE);
            h.setFilter(NOT_ENCODED_PATTERN);
            return h;
        }

        void clearVirtualInputs() {
            virtualInputState.clearVirtualInputs();
            virtualInputAvailability.clear();
        }

        public boolean isMissingVirtualItemSlot(int slot) {
            return virtualInputAvailability.isItemMissing(slot);
        }

        public boolean isMissingVirtualFluidSlot(int slot) {
            return virtualInputAvailability.isFluidMissing(slot);
        }

        public IFluidHandler[] getFluidUiHandlers() {
            return virtualInputState.getFluidUiHandlers();
        }

        public void setCircuitConfiguration(int circuit) {
            if (!virtualInputState.isVirtualCircuit()) {
                virtualInputState.setManualCircuit(circuit);
            }
        }

        public boolean isEmpty() {
            return exportOnlyItemList.isEmpty() && exportOnlyFluidList.isEmpty();
        }

        private static final class Input {

            final ExportOnlyAESlot slot;
            final AEKey key;
            final long amount;
            private @Nullable Future<ICraftingPlan> calculation;
            private long shortage;
            private @Nullable ICraftingLink link;

            Input(ExportOnlyAESlot slot, AEKey key, long amount) {
                this.slot = slot;
                this.key = key;
                this.amount = amount;
            }

            void discardCalculation() {
                if (calculation != null) {
                    calculation.cancel(false);
                    calculation = null;
                }
            }

            // 计算绑定到本格原料。只重算缺口有变化的计划，已提交的请求仍由原链接跟踪。
            void request(InternalSlot owner, IGrid grid, long missing) {
                if (link != null) return;
                if (shortage != missing) discardCalculation();
                if (missing == 0) return;
                var machine = owner.machine;
                var crafting = grid.getCraftingService();
                if (calculation == null) {
                    shortage = missing;
                    calculation = crafting.beginCraftingCalculation(machine.getLevel(), machine::getActionSourceField,
                            key, missing, CalculationStrategy.CRAFT_LESS);
                    return;
                }
                if (!calculation.isDone()) return;
                var completed = calculation;
                calculation = null;
                if (completed.state() == Future.State.FAILED) {
                    GTOCore.LOGGER.warn("Failed to calculate crafting plan for {} x{}", key, missing, completed.exceptionNow());
                    return;
                }
                if (completed.isCancelled()) return;
                var plan = completed.resultNow();
                if (plan == null) return;
                var result = crafting.submitJob(plan, owner, null, false, machine.getActionSourceField());
                if (!result.successful()) return;
                var submitted = result.link();
                if (submitted != null && !submitted.isDone() && !submitted.isCanceled()) link = submitted;
            }

            long stored() {
                return GenericStack.getStackSizeOrZero(slot.getStock());
            }

            long target(long batches) {
                return Math.min(slot.getCapacity(), LongMath.saturatedMultiply(amount, batches));
            }
        }

        private boolean refund(MEStorage storage, ExportOnlyAESlot slot, GenericStack stack) {
            long accepted = storage.insert(stack.what(), stack.amount(), Actionable.MODULATE, machine.getActionSourceField());
            if (accepted == 0) return false;
            long left = slot.getStock().amount() - accepted;
            slot.setStock(left == 0 ? null : new GenericStack(stack.what(), left));
            return accepted == stack.amount();
        }

        // 退料可能被拒收。旧样板的库存清空前禁用配置，避免参与新样板的配方匹配。
        private boolean refundAll(@Nullable IGrid grid) {
            boolean pending = false;
            for (int i = 0; i < CONFIG_SLOTS * 2; i++) {
                var slot = i < CONFIG_SLOTS ? exportOnlyItemList.getInventory()[i] : exportOnlyFluidList.getInventory()[i - CONFIG_SLOTS];
                var stock = slot.getStock();
                if (stock != null && (grid == null || !refund(grid.getStorageService().getInventory(), slot, stock))) pending = true;
            }
            if (refundPending != pending) {
                refundPending = pending;
                machine.onChanged();
            }
            return !pending;
        }

        private void discardCalculations() {
            for (int i = 0; i < inputs.size(); i++) inputs.get(i).discardCalculation();
        }

        private void cancelRequests() {
            for (int i = 0; i < inputs.size(); i++) {
                var input = inputs.get(i);
                input.discardCalculation();
                if (input.link != null) {
                    input.link.cancel();
                    input.link = null;
                }
            }
        }

        @Override
        public void onPatternChange() {
            cancelRequests();
            clearConfig();
            refundAll(machine.getMainNode().getGrid());
            setRecipe(null);
            reloadConfig();
        }

        // 保留旧存档的两个字段。旧版允许同时勾选，实际由发信合成优先。
        public RestockMode getMode() {
            if (isEmitterMode) return RestockMode.EMITTER;
            if (minThreshold < 0) return RestockMode.ALWAYS;
            return highStock ? RestockMode.HIGH : RestockMode.LOW;
        }

        public void setMode(RestockMode mode) {
            if (mode == getMode() || mode == RestockMode.EMITTER && reportingKey == null) return;
            cancelRequests();
            boolean wasEmitter = isEmitterMode;
            isEmitterMode = mode == RestockMode.EMITTER;
            highStock = mode == RestockMode.HIGH;
            minThreshold = mode == RestockMode.ALWAYS ? -1 : Math.max(0, minThreshold);
            if (wasEmitter != isEmitterMode) machine.configureWatchers();
            else machine.onChanged();
        }

        public boolean monitorsStock() {
            return !isEmitterMode && minThreshold >= 0;
        }

        public @Nullable AEKey getMonitoredKey() {
            if (!monitorsStock()) return null;
            if (monitorKey != null) return monitorKey;
            if (highStock) return inputs.isEmpty() ? null : inputs.get(0).key;
            return reportingKey;
        }

        public void setMonitorKey(@Nullable AEKey key) {
            if (monitorKey == key) return;
            cancelRequests();
            monitorKey = key;
            machine.onChanged();
        }

        public void setKeepStock(boolean keepStock) {
            if (this.keepStock == keepStock) return;
            cancelRequests();
            this.keepStock = keepStock;
            machine.onChanged();
        }

        public void setMinThreshold(long minThreshold) {
            if (minThreshold < 0 || this.minThreshold == minThreshold || !monitorsStock()) return;
            this.minThreshold = minThreshold;
            machine.onChanged();
        }

        public void setMultiplier(long multiplier) {
            if (multiplier <= 0 || this.multiplier == multiplier) return;
            cancelRequests();
            this.multiplier = multiplier;
            machine.onChanged();
            reloadConfig();
        }

        public void setUseRequest(boolean useRequest) {
            if (this.useRequest == useRequest) return;
            if (!useRequest) cancelRequests();
            this.useRequest = useRequest;
            machine.onChanged();
        }

        public void reloadConfig() {
            reloadConfig(true);
        }

        void reloadConfig(boolean notifyWatchers) {
            final var oldWatcher = reportingKey;
            if (oldWatcher != null) {
                machine.watcher2SlotMap.remove(oldWatcher, this);
                machine.slot2WatcherMap.remove(this);
            }
            var newPattern = machine.getInternalPatternInventory().getStackInSlot(index);
            var details = machine.decodePattern(newPattern, index);
            var pattern = details instanceof AEProcessingPattern processing ? processing : null;
            var definition = pattern == null ? null : pattern.getDefinition();
            if (patternKey != definition) {
                cancelRequests();
                inputs.clear();
                if (patternKey != null) {
                    setRecipe(null);
                    if (pattern != null) MEPatternVirtualInputHelper.readRecipeTag(newPattern, this::setRecipe);
                }
                patternKey = definition;
                if (pattern != null) readInputs(pattern);
            }
            reportingKey = pattern == null ? null : pattern.getPrimaryOutput().what();
            if (reportingKey != null) {
                machine.watcher2SlotMap.put(reportingKey, this);
                machine.slot2WatcherMap.put(this, reportingKey);
            }
            clearConfig();
            // 终端改写样板和读档都可能跳过 onPatternChange。退完异种库存和已移除的尾槽后再开放配方。
            if (!refundPending && hasIncompatibleStock()) {
                cancelRequests();
                refundAll(machine.getMainNode().getGrid());
            }
            if (reportingKey != null && !refundPending) configureInputs();
            if (notifyWatchers && oldWatcher != reportingKey) machine.configureWatchers();
        }

        private void readInputs(AEProcessingPattern pattern) {
            int items = 0, fluids = 0;
            for (var ingredient : pattern.getSparseInputs()) {
                if (ingredient == null || ingredient.amount() <= 0) continue;
                var key = ingredient.what();
                if (key instanceof AEItemKey item && !MEPatternVirtualInputHelper.isVirtualProvider(item) && items < CONFIG_SLOTS) {
                    inputs.add(new Input(exportOnlyItemList.getInventory()[items++], key, ingredient.amount()));
                } else if (key instanceof AEFluidKey && fluids < CONFIG_SLOTS) {
                    inputs.add(new Input(exportOnlyFluidList.getInventory()[fluids++], key, ingredient.amount()));
                }
            }
        }

        private boolean hasIncompatibleStock() {
            int items = 0, fluids = 0;
            for (int i = 0; i < inputs.size(); i++) {
                var input = inputs.get(i);
                var stock = input.slot.getStock();
                if (stock != null && stock.what() != input.key) return true;
                if (input.key instanceof AEItemKey) items++;
                else fluids++;
            }
            return hasStockAfter(exportOnlyItemList.getInventory(), items) || hasStockAfter(exportOnlyFluidList.getInventory(), fluids);
        }

        private static boolean hasStockAfter(ExportOnlyAESlot[] slots, int used) {
            for (int i = used; i < slots.length; i++) {
                if (slots[i].getStock() != null) return true;
            }
            return false;
        }

        private void configureInputs() {
            for (int i = 0; i < inputs.size(); i++) {
                var input = inputs.get(i);
                input.slot.setConfig(new GenericStack(input.key, LongMath.saturatedMultiply(input.amount, multiplier)));
            }
            configured = true;
        }

        private void clearConfig() {
            for (var slot : exportOnlyItemList.getInventory()) slot.setConfig(null);
            for (var slot : exportOnlyFluidList.getInventory()) slot.setConfig(null);
            configured = false;
        }

        private boolean shouldSync(IGrid grid) {
            if (isEmitterMode) return grid.getCraftingService().isRequesting(reportingKey);
            if (minThreshold < 0) return true;
            var key = getMonitoredKey();
            if (key == null) return false;
            long stock = grid.getStorageService().getCachedInventory().get(key);
            return highStock ? stock > minThreshold : stock < minThreshold;
        }

        public boolean canKeepStock() {
            if (getMode() != RestockMode.HIGH) return false;
            var key = getMonitoredKey();
            for (int i = 0; i < inputs.size(); i++) {
                if (inputs.get(i).key == key) return true;
            }
            return false;
        }

        // 同一原料可占多个样板格。共用一次实时提取预算，网络缓存可能尚未反映前一槽的扣款。
        private long supplySurplus(MEStorage storage, AEKey key, boolean active) {
            long perBatch = 0, stored = 0, batches = multiplier;
            for (int i = 0; i < inputs.size(); i++) {
                var input = inputs.get(i);
                // 降低倍率或容量后先退超额，避免监控原料或整批数为零时跳过退料。
                if (active) {
                    var excess = input.slot.exceedStack();
                    if (excess != null) {
                        input.discardCalculation();
                        refund(storage, input.slot, excess);
                    }
                }
                batches = Math.min(batches, input.slot.getCapacity() / input.amount);
                if (input.key == key) {
                    perBatch = LongMath.saturatedAdd(perBatch, input.amount);
                    stored = LongMath.saturatedAdd(stored, input.stored());
                }
            }
            if (!active || stored / perBatch >= batches) return Math.min(batches, stored / perBatch);
            var source = machine.getActionSourceField();
            long available = storage.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, source);
            long total = LongMath.saturatedAdd(stored, Math.max(0, available - minThreshold));
            batches = Math.min(batches, total / perBatch);
            long remaining = batches * perBatch - stored;
            for (int i = 0; i < inputs.size() && remaining > 0; i++) {
                var input = inputs.get(i);
                if (input.key != key) continue;
                long need = Math.min(remaining, input.amount * batches - input.stored());
                if (need <= 0) continue;
                long received = extract(storage, input, need);
                stored += received;
                remaining -= received;
            }
            // 实提可能少于模拟量，只为已入仓的整批原料配齐辅料。
            return Math.min(batches, stored / perBatch);
        }

        private long extract(MEStorage storage, Input input, long amount) {
            long received = storage.extract(input.key, amount, Actionable.MODULATE, machine.getActionSourceField());
            if (received > 0) input.slot.setStock(new GenericStack(input.key, input.stored() + received));
            return received;
        }

        private void syncME(@NotNull IGrid grid) {
            if (refundPending && !refundAll(grid)) {
                machine.disconnectStates[index] = true;
                return;
            }
            if (reportingKey == null) {
                machine.disconnectStates[index] = true;
                return;
            }
            boolean active = shouldSync(grid);
            machine.disconnectStates[index] = !active;
            boolean high = getMode() == RestockMode.HIGH;
            if (!active && useRequest) discardCalculations();
            if (!active && !high) {
                if (configured) {
                    clearConfig();
                    refundAll(grid);
                }
                return;
            }
            // 高存量暂停时保留配置，机器仍能消耗已拉入的原料。
            if (!configured) configureInputs();
            boolean protect = keepStock && canKeepStock();
            if (!active && !protect) return;
            var storage = grid.getStorageService().getInventory();
            var monitored = high ? getMonitoredKey() : null;
            long batches = protect ? supplySurplus(storage, monitored, active) : multiplier;
            if (batches == 0) {
                if (active && useRequest) discardCalculations();
                return;
            }
            for (int i = 0; i < inputs.size(); i++) {
                var input = inputs.get(i);
                if (protect && input.key == monitored) continue;
                var excess = protect && active ? null : input.slot.exceedStack();
                if (excess != null) {
                    input.discardCalculation();
                    if (active) refund(storage, input.slot, excess);
                    continue;
                }
                long need = input.target(batches) - input.stored();
                if (need > 0) need -= extract(storage, input, need);
                if (active && useRequest && input.key != monitored) {
                    input.request(this, grid, Math.max(0, need));
                }
            }
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            virtualInputState.resetForDeserialize();
            if (tag.get("recipe") instanceof ByteArrayTag byteArrayTag) {
                var ops = JavaValueOps.create(0);
                setRecipe(GTRecipeDefinition.DATA_CODEC.decode(ops, ops.fromBytes(byteArrayTag.getAsByteArray())));
            }
            notConsumableItem.storage.deserializeNBT(tag.tags.get("inv"));
            if (tag.tags.get("tank") instanceof ListTag tanks) {
                MEPatternBufferPartMachine.readLegacyTanks(notConsumableFluid.storage, tanks);
            }
            if (tag.tags.get("exI") instanceof ListTag exportItems) {
                var slots = exportOnlyItemList.getInventory();
                for (int i = 0; i < exportItems.size() && i < slots.length; i++) {
                    var t = exportItems.getCompound(i);
                    slots[i].deserializeNBT(t);
                }
            }
            if (tag.tags.get("exF") instanceof ListTag exportFluids) {
                var slots = exportOnlyFluidList.getInventory();
                for (int i = 0; i < exportFluids.size() && i < slots.length; i++) {
                    var t = exportFluids.getCompound(i);
                    slots[i].deserializeNBT(t);
                }
            }
            if (tag.tags.get("emitterMode") instanceof ByteTag emitterMode) {
                isEmitterMode = emitterMode.getAsByte() != 0;
            }
            if (tag.tags.get("useRequest") instanceof ByteTag useReq) {
                this.useRequest = useReq.getAsByte() != 0;
            }
            if (tag.tags.get("minThreshold") instanceof LongTag minThres) {
                this.minThreshold = minThres.getAsLong();
            }
            if (tag.tags.get("multiplier") instanceof LongTag mul) {
                this.multiplier = mul.getAsLong();
            }
            var c = tag.getInt("c");
            if (c > 0) Circuits.set(circuitInventory.storage, 0, Math.min(c, Circuits.MAX));
        }

        @Override
        public void writeBuffer(LogicalSide logicalSide, FriendlyByteBuf friendlyByteBuf) {
            // 无同步，不实现
        }

        @Override
        public void readBuffer(LogicalSide logicalSide, FriendlyByteBuf friendlyByteBuf) {
            // 无同步，不实现
        }

        @Override
        public @NotNull Object writeValue(@NotNull ValueOps ops) {
            virtualItemSlots = virtualInputState.getVirtualItemSlots();
            virtualFluidSlots = virtualInputState.getVirtualFluidSlots();
            virtualCircuit = virtualInputState.isVirtualCircuit();
            return fieldDataManager.get().writeToValue(ops);
        }

        @Override
        public void readValue(@NotNull Object data, @NotNull ValueOps ops) {
            if (ops.isNull(data)) return;
            if (ops.dataVersion() < 2) {
                var nbt = LegacyIO.legacyCompound(ops, data);
                if (nbt != null) {
                    deserializeNBT(nbt);
                    return;
                }
            }
            fieldDataManager.get().readFromValue(data, ops);
            virtualInputState.restoreState(virtualItemSlots, virtualFluidSlots, virtualCircuit);
        }

        @Override
        public FieldDataManager getFieldDataManager() {
            return fieldDataManager.get();
        }

        @Override
        public boolean pushPattern(@NotNull IPatternDetails patternDetails, @NotNull KeyCounter @NotNull [] inputHolder) {
            return false;
        }

        @Override
        public ImmutableSet<ICraftingLink> getRequestedJobs() {
            var jobs = ImmutableSet.<ICraftingLink>builder();
            for (int i = 0; i < inputs.size(); i++) {
                var link = inputs.get(i).link;
                if (link != null) jobs.add(link);
            }
            return jobs.build();
        }

        @Override
        public long insertCraftedItems(ICraftingLink link, AEKey what, long amount, Actionable mode) {
            return 0;
        }

        @Override
        public void jobStateChange(ICraftingLink link) {
            for (int i = 0; i < inputs.size(); i++) {
                var input = inputs.get(i);
                if (input.link == link) {
                    input.link = null;
                    break;
                }
            }
            machine.updateSubscription();
        }

        @Override
        public @Nullable IGridNode getActionableNode() {
            return machine.getActionableNode();
        }
    }

    private static final class SlotRHL extends InternalSlotRecipeHandler.AbstractRHL<InternalSlot> {

        SlotRHL(InternalSlot slot, MEInputBufferPartMachine part) {
            super(slot, part, slot.notConsumableItem, slot.notConsumableFluid, slot.circuitInventory, slot.exportOnlyItemList, slot.exportOnlyFluidList);
        }

        private SlotRHL(InternalSlot slot, IRecipeHandler... handlers) {
            super(slot, null, handlers);
        }

        @Override
        protected @Nullable GTRecipeDefinition getCachedRecipe() {
            return slot.recipe;
        }

        @Override
        protected void clearCachedRecipe() {
            slot.setRecipe(null);
        }

        @Override
        protected @Nullable GTRecipeType getEffectiveRecipeType(GTRecipeType recipeType) {
            final var r = slot.recipe;
            if (r != null && r.recipeType != null && r.recipeType != recipeType) {
                return r.recipeType;
            }
            return recipeType;
        }

        @Override
        protected void onRecipeHandled(GTRecipe recipe) {
            slot.setRecipe(recipe.definition);
        }

        @Override
        public RecipeHandlerUnit wrapper(Collection<IRecipeHandler> handlers) {
            return new SlotRHL(slot, handlers.toArray(new IRecipeHandler[0]));
        }

        @Override
        public boolean findRecipe(GTRecipeType recipeType, BiPredicate<RecipeHandlerUnit, GTRecipeDefinition> canHandle) {
            if (slot.isEmpty()) return false;
            var cachedRecipe = getCachedRecipe();
            if (cachedRecipe != null) {
                if (canHandle.test(this, cachedRecipe)) {
                    return true;
                }
            }
            recipeType = getEffectiveRecipeType(recipeType);
            if (recipeType == null) return false;
            var map = this.getSearchMap(recipeType);
            if (map.isEmpty()) return false;
            return recipeType.search(this, map, canHandle);
        }
    }

    @RegisterLanguage(cn = "补货中", en = "Restocking")
    public static final String RESTOCKING = "gtocore.machine.me_input_buffer.restocking";
    @RegisterLanguage(cn = "已停止", en = "Stopped")
    public static final String STOPPED = "gtocore.machine.me_input_buffer.stopped";

    @Override
    public boolean savePickClone() {
        return false;
    }
}

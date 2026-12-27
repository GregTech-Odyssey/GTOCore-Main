package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.api.gui.GTOGuiTextures;
import com.gtocore.common.machine.multiblock.part.ae.widget.slot.MEPatternViewSlotWidget;
import com.gtocore.eio_travel.logic.TravelSavedData;
import com.gtocore.eio_travel.logic.TravelUtils;
import com.gtocore.integration.ae.PatternContainerGroupHelper;
import com.gtocore.integration.ae.hooks.IExtendedPatternContainer;
import com.gtocore.integration.ae.wireless.WirelessMachine;

import com.gtolib.api.ae2.MyPatternDetailsHelper;
import com.gtolib.api.ae2.pattern.IParallelPatternDetails;
import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.recipe.RecipeBuilder;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfiguratorButton;
import com.gregtechceu.gtceu.api.machine.feature.IDropSaveMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.transfer.key.StackInventory;
import com.gregtechceu.gtceu.datasynclib.GTDataFixer;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.data.SyncValue;
import com.gregtechceu.gtceu.uipro.elements.Button;
import com.gregtechceu.gtceu.uipro.elements.ConfirmButton;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uipro.window.MachineWindow;
import com.gregtechceu.gtceu.uipro.window.Popup;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IStackWatcher;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.storage.IStorageWatcherNode;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.core.definitions.AEItems;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.crafting.pattern.ProcessingPatternItem;
import appeng.helpers.patternprovider.PatternContainer;

import com.gto.datasynclib.AbstractDataSerializable;
import com.gto.datasynclib.LogicalSide;
import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;
import com.gto.datasynclib.datastream.codec.JavaValueOps;
import com.gto.datasynclib.datastream.codec.ValueOps;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import com.lowdragmc.lowdraglib.gui.modular.ModularUI;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.mojang.logging.LogUtils;
import com.suried.gtoutils.schedule.SchedulerRegistry;
import com.suried.gtoutils.schedule.Task;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * 装 AE 样板的 ME 部件基类：把样板提供给 AE 网络（{@link ICraftingProvider}），每个样板槽对应一个内部槽 {@code T}。
 * <p>
 * 存档键：{@link SaveToDisk} 字段都显式写明 {@code key}，取值与改写成 Java 前的 Kotlin 属性名一致，旧存档原样读取。
 * 拆下后放置用的物品 NBT 见 {@link #saveToItem}/{@link #loadFromItem}，兼容所有旧格式。
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@DataGeneratorScanned
public abstract class MEPatternPartMachine<T extends MEPatternPartMachine.AbstractInternalSlot> extends MEPartMachine
                                          implements ICraftingProvider, WirelessMachine, IExtendedPatternContainer, IDropSaveMachine {

    private static final Logger LOGGER = LogUtils.getLogger();

    @RegisterLanguage(cn = "AE显示名称:", en = "AE Name:")
    public static final String AE_NAME = "gtceu.ae.pattern_part_machine.ae_name";
    @RegisterLanguage(cn = "仅在简单游戏难度下启用", en = "Enable only in Easy Game Mode")
    public static final String NOT_SIMPLE = "gtceu.ae.pattern_part_machine.not_simple";
    @RegisterLanguage(cn = "不在旅行网络中显示", en = "Do not show in Travel Network")
    public static final String NOT_SHOW_IN_TRAVEL = "gtceu.ae.pattern_part_machine.not_show_in_travel";
    @RegisterLanguage(cn = "在旅行网络中显示", en = "Show in Travel Network")
    public static final String SHOW_IN_TRAVEL = "gtceu.ae.pattern_part_machine.show_in_travel";
    @RegisterLanguage(cn = "样板 #%s 独立配置", en = "Pattern #%s Settings")
    public static final String SLOT_CONFIG_TITLE = "gtocore.pattern_part.slot_config.title";
    @RegisterLanguage(cn = "中键点击：打开此样板的独立配置", en = "Middle-click: open this pattern's settings")
    public static final String SLOT_CONFIG_HINT = "gtocore.pattern_part.slot_config.hint";
    @RegisterLanguage(cn = "配方处理", en = "Recipe Handling")
    public static final String RECIPE_HANDLING = "gtceu.ae.pattern_part_machine.RECIPE_HANDLING";
    @RegisterLanguage(cn = "启用此样板", en = "Enable Pattern")
    public static final String RECIPE_HANDLING_ENABLED = "gtceu.ae.pattern_part_machine.RECIPE_HANDLING_ENABLED";
    @RegisterLanguage(cn = "关闭后此样板不参与机器的配方匹配；样板的配置与缓存都会保留",
                      en = "When off, this pattern takes no part in the machine's recipe matching; its configuration and cache are kept")
    public static final String RECIPE_HANDLING_TOOLTIP = "gtceu.ae.pattern_part_machine.RECIPE_HANDLING_TOOLTIP";
    @RegisterLanguage(cn = "点击箭头或滚动滚轮切换电路编号", en = "Click the arrows or scroll to change the circuit number")
    public static final Component CIRCUIT_HINT = Component.translatable("gtocore.pattern_part.circuit_hint");
    @RegisterLanguage(cn = "-1 表示不放电路；0~32 为对应编号的编程电路", en = "-1 means no circuit; 0-32 select the programmed circuit with that number")
    public static final Component CIRCUIT_NONE = Component.translatable("gtocore.pattern_part.circuit_none");
    @RegisterLanguage(cn = "电路由右侧的编号设置，不能直接放取", en = "The circuit is set by the number on the right; it cannot be placed or taken directly")
    public static final Component CIRCUIT_READ_ONLY = Component.translatable("gtocore.pattern_part.circuit_read_only");
    @RegisterLanguage(cn = "此槽已缓存配方", en = "Recipe cached in this slot")
    private static final String RECIPE_CACHED = "gtocore.pattern_buffer.cache";
    @RegisterLanguage(cn = "重置缓存", en = "Recache")
    public static final Component CLEAR_MACHINE_RECIPE_CACHE = Component.translatable("gtceu.ae.pattern_part_machine.clear_machine_recipe_cache");
    @RegisterLanguage(cn = "重置机器的所有配方缓存，不会改变样板的任何数据内容", en = "Clear all recipe cache of the machine, will not change any data content in pattern")
    public static final Component CLEAR_MACHINE_RECIPE_CACHE_TOOLTIP = Component.translatable("gtceu.ae.pattern_part_machine.clear_machine_recipe_cache_tooltip");
    @RegisterLanguage(cn = "清除配方", en = "Clear")
    public static final Component CLEAR_PATTERN_RECIPE_CACHE = Component.translatable("gtceu.ae.pattern_part_machine.clear_pattern_recipe_cache");
    @RegisterLanguage(cn = "重置样板内的配方缓存，会清除样板内的编写的配方（不会改变原料与产物内容）", en = "Clear recipe cache in pattern, will clear the recipe written in pattern (will not change input and output)")
    public static final Component CLEAR_PATTERN_RECIPE_CACHE_TOOLTIP = Component.translatable("gtceu.ae.pattern_part_machine.clear_pattern_recipe_cache_tooltip");

    /// 单槽配置弹出面板的键，参数为样板槽号
    public static final String SLOT_CONFIG_POPUP = "pattern_slot_config";

    // 拆下后物品 NBT 的键：p 样板、n 显示名、i 内部槽（每项一个 ByteArrayTag，LDLib 时代为 CompoundTag）、
    // dv 写入时的 DataSyncLib 数据版本（旧物品没有，按当前版本读取）
    public static final String PATTERN_INVENTORY = "patternInventory";
    public static final String INTERNAL_INVENTORY = "internalInventory";
    private static final String ITEM_PATTERNS = "p";
    private static final String ITEM_NAME = "n";
    private static final String ITEM_SLOTS = "i";
    private static final String ITEM_DATA_VERSION = "dv";

    // ==================== 持久化 ====================

    @Getter
    @SaveToDisk(key = PATTERN_INVENTORY)
    private final StackInventory patternInventory;

    @SaveToDisk(key = INTERNAL_INVENTORY)
    private final AbstractInternalSlot[] internalInventory;

    @Getter
    @SyncToClient
    @SaveToDisk(key = "customName", defaultValue = "")
    private String customName = "";

    /// 默认不在旅行网络显示（见 {@link #defaultShowInTravel()}），等于默认值时不写盘
    @Setter
    @SaveToDisk(key = "showInTravelNetwork", defaultValueGetter = "defaultShowInTravel")
    private boolean showInTravelNetwork;

    // ==================== 运行时 ====================

    @Getter
    private final int maxPatternCount;
    @Getter
    private final BiMap<IPatternDetails, T> detailsSlotMap;
    @Getter
    private final PatternInventory internalPatternInventory = new PatternInventory(this);
    private boolean detailsInit;
    @Getter
    private List<IPatternDetails> patterns = Collections.emptyList();
    private boolean needPatternSync;
    @Nullable
    private Task updateSubs;
    @Nullable
    private IStackWatcher virtualProviderWatcher;
    private boolean virtualInputsStale;

    protected MEPatternPartMachine(MetaMachineBlockEntity holder, int maxPatternCount) {
        super(holder, IO.IN);
        if (maxPatternCount > 500) throw new IllegalArgumentException("maxPatternCount " + maxPatternCount + " > 500");
        this.maxPatternCount = maxPatternCount;
        this.detailsSlotMap = HashBiMap.create(maxPatternCount);
        this.patternInventory = new StackInventory(maxPatternCount) {

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public void onContentsChanged(int slot) {
                internalPatternInventory.updateOccupiedSlot(slot);
                super.onContentsChanged(slot);
            }

            @Override
            public void clear() {
                internalPatternInventory.invalidateOccupiedSlots();
                super.clear();
            }

            @Override
            public void readBuffer(LogicalSide side, FriendlyByteBuf data) {
                internalPatternInventory.invalidateOccupiedSlots();
                super.readBuffer(side, data);
            }

            @Override
            public void readValue(Object data, ValueOps ops) {
                internalPatternInventory.invalidateOccupiedSlots();
                super.readValue(data, ops);
            }
        };
        this.patternInventory.setFilter(this::patternFilter);
        this.internalInventory = createInternalSlotArray();
        for (int i = 0; i < internalInventory.length; i++) {
            internalInventory[i] = createInternalSlot(i);
        }
        this.showInTravelNetwork = defaultShowInTravel();
        getMainNode().addService(ICraftingProvider.class, this);
        getMainNode().addService(IStorageWatcherNode.class, new VirtualProviderWatcher());
    }

    // ==================== 子类实现 ====================

    public abstract AbstractInternalSlot[] createInternalSlotArray();

    public abstract boolean patternFilter(ItemStack stack);

    public abstract T createInternalSlot(int i);

    // ==================== 扩展钩子 ====================

    /** 样板槽悬浮提示的附加行。 */
    @Nullable
    public Component appendHoverTooltips(int index) {
        return null;
    }

    @Nullable
    protected BooleanSupplier recipeCachedFlag(int index) {
        return null;
    }

    /** 联网后样板全部解码完成时回调。 */
    public void onDetailsPostInit() {}

    public boolean defaultShowInTravel() {
        return false;
    }

    public void clearPatternRecipeCache() {}

    public void clearMachineRecipeCache() {}

    // ==================== 样板 ====================

    @SuppressWarnings("unchecked")
    public T[] getInternalInventory() {
        return (T[]) internalInventory;
    }

    public void refreshPatterns() {
        if (isRemote()) return;
        var slots = getInternalInventory();
        for (int i = 0; i < patternInventory.getSlots(); i++) {
            var patternDetails = decodePattern(patternInventory.getStackInSlot(i), i);
            if (patternDetails != null) {
                detailsSlotMap.forcePut(patternDetails, slots[i]);
            } else {
                detailsSlotMap.inverse().remove(slots[i]);
            }
        }
        updatePatterns();
        onDetailsPostInit();
    }

    public void onPatternChange(int index) {
        if (isRemote()) return;
        if (internalInventory[index] instanceof AbstractRecipeInternalSlot slot && !slot.writingEditorPattern) {
            slot.resetEditorTemplate();
        }
        onChanged();
        var internalSlot = getInternalInventory()[index];
        var newPatternDetails = decodePattern(patternInventory.getStackInSlot(index), index);
        var oldPatternDetails = detailsSlotMap.inverse().get(internalSlot);
        detailsSlotMap.forcePut(newPatternDetails, internalSlot);
        // 旧版写成 Kotlin 时这里的"是否变化"判断实际没有生效，一律通知内部槽；保持该行为
        internalSlot.onPatternChange();
        updatePatterns();
    }

    public IPatternDetails convertPattern(IPatternDetails pattern, int index) {
        return pattern;
    }

    @Nullable
    public IPatternDetails decodePattern(ItemStack stack, int index) {
        if (hasIncompleteEditorPattern(index)) return null;
        var pattern = MyPatternDetailsHelper.decodePattern(stack, holder, getGrid());
        if (pattern == null) return null;
        return IParallelPatternDetails.of(convertPattern(pattern, index), getLevel(), 1);
    }

    @Nullable
    MEVirtualInputAvailability virtualInputAvailability(int index) {
        return null;
    }

    void refreshVirtualInputs(int index) {
        var details = decodePattern(patternInventory.getStackInSlot(index), index);
        if (details != null) detailsSlotMap.forcePut(details, getInternalInventory()[index]);
    }

    final void watchVirtualProviders() {
        var watcher = virtualProviderWatcher;
        if (watcher == null) return;
        watcher.reset();
        for (int i = 0; i < maxPatternCount; i++) {
            var availability = virtualInputAvailability(i);
            if (availability != null) availability.watch(watcher);
        }
    }

    final void markVirtualInputsStale() {
        if (isRemote()) return;
        for (int i = 0; i < maxPatternCount; i++) {
            var availability = virtualInputAvailability(i);
            if (availability != null && availability.markStaleIfWatched()) virtualInputsStale = true;
        }
        if (virtualInputsStale) updateSubs = subscribeServerTick(updateSubs, this::update);
    }

    final void markVirtualInputStale(int index) {
        if (isRemote()) return;
        var availability = virtualInputAvailability(index);
        if (availability != null && availability.markStaleIfWatched()) {
            virtualInputsStale = true;
            updateSubs = subscribeServerTick(updateSubs, this::update);
        }
    }

    private final class VirtualProviderWatcher implements IStorageWatcherNode {

        @Override
        public void updateWatcher(IStackWatcher newWatcher) {
            virtualProviderWatcher = newWatcher;
            watchVirtualProviders();
        }

        @Override
        public void onStackChange(AEKey what, long amount) {
            for (int i = 0; i < maxPatternCount; i++) {
                var availability = virtualInputAvailability(i);
                if (availability != null && availability.markStale(what, amount)) virtualInputsStale = true;
            }
            if (virtualInputsStale) updateSubs = subscribeServerTick(updateSubs, MEPatternPartMachine.this::update);
        }
    }

    // ==================== 处理样板编辑 ====================

    protected boolean supportsPatternEditor() {
        return false;
    }

    boolean canEditPattern(int index) {
        var stack = patternInventory.getStackInSlot(index);
        if (!stack.isEmpty()) return stack.is(AEItems.BLANK_PATTERN.asItem()) || stack.getItem() instanceof ProcessingPatternItem;
        if (!isOnline()) return false;
        var grid = getGrid();
        return grid != null && grid.getStorageService().getInventory().extract(AEItemKey.of(AEItems.BLANK_PATTERN), 1, Actionable.SIMULATE, getActionSource()) == 1;
    }

    protected final boolean hasIncompleteEditorPattern(int index) {
        return internalInventory[index] instanceof AbstractRecipeInternalSlot slot && slot.hasIncompleteEditorPattern();
    }

    private AbstractRecipeInternalSlot editorSlot(int index) {
        return (AbstractRecipeInternalSlot) internalInventory[index];
    }

    private void ensureEditorTemplate(int index) {
        var slot = editorSlot(index);
        if (slot.editingPattern || isRemote() || !canEditPattern(index)) return;
        var stack = patternInventory.getStackInSlot(index);
        var pattern = stack.getItem() instanceof ProcessingPatternItem item ? item.decode(stack, getLevel(), false) : null;
        slot.setEditorTemplate(pattern == null ? AbstractRecipeInternalSlot.EMPTY_EDITOR_STACKS : pattern.getSparseInputs().clone(),
                pattern == null ? AbstractRecipeInternalSlot.EMPTY_EDITOR_STACKS : pattern.getSparseOutputs().clone());
        onChanged();
    }

    @Nullable
    GenericStack getEditorStack(int patternIndex, boolean output, int index) {
        ensureEditorTemplate(patternIndex);
        var slot = editorSlot(patternIndex);
        var stacks = output ? slot.editorOutputs : slot.editorInputs;
        return index < stacks.length ? stacks[index] : null;
    }

    int getEditorState(int index) {
        if (!canEditPattern(index)) return 0;
        if (patternInventory.getStackInSlot(index).isEmpty()) return 3;
        ensureEditorTemplate(index);
        return hasIncompleteEditorPattern(index) ? 1 : 2;
    }

    /** 空槽首次编辑时从网络取入一张空白样板，只按实际提取结果安装。 */
    private boolean ensureEditorPattern(int index) {
        if (!patternInventory.getStackInSlot(index).isEmpty()) return true;
        if (!isOnline()) return false;
        var grid = getGrid();
        if (grid == null || grid.getStorageService().getInventory().extract(AEItemKey.of(AEItems.BLANK_PATTERN), 1, Actionable.MODULATE, getActionSource()) != 1) return false;
        patternInventory.setStackInSlot(index, AEItems.BLANK_PATTERN.stack());
        return true;
    }

    void setEditorStack(int patternIndex, boolean output, int index, @Nullable GenericStack value) {
        if (isRemote() || !canEditPattern(patternIndex) || index < 0 || index >= (output ? AEProcessingPattern.MAX_OUTPUT_SLOTS : AEProcessingPattern.MAX_INPUT_SLOTS)) return;
        if (value != null && (value.amount() <= 0 || value.amount() > getEditorAmountLimit(patternIndex, output, index, value.what()))) return;
        ensureEditorTemplate(patternIndex);
        var slot = editorSlot(patternIndex);
        var stacks = output ? slot.editorOutputs : slot.editorInputs;
        var previous = index < stacks.length ? stacks[index] : null;
        if (Objects.equals(previous, value)) return;
        if (!ensureEditorPattern(patternIndex)) return;
        if (index >= stacks.length) stacks = Arrays.copyOf(stacks, index + 1);
        stacks[index] = value;
        if (output) slot.editorOutputs = stacks;
        else slot.editorInputs = stacks;
        if (!slot.hasIncompleteEditorPattern()) {
            var outputs = compactEditorStacks(slot.editorOutputs);
            if (hasDuplicateEditorOutput(patternIndex, outputs[0].what())) {
                stacks[index] = previous;
                return;
            }
            writeEditorPattern(patternIndex, compactEditorStacks(slot.editorInputs), outputs, null);
        }
        notifyEditorPatternChanged(patternIndex);
    }

    /** EMI 填充整份模板，只写回和刷新一次，不经过逐格修改的中间状态。 */
    boolean fillEditorPattern(int patternIndex, List<GenericStack> inputs, List<GenericStack> outputs, @Nullable ResourceLocation recipeId) {
        if (isRemote() || !canEditPattern(patternIndex) || !validEditorStacks(inputs, AEProcessingPattern.MAX_INPUT_SLOTS) || !validEditorStacks(outputs, AEProcessingPattern.MAX_OUTPUT_SLOTS) || hasDuplicateEditorOutput(patternIndex, outputs.getFirst().what()) || !ensureEditorPattern(patternIndex)) return false;
        var inputStacks = inputs.toArray(GenericStack[]::new);
        var outputStacks = outputs.toArray(GenericStack[]::new);
        writeEditorPattern(patternIndex, inputStacks, outputStacks, recipeId);
        editorSlot(patternIndex).setEditorTemplate(inputStacks, outputStacks);
        notifyEditorPatternChanged(patternIndex);
        return true;
    }

    static boolean validEditorStacks(List<GenericStack> stacks, int limit) {
        if (stacks.isEmpty() || stacks.size() > limit) return false;
        for (int i = 0; i < stacks.size(); i++) {
            var stack = stacks.get(i);
            if (stack == null || stack.what() == null || stack.amount() <= 0) return false;
            long available = Long.MAX_VALUE;
            for (int j = 0; j < i; j++) {
                var previous = stacks.get(j);
                if (previous.what() == stack.what()) available -= previous.amount();
            }
            if (stack.amount() > available) return false;
        }
        return true;
    }

    private void writeEditorPattern(int patternIndex, GenericStack[] inputs, GenericStack[] outputs, @Nullable ResourceLocation recipeId) {
        var encoded = PatternDetailsHelper.encodeProcessingPattern(inputs, outputs);
        var stack = patternInventory.getStackInSlot(patternIndex);
        var installed = stack.is(AEItems.BLANK_PATTERN.asItem()) ? encoded : stack.copy();
        if (installed != encoded) installed.getOrCreateTag().merge(encoded.getOrCreateTag());
        if (recipeId != null && RecipeBuilder.get(recipeId) != null) installed.getOrCreateTag().putString("recipe", recipeId.toString());
        else installed.getOrCreateTag().remove("recipe");
        patternInventory.setStackInSlot(patternIndex, installed);
    }

    private void notifyEditorPatternChanged(int patternIndex) {
        var slot = editorSlot(patternIndex);
        slot.markAsChanged();
        slot.writingEditorPattern = true;
        onPatternChange(patternIndex);
        slot.writingEditorPattern = false;
        onEditorPatternChanged();
    }

    /** 通配符总成在写回后立即刷新扫描；普通总成沿用样板变化通知。 */
    protected void onEditorPatternChanged() {}

    private boolean hasDuplicateEditorOutput(int index, AEKey output) {
        for (int i = 0; i < maxPatternCount; i++) {
            if (i == index) continue;
            var stack = patternInventory.getStackInSlot(i);
            if (!(stack.getItem() instanceof ProcessingPatternItem item)) continue;
            var pattern = item.decode(stack, getLevel(), false);
            if (pattern != null && pattern.getPrimaryOutput().what() == output) return true;
        }
        return false;
    }

    /** AE 会合并同 key 的槽位，数量之和不能溢出 long。 */
    long getEditorAmountLimit(int patternIndex, boolean output, int index, @Nullable AEKey key) {
        if (key == null) return Long.MAX_VALUE;
        ensureEditorTemplate(patternIndex);
        var slot = editorSlot(patternIndex);
        var stacks = output ? slot.editorOutputs : slot.editorInputs;
        long available = Long.MAX_VALUE;
        for (int i = 0; i < stacks.length; i++) {
            var stack = stacks[i];
            if (i != index && stack != null && stack.what() == key) available -= stack.amount();
        }
        return Math.max(0, available);
    }

    private static GenericStack[] compactEditorStacks(GenericStack[] stacks) {
        int size = 0;
        for (var stack : stacks) if (stack != null) size++;
        var result = new GenericStack[size];
        int index = 0;
        for (var stack : stacks) if (stack != null) result[index++] = stack;
        return result;
    }

    private void updatePatterns() {
        var list = new ArrayList<IPatternDetails>(detailsSlotMap.size());
        for (var details : detailsSlotMap.keySet()) {
            if (details != null) list.add(details);
        }
        patterns = list;
        needPatternSync = true;
        watchVirtualProviders();
        if (getMainNode().isOnline()) {
            updateSubs = subscribeServerTick(updateSubs, this::update);
        } else if (updateSubs != null) {
            updateSubs.cancel();
            updateSubs = null;
        }
    }

    private void update() {
        if (virtualInputsStale) {
            virtualInputsStale = false;
            for (int i = 0; i < maxPatternCount; i++) {
                var availability = virtualInputAvailability(i);
                if (availability != null && availability.consumeStale()) refreshVirtualInputs(i);
            }
            updatePatterns();
        }
        if (needPatternSync) {
            if (isOnline()) {
                ICraftingProvider.requestUpdate(getMainNode());
                needPatternSync = false;
            }
        } else if (updateSubs != null) {
            updateSubs.cancel();
            updateSubs = null;
        }
    }

    /** 放入样板前检查：同一台机器里不允许两张主产物相同的样板。 */
    public static boolean checkDuplicatedPattern(MEPatternPartMachine<?> machine, ItemStack stack) {
        var patternDetails = PatternDetailsHelper.decodePattern(stack, machine.getLevel());
        if (patternDetails == null) return false;
        var level = machine.getLevel();
        if (level != null && level.isClientSide) return true;
        if (machine.detailsSlotMap.isEmpty()) return true;
        var primaryOutput = patternDetails.getPrimaryOutput().what();
        for (var details : machine.patterns) {
            if (details.getPrimaryOutput().what().equals(primaryOutput)) return false;
        }
        return true;
    }

    // ==================== 生命周期 ====================

    @Override
    public void onLoad() {
        super.onLoad();
        detailsInit = false;
        var level = getLevel();
        if (level != null) TravelUtils.removeAndReadd(level, this);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        detailsInit = false;
        var level = getLevel();
        if (level != null) TravelSavedData.getTravelData(level).removeTravelTargetAt(level, holder.getBlockPos());
    }

    @Override
    public boolean canShared() {
        return false;
    }

    @Override
    public void addedToController(IMultiController controller) {
        super.addedToController(controller);
        TravelUtils.requireResync(Objects.requireNonNull(getLevel()));
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        super.onMainNodeStateChanged(reason);
        if (!isOnline()) {
            detailsInit = false;
            return;
        }
        if (!detailsInit && getLevel() instanceof ServerLevel level) {
            SchedulerRegistry.of(level).schedule(10, () -> {
                if (isRemoved() || !isOnline()) return;
                refreshPatterns();
                detailsInit = true;
            });
        }
    }

    // ==================== ICraftingProvider ====================

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        return patterns;
    }

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder) {
        if (!getMainNode().isActive()) return false;
        var slot = detailsSlotMap.get(patternDetails);
        return slot != null && slot.pushPattern(patternDetails, inputHolder);
    }

    /**
     * 切换某个样板槽的配方处理开关：关闭后该样板不参与机器的配方匹配，
     * 槽内配置、缓存与已推送的原料/产物都保留。
     */
    public void setPatternSlotActive(int index, boolean active) {
        if (isRemote() || index < 0 || index >= internalInventory.length) return;
        var slot = internalInventory[index];
        if (slot.isRecipeProcessingEnabled() == active) return;
        slot.setRecipeProcessingEnabled(active);
        onChanged();
        markControllersRecipeDirty();
    }

    /** 样板开关变化后让所属多方块机器的配方逻辑重新检索配方。 */
    protected void markControllersRecipeDirty() {
        for (var controller : getControllers()) {
            if (controller instanceof IRecipeLogicMachine machine) {
                machine.getRecipeLogic().markLastRecipeDirty();
                machine.getRecipeLogic().updateTickSubscription();
            }
        }
    }

    @Override
    public boolean isBusy() {
        return false;
    }

    // ==================== PatternContainer ====================

    @Override
    public PatternInventory getTerminalPatternInventory() {
        return internalPatternInventory;
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        if (isFormed()) return formedGroup(customName);
        var description = customName.isEmpty() ? getDefinition().asItem().getDescription() : Component.literal(customName);
        return new PatternContainerGroup(AEItemKey.of(getDefinition().asItem()), description, Collections.emptyList());
    }

    @Override
    public @Nullable AEKey gto$getProviderIcon() {
        return AEItemKey.of(getDefinition().asStack());
    }

    @Override
    public @Nullable Component gto$getPlainCustomName() {
        return PatternContainerGroupHelper.isPlainCustomName(customName) ? Component.literal(customName) : null;
    }

    /** 发送样板面板：忽略普通改名时的分组，名字回到所属多方块机器。 */
    @Override
    public PatternContainerGroup gto$getMachineGroup() {
        if (gto$getPlainCustomName() == null) return getTerminalGroup();
        if (isFormed()) return formedGroup("");
        return new PatternContainerGroup(AEItemKey.of(getDefinition().asStack()), getDefinition().asItem().getDescription(), Collections.emptyList());
    }

    /** 已成形时的分组：按所属多方块机器命名，{@code name} 为自定义名（普通改名或 "+" 后缀），空串表示不改名。 */
    private PatternContainerGroup formedGroup(String name) {
        var controller = getController();
        List<GTRecipeType> availableRecipeTypes = controller instanceof IRecipeLogicMachine recipeMachine ?
                List.of(recipeMachine.getAvailableRecipeTypes()) : Collections.emptyList();
        return PatternContainerGroupHelper.forPatternBuffer(controller.self(), this, name, groupRecipeType(), availableRecipeTypes);
    }

    /** 分组名中用于显示的已选配方类型；样板总成按自身设置覆写。 */
    @Nullable
    protected GTRecipeType groupRecipeType() {
        return null;
    }

    @Override
    public Component gto$getTerminalGroupSearchName() {
        if (!isFormed()) return getTerminalGroup().name();
        if (!customName.isEmpty() && !customName.startsWith("+")) return Component.literal(customName);
        var controller = getController();
        List<GTRecipeType> availableRecipeTypes = controller instanceof IRecipeLogicMachine recipeMachine ?
                List.of(recipeMachine.getAvailableRecipeTypes()) : Collections.emptyList();
        var extraSuffix = customName.startsWith("+") ? customName.substring(1).strip() : "";
        return PatternContainerGroupHelper.getSearchName(controller.self(), extraSuffix, groupRecipeType(), availableRecipeTypes);
    }

    // ==================== 其他接口 ====================

    @Override
    public @Nullable IGrid getGrid() {
        return getMainNode().getGrid();
    }

    @Override
    public List<RecipeHandlerUnit> getRecipeHandlers() {
        return Collections.emptyList();
    }

    @Override
    public RecipeHandlerUnit getHandlerUnit() {
        return RecipeHandlerUnit.NO_DATA;
    }

    @Override
    public boolean isWorkingEnabled() {
        return true;
    }

    @Override
    public void setWorkingEnabled(boolean ignored) {}

    @Override
    public boolean isDistinct() {
        return true;
    }

    @Override
    public void setDistinct(boolean isDistinct) {}

    @Override
    public boolean savePickClone() {
        return false;
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        var toggle = new IFancyConfiguratorButton.Toggle(
                GTOGuiTextures.TRAVEL_OFF,
                GTOGuiTextures.TRAVEL_ON,
                () -> showInTravelNetwork,
                (clickData, show) -> {
                    showInTravelNetwork = show;
                    TravelUtils.requireResync(Objects.requireNonNull(getLevel()));
                })
                .setTooltipsSupplier(show -> List.of(Component.translatable(show ? SHOW_IN_TRAVEL : NOT_SHOW_IN_TRAVEL)));
        configuratorPanel.attachConfigurators(toggle);
    }

    // ==================== 界面 ====================

    /** 使用新式机器外壳（{@link MachineWindow}）。 */
    @Override
    public ModularUI createUI(Player entityPlayer) {
        return MachineWindow.createUI(this, this, entityPlayer);
    }

    /**
     * 放进 {@link MachineWindow} 时，网络状态和 AE 名称放在窗口标题栏里，省下一行高度；
     * 其他外壳里仍放在页面第一行。
     */
    @Override
    public Widget createMainPage(FancyMachineUIWidget widget) {
        if (widget instanceof MachineWindow window) {
            window.setTitleContent(width -> MEPatternPartUI.header(this, width));
            registerPopups(window);
            return createUIWidget();
        }
        return UIElement.column(UISizes.CONTENT_WIDTH).layout(l -> l.gapAll(UISizes.SECTION_GAP))
                .addChildren(MEPatternPartUI.header(this, UISizes.CONTENT_WIDTH), createUIWidget());
    }

    /**
     * 注册本机器用到的弹出面板，由子类决定有几种（默认只有支持单槽配置时的一种）。
     * 覆写时先调用 super 保留父类的面板。
     */
    protected void registerPopups(MachineWindow window) {
        if (supportsSlotConfig()) window.registerPopup(SLOT_CONFIG_POPUP, index -> createSlotConfigPopup(index, null));
    }

    @Nullable
    public final Popup createSlotConfigPopup(int index, @Nullable BooleanSupplier disabled) {
        if (!supportsSlotConfig() || index < 0 || index >= maxPatternCount) return null;
        return Popup.of(() -> Component.translatable(SLOT_CONFIG_TITLE, index + 1), column -> {
            if (disabled != null) column.getState().setDisabled(disabled, null);
            if (supportsPatternEditor()) PatternEditor.buildSection(this, index, column);
            buildSlotConfig(column, index);
        });
    }

    @Override
    public Widget createUIWidget() {
        var root = UIElement.column(UISizes.CONTENT_WIDTH).layout(l -> l.gapAll(UISizes.SECTION_GAP));
        buildUI(root);
        return root;
    }

    /** 页面主体：样板网格 / 底栏（见 {@link MEPatternPartUI}），宽 {@link UISizes#CONTENT_WIDTH}，高度随内容。 */
    protected void buildUI(UIElement root) {
        int width = root.getContentWidth();
        var pages = MEPatternPartUI.patternPages(this, width, this::buildGridHeader, gridHeaderHeight(), () -> Component.translatable(NOT_SIMPLE));
        root.addChild(pages);

        Widget[] actions = hasRecipeCacheButtons() ? new Widget[] {
                Button.text(UISizes.BUTTON_WIDTH, CLEAR_MACHINE_RECIPE_CACHE).setOnServerClick(this::clearMachineRecipeCache)
                        .tooltips(CLEAR_MACHINE_RECIPE_CACHE_TOOLTIP),
                ConfirmButton.of(UISizes.BUTTON_WIDTH, CLEAR_PATTERN_RECIPE_CACHE).setOnServerConfirm(this::clearPatternRecipeCache)
                        .setVariant(UITheme.ButtonVariant.DANGER).tooltips(CLEAR_PATTERN_RECIPE_CACHE_TOOLTIP)
        } : new Widget[0];
        var footer = MEPatternPartUI.footer(this, width, pages, actions);
        if (footer != null) root.addChild(footer);
    }

    /** 是否支持中键打开单槽配置弹出面板；支持时样板槽提示里会附上操作说明。 */
    public boolean supportsSlotConfig() {
        return false;
    }

    /** 单槽配置弹出面板的内容：用 {@link MEPatternPartUI#section} 往 {@code column} 里加面板区块。 */
    protected void buildSlotConfig(UIElement column, int index) {}

    /** 样板网格每页上方的附加内容（可选），高度由 {@link #gridHeaderHeight()} 声明（含与网格的间距）。 */
    protected void buildGridHeader(UIElement page) {}

    protected int gridHeaderHeight() {
        return 0;
    }

    protected boolean hasRecipeCacheButtons() {
        return false;
    }

    public MEPatternViewSlotWidget createPatternSlotWidget(int index) {
        return new MEPatternViewSlotWidget(index, patternInventory, supportsSlotConfig() ? SLOT_CONFIG_POPUP : null);
    }

    public MEPatternViewSlotWidget createPatternSlot(int index) {
        var slot = createPatternSlotWidget(index);
        var cachedFlag = recipeCachedFlag(index);
        var cached = cachedFlag == null ? null : slot.addSyncValue(SyncValue.ofBool(cachedFlag));
        slot.getInner().setChangeListener(() -> onPatternChange(index));
        slot.getInner().setOnAddedTooltips((s, tooltips) -> {
            if (cached != null && cached.getValue()) tooltips.add(Component.translatable(RECIPE_CACHED));
            var tooltip = appendHoverTooltips(index);
            if (tooltip != null) tooltips.add(tooltip);
            if (supportsSlotConfig() && !patternInventory.getStackInSlot(index).isEmpty()) tooltips.add(Component.translatable(SLOT_CONFIG_HINT).withStyle(ChatFormatting.GRAY));
        });
        return slot;
    }

    // ==================== 拆下保存 ====================

    @Override
    public void saveToItem(CompoundTag tag) {
        tag.put(ITEM_PATTERNS, patternInventory.serializeNBT());
        tag.putString(ITEM_NAME, customName);
        var list = new ListTag();
        for (var slot : internalInventory) {
            list.add(new ByteArrayTag(JavaValueOps.INSTANCE.toBytes(slot.writeValue(JavaValueOps.INSTANCE))));
        }
        tag.put(ITEM_SLOTS, list);
        tag.putInt(ITEM_DATA_VERSION, GTDataFixer.VERSION);
    }

    /**
     * 兼容三代物品格式：内部槽列表元素为 {@link ByteArrayTag}（DataSyncLib，带或不带 {@code dv}）
     * 或 {@link CompoundTag}（LDLib 时代）。单个槽读取失败只记日志并跳过，不影响放置。
     */
    @Override
    public void loadFromItem(CompoundTag tag) {
        var patterns = tag.get(ITEM_PATTERNS);
        if (patterns != null) {
            internalPatternInventory.invalidateOccupiedSlots();
            patternInventory.deserializeNBT(patterns);
        }
        customName = tag.getString(ITEM_NAME);
        if (!(tag.get(ITEM_SLOTS) instanceof ListTag list)) return;
        int dataVersion = tag.contains(ITEM_DATA_VERSION) ? tag.getInt(ITEM_DATA_VERSION) : GTDataFixer.VERSION;
        int count = Math.min(list.size(), internalInventory.length);
        for (int i = 0; i < count; i++) {
            try {
                if (list.get(i) instanceof ByteArrayTag bytes) {
                    internalInventory[i].readValue(JavaValueOps.INSTANCE.fromBytes(bytes.getAsByteArray()), JavaValueOps.create(dataVersion));
                } else if (list.get(i) instanceof CompoundTag compound) {
                    internalInventory[i].deserializeNBT(compound);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to load pattern slot {} of {} from item", i, getDefinition().getId(), e);
            }
        }
    }

    // ==================== 访问器 ====================

    public void setCustomName(String customName) {
        if (this.customName.equals(customName)) return;
        this.customName = customName;
        onChanged();
    }

    public boolean getShowInTravelNetwork() {
        return showInTravelNetwork;
    }

    // ==================== 内部类 ====================

    public abstract static class AbstractInternalSlot extends AbstractDataSerializable {

        public abstract boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder);

        public abstract void onPatternChange();

        /** 该样板是否启用配方处理；关闭后不参与机器的配方匹配。默认启用。 */
        public boolean isRecipeProcessingEnabled() {
            return true;
        }

        /** 切换该样板的配方处理开关；只有持久化该状态的槽位实现才有意义。 */
        public void setRecipeProcessingEnabled(boolean enabled) {}

        /** 读取 LDLib 时代的 NBT 格式：拆下后物品 NBT 里仍是 {@link CompoundTag} 的旧槽位。 */
        public abstract void deserializeNBT(CompoundTag compoundTag);
    }

    /** 给 AE 样板终端看的样板槽视图，写入时同时触发样板变化处理。 */
    public static final class PatternInventory implements PatternContainer.BatchInventory {

        @Getter
        private final MEPatternPartMachine<?> machine;
        @Nullable
        private BitSet occupiedSlots;
        @Getter
        private long revision;

        private PatternInventory(MEPatternPartMachine<?> machine) {
            this.machine = machine;
        }

        @Override
        public int size() {
            return machine.maxPatternCount;
        }

        /** Returns the next populated slot, or -1 if none remain. */
        public int nextOccupiedSlot(int fromIndex) {
            return occupiedSlots().nextSetBit(fromIndex);
        }

        /** Returns the next empty slot, or the inventory size if none remain. */
        public int nextEmptySlot(int fromIndex) {
            return Math.min(size(), occupiedSlots().nextClearBit(fromIndex));
        }

        private BitSet occupiedSlots() {
            var occupied = occupiedSlots;
            if (occupied == null) {
                occupied = new BitSet(size());
                for (int i = 0, size = size(); i < size; i++) {
                    if (!getStackInSlot(i).isEmpty()) occupied.set(i);
                }
                occupiedSlots = occupied;
            }
            return occupied;
        }

        private void updateOccupiedSlot(int slot) {
            revision++;
            if (occupiedSlots != null) occupiedSlots.set(slot, !getStackInSlot(slot).isEmpty());
        }

        private void invalidateOccupiedSlots() {
            revision++;
            occupiedSlots = null;
        }

        @Override
        public int getSlotLimit(int slot) {
            return machine.patternInventory.getSlotLimit(slot);
        }

        @Override
        public ItemStack getStackInSlot(int slotIndex) {
            return machine.patternInventory.getStackInSlot(slotIndex);
        }

        @Override
        public boolean isItemValid(int slotIndex, ItemStack stack) {
            return machine.patternInventory.isItemValid(slotIndex, stack);
        }

        @Override
        public boolean requiresDistinctOutputs() {
            return true;
        }

        @Override
        public void stagePattern(int slot, ItemStack stack) {
            // 批量移动已通过槽位过滤；整批提交前不触发库存监听、退料或清除待产物。
            machine.patternInventory.stacks[slot] = stack;
        }

        @Override
        public void commitPattern(int slot) {
            machine.patternInventory.onContentsChanged(slot);
            machine.onPatternChange(slot);
        }

        @Override
        public void setItemDirect(int slotIndex, ItemStack stack) {
            stagePattern(slotIndex, stack);
            commitPattern(slotIndex);
        }
    }
}

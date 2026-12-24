package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.api.gui.configurators.MultiMachineModeFancyConfigurator;
import com.gtocore.common.data.GTORecipeTypes;
import com.gtocore.common.data.GTORecipes;
import com.gtocore.common.machine.trait.InternalSlotRecipeHandler;
import com.gtocore.config.GTORules;
import com.gtocore.integration.jade.AEKeyTooltip;

import com.gtolib.ae2.pattern.ParallelAEProcessingPattern;
import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.trait.MEStorageCapacity;
import com.gtolib.api.machine.trait.NotifiableNotConsumableFluidHandler;
import com.gtolib.api.machine.trait.NotifiableNotConsumableItemHandler;
import com.gtolib.api.network.NetworkPack;
import com.gtolib.api.recipe.RecipeBuilder;
import com.gtolib.api.recipe.RecipeType;
import com.gtolib.api.wireless.PartProxyConnections;
import com.gtolib.utils.LegacyIO;
import com.gtolib.utils.RLUtils;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.IWailaDisplayProvider;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.TabsWidget;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.fancyconfigurator.ButtonConfigurator;
import com.gregtechceu.gtceu.api.machine.fancyconfigurator.CircuitFancyConfigurator;
import com.gregtechceu.gtceu.api.machine.fancyconfigurator.FancyInvConfigurator;
import com.gregtechceu.gtceu.api.machine.fancyconfigurator.FancyTankConfigurator;
import com.gregtechceu.gtceu.api.machine.feature.IDataStickInteractable;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.trait.CircuitHandler;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableInventory;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.Circuits;
import com.gregtechceu.gtceu.api.recipe.handler.IFilteredHandler;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.api.transfer.forge.MenuItemAdapter;
import com.gregtechceu.gtceu.api.transfer.key.KeyInventory;
import com.gregtechceu.gtceu.api.transfer.key.Keys;
import com.gregtechceu.gtceu.client.util.TooltipHelper;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.elements.Button;
import com.gregtechceu.gtceu.uipro.elements.ItemSlot;
import com.gregtechceu.gtceu.uipro.elements.Switch;
import com.gregtechceu.gtceu.uipro.elements.TextField;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uiwidgets.icon.WidgetIcons;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fluids.FluidStack;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.stacks.*;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.storage.AEKeyFilter;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.core.definitions.AEItems;
import appeng.crafting.pattern.EncodedPatternItem;
import appeng.crafting.pattern.ProcessingPatternItem;

import com.gto.datasynclib.FieldDataManager;
import com.gto.datasynclib.IFieldDataHolder;
import com.gto.datasynclib.LazyFieldDataManager;
import com.gto.datasynclib.LogicalSide;
import com.gto.datasynclib.annotations.AdditionalHolder;
import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;
import com.gto.datasynclib.datastream.codec.JavaValueOps;
import com.gto.datasynclib.datastream.codec.ValueOps;
import com.gto.datasynclib.util.ByteBufCodecExtends;
import com.gto.fastcollection.fastutil.OpenCacheHashSet;
import com.gto.recipesearch.IntLongMap;

import com.lowdragmc.lowdraglib.gui.modular.ModularUIContainer;
import com.lowdragmc.lowdraglib.gui.util.ClickData;
import com.suried.gtoutils.level.LoadedChunks;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.stack.EmiStack;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.ObjLongConsumer;

import javax.annotation.ParametersAreNonnullByDefault;

@DataGeneratorScanned
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class MEPatternBufferPartMachineV2 extends MEPatternPartMachine<MEPatternBufferPartMachineV2.InternalSlot> implements IDataStickInteractable, IWailaDisplayProvider {

    @AdditionalHolder
    private final MEStorageCapacity capacity = MEStorageCapacity.forMEHatch(this, this::isCapacityLimited);

    protected boolean isCapacityLimited() {
        return GTORules.ME_CAPACITY_LIMIT.get();
    }

    @RegisterLanguage(cn = "此样板物品输入槽", en = "The item input slots of this pattern")
    public static final String ITEM_SPECIAL = "gtceu.ae.pattern_part_machine.ITEM_SPECIAL";
    @RegisterLanguage(cn = "此样板流体输入槽", en = "The fluid input slots of this pattern")
    public static final String FLUID_SPECIAL = "gtceu.ae.pattern_part_machine.FLUID_SPECIAL";
    @RegisterLanguage(cn = "此样板电路输入槽", en = "The circuit input slot of this pattern")
    public static final String CIRCUIT_SPECIAL = "gtceu.ae.pattern_part_machine.CIRCUIT_SPECIAL";
    @RegisterLanguage(cn = "此样板记录的配方", en = "The recipe recorded by this pattern")
    public static final String RECIPE_SPECIAL = "gtceu.ae.pattern_part_machine.RECIPE_SPECIAL";
    @RegisterLanguage(cn = "点此查看配方详情", en = "Click to see recipe details")
    public static final String VIEW_RECIPE = "gtceu.ae.pattern_part_machine.VIEW_RECIPE";
    @RegisterLanguage(cn = "当前并没有记录任何配方", en = "No recipe is recorded currently")
    public static final String NO_RECIPE = "gtceu.ae.pattern_part_machine.NO_RECIPE";
    @RegisterLanguage(cn = "EMI 中找不到配方 %s", en = "Recipe %s is not available in EMI")
    public static final String RECIPE_NOT_IN_EMI = "gtocore.pattern_buffer.recipe_not_in_emi";
    @RegisterLanguage(cn = "解除当前机器的配方锁定", en = "Clear the recipe lock of this machine")
    public static final Component CLEAR_RECIPE_SLOT = Component.translatable("gtceu.ae.pattern_part_machine.clear_recipe");
    @RegisterLanguage(cn = "当前机器的配方锁定已清除", en = "The recipe lock of this machine has been cleared")
    public static final String CLEAR_RECIPE_SLOT_MSG = "gtceu.ae.pattern_part_machine.clear_recipe_msg";
    @RegisterLanguage(cn = "打开emi页面后，选择一个配方，用“+”按钮将其添加到样板中。", en = "After opening the emi page, select a recipe and use the \"+\" button to add it to the pattern.")
    public static final String ADD_RECIPE_MSG = "gtceu.ae.pattern_part_machine.clear_recipe_msg2";
    @RegisterLanguage(cn = "此样板物品与流体配置", en = "The item and fluid configuration of this pattern")
    public static final String PATTERN_CONFIGURATION = "gtceu.ae.pattern_part_machine.PATTERN_CONFIGURATION";
    @RegisterLanguage(cn = "发信合成模式", en = "Emitting crafting mode")
    public static final String EMITTING_CRAFTING_MODE = "gtceu.ae.pattern_part_machine.EMITTING_CRAFTING_MODE";
    @RegisterLanguage(cn = "物品不够时请求合成", en = "Request crafting when items are insufficient")
    public static final String REQUEST_CRAFTING_WHEN_INSUFFICIENT = "gtceu.ae.pattern_part_machine.REQUEST_CRAFTING_WHEN_INSUFFICIENT";
    @RegisterLanguage(cn = "已锁定，由样板内的配方自动拉取虚拟成分进行合成", en = "Locked, automatically pull virtual ingredients for crafting according to the recipe in the pattern")
    public static final Component ITEM_LOCKED = Component.translatable("gtceu.ae.pattern_part_machine.locked_emitting_crafting_mode");
    @RegisterLanguage(cn = "该模式与标准发信器的合成卡功能相似，在下单请求该物品后，机器会使用样板中的配方被动持续向机器内输入",
                      en = "This mode is similar to the crafting card function of a standard emitter. " +
                              "After placing an order for the item, the machine will passively and continuously input items into the machine using the recipe in the pattern.")
    public static final String EMITTING_CRAFTING_MODE_TOOLTIP = "gtceu.ae.pattern_part_machine.EMITTING_CRAFTING_MODE_TOOLTIP";
    @RegisterLanguage(cn = "需要先在此槽放入处理样板（发信合成监听样板产物的下单请求）",
                      en = "Put a processing pattern in this slot first (emitting crafting watches orders for the pattern's output)")
    public static final Component EMITTING_CRAFTING_MODE_NEED_PATTERN = Component.translatable("gtocore.pattern_buffer.emitting_crafting_mode.need_pattern");
    @RegisterLanguage(cn = "需要先在此槽放入样板", en = "Put a pattern in this slot first")
    public static final Component PATTERN_REQUIRED = Component.translatable("gtocore.pattern_buffer.pattern_required");
    @RegisterLanguage(cn = "低存量触发模式", en = "Low stock triggering mode")
    public static final String LOW_STOCK_TRIGGERING_MODE = "gtceu.ae.pattern_part_machine.LOW_STOCK_TRIGGERING_MODE";
    @RegisterLanguage(cn = "该模式会在网络库存量低于设定数量时触发持续被动配方输入，直到库存量满足要求。",
                      en = "This mode will trigger continuous passive recipe input when the network inventory is below the set quantity, until the inventory meets the requirements.")
    public static final String LOW_STOCK_TRIGGERING_MODE_TOOLTIP = "gtceu.ae.pattern_part_machine.LOW_STOCK_TRIGGERING_MODE_TOOLTIP";
    @RegisterLanguage(cn = "低存量库存触发阈值", en = "Low stock triggering threshold")
    public static final String LOW_STOCK_TRIGGERING_THRESHOLD = "gtceu.ae.pattern_part_machine.LOW_STOCK_TRIGGERING_THRESHOLD";
    @RegisterLanguage(cn = "被动输入乘数", en = "Passive input multiplier")
    public static final String PASSIVE_INPUT_MULTIPLIER = "gtceu.ae.pattern_part_machine.PASSIVE_INPUT_MULTIPLIER";
    @RegisterLanguage(cn = "按照设定的乘数调整被动输入的数量。例如，设定为10时，按样板配置的数量×10进行被动输入。",
                      en = "Adjust the quantity of passive input according to the set multiplier. For example, when set to 10, passive input will be performed according to the quantity configured in the pattern x10.")
    public static final String PASSIVE_INPUT_MULTIPLIER_TOOLTIP = "gtceu.ae.pattern_part_machine.PASSIVE_INPUT_MULTIPLIER_TOOLTIP";

    /// EMI 配方页的"+"按钮：把选中的配方写进指定样板槽（客户端发往服务端）
    public static final NetworkPack SET_ID_CHANNEL = NetworkPack.registerC2S("me_pattern_buffer_set_id_channel", (player, buf) -> {
        var blockPos = buf.readBlockPos();
        var slot = buf.readVarInt();
        var recipeId = ByteBufCodecExtends.RESOURCE_LOCATION_CODEC.decode(buf);
        if (!(player.containerMenu instanceof ModularUIContainer container) || !(container.getModularUI().holder instanceof MEPatternBufferPartMachineV2 machine)) return;
        if (machine.isRemoved() || machine.getLevel() != player.level() || !machine.getPos().equals(blockPos)) return;
        if (slot < 0 || slot >= machine.getMaxPatternCount() || machine.getPatternInventory().getStackInSlot(slot).isEmpty()) return;
        if (RecipeBuilder.get(recipeId) == null) return;
        machine.setSlotRecipeId(slot, recipeId);
    });

    static final int SHARE_SLOTS = 9;
    static final int SHARE_TANK_CAPACITY = 64000;
    public static final String DATA_STICK_POS = "pos";
    static final String JADE_FORMED = "formed";
    static final String JADE_PROXIES = "proxies";
    static final String JADE_ITEMS = "items";
    static final String JADE_FLUIDS = "fluids";
    private static final String ITEM_SHARE_INVENTORY = "si";
    private static final String ITEM_SHARE_TANKS = "st";
    private static final String ITEM_CIRCUIT = "ci";
    private static final String ITEM_RECIPE_TYPE = "rt";
    private static final AEKeyFilter NOT_ENCODED_PATTERN = key -> !(key instanceof AEItemKey itemKey && itemKey.getItem() instanceof EncodedPatternItem);

    @Override
    public @Nullable GTRecipeType gto$getRecipeType() {
        return recipeType;
    }

    @Override
    public @Nullable Collection<GTRecipeType> gto$getRecipeTypes() {
        return recipeTypes;
    }

    @SaveToDisk
    @SyncToClient
    @Getter
    private final ArrayList<GTRecipeType> recipeTypes = new ArrayList<>();
    @SaveToDisk
    @SyncToClient
    @Getter
    public GTRecipeType recipeType = null;

    @SaveToDisk
    public final NotifiableNotConsumableItemHandler shareInventory;
    @SaveToDisk
    public final NotifiableNotConsumableFluidHandler shareTank;
    @SaveToDisk
    public final NotifiableInventory<AEItemKey> circuitInventorySimulated;

    @SaveToDisk
    private final Set<BlockPos> proxies = new OpenCacheHashSet<>();
    private final Set<MEPatternBufferProxyPartMachineV2> proxyMachines = new ReferenceOpenHashSet<>();
    private int proxySweepAt;
    public final InternalSlotRecipeHandler internalRecipeHandler;

    protected ConfiguratorPanel configuratorPanel;

    @Getter
    @SaveToDisk(defaultValue = "0")
    private int priority = 0;

    @Getter
    private final PatternBufferType type;

    public MEPatternBufferPartMachineV2(MetaMachineBlockEntity holder, PatternBufferType type) {
        super(holder, type.getSlots());
        this.type = type;
        BooleanSupplier loaded = () -> !isRemoved();
        this.shareInventory = createShareInventory(loaded);
        this.shareTank = createShareTank(loaded);
        this.circuitInventorySimulated = createCircuit(loaded);
        this.internalRecipeHandler = new InternalSlotRecipeHandler(this, getInternalInventory());
        this.shareInventory.addChangedListener(this::onSharedStorageChanged);
        this.shareTank.addChangedListener(this::onSharedStorageChanged);
    }

    protected void onSharedStorageChanged() {
        markVirtualInputsStale();
    }

    protected void onSlotSharedStorageChanged(int index) {
        markVirtualInputStale(index);
    }

    private void setPriority(int priority) {
        if (priority == Integer.MIN_VALUE) return;
        this.priority = priority;
        circuitInventorySimulated.setPriority(priority);
        RecipeHandlerUnit.notify(this);
    }

    @Override
    public boolean isRecipeHandlingActive() {
        // 整仓开关同步切换三个公共仓。单独停用共享输入或某个样板不能连带停用其他原料。
        return circuitInventorySimulated.isActive() || shareInventory.isActive() || shareTank.isActive();
    }

    NotifiableNotConsumableItemHandler createShareInventory(BooleanSupplier enabled) {
        var h = new NotifiableNotConsumableItemHandler(this, SHARE_SLOTS, IO.NONE) {

            @Override
            public boolean isActive() {
                return super.isActive() && enabled.getAsBoolean();
            }

            @Override
            public void addToSearchMap(@NotNull IntLongMap target, @NotNull GTRecipeType type) {
                // GTM 的单仓缓存不区分配方类型，维度数据和数据光盘须按当前类型转换。
                if (!storage.isEmpty()) fillSearchMap(type, target);
            }
        };
        h.setFilter(NOT_ENCODED_PATTERN);
        return h;
    }

    private NotifiableNotConsumableFluidHandler createShareTank(BooleanSupplier enabled) {
        return new NotifiableNotConsumableFluidHandler(this, SHARE_SLOTS, SHARE_TANK_CAPACITY) {

            @Override
            public boolean isActive() {
                return super.isActive() && enabled.getAsBoolean();
            }

            @Override
            public void addToSearchMap(@NotNull IntLongMap target, @NotNull GTRecipeType type) {
                if (!storage.isEmpty()) fillSearchMap(type, target);
            }
        };
    }

    private CircuitHandler createCircuit(BooleanSupplier enabled) {
        return new CircuitHandler(this) {

            @Override
            public boolean isActive() {
                return super.isActive() && enabled.getAsBoolean();
            }

            @Override
            public void addToSearchMap(@NotNull IntLongMap target, @NotNull GTRecipeType type) {
                fillSearchMap(type, target);
            }
        };
    }

    @Override
    public boolean allowWirelessConnection() {
        return type.isWireless();
    }

    @Override
    protected boolean hasRecipeCacheButtons() {
        return type.hasRecipeCacheButtons();
    }

    @Override
    public InternalSlot[] createInternalSlotArray() {
        return new InternalSlot[getMaxPatternCount()];
    }

    @Override
    public boolean patternFilter(ItemStack stack) {
        if (stack.is(AEItems.BLANK_PATTERN.asItem())) return true;
        if (!isRemote() && stack.getOrCreateTag().tags.get("recipe") instanceof StringTag stringTag) {
            var recipe = RecipeBuilder.get(RLUtils.parse(stringTag.getAsString()));
            if (recipe != null) {
                if (recipeType == null) {
                    if (!recipeTypes.isEmpty() && !RecipeType.available(recipe.recipeType, recipeTypes.toArray(new GTRecipeType[0])) && !isUsableByProxies(recipe.recipeType)) return false;
                } else if (!RecipeType.available(recipe.recipeType, recipeType)) {
                    return false;
                }
            }
        }
        var f = stack.getItem() instanceof ProcessingPatternItem;
        if (!f) return false;
        return checkDuplicatedPattern(this, stack);
    }

    @Override
    public InternalSlot createInternalSlot(int i) {
        return new InternalSlot(this, i);
    }

    @Override
    public List<RecipeHandlerUnit> getRecipeHandlers() {
        return internalRecipeHandler.getSlotHandlers();
    }

    @Override
    public boolean canShared() {
        return true;
    }

    void addProxy(MEPatternBufferProxyPartMachineV2 proxy) {
        proxies.add(proxy.getPos());
        proxyMachines.add(proxy);
        onChanged();
    }

    void removeProxy(MEPatternBufferProxyPartMachineV2 proxy) {
        proxies.remove(proxy.getPos());
        proxyMachines.remove(proxy);
        onChanged();
    }

    /// 镜像所在区块卸载：保留绑定位置，只是暂时拿不到它那台机器
    void unloadProxy(MEPatternBufferProxyPartMachineV2 proxy) {
        proxyMachines.remove(proxy);
    }

    /// 缓存配方的类型是否还有机器能跑（主机器或任一镜像的机器）；有镜像未加载或未成型时无法判断，视为能跑
    public boolean isRecipeTypeUsable(GTRecipeType type) {
        if (recipeTypes.isEmpty() || recipeTypes.contains(type)) return true;
        return isUsableByProxies(type);
    }

    private boolean isUsableByProxies(GTRecipeType type) {
        if (proxyMachines.size() < proxies.size() && !dropDeadProxies()) return true;
        for (var proxy : proxyMachines) {
            var controllers = proxy.getControllers();
            if (controllers.isEmpty()) return true;
            for (var controller : controllers) {
                if (controller instanceof IRecipeLogicMachine machine && GTRecipeType.available(type, machine.getAvailableRecipeTypes())) return true;
            }
        }
        return false;
    }

    private boolean dropDeadProxies() {
        if (!(getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return false;
        var now = getOffsetTimer();
        if (now < proxySweepAt) return false;
        proxySweepAt = now + 200;
        var self = getPos();
        if (proxies.removeIf(pos -> LoadedChunks.isLoaded(level, pos) && !(MetaMachine.getMachine(LoadedChunks.blockEntity(level, pos)) instanceof MEPatternBufferProxyPartMachineV2 proxy && self.equals(proxy.getBufferPos())))) {
            onChanged();
        }
        return proxyMachines.size() >= proxies.size();
    }

    private void refundAll(ClickData clickData) {
        if (!clickData.isRemote) {
            for (InternalSlot internalSlot : getInternalInventory()) {
                internalSlot.refund();
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (recipeType == GTORecipeTypes.DUMMY_RECIPES || recipeType == GTORecipeTypes.HATCH_COMBINED) {
            recipeType = null;
        }
        if (!recipeTypes.isEmpty()) {
            MultiMachineModeFancyConfigurator.verify(recipeTypes, recipeType, () -> recipeType = null);
        }
        circuitInventorySimulated.setPriority(priority);
    }

    @Override
    public void onUnload() {
        PartProxyConnections.PATTERN_BUFFERS.unregisterTarget(getLevel(), getPos());
        super.onUnload();
    }

    @Override
    public void attachSideTabs(TabsWidget sideTabs) {
        super.attachSideTabs(sideTabs);
        sideTabs.attachSubTab(new MultiMachineModeFancyConfigurator(recipeTypes, recipeType, this::setRecipeType));
        sideTabs.attachSubTab(IFilteredHandler.createPriorityConfigurator(this::getPriority, this::setPriority));
    }

    @Override
    public void addedToController(IMultiController controller) {
        super.addedToController(controller);
        this.recipeTypes.clear();
        this.recipeTypes.addAll(MultiMachineModeFancyConfigurator.extractRecipeTypes(this.getController()));
        MultiMachineModeFancyConfigurator.verify(recipeTypes, recipeType, () -> recipeType = null);
        for (InternalSlot internalSlot : getInternalInventory()) {
            internalSlot.verify();
        }
    }

    @Override
    public void setAvailableRecipeTypes(@NotNull GTRecipeType[] types) {
        this.recipeTypes.clear();
        this.recipeTypes.addAll(Arrays.asList(types));
        MultiMachineModeFancyConfigurator.verify(recipeTypes, recipeType, () -> recipeType = null);
    }

    @Override
    public void removedFromController(IMultiController controller) {
        super.removedFromController(controller);
        this.recipeTypes.clear();
    }

    public void setRecipeType(GTRecipeType type) {
        if (type != recipeType) {
            recipeType = type;
            if (!isRemote()) {
                // 总成模式覆盖机器模式：丢掉与新模式不符的槽位缓存，再按新模式重读样板配方
                var slots = getInternalInventory();
                for (int i = 0; i < slots.length; i++) {
                    slots[i].setRecipe(slots[i].recipe);
                    if (slots[i].recipe == null) reloadPatternRecipe(i);
                }
            }
            for (var c : getControllers()) {
                if (c instanceof IRecipeLogicMachine machine) {
                    machine.getRecipeLogic().markLastRecipeDirty();
                    machine.getRecipeLogic().updateTickSubscription();
                }
            }
        }
    }

    @Override
    public void onPatternChange(int index) {
        getInternalInventory()[index].setLock(false);
        super.onPatternChange(index);
        // super 里 decodePattern 读到的样板配方会被随后的 InternalSlot.onPatternChange 清掉，这里补读
        if (!isRemote()) reloadPatternRecipe(index);
    }

    private void reloadPatternRecipe(int index) {
        if (hasIncompleteEditorPattern(index)) return;
        var stack = getInternalPatternInventory().getStackInSlot(index);
        if (stack.getItem() instanceof ProcessingPatternItem) MEPatternVirtualInputHelper.readRecipeTag(stack, getInternalInventory()[index]::setRecipe);
    }

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder) {
        var slot = getPushSlot(patternDetails);
        return slot != null && slot.pushPattern(patternDetails, inputHolder);
    }

    @Nullable
    protected InternalSlot getPushSlot(IPatternDetails patternDetails) {
        return getDetailsSlotMap().get(patternDetails);
    }

    public long limitInputParallel(ParallelAEProcessingPattern pattern, long parallel) {
        if (!capacity.isEnabled()) return parallel;
        var slot = getPushSlot(pattern);
        if (slot == null) return 0;
        return slot.limitInputParallel(pattern.getInputs(), parallel);
    }

    @Override
    public @Nullable IPatternDetails decodePattern(ItemStack stack, int index) {
        var pattern = super.decodePattern(stack, index);
        if (pattern == null) return null;
        if (getInternalInventory()[index].recipe == null) {
            MEPatternVirtualInputHelper.readRecipeTag(stack, getInternalInventory()[index]::setRecipe);
        }
        return pattern;
    }

    @Override
    public IPatternDetails convertPattern(IPatternDetails pattern, int index) {
        var slot = getInternalInventory()[index];
        boolean slotWasLocked = slot.isLock();
        if (slotWasLocked) slot.setLock(false);
        return MEPatternVirtualInputHelper.convertPattern(pattern, this::getGrid, this::getActionSource,
                slot.circuitInventory, slot.shareInventory.storage, slot.shareTank.storage,
                shareInventory.storage, shareTank.storage, null,
                slot.virtualInputAvailability, true, slotWasLocked, () -> {
                    slot.setLock(true);
                    return true;
                });
    }

    protected IPatternDetails convertWildcardPattern(IPatternDetails pattern, int index, boolean slotWasLocked, java.util.function.BooleanSupplier lockOnce) {
        var slot = getInternalInventory()[index];
        return MEPatternVirtualInputHelper.convertPattern(pattern, this::getGrid, this::getActionSource,
                slot.circuitInventory, slot.shareInventory.storage, slot.shareTank.storage,
                shareInventory.storage, shareTank.storage, null,
                slot.virtualInputAvailability, false, slotWasLocked, lockOnce);
    }

    @Override
    MEVirtualInputAvailability virtualInputAvailability(int index) {
        return getInternalInventory()[index].virtualInputAvailability;
    }

    @Override
    protected BooleanSupplier recipeCachedFlag(int index) {
        var slot = getInternalInventory()[index];
        return () -> slot.recipe != null;
    }

    // ==================== 单槽配方 ====================

    /** 样板槽记录的配方：优先取已缓存的配方，否则读样板物品上的 {@code recipe} 标签；槽号越界或都没有时返回 null。 */
    @Nullable
    public ResourceLocation getSlotRecipeId(int slot) {
        if (slot < 0 || slot >= getMaxPatternCount()) return null;
        var stack = getPatternInventory().getStackInSlot(slot);
        if (!(stack.getItem() instanceof ProcessingPatternItem)) return null;
        var recipe = getInternalInventory()[slot].recipe;
        if (recipe != null) return recipe.id;
        if (stack.getTag() == null) return null;
        var recipeId = stack.getTag().getString("recipe");
        // 空串会被解析成 "minecraft:"
        return recipeId.isEmpty() ? null : ResourceLocation.tryParse(recipeId);
    }

    /** 把配方写进样板物品的 {@code recipe} 标签并缓存到该槽；{@code recipeId} 为空或查无此配方时清除。槽里没有样板时不做任何事。 */
    public void setSlotRecipeId(int slot, @Nullable ResourceLocation recipeId) {
        if (slot < 0 || slot >= getMaxPatternCount()) return;
        var stack = getPatternInventory().getStackInSlot(slot);
        if (!(stack.getItem() instanceof ProcessingPatternItem)) return;
        var recipe = recipeId == null ? null : RecipeBuilder.get(recipeId);
        if (recipe == null) stack.getOrCreateTag().remove("recipe");
        else stack.getOrCreateTag().putString("recipe", recipe.id.toString());
        getInternalInventory()[slot].setRecipe(recipe);
        // 改样板物品的 NBT 不会触发物品栏回调，要标记同步和存盘
        getPatternInventory().onContentsChanged(slot);
        onChanged();
    }

    @Override
    public boolean supportsSlotConfig() {
        return true;
    }

    @Override
    protected boolean supportsPatternEditor() {
        return true;
    }

    /** 单槽配置：配方处理开关、物品输入、流体输入、电路、记录的配方，各占一个面板区块。 */
    @Override
    protected void buildSlotConfig(UIElement column, int index) {
        var slot = getInternalInventory()[index];

        var handling = MEPatternPartUI.section(column, RECIPE_HANDLING);
        handling.addChild(MEPatternPartUI.labeledRow(handling.getContentWidth(), RECIPE_HANDLING_ENABLED,
                Switch.of(slot::isRecipeProcessingEnabled, enabled -> setPatternSlotActive(index, enabled)), RECIPE_HANDLING_TOOLTIP));

        var items = MEPatternPartUI.section(column, ITEM_SPECIAL);
        MEPatternPartUI.slotRows(items, slot.lockableInventory.getSlots(),
                // 样板被虚拟输入锁定时只读（锁定状态由服务端判定下发）
                i -> MEPatternPartUI.missingVirtualInputOverlay(ItemSlot.of(slot.lockableInventory, i).disabled(slot::isLock, ITEM_LOCKED),
                        () -> slot.isMissingVirtualItemSlot(i)));

        var fluids = MEPatternPartUI.section(column, FLUID_SPECIAL);
        MEPatternPartUI.fluidSlots(fluids, slot.shareTank.storage,
                (i, tank) -> MEPatternPartUI.missingVirtualInputOverlay(tank, () -> slot.isMissingVirtualFluidSlot(i)));

        var circuitStorage = slot.circuitInventory.storage;
        MEPatternPartUI.section(column, CIRCUIT_SPECIAL).addChild(MEPatternPartUI.circuitRow(
                MEPatternPartUI.readOnlyCircuitSlot(circuitStorage),
                () -> MEPatternPartUI.circuitOf(circuitStorage),
                circuit -> MEPatternPartUI.setCircuit(circuitStorage, circuit)));

        var recipe = MEPatternPartUI.section(column, RECIPE_SPECIAL);
        var recipeField = TextField.of(0, () -> {
            var recipeId = getSlotRecipeId(index);
            return recipeId == null ? "" : recipeId.toString();
        }, text -> setSlotRecipeId(index, ResourceLocation.tryParse(text))).setRightClickClear(true);
        recipeField.layout(l -> l.flexGrow(1));
        recipeField.setHoverTooltips(Component.translatable(ADD_RECIPE_MSG));
        // 没有已编码样板时整行只读：查看、输入、清除三个控件一起叠斜纹，悬停说明原因
        recipe.addChild(UIElement.centeredRow(UISizes.CONTROL_HEIGHT).layout(l -> l.width(recipe.getContentWidth()))
                .disabled(() -> !(getPatternInventory().getStackInSlot(index).getItem() instanceof ProcessingPatternItem), PATTERN_REQUIRED).addChildren(
                        Button.glyph("?")
                                .bindTooltip(() -> Component.translatable(getSlotRecipeId(index) != null ? VIEW_RECIPE : NO_RECIPE))
                                .setOnClientClick(() -> {
                                    var recipeId = getSlotRecipeId(index);
                                    if (recipeId != null) displayEmiRecipe(recipeId);
                                }),
                        recipeField,
                        Button.glyph("×").setVariant(UITheme.ButtonVariant.DANGER)
                                .setOnServerClick(() -> {
                                    if (!(getPatternInventory().getStackInSlot(index).getItem() instanceof ProcessingPatternItem)) return;
                                    slot.setRecipe(null);
                                    onChanged();
                                })
                                .tooltips(CLEAR_RECIPE_SLOT)));
    }

    @OnlyIn(Dist.CLIENT)
    private static void displayEmiRecipe(ResourceLocation recipeId) {
        // 先按 id 在 EMI 里找这条配方
        var emiRecipe = EmiApi.getRecipeManager().getRecipe(recipeId);
        if (emiRecipe == null) {
            for (var recipe : GTORecipes.EMI_RECIPES) {
                if (recipeId.equals(recipe.getId())) {
                    emiRecipe = recipe;
                    break;
                }
            }
        }
        if (emiRecipe != null) {
            EmiApi.displayRecipe(emiRecipe);
            return;
        }
        // EMI 里没有这条配方（如所在类别不在 EMI 展示）：退而打开它第一个物品产物的全部配方
        var definition = RecipeBuilder.get(recipeId);
        if (definition != null) {
            var outputs = definition.itemOutputs;
            for (int i = 0; i < outputs.size(); i++) {
                if (outputs.outputKey(i) instanceof AEItemKey key) {
                    EmiApi.displayRecipes(EmiStack.of(key.toStack()));
                    return;
                }
            }
        }
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.translatable(RECIPE_NOT_IN_EMI, recipeId.toString()), true);
    }

    public @Nullable GTRecipeType getEffectiveRecipeType() {
        return recipeType;
    }

    @Override
    protected GTRecipeType groupRecipeType() {
        return recipeType;
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel configuratorPanel) {
        this.configuratorPanel = configuratorPanel;
        configuratorPanel.attachConfigurators(new ButtonConfigurator(WidgetIcons.REFUND, this::refundAll).setTooltips(List.of(Component.translatable("gui.gtceu.refund_all.desc"))));
        configuratorPanel.attachConfigurators(new CircuitFancyConfigurator(circuitInventorySimulated.storage));
        configuratorPanel.attachConfigurators(new FancyInvConfigurator(shareInventory.storage, Component.translatable("gui.gtceu.share_inventory.title")).setTooltips(List.of(Component.translatable("gui.gtceu.share_inventory.desc.0"), Component.translatable("gui.gtceu.share_inventory.desc.1"))));
        configuratorPanel.attachConfigurators(new FancyTankConfigurator(shareTank.storage, Component.translatable("gui.gtceu.share_tank.title")).setTooltips(List.of(Component.translatable("gui.gtceu.share_tank.desc.0"), Component.translatable("gui.gtceu.share_inventory.desc.1"))));
        super.attachConfigurators(configuratorPanel);
    }

    @Override
    public void saveToItem(CompoundTag tag) {
        super.saveToItem(tag);
        tag.put(ITEM_SHARE_INVENTORY, shareInventory.storage.serializeNBT());
        tag.put(ITEM_SHARE_TANKS, shareTank.storage.serializeNBT());
        tag.put(ITEM_CIRCUIT, circuitInventorySimulated.storage.serializeNBT());
        if (recipeType != null && recipeType != GTORecipeTypes.DUMMY_RECIPES && recipeType != GTORecipeTypes.HATCH_COMBINED) {
            tag.putString(ITEM_RECIPE_TYPE, recipeType.registryName.toString());
        }
    }

    @Override
    public void loadFromItem(CompoundTag tag) {
        recipeType = null;
        if (tag.contains(ITEM_RECIPE_TYPE, Tag.TAG_STRING)) {
            String typeId = tag.getString(ITEM_RECIPE_TYPE);
            if (!typeId.isEmpty()) {
                var rl = ResourceLocation.tryParse(typeId);
                if (rl != null) {
                    var loaded = GTRegistries.RECIPE_TYPES.get(rl);
                    if (loaded != null && loaded != GTORecipeTypes.DUMMY_RECIPES && loaded != GTORecipeTypes.HATCH_COMBINED) {
                        recipeType = loaded;
                    }
                }
            }
        }
        super.loadFromItem(tag);
        shareInventory.storage.deserializeNBT(tag.get(ITEM_SHARE_INVENTORY));
        var tanks = tag.get(ITEM_SHARE_TANKS);
        if (tanks instanceof ListTag legacyTanks) {
            readLegacyTanks(shareTank.storage, legacyTanks);
        } else if (tanks != null) {
            shareTank.storage.deserializeNBT(tanks);
        }
        circuitInventorySimulated.storage.deserializeNBT(tag.get(ITEM_CIRCUIT));
        onChanged();
        if (recipeType != null) {
            requestSync();
        }
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    static void readLegacyTanks(KeyInventory<AEFluidKey> storage, ListTag tanks) {
        int size = Math.min(tanks.size(), storage.size());
        for (int i = 0; i < size; i++) {
            var t = tanks.getCompound(i);
            if (t.isEmpty()) continue;
            var fluid = FluidStack.loadFluidStackFromNBT(t);
            storage.set(i, Keys.fluid(fluid), fluid.getAmount());
        }
    }

    @Override
    public InteractionResult onDataStickShiftUse(Player player, ItemStack dataStick) {
        dataStick.getOrCreateTag().putIntArray(DATA_STICK_POS, new int[] { getPos().getX(), getPos().getY(), getPos().getZ() });
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendWailaTooltip(CompoundTag data, ITooltip iTooltip, BlockAccessor blockAccessor, IPluginConfig iPluginConfig) {
        if (!data.getBoolean(JADE_FORMED)) return;
        var proxies = data.getInt(JADE_PROXIES);
        if (proxies > 0) iTooltip.add(Component.translatable("gtceu.top.proxies_bound", proxies).withStyle(TooltipHelper.RAINBOW_HSL_SLOW));
        readBufferTag(iTooltip, data);
    }

    @Override
    public void appendWailaData(CompoundTag data, BlockAccessor blockAccessor) {
        if (!isFormed()) {
            data.putBoolean(JADE_FORMED, false);
            return;
        }
        data.putBoolean(JADE_FORMED, true);
        var proxies = proxyMachines.size();
        if (proxies > 0) data.putInt(JADE_PROXIES, proxies);
        writeBufferTag(data, this);
    }

    @Override
    public void clearMachineRecipeCache() {
        var slots = getInternalInventory();
        for (int i = 0; i < slots.length; i++) {
            slots[i].setRecipe(null);
            reloadPatternRecipe(i);
        }
        getControllers().forEach(controller -> {
            if (controller instanceof IRecipeLogicMachine rlm) {
                rlm.getRecipeLogic().updateTickSubscription();
            }
        });
    }

    @Override
    public void clearPatternRecipeCache() {
        for (var pattern : getInternalPatternInventory()) {
            pattern.getOrCreateTag().remove("recipe");
        }
        ICraftingProvider.requestUpdate(getMainNode());
        clearMachineRecipeCache();
    }

    static void writeBufferTag(CompoundTag data, MEPatternBufferPartMachineV2 buffer) {
        var items = new AEKeyLongMap<AEItemKey>();
        var fluids = new AEKeyLongMap<AEFluidKey>();
        for (InternalSlot slot : buffer.getInternalInventory()) {
            var itemInventory = slot.itemInventory;
            for (int i = 0; i < itemInventory.size(); i++) {
                var key = itemInventory.keyAt(i);
                if (key != null) items.insert(key, itemInventory.amountAt(i));
            }
            var fluidInventory = slot.fluidInventory;
            for (int i = 0; i < fluidInventory.size(); i++) {
                var key = fluidInventory.keyAt(i);
                if (key != null) fluids.insert(key, fluidInventory.amountAt(i));
            }
        }
        AEKeyTooltip.write(data, JADE_ITEMS, items);
        AEKeyTooltip.write(data, JADE_FLUIDS, fluids);
    }

    static void readBufferTag(ITooltip iTooltip, CompoundTag data) {
        AEKeyTooltip.read(iTooltip, data, JADE_ITEMS);
        AEKeyTooltip.readFluids(iTooltip, data, JADE_FLUIDS);
    }

    public static final class InternalSlot extends AbstractRecipeInternalSlot implements IFieldDataHolder {

        private static final String ITEM_INVENTORY = "itemInventory";
        private static final String FLUID_INVENTORY = "fluidInventory";

        @SaveToDisk(listener = "setRecipe")
        public GTRecipeDefinition recipe;
        public final MEPatternBufferPartMachineV2 machine;
        public final int index;
        private final InputSink inputSink;
        private final AEKeyLongMap<AEKey> pendingInputs = new AEKeyLongMap<>(18);
        private final IPatternDetails.PatternInputSink pendingSink = pendingInputs::addTo;
        @SaveToDisk
        public final KeyInventory<AEItemKey> itemInventory = KeyInventory.growable(AEKeyTypes.ITEMS, 1, Long.MAX_VALUE);
        @SaveToDisk
        public final KeyInventory<AEFluidKey> fluidInventory = KeyInventory.growable(AEKeyTypes.FLUIDS, 1, Long.MAX_VALUE);
        private boolean batching;

        @SaveToDisk(skipWhen = "isLock")
        public final NotifiableNotConsumableItemHandler shareInventory;
        @SaveToDisk(skipWhen = "isLock")
        public final NotifiableNotConsumableFluidHandler shareTank;
        @SaveToDisk(skipWhen = "isLock")
        public final NotifiableInventory<AEItemKey> circuitInventory;
        final MEVirtualInputState.LockableItems lockableInventory;
        private final MEVirtualInputAvailability virtualInputAvailability = new MEVirtualInputAvailability();
        @Getter
        @SaveToDisk(defaultValue = "false", listener = "setLock")
        private boolean lock;
        /** 该样板是否参与配方处理；关掉后只保留配置与缓存，不再参与机器配方匹配。 */
        @SaveToDisk(defaultValue = "true")
        private boolean recipeProcessingEnabled = true;
        @Setter
        private boolean shouldLockRecipe = true;
        private final LazyFieldDataManager fieldDataManager = new LazyFieldDataManager(this);

        private InternalSlot(MEPatternBufferPartMachineV2 machine, int index) {
            this.machine = machine;
            this.index = index;
            BooleanSupplier enabled = this::isRecipeActive;
            this.shareInventory = machine.createShareInventory(enabled);
            this.shareTank = machine.createShareTank(enabled);
            this.circuitInventory = machine.createCircuit(enabled);
            this.inputSink = new InputSink(this);
            this.lockableInventory = new MEVirtualInputState.LockableItems(new MenuItemAdapter(shareInventory.storage));
            Runnable onSlotShareChanged = () -> {
                if (!lock) machine.onSlotSharedStorageChanged(index);
            };
            this.shareInventory.addChangedListener(onSlotShareChanged);
            this.shareTank.addChangedListener(onSlotShareChanged);
            itemInventory.setOnChanged(this::onInventoryChanged);
            fluidInventory.setOnChanged(this::onInventoryChanged);
        }

        private void onInventoryChanged() {
            if (!batching) markContentsChanged();
        }

        @SuppressWarnings("rawtypes")
        private boolean isLock(NotifiableInventory circuitInventory) {
            return lock;
        }

        private boolean isLock(NotifiableNotConsumableFluidHandler shareTank) {
            return lock;
        }

        private boolean isLock(NotifiableNotConsumableItemHandler shareInventory) {
            return lock;
        }

        public void verify() {
            if (recipe != null && !machine.isRecipeTypeUsable(recipe.recipeType)) {
                setRecipe(null);
            }
        }

        public void setLock(boolean lock) {
            if (this.lock) {
                circuitInventory.storage.set(0, null, 0);
                shareInventory.storage.clear();
                shareTank.storage.clear();
            }
            if (!lock) virtualInputAvailability.clear();
            this.lock = lock;
            lockableInventory.setLock(lock);
            markAsChanged();
        }

        public boolean isMissingVirtualItemSlot(int slot) {
            return virtualInputAvailability.isItemMissing(slot);
        }

        public boolean isMissingVirtualFluidSlot(int slot) {
            return virtualInputAvailability.isFluidMissing(slot);
        }

        public void setRecipe(@Nullable GTRecipeDefinition recipe) {
            if (!shouldLockRecipe) return;
            if (recipe != null && recipe.registered && (machine.recipeType == null || GTRecipeType.available(recipe.recipeType, machine.recipeType))) {
                this.recipe = recipe;
            } else {
                this.recipe = null;
            }
            markAsChanged();
        }

        public boolean isEmpty() {
            return itemInventory.isEmpty() && fluidInventory.isEmpty();
        }

        private void refund() {
            var network = machine.getMainNode().getGrid();
            if (network != null) {
                MEStorage networkInv = network.getStorageService().getInventory();
                var energy = network.getEnergyService();
                batching = true;
                try {
                    refund(itemInventory, energy, networkInv);
                    refund(fluidInventory, energy, networkInv);
                } finally {
                    batching = false;
                }
                markContentsChanged();
            }
        }

        private void refund(KeyInventory<?> inventory, IEnergyService energy, MEStorage networkInv) {
            for (int i = 0; i < inventory.size(); i++) {
                long count = inventory.amountAt(i);
                if (count <= 0) continue;
                var key = inventory.rawKeyAt(i);
                long inserted = StorageHelper.poweredInsert(energy, networkInv, key, count, machine.getActionSourceField());
                if (inserted > 0) inventory.set(i, key, count - inserted);
            }
        }

        @Override
        public void onPatternChange() {
            setRecipe(null);
            refund();
        }

        @Override
        public boolean isRecipeProcessingEnabled() {
            return recipeProcessingEnabled;
        }

        public boolean isRecipeActive() {
            return recipeProcessingEnabled && machine.isRecipeHandlingActive();
        }

        @Override
        public void setRecipeProcessingEnabled(boolean enabled) {
            recipeProcessingEnabled = enabled;
            markAsChanged();
            markContentsChanged();
        }

        @Override
        public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder) {
            pendingInputs.clear();
            patternDetails.pushInputsToExternalInventory(inputHolder, pendingSink);
            for (var entry : pendingInputs) {
                if (entry.getLongValue() > remainingInputCapacity(entry.getKey())) {
                    pendingInputs.clear();
                    return false;
                }
            }
            batching = true;
            try {
                pendingInputs.fastForEach(inputSink);
                pendingInputs.clear();
            } finally {
                batching = false;
            }
            markContentsChanged();
            return true;
        }

        private long limitInputParallel(IPatternDetails.IInput[] inputs, long parallel) {
            // 加工样板已按 AEKey 合并原料，单次用量是 multiplier。
            for (var input : inputs) {
                long perCraft = input.getMultiplier();
                if (perCraft <= 0) return 0;
                var key = input.getPossibleInputs()[0].what();
                parallel = Math.min(parallel, remainingInputCapacity(key) / perCraft);
                if (parallel == 0) break;
            }
            return parallel;
        }

        private long remainingInputCapacity(AEKey key) {
            long stored = key instanceof AEItemKey item ? itemInventory.count(item) :
                    key instanceof AEFluidKey fluid ? fluidInventory.count(fluid) : Long.MAX_VALUE;
            return Math.max(0, machine.capacity.capacity(key) - stored);
        }

        @Override
        public void deserializeNBT(CompoundTag tag) {
            if (tag.get("recipe") instanceof ByteArrayTag byteArrayTag) {
                var ops = JavaValueOps.create(0);
                setRecipe(GTRecipeDefinition.DATA_CODEC.decode(ops, ops.fromBytes(byteArrayTag.getAsByteArray())));
            }
            ListTag items = tag.getList("inventory", Tag.TAG_COMPOUND);
            for (Tag t : items) {
                if (!(t instanceof CompoundTag ct)) continue;
                var stack = AEItemKey.fromTag(ct);
                if (stack == null) continue;
                var amount = ct.getLong("real");
                if (amount > 0) {
                    itemInventory.insert(stack, amount, false);
                }
            }
            ListTag fluids = tag.getList("fluidInventory", Tag.TAG_COMPOUND);
            for (Tag t : fluids) {
                if (!(t instanceof CompoundTag ct)) continue;
                var stack = AEFluidKey.fromTag(ct);
                if (stack == null) continue;
                var amount = ct.getLong("real");
                if (amount > 0) {
                    fluidInventory.insert(stack, amount, false);
                }
            }
            shareInventory.storage.deserializeNBT(tag.tags.get("inv"));
            if (tag.tags.get("tank") instanceof ListTag tanks) {
                readLegacyTanks(shareTank.storage, tanks);
            }
            var c = tag.getInt("c");
            if (c > 0) Circuits.set(circuitInventory.storage, 0, Math.min(c, Circuits.MAX));
            setLock(tag.getBoolean("l"));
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
            // 存档省略空配方与默认开关，重读同一槽位时不能沿用旧值。
            recipe = null;
            recipeProcessingEnabled = true;
            fieldDataManager.get().readFromValue(data, ops);
        }

        @Override
        public FieldDataManager getFieldDataManager() {
            return fieldDataManager.get();
        }
    }

    private record InputSink(InternalSlot slot) implements IPatternDetails.PatternInputSink, ObjLongConsumer<AEKey> {

        @Override
        public void accept(AEKey key, long amount) {
            pushInput(key, amount);
        }

        @Override
        public void pushInput(AEKey key, long amount) {
            if (amount < 1) return;
            if (key instanceof AEItemKey itemKey) {
                if (MEPatternVirtualInputHelper.isVirtualProvider(itemKey)) return;
                slot.itemInventory.insert(itemKey, amount, false);
            } else if (key instanceof AEFluidKey fluidKey) {
                slot.fluidInventory.insert(fluidKey, amount, false);
            }
        }
    }

    @Override
    public boolean savePickClone() {
        return false;
    }
}

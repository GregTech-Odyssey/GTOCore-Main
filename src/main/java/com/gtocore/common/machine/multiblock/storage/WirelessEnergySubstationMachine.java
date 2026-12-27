package com.gtocore.common.machine.multiblock.storage;

import com.gtocore.api.pattern.GTOPredicates;
import com.gtocore.common.block.BlockMap;
import com.gtocore.common.block.WirelessEnergyTowerUnit;
import com.gtocore.common.block.WirelessEnergyTransferUnitBlock;
import com.gtocore.common.block.WirelessEnergyUnitBlock;
import com.gtocore.common.blockentity.WirelessEnergyUnitBlockEntity;
import com.gtocore.common.data.GTOBlocks;
import com.gtocore.common.data.GTORecipeDataKeys;
import com.gtocore.common.wireless.energy.GridMapEntry;
import com.gtocore.common.wireless.energy.GridReadouts;
import com.gtocore.common.wireless.energy.map.GridFormat;
import com.gtocore.common.wireless.energy.map.GridMapMode;
import com.gtocore.common.wireless.energy.map.GridSummaryPanel;

import com.gtolib.GTOCore;
import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.feature.multiblock.ITierCasingMachine;
import com.gtolib.api.machine.multiblock.NoRecipeLogicMultiblockMachine;
import com.gtolib.api.machine.trait.TierCasingTrait;
import com.gtolib.api.recipe.TierDataKey;
import com.gtolib.api.scope.MachineScopeTrait;
import com.gtolib.api.wireless.energy.account.GridAccount;
import com.gtolib.api.wireless.energy.account.GridRegistry;
import com.gtolib.api.wireless.energy.provider.EnergyProvider;
import com.gtolib.api.wireless.energy.provider.EnergyProviderRegistry;
import com.gtolib.api.wireless.energy.provider.IWirelessGridProvider;
import com.gtolib.api.wireless.energy.scheduling.GridClock;
import com.gtolib.api.wireless.energy.view.GridView;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.IEnergyInfoProvider;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyUIProvider;
import com.gregtechceu.gtceu.api.gui.fancy.TabsWidget;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.feature.IMachineSubWindows;
import com.gregtechceu.gtceu.api.machine.multiblockpro.StructureDefinition;
import com.gregtechceu.gtceu.api.machine.multiblockpro.composition.StructureParameterKey;
import com.gregtechceu.gtceu.api.machine.multiblockpro.composition.StructureSize;
import com.gregtechceu.gtceu.api.machine.multiblockpro.constraint.StructureCellPredicate;
import com.gregtechceu.gtceu.api.machine.multiblockpro.constraint.StructureConstraints;
import com.gregtechceu.gtceu.api.machine.multiblockpro.shape.StructureShape;
import com.gregtechceu.gtceu.api.pattern.MultiblockState;
import com.gregtechceu.gtceu.api.pattern.MultiblockWorldData;
import com.gregtechceu.gtceu.api.pattern.Predicates;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.uipro.LayoutStyle;
import com.gregtechceu.gtceu.uipro.Level;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.data.SyncValue;
import com.gregtechceu.gtceu.uipro.elements.Button;
import com.gregtechceu.gtceu.uipro.elements.Form;
import com.gregtechceu.gtceu.uipro.elements.RichText;
import com.gregtechceu.gtceu.uipro.elements.ScrollerView;
import com.gregtechceu.gtceu.uipro.elements.StatusPanel;
import com.gregtechceu.gtceu.uipro.elements.TextLine;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uipro.window.MachineWindow;
import com.gregtechceu.gtceu.uipro.window.Popup;
import com.gregtechceu.gtceu.uiwidgets.display.MachineDisplay;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.fastcollection.fastutil.OpenCacheHashSet;

import com.google.common.collect.Multimap;
import com.google.common.collect.Multimaps;
import com.hepdd.gtmthings.api.capability.IBindable;
import com.hepdd.gtmthings.data.WirelessMachines;
import com.lowdragmc.lowdraglib.gui.modular.ModularUI;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.suried.gtoutils.schedule.SchedulerRegistry;
import com.suried.gtoutils.scope.Cell;
import com.suried.gtoutils.scope.Scope;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntComparators;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import static com.gregtechceu.gtceu.api.pattern.util.RelativeDirection.*;

/**
 * 无线能源塔：宽为 3~11 的奇数、深 3~11、高 3~20 的盒子，棱为框架、六面为同级玻璃、内部放存储与传输单元，控制器在正面底边正中。
 * 成型后按玻璃等级向所在维度登记容量与同档吞吐。
 */
@DataGeneratorScanned
public final class WirelessEnergySubstationMachine extends NoRecipeLogicMultiblockMachine implements IWirelessGridProvider, IBindable, ITierCasingMachine, IEnergyInfoProvider, IMachineLife, IMachineSubWindows {

    public static final int MIN_SIZE = 3;
    public static final int MAX_WIDTH = 11;
    public static final int MAX_HEIGHT = 20;
    private static final int RELEASE_DELAY = 20;

    @RegisterLanguage(cn = "左侧宽度", en = "Left Width")
    private static final String LEFT_NAME = "gtocore.multiblock.wireless_energy_substation.left";
    @RegisterLanguage(cn = "控制器向左连续的框架数 + 1", en = "Consecutive frames to the left of the controller, plus 1")
    private static final String LEFT_DESC = "gtocore.multiblock.wireless_energy_substation.left.desc";
    @RegisterLanguage(cn = "右侧宽度", en = "Right Width")
    private static final String RIGHT_NAME = "gtocore.multiblock.wireless_energy_substation.right";
    @RegisterLanguage(cn = "控制器向右连续的框架数 + 1", en = "Consecutive frames to the right of the controller, plus 1")
    private static final String RIGHT_DESC = "gtocore.multiblock.wireless_energy_substation.right.desc";
    @RegisterLanguage(cn = "高度", en = "Height")
    private static final String UP_NAME = "gtocore.multiblock.wireless_energy_substation.up";
    @RegisterLanguage(cn = "从底边到顶边的格数", en = "Blocks from the bottom edge to the top edge")
    private static final String UP_DESC = "gtocore.multiblock.wireless_energy_substation.up.desc";
    @RegisterLanguage(cn = "深度", en = "Depth")
    private static final String BACK_NAME = "gtocore.multiblock.wireless_energy_substation.back";
    @RegisterLanguage(cn = "从正面到背面的格数", en = "Blocks from the front face to the back face")
    private static final String BACK_DESC = "gtocore.multiblock.wireless_energy_substation.back.desc";
    @RegisterLanguage(cn = "宽度", en = "Width")
    private static final String WIDTH_NAME = "gtocore.multiblock.wireless_energy_substation.width";
    @RegisterLanguage(cn = "左右方向的格数，控制器位于正面底边正中，因此只能为奇数", en = "Blocks from side to side; the controller sits at the middle of the front bottom edge, so the width is always odd")
    private static final String WIDTH_DESC = "gtocore.multiblock.wireless_energy_substation.width.desc";

    public static final StructureParameterKey LEFT_EDGE = StructureParameterKey.of(LEFT_NAME, LEFT_DESC);
    public static final StructureParameterKey RIGHT_EDGE = StructureParameterKey.of(RIGHT_NAME, RIGHT_DESC);
    public static final StructureParameterKey UP_EDGE = StructureParameterKey.of(UP_NAME, UP_DESC);
    public static final StructureParameterKey BACK_EDGE = StructureParameterKey.of(BACK_NAME, BACK_DESC);
    public static final StructureParameterKey WIDTH = StructureParameterKey.of(WIDTH_NAME, WIDTH_DESC);

    @RegisterLanguage(cn = "电网总览", en = "Grid Overview")
    private static final String OVERVIEW = "gtocore.machine.wireless_energy_substation.overview";
    @RegisterLanguage(cn = "本塔贡献", en = "Tower contribution")
    private static final String STATION = "gtocore.machine.wireless_energy_substation.station";
    @RegisterLanguage(cn = "提供电压", en = "Supplied voltage")
    private static final Component STATION_TIER = Component.translatable("gtocore.machine.wireless_energy_substation.tier");
    @RegisterLanguage(cn = "内部生效普通单元的最高等级 + 1，最高为 MAX；超级单元仅提供乘区", en = "Highest effective ordinary unit tier + 1, at most MAX; super units only provide multipliers")
    private static final String STATION_TIER_DETAIL = "gtocore.machine.wireless_energy_substation.tier.detail";
    @RegisterLanguage(cn = "单元上限", en = "Unit tier limit")
    private static final Component STATION_LIMIT = Component.translatable("gtocore.machine.wireless_energy_substation.limit");
    @RegisterLanguage(cn = "%s（玻璃等级 %s）", en = "%s (glass tier %s)")
    private static final String STATION_LIMIT_VALUE = "gtocore.machine.wireless_energy_substation.limit.value";
    @RegisterLanguage(cn = "高于此等级的单元不生效", en = "Units above this tier have no effect")
    private static final String STATION_LIMIT_DETAIL = "gtocore.machine.wireless_energy_substation.limit.detail";
    @RegisterLanguage(cn = "存储单元", en = "Storage units")
    private static final Component STATION_UNITS = Component.translatable("gtocore.machine.wireless_energy_substation.units");
    @RegisterLanguage(cn = "传输单元", en = "Transfer units")
    private static final Component STATION_TRANSFER_UNITS = Component.translatable("gtocore.machine.wireless_energy_substation.transfer_units");
    @RegisterLanguage(cn = "%s×%s", en = "%s×%s")
    private static final String UNIT_COUNT = "gtocore.machine.wireless_energy_substation.unit_count";
    @RegisterLanguage(cn = "超级 %s×%s", en = "Super %s×%s")
    private static final String SUPER_UNIT_COUNT = "gtocore.machine.wireless_energy_substation.super_unit_count";
    @RegisterLanguage(cn = "储能容量", en = "Capacity")
    private static final Component STATION_CAPACITY = Component.translatable("gtocore.machine.wireless_energy_substation.capacity");
    @RegisterLanguage(cn = "单向额度", en = "Each way")
    private static final Component STATION_THROUGHPUT = Component.translatable("gtocore.machine.wireless_energy_substation.throughput");
    @RegisterLanguage(cn = "%s", en = "%s")
    private static final String STATION_THROUGHPUT_VALUE = "gtocore.machine.wireless_energy_substation.throughput.value";
    @RegisterLanguage(cn = "容量公式", en = "Capacity calculation")
    private static final String CAPACITY_CALCULATION = "gtocore.machine.wireless_energy_substation.capacity_calculation";
    @RegisterLanguage(cn = "%s × (%s) = %s", en = "%s × (%s) = %s")
    private static final String CAPACITY_FORMULA = "gtocore.machine.wireless_energy_substation.capacity_formula";
    @RegisterLanguage(cn = "传输上限公式", en = "Transfer limit calculation")
    private static final String TRANSFER_CALCULATION = "gtocore.machine.wireless_energy_substation.transfer_calculation";
    @RegisterLanguage(cn = "%s × (%s) = %s", en = "%s × (%s) = %s")
    private static final String TRANSFER_FORMULA = "gtocore.machine.wireless_energy_substation.transfer_formula";
    @RegisterLanguage(cn = "min(%s × (%s), %s) = %s", en = "min(%s × (%s), %s) = %s")
    private static final String TRANSFER_FORMULA_CAPPED = "gtocore.machine.wireless_energy_substation.transfer_formula.capped";
    private static final Component CAPACITY_CALCULATION_TEXT = Component.translatable(CAPACITY_CALCULATION);
    private static final Component TRANSFER_CALCULATION_TEXT = Component.translatable(TRANSFER_CALCULATION);
    @RegisterLanguage(cn = "本节点同档额度   已用 / 上限", en = "Node tier   Used / limit")
    private static final String DIMENSION = "gtocore.machine.wireless_energy_substation.dimension";
    @RegisterLanguage(cn = "输出含预约", en = "Out + reserved")
    private static final Component BANK_OUTPUT = Component.translatable("gtocore.machine.wireless_energy_substation.bank_output");
    @RegisterLanguage(cn = "输入", en = "Input")
    private static final Component BANK_INPUT = Component.translatable("gtocore.machine.wireless_energy_substation.bank_input");
    @RegisterLanguage(cn = "同一节点内相同供电等级的能源塔共享额度，输入与输出分别计算。输出已用量包含预约。", en = "Towers supplying the same tier on this node pool their budgets. Input and output are separate. Output includes reservations.")
    private static final String BANK_DETAIL = "gtocore.machine.wireless_energy_substation.bank_detail";
    @RegisterLanguage(cn = "节点总储能", en = "Node storage")
    private static final Component DIMENSION_STORAGE = Component.translatable("gtocore.machine.wireless_energy_substation.dimension_storage");
    @RegisterLanguage(cn = "最高 %s   %s", en = "Up to %s   %s")
    private static final String DIMENSION_STORAGE_VALUE = "gtocore.machine.wireless_energy_substation.dimension_storage.value";
    @RegisterLanguage(cn = "本节点所有档位的存量与容量，星球与其轨道共享节点。", en = "Storage across all tiers on this node, shared by a planet and its orbit.")
    private static final String DIMENSION_STORAGE_DETAIL = "gtocore.machine.wireless_energy_substation.dimension_storage.detail";
    private static final Component STATION_TIER_DETAIL_TEXT = Component.translatable(STATION_TIER_DETAIL);
    private static final Component STATION_LIMIT_DETAIL_TEXT = Component.translatable(STATION_LIMIT_DETAIL);
    private static final Component BANK_DETAIL_TEXT = Component.translatable(BANK_DETAIL);
    private static final Component DIMENSION_STORAGE_DETAIL_TEXT = Component.translatable(DIMENSION_STORAGE_DETAIL);

    private final TierCasingTrait tierCasingTrait;
    private final Multimap<Integer, BlockPos> storagePositions = Multimaps.newMultimap(new Int2ObjectOpenHashMap<>(), ObjectOpenHashSet::new);
    private final Multimap<Integer, BlockPos> transferPositions = Multimaps.newMultimap(new Int2ObjectOpenHashMap<>(), ObjectOpenHashSet::new);
    private final Multimap<Integer, BlockPos> superStoragePositions = Multimaps.newMultimap(new Int2ObjectOpenHashMap<>(), OpenCacheHashSet::new);
    private final Multimap<Integer, BlockPos> superTransferPositions = Multimaps.newMultimap(new Int2ObjectOpenHashMap<>(), OpenCacheHashSet::new);
    private Component unitsText = MultiblockPage.NO_VALUE;
    private Component transferText = MultiblockPage.NO_VALUE;
    private boolean unitsOverTier;
    private int towerTier = -1;
    private int glassLimit = -1;
    private long throughput;
    private int storageMultiplierHalf;
    private String storageMultiplierExpression = "1";
    private Component throughputFormulaText = MultiblockPage.NO_VALUE;
    @SaveToDisk(defaultValue = "0")
    private int gridWindow;
    @Nullable
    private WirelessEnergyUnitBlockEntity.Snapshot pendingRelease;
    private int formations;
    private final Cell<TowerSpec> tower = Cell.of(null);
    private final Cell<Boolean> retiring = Cell.of(Boolean.FALSE);
    private final MachineScopeTrait<WirelessEnergySubstationMachine> scope = new MachineScopeTrait<>(this, this::mount);

    public WirelessEnergySubstationMachine(MetaMachineBlockEntity holder) {
        super(holder);
        tierCasingTrait = new TierCasingTrait(this, GTORecipeDataKeys.GLASS_TIER);
    }

    private void mount(Scope opened, MachineScopeTrait<WirelessEnergySubstationMachine> self) {
        opened.watch(() -> {
            var spec = tower.get();
            return spec == null ? null : new Registration(self.owner(), spec);
        }, this::apply);
        opened.when(() -> retiring.get() && tower.get() == null, off -> off.schedule(RELEASE_DELAY, this::retire));
    }

    private void apply(@Nullable Registration registration) {
        if (registration == null) return;
        if (registration.owner() == null) {
            EnergyProviderRegistry.unregister(this);
            return;
        }
        var spec = registration.spec();
        EnergyProviderRegistry.registerTower(this, spec.units(), spec.tier(), spec.throughput());
        WirelessEnergyUnitBlockEntity.absorb(this, storagePositions, spec.glassTier());
    }

    private void retire() {
        if (!isRemoved() && !isFormed()) release();
        else retiring.set(Boolean.FALSE);
    }

    public static StructureDefinition structure(MultiblockMachineDefinition definition) {
        var symbols = StructureConstraints.create()
                .where('C', Predicates.controller(definition))
                .where('F', Predicates.blocks(GTOBlocks.WIRELESS_ENERGY_TOWER_FRAME.get()))
                .where('G', GTOPredicates.glass())
                .where('U', Predicates.air().or(GTOPredicates.wirelessEnergyUnit()));
        var sideEnd = new StructureCellPredicate(WirelessEnergySubstationMachine::isSideEnd, null, null);
        var backEnd = new StructureCellPredicate(WirelessEnergySubstationMachine::isPastBack, null, null);
        return StructureDefinition.root(StructureShape.sized(WirelessEnergySubstationMachine::box))
                .constraints(symbols)
                .measure(m -> m.param(LEFT_EDGE).toward(LEFT).until(sideEnd).range(1, MAX_WIDTH).preset(2))
                .measure(m -> m.param(RIGHT_EDGE).toward(RIGHT).until(sideEnd).range(1, MAX_WIDTH).preset(2))
                .measure(m -> m.param(UP_EDGE).toward(UP).until(sideEnd).range(MIN_SIZE, MAX_HEIGHT))
                .measure(m -> m.param(BACK_EDGE).toward(BACK).until(backEnd).range(MIN_SIZE, MAX_WIDTH))
                .symmetric(WIDTH, LEFT_EDGE, RIGHT_EDGE, -1, MIN_SIZE, MAX_WIDTH)
                .build();
    }

    private static boolean isShell(BlockState state) {
        var block = state.getBlock();
        return block == GTOBlocks.WIRELESS_ENERGY_TOWER_FRAME.get() || BlockMap.test(block, BlockMap.GLASSMAP);
    }

    private static boolean isSideEnd(MultiblockState state) {
        if (tooFar(state)) return true;
        var block = state.getBlockState().getBlock();
        if (block == GTOBlocks.WIRELESS_ENERGY_TOWER_FRAME.get()) return false;
        if (!BlockMap.test(block, BlockMap.GLASSMAP)) return true;
        var pos = state.getPos();
        var controller = state.controllerPos;
        var previous = pos.offset(Integer.signum(controller.getX() - pos.getX()), Integer.signum(controller.getY() - pos.getY()), Integer.signum(controller.getZ() - pos.getZ()));
        return !previous.equals(controller) && state.world.isLoaded(previous) && state.world.getBlockState(previous).getBlock() == GTOBlocks.WIRELESS_ENERGY_TOWER_FRAME.get();
    }

    private static boolean tooFar(MultiblockState state) {
        return state.getPos().distManhattan(state.controllerPos) > MAX_HEIGHT + MAX_WIDTH * 2;
    }

    private static boolean isPastBack(MultiblockState state) {
        if (tooFar(state)) return true;
        if (isShell(state.getBlockState())) return false;
        var previous = state.getPos().relative(state.controller.self().getFrontFacing());
        return !previous.equals(state.controllerPos) && state.world.isLoaded(previous) && isShell(state.world.getBlockState(previous));
    }

    public static int[] dimensions(ToIntFunction<StructureParameterKey> values) {
        return new int[] { values.applyAsInt(LEFT_EDGE) - 1, values.applyAsInt(RIGHT_EDGE) - 1, values.applyAsInt(UP_EDGE) - 1, 0, values.applyAsInt(BACK_EDGE) };
    }

    private static StructureShape box(StructureSize size) {
        var dims = dimensions(size::get);
        int right = dims[1], down = dims[3], depth = dims[4];
        int width = dims[0] + right + 1;
        int height = dims[2] + down + 1;
        var builder = StructureShape.start(LEFT, UP, FRONT);
        for (int z = 0; z < depth; z++) {
            var layer = new String[height];
            for (int y = 0; y < height; y++) {
                var row = new StringBuilder(width);
                for (int x = 0; x < width; x++) {
                    int edges = (x == 0 || x == width - 1 ? 1 : 0) + (y == 0 || y == height - 1 ? 1 : 0) + (z == 0 || z == depth - 1 ? 1 : 0);
                    if (z == depth - 1 && x == right && y == down) row.append('C');
                    else row.append(edges >= 2 ? 'F' : edges == 1 ? 'G' : 'U');
                }
                layer[y] = row.toString();
            }
            builder.aisle(layer);
        }
        return builder.build();
    }

    private void register() {
        if (isRemote()) return;
        int glassTier = getCasingTier(GTORecipeDataKeys.GLASS_TIER);
        var data = getAssembly().get(GTOPredicates.DataKeys.WIRELESS_ENERGY_UNIT);
        var counts = new int[GTValues.MAX + 1];
        int highestUnit = -1;
        long total = 0;
        storageMultiplierHalf = 0;
        int transferMultiplierHalf = 0;
        storagePositions.clear();
        transferPositions.clear();
        superStoragePositions.clear();
        superTransferPositions.clear();
        if (data != null) {
            for (var entry : data) {
                var unit = entry.unit();
                if (unit == null) continue;
                int tier = unit.getTier();
                boolean storage = unit instanceof WirelessEnergyUnitBlock;
                positions(unit).put(tier, entry.pos());
                if (tier > glassTier) continue;
                if (unit.isSuperUnit()) {
                    if (storage) storageMultiplierHalf += unit.getSuperMultiplierHalf();
                    else transferMultiplierHalf += unit.getSuperMultiplierHalf();
                    continue;
                }
                highestUnit = Math.max(highestUnit, tier);
                if (storage) counts[tier]++;
                long t = unit.getThroughput();
                total = total > Long.MAX_VALUE - t ? Long.MAX_VALUE : total + t;
            }
            data.clear();
        }
        var units = new ArrayList<EnergyProvider.Unit>();
        for (int t = 1; t <= GTValues.MAX; t++) {
            if (counts[t] == 0) continue;
            var unit = WirelessEnergyUnitBlock.get(t);
            if (unit != null) units.add(new EnergyProvider.Unit(unit.isGridScaled() ? t : EnergyProvider.Unit.FIXED, counts[t], WirelessEnergyTowerUnit.boostCapacity(unit.getCapacity(), storageMultiplierHalf), unit.getLoss()));
        }
        glassLimit = glassTier;
        towerTier = highestUnit < 0 ? -1 : Math.min(highestUnit + 1, GTValues.MAX);
        throughput = WirelessEnergyTowerUnit.boostThroughput(total, transferMultiplierHalf);
        storageMultiplierExpression = multiplierExpression(superStoragePositions, glassTier);
        String transferMultiplierExpression = multiplierExpression(superTransferPositions, glassTier);
        var uncappedThroughput = WirelessEnergyTowerUnit.boostCapacity(BigInteger.valueOf(total), transferMultiplierHalf);
        throughputFormulaText = uncappedThroughput.bitLength() > 63 ?
                Component.translatable(TRANSFER_FORMULA_CAPPED, ElectricText.power(total), transferMultiplierExpression, ElectricText.power(Long.MAX_VALUE), ElectricText.power(throughput)) :
                Component.translatable(TRANSFER_FORMULA, ElectricText.power(total), transferMultiplierExpression, ElectricText.power(throughput));
        unitsText = describe(storagePositions, superStoragePositions);
        transferText = describe(transferPositions, superTransferPositions);
        unitsOverTier = overTier(storagePositions, glassTier) || overTier(transferPositions, glassTier) || overTier(superStoragePositions, glassTier) || overTier(superTransferPositions, glassTier);
        if (unitsOverTier) {
            unitsText = unitsText.copy().append("\n").append(STATION_LIMIT_DETAIL_TEXT);
            transferText = transferText.copy().append("\n").append(STATION_LIMIT_DETAIL_TEXT);
        }
        tower.post(new TowerSpec(units, towerTier, throughput, glassTier, ++formations));
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        pendingRelease = null;
        register();
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        if (getLevel() instanceof ServerLevel) {
            pendingRelease = WirelessEnergyUnitBlockEntity.Snapshot.of(storagePositions, glassLimit, storageMultiplierHalf);
            retiring.post(Boolean.TRUE);
            tower.post(null);
        }
        storagePositions.clear();
        transferPositions.clear();
        superStoragePositions.clear();
        superTransferPositions.clear();
        unitsText = MultiblockPage.NO_VALUE;
        transferText = MultiblockPage.NO_VALUE;
        unitsOverTier = false;
        towerTier = -1;
        glassLimit = -1;
        throughput = 0;
        storageMultiplierHalf = 0;
        storageMultiplierExpression = "1";
        throughputFormulaText = MultiblockPage.NO_VALUE;
    }

    @Override
    public void onMachineRemoved() {
        if (pendingRelease == null && isFormed()) pendingRelease = WirelessEnergyUnitBlockEntity.Snapshot.of(storagePositions, glassLimit, storageMultiplierHalf);
        release();
    }

    private void release() {
        var snapshot = pendingRelease;
        pendingRelease = null;
        retiring.post(Boolean.FALSE);
        WirelessEnergyUnitBlockEntity.release(this, snapshot, null);
    }

    public static void onUnitRemoving(net.minecraft.world.level.Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        var data = MultiblockWorldData.get(serverLevel);
        var states = data == null ? null : data.getControllersInChunk(ChunkPos.asLong(pos));
        if (states == null) return;
        long p = pos.asLong();
        for (var state : states) {
            if (state.controller instanceof WirelessEnergySubstationMachine tower && state.inStructure(p)) {
                tower.releaseUnit(serverLevel, pos);
                return;
            }
        }
    }

    private void releaseUnit(ServerLevel level, BlockPos pos) {
        if (!isFormed() || isRemoved() || !storagePositions.containsValue(pos)) return;
        WirelessEnergyUnitBlockEntity.release(this, WirelessEnergyUnitBlockEntity.Snapshot.of(storagePositions, glassLimit, storageMultiplierHalf), pos);
        SchedulerRegistry.of(level).schedule(1, () -> {
            if (!isRemoved() && isFormed()) requestCheck();
        });
    }

    @Override
    public boolean isProvidingWirelessGrid() {
        return isFormed() || pendingRelease != null;
    }

    private GridAccount account() {
        return GridRegistry.accountIfPresent(isRemote() ? null : getOwnerUUID());
    }

    @Override
    public Widget createMainPage(FancyMachineUIWidget widget) {
        if (widget instanceof MachineWindow window) {
            window.registerPopup(CAPACITY_CALCULATION, ignored -> calculationPopup(true));
            window.registerPopup(TRANSFER_CALCULATION, ignored -> calculationPopup(false));
        }
        return super.createMainPage(widget);
    }

    @Override
    public UIElement createUIWidget() {
        var invalid = MachineDisplay.page(this);
        var scroller = ScrollerView.page("wireless_energy_substation.page", UISizes.CONTENT_WIDTH).adaptiveWidth();
        scroller.addScrollViewChild(Form.page().addChildren(stationPanel(), dimensionPanel(), GridMapEntry.openButton(this, GridMapEntry.OPEN, GridMapEntry.HINT)));
        var formed = UIElement.column(LayoutStyle.AUTO).addChild(scroller);
        var root = UIElement.column(LayoutStyle.AUTO).addChildren(invalid, formed);
        invalid.setDisplay(!isFormed());
        formed.setDisplay(isFormed());
        root.addSyncValue(SyncValue.ofBool(this::isFormed).onChanged(structureFormed -> {
            invalid.setDisplay(!structureFormed);
            formed.setDisplay(structureFormed);
        }));
        return root;
    }

    private UIElement stationPanel() {
        var panel = new StatusPanel(LayoutStyle.AUTO);
        panel.addLine(STATION_TIER, MultiblockPage.cached(() -> towerTier, WirelessEnergySubstationMachine::tierName))
                .bindDetail(() -> STATION_TIER_DETAIL_TEXT);
        panel.addLine(STATION_LIMIT, MultiblockPage.cached(() -> glassLimit, tier -> tier < 0 ? MultiblockPage.NO_VALUE : Component.translatable(STATION_LIMIT_VALUE, tierName(tier), tier)))
                .bindDetail(() -> STATION_LIMIT_DETAIL_TEXT);
        panel.addLine(STATION_UNITS, MultiblockPage.cached(() -> storagePositions.size() + superStoragePositions.size(), value -> Component.literal(Long.toString(value))))
                .bindLevel(() -> unitsOverTier ? Level.WARNING : Level.NORMAL)
                .bindDetail(() -> unitsText);
        panel.addLine(STATION_TRANSFER_UNITS, MultiblockPage.cached(() -> transferPositions.size() + superTransferPositions.size(), value -> Component.literal(Long.toString(value))))
                .bindLevel(() -> unitsOverTier ? Level.WARNING : Level.NORMAL)
                .bindDetail(() -> transferText);
        panel.addLine(STATION_CAPACITY, MultiblockPage.cachedRef(() -> EnergyProviderRegistry.towerCapacity(this), ElectricText::energyExact));
        panel.addLine(STATION_THROUGHPUT, MultiblockPage.cached(() -> throughput, value -> Component.translatable(STATION_THROUGHPUT_VALUE, GridFormat.power(value))));
        return section(STATION, panel).addChildren(calculationButton(CAPACITY_CALCULATION, CAPACITY_CALCULATION_TEXT), calculationButton(TRANSFER_CALCULATION, TRANSFER_CALCULATION_TEXT));
    }

    private static Button calculationButton(String key, Component title) {
        var button = Button.text(LayoutStyle.AUTO, title);
        button.setOnClientClick(() -> {
            var window = MachineWindow.of(button);
            if (window != null) window.togglePopup(key, 0);
        });
        button.setSelected(() -> {
            var window = MachineWindow.of(button);
            return window != null && window.isPopupOpen(key, 0);
        });
        return button;
    }

    private Popup calculationPopup(boolean capacity) {
        return Popup.of(() -> capacity ? CAPACITY_CALCULATION_TEXT : TRANSFER_CALCULATION_TEXT, column -> {
            Supplier<Component> calculation = capacity ? MultiblockPage.cached(() -> getOffsetTimer() / 20, second -> capacityFormula()) : () -> throughputFormulaText;
            var text = new RichText();
            text.textSupplier(isRemote() ? null : lines -> lines.add(calculation.get()));
            column.addChild(text);
        });
    }

    private Component capacityFormula() {
        var capacity = EnergyProviderRegistry.towerCapacity(this);
        var baseCapacity = storageMultiplierHalf == 0 ? capacity : capacity.shiftLeft(1).divide(BigInteger.valueOf(storageMultiplierHalf));
        return Component.translatable(CAPACITY_FORMULA, ElectricText.energyExact(baseCapacity), storageMultiplierExpression, ElectricText.energyExact(capacity));
    }

    private static String multiplierExpression(Multimap<Integer, BlockPos> positions, int glassTier) {
        var expression = new StringBuilder();
        for (int tier = GTValues.UHV; tier <= Math.min(glassTier, GTValues.MAX); tier++) {
            int count = positions.get(tier).size();
            if (count == 0) continue;
            if (!expression.isEmpty()) expression.append(" + ");
            int multiplier = WirelessEnergyTowerUnit.superMultiplierHalf(tier);
            expression.append(count).append(" × ").append(multiplier / 2);
            if ((multiplier & 1) != 0) expression.append(".5");
        }
        return expression.isEmpty() ? "1" : expression.toString();
    }

    private UIElement dimensionPanel() {
        var panel = new StatusPanel(LayoutStyle.AUTO);
        panel.addLine(BANK_OUTPUT, MultiblockPage.cached(() -> getOffsetTimer() / 20, second -> bankText(true)))
                .bindDetail(() -> BANK_DETAIL_TEXT);
        panel.addLine(BANK_INPUT, MultiblockPage.cached(() -> getOffsetTimer() / 20, second -> bankText(false)))
                .bindDetail(() -> BANK_DETAIL_TEXT);
        panel.addLine(DIMENSION_STORAGE, MultiblockPage.cached(() -> getOffsetTimer() / 20, second -> storageText()))
                .bindDetail(() -> DIMENSION_STORAGE_DETAIL_TEXT);
        return section(DIMENSION, panel);
    }

    private static UIElement section(String titleKey, StatusPanel panel) {
        return section(Component.translatable(titleKey), panel);
    }

    private static UIElement section(Component title, StatusPanel panel) {
        return UIElement.column(LayoutStyle.AUTO).layout(l -> l.gapAll(UISizes.GAP))
                .addChildren(TextLine.constant(LayoutStyle.AUTO, title).bindClientColor(UITheme::panelText), panel);
    }

    private static Component tierName(long tier) {
        return tier < 0 || tier > GTValues.MAX ? MultiblockPage.NO_VALUE : Component.literal(GTValues.VN[(int) tier]);
    }

    private Component storageText() {
        var level = getLevel();
        if (level == null) return MultiblockPage.NO_VALUE;
        var node = account().node(level.dimension());
        if (node.tier() < 0) return MultiblockPage.NO_VALUE;
        return Component.translatable(DIMENSION_STORAGE_VALUE, GTValues.VN[node.tier()], GridFormat.storage(node.storageDouble(), node.capacityDouble()));
    }

    private Component bankText(boolean output) {
        var level = getLevel();
        if (level == null || towerTier < 0) return MultiblockPage.NO_VALUE;
        var node = account().node(level.dimension());
        var quota = node.energy.quota;
        long used = output ? quota.outputUsed(towerTier) : quota.inputUsed(towerTier);
        long capacity = output ? quota.outputCapacity(towerTier) : quota.inputCapacity(towerTier);
        return Component.literal(GridFormat.powerDigits(used) + " / " + GridFormat.powerDigits(capacity) + " EU/t");
    }

    @Override
    public @Nullable ModularUI createSubWindow(String key, Player player) {
        return GridMapEntry.window(this, key, player, GridMapMode.VIEW);
    }

    private static Component describe(Multimap<Integer, BlockPos> positions, Multimap<Integer, BlockPos> superPositions) {
        var text = Component.empty();
        describe(text, positions, false);
        describe(text, superPositions, true);
        return text.getSiblings().isEmpty() ? MultiblockPage.NO_VALUE : text;
    }

    private static void describe(MutableComponent text, Multimap<Integer, BlockPos> positions, boolean superUnit) {
        var tiers = new IntArrayList(positions.keySet());
        tiers.sort(IntComparators.OPPOSITE_COMPARATOR);
        for (int i = 0; i < tiers.size(); i++) {
            int tier = tiers.getInt(i);
            if (tier < 1 || tier > GTValues.MAX) continue;
            if (!text.getSiblings().isEmpty()) text.append(" ");
            text.append(Component.translatable(superUnit ? SUPER_UNIT_COUNT : UNIT_COUNT, GTValues.VN[tier], positions.get(tier).size()));
        }
    }

    private static boolean overTier(Multimap<Integer, BlockPos> positions, int casingTier) {
        for (int tier : positions.keySet()) {
            if (tier > casingTier) return true;
        }
        return false;
    }

    @Override
    public void attachSideTabs(TabsWidget sideTabs) {
        super.attachSideTabs(sideTabs);
        sideTabs.attachSubTab(new OverviewTab());
    }

    private final class OverviewTab implements IFancyUIProvider {

        @Override
        public Widget createMainPage(FancyMachineUIWidget widget) {
            var scroller = ScrollerView.page("wireless_energy_substation.overview", UISizes.CONTENT_WIDTH).adaptiveWidth();
            scroller.addScrollViewChild(Form.page().addChildren(GridSummaryPanel.of(UISizes.CONTENT_WIDTH, WirelessEnergySubstationMachine.this::getOwnerUUID,
                    WirelessEnergySubstationMachine.this::getGridWindow, WirelessEnergySubstationMachine.this::setGridWindow)));
            return UIElement.column(LayoutStyle.AUTO).addChild(scroller);
        }

        @Override
        public boolean hasPlayerInventory() {
            return false;
        }

        @Override
        public IGuiTexture getTabIcon() {
            return new ItemStackTexture(WirelessMachines.WIRELESS_ENERGY_MONITOR.asStack());
        }

        @Override
        public List<Component> getTabTooltips() {
            return List.of(Component.translatable(OVERVIEW));
        }

        @Override
        public Component getTitle() {
            return Component.translatable(OVERVIEW);
        }
    }

    @Override
    public Reference2IntMap<TierDataKey> getCasingTiers() {
        return tierCasingTrait.getCasingTiers();
    }

    @Override
    public EnergyInfo getEnergyInfo() {
        var account = account();
        if (account.isNone()) return new EnergyInfo(BigInteger.ZERO, BigInteger.ZERO);
        return new EnergyInfo(account.totalCapacity(), account.totalStorage());
    }

    @Override
    public boolean supportsBigIntEnergyValues() {
        return true;
    }

    public int getGridWindow() {
        return GridView.clampWindow(gridWindow);
    }

    public void setGridWindow(int window) {
        gridWindow = GridView.clampWindow(window);
        // @SaveToDisk 只负责把字段写进存档数据，标脏才会让区块在卸载/自动存档前落盘
        markAsDirty();
    }

    @Override
    @Nullable
    public UUID getUUID() {
        return getOwnerUUID();
    }

    @Override
    public boolean preferTeamName() {
        return true;
    }

    @Override
    public long getInputPerSec() {
        var stats = account().stats();
        return stats == null ? 0 : (long) (stats.nowIn(GridClock.second()) * GridReadouts.TICKS_PER_SECOND);
    }

    @Override
    public long getOutputPerSec() {
        var stats = account().stats();
        return stats == null ? 0 : (long) (stats.nowOut(GridClock.second()) * GridReadouts.TICKS_PER_SECOND);
    }

    private record TowerSpec(List<EnergyProvider.Unit> units, int tier, long throughput, int glassTier, int formation) {}

    private record Registration(@Nullable UUID owner, TowerSpec spec) {}

    public int substituteBlocks(WirelessEnergyTowerUnit unit, int count, ServerPlayer player) {
        if (getLevel() == null || count <= 0) {
            return 0;
        }
        var candidates = new ArrayList<WirelessEnergyTowerUnit.BlockData>();
        int tier = unit.getTier();
        var ordinary = unit instanceof WirelessEnergyTransferUnitBlock ? transferPositions : storagePositions;
        collectUpgrades(ordinary, tier + (unit.isSuperUnit() ? 1 : 0), candidates);
        if (unit.isSuperUnit()) collectUpgrades(positions(unit), tier, candidates);
        if (candidates.isEmpty()) {
            return 0;
        }
        candidates.sort(Comparator.comparingInt((WirelessEnergyTowerUnit.BlockData data) -> data.pos().getY())
                .thenComparingInt(data -> data.pos().getX())
                .thenComparingInt(data -> data.pos().getZ()));
        int numToReplace = Math.min(count, candidates.size());
        int successfulCount = 0;
        for (var data : candidates.subList(0, numToReplace)) {
            if (getLevel().setBlock(data.pos(), unit.towerBlock().defaultBlockState(), 11)) {
                successfulCount++;
                var origin = data.unit();
                if (origin != null && !player.getInventory().add(origin.towerBlock().asItem().getDefaultInstance())) {
                    player.drop(origin.towerBlock().asItem().getDefaultInstance(), false);
                }
            }
        }
        if (successfulCount > 0) {
            this.requestCheck();
        }
        return successfulCount;
    }

    private void collectUpgrades(Multimap<Integer, BlockPos> positions, int exclusiveTier, ArrayList<WirelessEnergyTowerUnit.BlockData> candidates) {
        for (int tier = 1; tier < exclusiveTier; tier++) {
            for (BlockPos pos : positions.get(tier)) {
                if (getLevel().getBlockState(pos).getBlock() instanceof WirelessEnergyTowerUnit old) candidates.add(new WirelessEnergyTowerUnit.BlockData(old, pos));
            }
        }
    }

    private Multimap<Integer, BlockPos> positions(WirelessEnergyTowerUnit unit) {
        if (unit instanceof WirelessEnergyTransferUnitBlock) return unit.isSuperUnit() ? superTransferPositions : transferPositions;
        return unit.isSuperUnit() ? superStoragePositions : storagePositions;
    }

    @Override
    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel serverLevel) SchedulerRegistry.of(serverLevel).schedule(1, () -> convertLegacyTower(0));
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static final int LEGACY_RADIUS = 3, LEGACY_DEPTH = 6, LEGACY_RETRIES = 30;

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private void convertLegacyTower(int attempt) {
        if (isRemoved() || !(getLevel() instanceof ServerLevel level)) return;
        var front = getFrontFacing();
        if (front.getAxis() == Direction.Axis.Y) return;
        var side = front.getClockWise();
        var back = front.getOpposite();
        var origin = getPos();
        var steel = GTBlocks.CASING_STEEL_SOLID.get();
        if (!level.isLoaded(origin.relative(side)) || level.getBlockState(origin.relative(side)).getBlock() != steel) return;
        for (int a = -LEGACY_RADIUS; a <= LEGACY_RADIUS; a += LEGACY_RADIUS * 2) {
            for (int b = 0; b <= LEGACY_DEPTH; b += LEGACY_DEPTH) {
                if (!level.isLoaded(origin.relative(side, a).relative(back, b))) {
                    if (attempt < LEGACY_RETRIES) SchedulerRegistry.of(level).schedule(40, () -> convertLegacyTower(attempt + 1));
                    return;
                }
            }
        }
        int layers = legacyLayers(level, origin, side, back, steel);
        if (layers < 0) return;
        var glass = level.getBlockState(origin.above());
        int height = Math.min(layers + 2, MAX_HEIGHT);

        var frame = GTOBlocks.WIRELESS_ENERGY_TOWER_FRAME.get().defaultBlockState();
        var drops = new Object2IntOpenHashMap<Item>();
        for (int h = 0; h < height; h++) {
            for (int a = -LEGACY_RADIUS; a <= LEGACY_RADIUS; a++) {
                for (int b = 0; b <= LEGACY_DEPTH; b++) {
                    if (h == 0 && a == 0 && b == 0) continue;
                    int edges = (Math.abs(a) == LEGACY_RADIUS ? 1 : 0) + (b == 0 || b == LEGACY_DEPTH ? 1 : 0) + (h == 0 || h == height - 1 ? 1 : 0);
                    if (edges == 0) continue;
                    var pos = origin.relative(side, a).relative(back, b).above(h);
                    var state = level.getBlockState(pos);
                    var target = edges >= 2 ? frame : glass;
                    if (state == target) continue;
                    if (state.getBlock() instanceof WirelessEnergyTowerUnit unit) drops.addTo(unit.towerBlock().asItem(), 1);
                    level.setBlock(pos, target, 3);
                }
            }
        }
        var dropAt = origin.relative(front);
        for (var entry : drops.object2IntEntrySet()) {
            var item = entry.getKey();
            for (int left = entry.getIntValue(); left > 0;) {
                int count = Math.min(left, item.getMaxStackSize());
                Block.popResource(level, dropAt, new ItemStack(item, count));
                left -= count;
            }
        }
        GTOCore.LOGGER.info("[无线电网] 旧版无线能源塔 {} 已原地转换为新结构（{} 层储能，高 {}）", origin, layers, height);
        requestCheck();
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    private static int legacyLayers(ServerLevel level, BlockPos origin, Direction side, Direction back, Block steel) {
        for (int a = -LEGACY_RADIUS; a <= LEGACY_RADIUS; a++) {
            for (int b = 0; b <= LEGACY_DEPTH; b++) {
                if ((a != 0 || b != 0) && level.getBlockState(origin.relative(side, a).relative(back, b)).getBlock() != steel) return -1;
            }
        }
        var glass = level.getBlockState(origin.above()).getBlock();
        if (!BlockMap.test(glass, BlockMap.GLASSMAP)) return -1;
        int layers = 0;
        for (int h = 1; h <= 31; h++) {
            var above = origin.above(h);
            if (!level.isLoaded(above)) return -1;
            var block = level.getBlockState(above).getBlock();
            if (block == steel) break;
            if (block != glass) return -1;
            for (int a = -LEGACY_RADIUS; a <= LEGACY_RADIUS; a += LEGACY_RADIUS * 2) {
                for (int b = 0; b <= LEGACY_DEPTH; b += LEGACY_DEPTH) {
                    if (level.getBlockState(origin.relative(side, a).relative(back, b).above(h)).getBlock() != steel) return -1;
                }
            }
            layers = h;
        }
        if (layers < 1) return -1;
        var roof = origin.above(layers + 1);
        for (int a = -LEGACY_RADIUS; a <= LEGACY_RADIUS; a++) {
            for (int b = 0; b <= LEGACY_DEPTH; b++) {
                if (level.getBlockState(roof.relative(side, a).relative(back, b)).getBlock() != steel) return -1;
            }
        }
        return layers;
    }
}

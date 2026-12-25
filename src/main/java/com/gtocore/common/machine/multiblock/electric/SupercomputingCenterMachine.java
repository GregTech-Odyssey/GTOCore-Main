package com.gtocore.common.machine.multiblock.electric;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTORecipeDataKeys;
import com.gtocore.common.data.GTOTickTimeMonitors;
import com.gtocore.common.machine.multiblock.part.ThermalConductorHatchPartMachine;
import com.gtocore.common.machine.multiblock.part.research.computer.ExResearchBasePartMachine;
import com.gtocore.common.machine.multiblock.part.research.computer.ExResearchBridgePartMachine;
import com.gtocore.common.machine.multiblock.part.research.computer.ExResearchComputationPartMachine;
import com.gtocore.common.machine.multiblock.part.research.computer.ExResearchCoolerPartMachine;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.item.IItem;
import com.gtolib.api.machine.multiblock.StorageMultiblockMachine;
import com.gtolib.api.recipe.RecipeBuilder;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.ComputationContext;
import com.gregtechceu.gtceu.api.capability.IOpticalComputationProvider;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.ConditionalSubscriptionHandler;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.misc.TickTimeMonitor;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.api.transfer.key.KeyInventory;
import com.gregtechceu.gtceu.common.machine.multiblock.part.hpca.HPCABridgePartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.hpca.HPCAComponentPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.hpca.HPCAComputationPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.hpca.HPCACoolerPartMachine;
import com.gregtechceu.gtceu.uipro.Level;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;

import com.gto.datasynclib.annotations.SaveToDisk;

import com.google.common.collect.ImmutableMap;
import com.suried.gtoutils.schedule.SchedulerRegistry;
import com.suried.gtoutils.schedule.Task;
import earth.terrarium.adastra.common.registry.ModItems;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

import javax.annotation.ParametersAreNonnullByDefault;

import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.GAS;
import static com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys.LIQUID;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static com.gtocore.common.data.GTOMaterials.*;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@DataGeneratorScanned
public final class SupercomputingCenterMachine extends StorageMultiblockMachine implements IOpticalComputationProvider {

    @RegisterLanguage(cn = "主机", en = "Mainframe")
    private static final Component SLOT_LABEL = Component.translatable("gtocore.machine.supercomputing_center.slot");

    @RegisterLanguage(cn = "桥接", en = "Bridging")
    private static final Component BRIDGING = Component.translatable("gtocore.machine.supercomputing_center.bridging");
    @RegisterLanguage(cn = "组件总能耗", en = "Component Energy Usage")
    private static final Component ENERGY_CONSUMPTION = Component.translatable("gtocore.machine.supercomputing_center.energy_consumption");
    @RegisterLanguage(cn = "冷却液需求", en = "Coolant Needed")
    private static final Component COOLANT = Component.translatable("gtocore.machine.supercomputing_center.coolant");

    /** tick 耗时监控（只有被 Jade 查看时才计时）。 */
    private TickTimeMonitor cwutMonitor = holder.monitorTick(GTOTickTimeMonitors.CWUT_MODIFICATION, this::maxCWUtModificationUpdate);

    private static final Map<Item, Integer> MAINFRAME = Map.of(GTOItems.BIOWARE_MAINFRAME.asItem(), 2, GTOItems.SUPRACAUSAL_MAINFRAME.asItem(), 3);
    private static final Map<Integer, Integer> GLASS_MAP = Map.of(1, GTValues.IV, 2, GTValues.UHV, 3, GTValues.UIV);
    private static final Map<Item, Item> MFPCs;

    static {
        ImmutableMap.Builder<Item, Item> mfpcRecipe = ImmutableMap.builder();
        mfpcRecipe.put(ChemicalHelper.getItem(block, CascadeMFPC), ChemicalHelper.getItem(block, InvalidationCascadeMFPC));
        mfpcRecipe.put(ChemicalHelper.getItem(block, BasicMFPC), ChemicalHelper.getItem(block, InvalidationBasicMFPC));
        mfpcRecipe.put(ChemicalHelper.getItem(ingot, CascadeMFPC), ChemicalHelper.getItem(ingot, InvalidationCascadeMFPC));
        mfpcRecipe.put(ChemicalHelper.getItem(ingot, BasicMFPC), ChemicalHelper.getItem(ingot, InvalidationBasicMFPC));
        mfpcRecipe.put(ChemicalHelper.getItem(nugget, CascadeMFPC), ChemicalHelper.getItem(nugget, InvalidationCascadeMFPC));
        mfpcRecipe.put(ChemicalHelper.getItem(nugget, BasicMFPC), ChemicalHelper.getItem(nugget, InvalidationBasicMFPC));
        mfpcRecipe.put(ModItems.ICE_SHARD.get().asItem(), ChemicalHelper.getItem(dustTiny, Ice));
        MFPCs = mfpcRecipe.build();
    }

    private static final Map<Item, Integer> ITEM_INDEX_MAP = Map.of(ChemicalHelper.getItem(block, CascadeMFPC), 0, ChemicalHelper.getItem(block, BasicMFPC), 1, ChemicalHelper.getItem(ingot, CascadeMFPC), 2, ChemicalHelper.getItem(ingot, BasicMFPC), 3, ChemicalHelper.getItem(nugget, CascadeMFPC), 4, ChemicalHelper.getItem(nugget, BasicMFPC), 5, ModItems.ICE_SHARD.get().asItem(), 6);
    @Setter
    private ThermalConductorHatchPartMachine ThermalConductorHatchPart;
    private final ConditionalSubscriptionHandler maxCWUtModificationSubs;
    @SaveToDisk(defaultValue = "1")
    private int machineTier = 1;
    @SaveToDisk(defaultValue = "0")
    private int maxCWUtModification;
    private boolean incompatible;
    private boolean canBridge;
    private int maxCWUt;
    private int coolingAmountRequired;
    private int coolingAmountProvided;
    private int coolantAmount;
    private final Reference2IntOpenHashMap<IItem> componentsMap = new Reference2IntOpenHashMap<>();
    private int lastTimeStamp = Integer.MIN_VALUE;
    private long allocatedCWUt;
    @Getter
    private long cacheCWUt;
    private long maxEUt;
    private GTRecipeDefinition runRecipe;
    @Nullable
    private Task tickSubs;

    /** tick 耗时监控（只有被 Jade 查看时才计时）。 */
    private TickTimeMonitor computationMonitor = holder.monitorTick(GTOTickTimeMonitors.RESEARCH_COMPUTATION, this::tick);

    public SupercomputingCenterMachine(MetaMachineBlockEntity holder) {
        super(holder, 1, stack -> MAINFRAME.containsKey(stack.getItem()));
        maxCWUtModificationSubs = new ConditionalSubscriptionHandler(this, cwutMonitor, 10, () -> isFormed);
    }

    private void clean(boolean scanOnly) {
        canBridge = false;
        incompatible = false;
        runRecipe = null;
        if (!scanOnly) lastTimeStamp = Integer.MIN_VALUE;
        allocatedCWUt = scanOnly ? allocatedCWUt : 0;
        cacheCWUt = scanOnly ? cacheCWUt : 0;
        maxCWUt = 0;
        coolingAmountRequired = 0;
        coolingAmountProvided = 0;
        coolantAmount = 0;
        maxEUt = 0;
        componentsMap.clear();
    }

    private void changed(boolean scanOnly) {
        int maxCoolantAmount = 0;
        int hpcaPassiveCoolingAmount = 0;

        clean(scanOnly);
        if (!isFormed) return;
        Integer computerTier = getAssembly().get(GTORecipeDataKeys.COMPUTER_CASING_TIER);
        if (computerTier == null || machineTier != computerTier) {
            incompatible = true;
            return;
        }
        Integer heatTier = getAssembly().get(GTORecipeDataKeys.COMPUTER_HEAT_TIER);
        if (heatTier == null || machineTier != heatTier) {
            incompatible = true;
            return;
        }
        Integer glassTier = getAssembly().get(GTORecipeDataKeys.GLASS_TIER);
        if (glassTier == null || glassTier < GLASS_MAP.get(machineTier)) {
            incompatible = true;
            return;
        }
        if (machineTier == 3) canBridge = true;

        for (var part : getParts(HPCAComponentPartMachine.class)) {
            if (incompatible) return;

            maxEUt += part.getMaxEUt();
            addToComponentsMap(part);

            switch (part) {
                // NICH & GWCA
                case ExResearchBasePartMachine exPart -> {
                    if (exPart.getTier() - 1 != machineTier) {
                        incompatible = true;
                        return;
                    }

                    switch (exPart) {
                        case ExResearchBridgePartMachine b -> canBridge = true;
                        case ExResearchComputationPartMachine c when !c.isDamaged() -> {
                            maxCWUt += c.getCWUPerTick();
                            coolingAmountRequired += c.getCoolingPerTick();
                        }
                        case ExResearchCoolerPartMachine c -> {
                            coolingAmountProvided += c.getCoolingAmount();
                            maxCoolantAmount += c.getMaxCoolantPerTick();
                        }
                        default -> {}
                    }
                }

                // HPCA
                // must be handled after NICH & GWCA as they extend HPCAComponentPartMachine
                case HPCAComponentPartMachine hpcaPart -> {
                    if (machineTier > 1) {
                        incompatible = true;
                        return;
                    }

                    switch (hpcaPart) {
                        case HPCABridgePartMachine b -> canBridge = true;
                        case HPCAComputationPartMachine c when !c.isDamaged() -> {
                            maxCWUt += c.getCWUPerTick();
                            coolingAmountRequired += c.getCoolingPerTick();
                        }
                        case HPCACoolerPartMachine c -> {
                            coolingAmountProvided += c.getCoolingAmount();
                            if (!c.isActiveCooler()) hpcaPassiveCoolingAmount += c.getCoolingAmount();
                            maxCoolantAmount += c.getMaxCoolantPerTick();
                        }
                        default -> {}
                    }
                }
            }
        }

        if (coolingAmountProvided > 0 && coolingAmountProvided > hpcaPassiveCoolingAmount) {
            var coolantRatio = (double) maxCoolantAmount / (coolingAmountProvided - hpcaPassiveCoolingAmount);
            var activeCoolingNeeded = Math.max(0, coolingAmountRequired - hpcaPassiveCoolingAmount);
            coolantAmount = (int) Math.ceil(activeCoolingNeeded * coolantRatio);
        }

        if (maxEUt > 0) {
            if (coolantAmount == 0) {
                runRecipe = RecipeBuilder.ofRaw().EUt(machineTier == 1 ? Math.max(1, maxEUt / 4) : maxEUt).duration(20).build();
            } else if (machineTier == 1) {
                runRecipe = RecipeBuilder.ofRaw().inputFluids(PCBCoolant.getFluid(LIQUID, coolantAmount)).EUt(Math.max(1, maxEUt / 4)).duration(20).build();
            } else {
                runRecipe = RecipeBuilder.ofRaw().inputFluids(Helium.getFluid(LIQUID, coolantAmount)).outputFluids(Helium.getFluid(GAS, coolantAmount)).EUt(maxEUt).duration(20).build();
            }
        }
        maxCWUtModificationSubs.initialize(getLevel());

        updateTickSubscription();
    }

    private static int getIndexForItem(Item item) {
        return ITEM_INDEX_MAP.getOrDefault(item, -1);
    }

    private void addToComponentsMap(HPCAComponentPartMachine partMachine) {
        if (partMachine instanceof HPCAComponentPartMachine p && (p instanceof HPCAComputationPartMachine ||
                p instanceof HPCACoolerPartMachine ||
                p instanceof ExResearchComputationPartMachine ||
                p instanceof ExResearchCoolerPartMachine)) {
            if (partMachine.isDamaged()) {
                return;
            }
        } else {
            return;
        }

        componentsMap.addTo((IItem) partMachine.getDefinition().asItem(), 1);
    }

    private final int[] N_MFPCs = { 5400, 1800, 600, 200, 66, 22, 1 };

    @Override
    public void onPartScan(IMultiPart part) {
        super.onPartScan(part);
        if (ThermalConductorHatchPart == null && part instanceof ThermalConductorHatchPartMachine thermalConductorHatchPart) {
            ThermalConductorHatchPart = thermalConductorHatchPart;
        }
    }

    @Override
    public void onMachineChanged() {
        machineTier = 1;
        Integer integer = MAINFRAME.get(getStorageStack().getItem());
        if (integer != null) {
            machineTier = integer;
        }
        changed(false);
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        changed(false);
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        ThermalConductorHatchPart = null;
        maxCWUtModification = 10000;
        clean(false);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() instanceof ServerLevel serverLevel) {
            SchedulerRegistry.of(serverLevel).schedule(this::updateTickSubscription);
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        if (tickSubs != null) {
            tickSubs.cancel();
            tickSubs = null;
        }
    }

    private void updateTickSubscription() {
        if (isFormed && !incompatible) {
            tickSubs = subscribeServerTick(tickSubs, computationMonitor);
        } else if (tickSubs != null) {
            tickSubs.cancel();
            tickSubs = null;
        }
    }

    private void tick() {
        var timer = getOffsetTimer();
        if (lastTimeStamp != timer) {
            lastTimeStamp = timer;
            cacheCWUt = allocatedCWUt;
            allocatedCWUt = 0;
        }
    }

    @Override
    public void afterWorking() {
        boolean dirty = false;

        if (coolingAmountRequired > coolingAmountProvided) {
            int damaged = coolingAmountRequired - coolingAmountProvided;
            for (var part : getParts(HPCAComponentPartMachine.class)) {
                if (part.canBeDamaged() && !part.isDamaged()) {
                    damaged -= GTValues.RNG.nextInt(256);
                    part.setDamaged(true);
                    dirty = true;
                }
                if (damaged <= 0) break;
            }
        }
        super.afterWorking();

        if (dirty) {
            changed(true);
        }
    }

    @Override
    public GTRecipe fullModifyRecipe(RecipeHandlerUnit unit, GTRecipeDefinition definition) {
        // prevent any modification to mock the original behavior of setupRecipe
        return definition.toRuntime();
    }

    private long requestCWUt(boolean simulate, long cwu, @Nullable ComputationContext context) {
        if (cwu <= 0) return 0;
        var timer = getOffsetTimer();
        if (simulate) {
            long allocated = lastTimeStamp == timer ? allocatedCWUt : 0;
            long available = getAdjustedMaxCWU() - allocated;
            if (available <= 0) return 0;
            return context != null ? context.simulateAllocate(this, available, cwu) : Math.min(cwu, available);
        }
        if (lastTimeStamp != timer) {
            lastTimeStamp = timer;
            cacheCWUt = allocatedCWUt;
            allocatedCWUt = 0;
        }
        long available = getAdjustedMaxCWU() - allocatedCWUt;
        if (available <= 0) return 0;
        long toAllocate = Math.min(cwu, available);
        this.allocatedCWUt += toAllocate;
        return toAllocate;
    }

    @Override
    public long requestCWU(long cwu, boolean simulate) {
        return ComputationContext.request(this, cwu, simulate);
    }

    @Override
    public long requestCWU(long cwu, boolean simulate, ComputationContext context) {
        if (cwu <= 0 || incompatible) return 0;
        if (runRecipe != null && isFormed) {
            if (simulate) {
                if (!getRecipeLogic().isWorking() && getRecipeLogic().isSuspend()) return 0;
                return requestCWUt(true, cwu, context);
            }
            if (getRecipeLogic().isWorking()) {
                return requestCWUt(false, cwu, context);
            } else if (!getRecipeLogic().isSuspend()) {
                for (var u : getInputUnits()) {
                    if (getRecipeLogic().checkMatchedRecipeAvailable(u, runRecipe) && getRecipeLogic().isWorking()) {
                        return requestCWUt(false, cwu, context);
                    }
                }
            }
        }
        return 0;
    }

    public long getAdjustedMaxCWU() {
        return (getMaxCWUt() * maxCWUtModification / 10000);
    }

    private void maxCWUtModificationUpdate() {
        if (isFormed) {
            if (machineTier > 1) {
                int max = (machineTier == 2) ? 40000 : 160000;
                maxCWUtModification -= (int) ((Math.pow(maxCWUtModification - 4000, 2) / 500000) * (0.8 / (Math.log(maxCWUtModification + 600000) - Math.log(10000))));
                if ((maxCWUtModification <= max) && (ThermalConductorHatchPart != null)) {
                    KeyInventory<AEItemKey> stackTransfer = ThermalConductorHatchPart.getInventory().storage;
                    int slots = stackTransfer.size();
                    for (int i = 0; i < slots; i++) {
                        AEItemKey key = stackTransfer.keyAt(i);
                        Item valueItem = key == null ? null : MFPCs.get(key.getItem());
                        if (valueItem != null) {
                            int count = (int) Math.min(stackTransfer.amountAt(i), Integer.MAX_VALUE);
                            int index = getIndexForItem(key.getItem());
                            int consumption = Math.min(count, (max - maxCWUtModification) / N_MFPCs[index] + 1);
                            stackTransfer.set(i, key, count - consumption);
                            maxCWUtModification += N_MFPCs[index] * consumption;
                            for (int j = 0; j < slots; j++) {
                                AEItemKey slotKey = stackTransfer.keyAt(j);
                                if (slotKey != null && slotKey.getItem() == valueItem) {
                                    long count2 = stackTransfer.amountAt(j);
                                    if (count2 + consumption <= 64) {
                                        stackTransfer.set(j, AEItemKey.of(valueItem), count2 + consumption);
                                        break;
                                    }
                                }
                                if (slotKey == null) {
                                    stackTransfer.set(j, AEItemKey.of(valueItem), consumption);
                                    break;
                                }
                            }
                        }
                        if (maxCWUtModification >= max) break;
                    }
                }
                if (maxCWUtModification < 8000) maxCWUtModification = 8000;
            } else maxCWUtModification = 10000;
        }
        maxCWUtModificationSubs.updateSubscription();
    }

    public long getMaxCWUt() {
        if (incompatible) return 0;
        return maxCWUt;
    }

    @Override
    public boolean canBridge() {
        if (incompatible) return false;
        return canBridge;
    }

    @Override
    public void addDisplayText(List<Component> textList) {
        if (incompatible) {
            textList.add(Component.translatable("gtocore.tier.value", machineTier));
            textList.add(Component.translatable("gtceu.multiblock.invalid_structure").withStyle(ChatFormatting.RED));
        } else {
            super.addDisplayText(textList);
        }
    }

    @Override
    public void customText(List<Component> textList) {
        super.customText(textList);
        if (!MultiblockPage.isScreenText()) {
            textList.add(Component.translatable("gtocore.tier.value", machineTier));
            textList.add(Component.translatable(canBridge ? "gtceu.multiblock.hpca.info_bridging_enabled" : "gtceu.multiblock.hpca.info_bridging_disabled").withStyle(canBridge ? ChatFormatting.GREEN : ChatFormatting.RED));
            textList.add(Component.translatable("gtceu.multiblock.energy_consumption", ElectricText.power(maxEUt), GTValues.VNF[GTUtil.getTierByVoltage(maxEUt)]).withStyle(ChatFormatting.YELLOW));
            textList.add(Component.translatable("gtceu.multiblock.hpca.computation", Component.literal(cacheCWUt + " / " + getAdjustedMaxCWU()).append(Component.literal(" CWU/t")).withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.GRAY));
            textList.add(Component.translatable("gtocore.machine.cwut_modification", ((double) maxCWUtModification / 10000)).withStyle(ChatFormatting.AQUA));
            textList.add(Component.translatable("gtceu.multiblock.hpca.info_max_coolant_required", Component.literal(coolingAmountRequired + " / " + coolingAmountProvided + "  " + coolantAmount).withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.GRAY));
        }
        textList.add(Component.translatable("gtocore.machine.components_list").withStyle(ChatFormatting.YELLOW));
        for (var it = componentsMap.reference2IntEntrySet().fastIterator(); it.hasNext();) {
            var entries = it.next();
            textList.add(Component.literal(" - ").append(entries.getKey().gtolib$getReadOnlyStack().getDisplayName()).append(Component.literal(" x" + entries.getIntValue())).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addReading("gtocore.tier.value", MultiblockPage.numberText(() -> machineTier, ""));
        page.addOnOff(BRIDGING, () -> canBridge).bindLevel(() -> canBridge ? Level.GOOD : Level.ERROR);
        page.addLine(ENERGY_CONSUMPTION, MultiblockPage.cached(() -> maxEUt,
                eut -> ElectricText.power(eut).append(" (").append(ElectricText.tier(GTUtil.getTierByVoltage(eut))).append(")")));
        page.addReading("gtceu.multiblock.hpca.computation", MultiblockPage.fractionText(() -> cacheCWUt, this::getAdjustedMaxCWU, "CWU/t"));
        page.addReading("gtocore.machine.cwut_modification", MultiblockPage.decimalText(() -> maxCWUtModification / 10000D, ""));
        page.addReading("gtceu.multiblock.hpca.info_max_cooling_demand", MultiblockPage.numberText(() -> coolingAmountRequired, ""));
        page.addReading("gtceu.multiblock.hpca.info_max_cooling_available", MultiblockPage.numberText(() -> coolingAmountProvided, ""));
        page.addNumber(COOLANT, () -> coolantAmount, "mB/t");
    }

    @Override
    public Component getStorageSlotComponent() {
        return SLOT_LABEL;
    }

    @Override
    public Component getStorageSlotLabel() {
        return SLOT_LABEL;
    }

    @Override
    public ItemStack[] getStorageSlotGhosts() {
        return new ItemStack[] { GTOItems.BIOWARE_MAINFRAME.asStack(), GTOItems.SUPRACAUSAL_MAINFRAME.asStack() };
    }
}

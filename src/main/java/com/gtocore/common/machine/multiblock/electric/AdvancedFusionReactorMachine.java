package com.gtocore.common.machine.multiblock.electric;

import com.gtocore.common.data.GTOTickTimeMonitors;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.multiblock.CrossRecipeMultiblockMachine;
import com.gtolib.api.machine.trait.EnergyContainerTrait;
import com.gtolib.api.recipe.IdleReason;
import com.gtolib.utils.MachineUtils;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.machine.ConditionalSubscriptionHandler;
import com.gregtechceu.gtceu.api.machine.multiblockpro.composition.StructureParameterKey;
import com.gregtechceu.gtceu.api.machine.multiblockpro.shape.StructurePortKey;
import com.gregtechceu.gtceu.api.misc.TickTimeMonitor;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.common.data.GTRecipeDataKeys;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import appeng.api.stacks.AEFluidKey;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

import static com.gregtechceu.gtceu.api.GTValues.LuV;
import static com.gregtechceu.gtceu.common.machine.multiblock.electric.FusionReactorMachine.calculateEnergyStorageFactor;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@DataGeneratorScanned
public final class AdvancedFusionReactorMachine extends CrossRecipeMultiblockMachine {

    public static final StructurePortKey HIGH_ENERGY_OUT = StructurePortKey.of("high_energy_out");
    public static final StructurePortKey OVERCLOCK_OUT = StructurePortKey.of("overclock_out");

    @RegisterLanguage(cn = "一级高能模块", en = "High-Energy Module I")
    private static final String HIGH_ENERGY_1_NAME = "gtocore.multiblock.kuangbiao_one.high_energy_1";
    @RegisterLanguage(cn = "搭建后反应堆等级提升一级、热容量翻倍；二级高能模块搭建在此模块上", en = "Raises the reactor tier by one and doubles its heat capacity; the High-Energy Module II is built onto this module")
    private static final String HIGH_ENERGY_1_DESC = "gtocore.multiblock.kuangbiao_one.high_energy_1.desc";
    @RegisterLanguage(cn = "二级高能模块", en = "High-Energy Module II")
    private static final String HIGH_ENERGY_2_NAME = "gtocore.multiblock.kuangbiao_one.high_energy_2";
    @RegisterLanguage(cn = "搭建后反应堆等级再提升一级、热容量翻倍；三级高能模块搭建在此模块上", en = "Raises the reactor tier by one more and doubles its heat capacity; the High-Energy Module III is built onto this module")
    private static final String HIGH_ENERGY_2_DESC = "gtocore.multiblock.kuangbiao_one.high_energy_2.desc";
    @RegisterLanguage(cn = "三级高能模块", en = "High-Energy Module III")
    private static final String HIGH_ENERGY_3_NAME = "gtocore.multiblock.kuangbiao_one.high_energy_3";
    @RegisterLanguage(cn = "搭建后反应堆等级再提升一级、热容量翻倍；四级高能模块搭建在此模块上", en = "Raises the reactor tier by one more and doubles its heat capacity; the High-Energy Module IV is built onto this module")
    private static final String HIGH_ENERGY_3_DESC = "gtocore.multiblock.kuangbiao_one.high_energy_3.desc";
    @RegisterLanguage(cn = "四级高能模块", en = "High-Energy Module IV")
    private static final String HIGH_ENERGY_4_NAME = "gtocore.multiblock.kuangbiao_one.high_energy_4";
    @RegisterLanguage(cn = "搭建后反应堆等级再提升一级、热容量翻倍，并显示额外光环", en = "Raises the reactor tier by one more, doubles its heat capacity and shows additional light rings")
    private static final String HIGH_ENERGY_4_DESC = "gtocore.multiblock.kuangbiao_one.high_energy_4.desc";
    @RegisterLanguage(cn = "超频模块", en = "Overclock Module")
    private static final String OVERCLOCK_NAME = "gtocore.multiblock.kuangbiao_one.overclock";
    @RegisterLanguage(cn = "搭建后可在此模块上安装超频仓与线程仓", en = "Allows Overclock Hatches and Thread Hatches to be installed on this module")
    private static final String OVERCLOCK_DESC = "gtocore.multiblock.kuangbiao_one.overclock.desc";
    @RegisterLanguage(cn = "反应堆储能", en = "Reactor Energy Buffer")
    private static final Component ENERGY_BUFFER = Component.translatable("gtocore.machine.kuangbiao_one.energy_buffer");
    @RegisterLanguage(cn = "热量", en = "Heat")
    private static final Component HEAT = Component.translatable("gtocore.machine.kuangbiao_one.heat");

    public static final StructureParameterKey HIGH_ENERGY_1 = StructureParameterKey.of(HIGH_ENERGY_1_NAME, HIGH_ENERGY_1_DESC);
    public static final StructureParameterKey HIGH_ENERGY_2 = StructureParameterKey.of(HIGH_ENERGY_2_NAME, HIGH_ENERGY_2_DESC);
    public static final StructureParameterKey HIGH_ENERGY_3 = StructureParameterKey.of(HIGH_ENERGY_3_NAME, HIGH_ENERGY_3_DESC);
    public static final StructureParameterKey HIGH_ENERGY_4 = StructureParameterKey.of(HIGH_ENERGY_4_NAME, HIGH_ENERGY_4_DESC);
    public static final StructureParameterKey OVERCLOCK_MODULE = StructureParameterKey.of(OVERCLOCK_NAME, OVERCLOCK_DESC);
    /** tick 耗时监控（只有被 Jade 查看时才计时）。 */
    private TickTimeMonitor reactorHeatMonitor = holder.monitorTick(GTOTickTimeMonitors.REACTOR_HEAT, this::updateHeat);

    @Getter
    @SyncToClient
    private Fluid plasmaFluid = Fluids.EMPTY;
    @Getter
    @SyncToClient
    private int highEnergyModules;
    @Nullable
    private GTRecipe colorRecipe;
    private static final int tier = LuV;
    @SaveToDisk(defaultValue = "0")
    private long heat = 0;
    @SaveToDisk
    private final EnergyContainerTrait energyContainer;
    private final ConditionalSubscriptionHandler preHeatSubs;

    public AdvancedFusionReactorMachine(MetaMachineBlockEntity holder) {
        super(holder, false, true, MachineUtils::getHatchParallel);
        this.energyContainer = createEnergyContainer();
        preHeatSubs = new ConditionalSubscriptionHandler(this, reactorHeatMonitor, 0, () -> isFormed || heat > 0);
    }

    private EnergyContainerTrait createEnergyContainer() {
        return new EnergyContainerTrait(this, 0);
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        int size = 0;
        for (var handler : getCapabilitiesFlat(IO.IN, IEnergyContainer.class)) {
            size++;
        }
        var assembly = getAssembly();
        highEnergyModules = assembly.get(HIGH_ENERGY_1) + assembly.get(HIGH_ENERGY_2) + assembly.get(HIGH_ENERGY_3) + assembly.get(HIGH_ENERGY_4);
        energyContainer.resetBasicInfo(calculateEnergyStorageFactor(tier + highEnergyModules, size));
        preHeatSubs.initialize(getLevel());
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        highEnergyModules = 0;
        heat = 0;
        energyContainer.resetBasicInfo(0);
        energyContainer.setEnergyStored(0);
        clearPlasmaFluid();
    }

    @Override
    @Nullable
    public GTRecipe getRealRecipe(RecipeHandlerUnit unit, GTRecipe recipe) {
        long eu_to_start = recipe.data.getLong(GTRecipeDataKeys.EU_TO_START);
        if (eu_to_start > energyContainer.getEnergyCapacity()) {
            setIdleReason(IdleReason.START_ENERGY_CAPACITY, ElectricText.energyExact(eu_to_start), ElectricText.energyExact(energyContainer.getEnergyCapacity()));
            return null;
        }
        long heatDiff = eu_to_start - heat;
        if (heatDiff > 0 && energyContainer.getEnergyStored() < heatDiff) {
            setIdleReason(IdleReason.START_ENERGY_SHORT, ElectricText.energyExact(heatDiff), ElectricText.energyExact(energyContainer.getEnergyStored()));
            return null;
        }
        return super.getRealRecipe(unit, recipe);
    }

    @Override
    public void beforeWorking(RecipeHandlerUnit unit, GTRecipe recipe) {
        long heatDiff = recipe.data.getLong(GTRecipeDataKeys.EU_TO_START) - heat;
        if (heatDiff > 0) {
            long removed = energyContainer.removeEnergy(heatDiff);
            heat += removed;
            preHeatSubs.updateSubscription();
        }
        if (plasmaFluid == Fluids.EMPTY) {
            setPlasmaFluid(extractPlasmaFluid(recipe));
        }
        super.beforeWorking(unit, recipe);
    }

    public boolean ensureStartupHeat(GTRecipe recipe) {
        long heatDiff = recipe.data.getLong(GTRecipeDataKeys.EU_TO_START) - heat;
        if (heatDiff <= 0) return true;
        long stored = energyContainer.getEnergyStored();
        if (stored < heatDiff) {
            recipeLogic.setWaiting(IdleReason.START_ENERGY_SHORT.reason(ElectricText.energyExact(heatDiff), ElectricText.energyExact(stored)));
            return false;
        }
        energyContainer.removeEnergy(heatDiff);
        heat += heatDiff;
        preHeatSubs.updateSubscription();
        return true;
    }

    public static Fluid extractPlasmaFluid(@Nullable GTRecipe recipe) {
        if (recipe != null && !recipe.fluidOutputs.isEmpty() && recipe.fluidOutputs.outputKey(0) instanceof AEFluidKey fluidKey) {
            return fluidKey.getFluid();
        }
        return Fluids.EMPTY;
    }

    private void setPlasmaFluid(Fluid fluid) {
        if (plasmaFluid != fluid) {
            plasmaFluid = fluid;
            requestSync();
        }
    }

    public void clearPlasmaFluid() {
        colorRecipe = null;
        setPlasmaFluid(Fluids.EMPTY);
    }

    private void updateHeat() {
        if (heat > 0 && (getRecipeLogic().isIdle() || !isWorkingEnabled() || (getRecipeLogic().isWaiting() && getRecipeLogic().getProgress() == 0))) {
            heat = heat <= 10000 ? 0 : (heat - 10000);
        }
        if (isFormed() && getEnergyContainer().getEnergyStored() > 0) {
            var leftStorage = energyContainer.getEnergyCapacity() - energyContainer.getEnergyStored();
            if (leftStorage > 0) {
                energyContainer.addEnergy(getEnergyContainer().removeEnergy(leftStorage));
            }
        }
        var threads = getThreads();
        if (!threads.isEmpty()) {
            Fluid next = Fluids.EMPTY;
            for (int i = 0, n = threads.size(); i < n; i++) {
                Fluid fluid = extractPlasmaFluid(threads.get(i).getRecipe());
                if (fluid != Fluids.EMPTY) {
                    next = fluid;
                    break;
                }
            }
            setPlasmaFluid(next);
        }
        preHeatSubs.updateSubscription();
    }

    @Override
    public void onWorking() {
        GTRecipe recipe = recipeLogic.getLastRecipe();
        if (recipe != null && recipe != colorRecipe) {
            colorRecipe = recipe;
            setPlasmaFluid(extractPlasmaFluid(recipe));
        }
        super.onWorking();
    }

    @Override
    public void customText(List<Component> textList) {
        super.customText(textList);
        if (MultiblockPage.isScreenText()) return;
        textList.add(Component.translatable("gtceu.multiblock.fusion_reactor.energy", this.energyContainer.getEnergyStored(), this.energyContainer.getEnergyCapacity()));
        textList.add(Component.translatable("gtceu.multiblock.fusion_reactor.heat", heat));
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addLine(ENERGY_BUFFER, MultiblockPage.chargeText(() -> energyContainer.getEnergyStored(), () -> energyContainer.getEnergyCapacity()));
        page.addNumber(HEAT, () -> heat, "");
    }

    @Override
    public int getTier() {
        return tier + highEnergyModules;
    }

    public interface PlasmaState {

        Fluid gtocore$getPlasmaFluid();

        void gtocore$clearPlasmaFluid();

        default boolean gtocore$ensureStartupHeat(GTRecipe recipe) {
            return true;
        }
    }
}

package com.gtocore.common.machine.multiblock.water;

import com.gtolib.api.capability.IIWirelessInteractor;
import com.gtolib.api.machine.feature.multiblock.IParallelMachine;
import com.gtolib.api.machine.multiblock.NoEnergyCustomParallelMultiblockMachine;
import com.gtolib.api.recipe.IdleReason;
import com.gtolib.utils.GTOUtils;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.ConditionalSubscriptionHandler;
import com.gregtechceu.gtceu.api.machine.feature.IDataInfoProvider;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.recipe.info.FluidRecipeInfo;
import com.gregtechceu.gtceu.api.sound.SoundEntry;
import com.gregtechceu.gtceu.common.data.GTSoundEntries;
import com.gregtechceu.gtceu.common.item.PortableScannerBehavior;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.KeyCounter;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.blockentity.SaveToItem;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage.NO_VALUE;

@MethodsReturnNonnullByDefault
abstract class WaterPurificationUnitMachine extends NoEnergyCustomParallelMultiblockMachine implements IIWirelessInteractor<WaterPurificationPlantMachine>, IDataInfoProvider {

    abstract long prepareRecipe(RecipeHandlerUnit unit);

    /// 本轮产出下一级净化水的成功率（0-100），仅在运行时有意义
    abstract double getSuccessChance();

    private static final long MB_PER_PARALLEL = 1000;

    private final NetCache<WaterPurificationPlantMachine> netCache = new NetCache<>();
    GTRecipe recipe;
    RecipeHandlerUnit unit;
    @SaveToDisk
    long eut;
    public final long multiple;
    private final ConditionalSubscriptionHandler tickSubs;
    @SaveToDisk(skipWhen = "isPendingFluidsEmpty", listener = "onPendingFluidsLoaded")
    @SaveToItem(saveOnClone = false)
    private KeyCounter pendingFluids = new KeyCounter();

    private boolean isPendingFluidsEmpty(KeyCounter value) {
        return value == null || value.isEmpty();
    }

    private void onPendingFluidsLoaded(KeyCounter value) {
        if (value == null) {
            pendingFluids = new KeyCounter();
        }
    }

    WaterPurificationUnitMachine(MetaMachineBlockEntity holder, long multiple) {
        super(holder, m -> IParallelMachine.MAX_PARALLEL, m -> MB_PER_PARALLEL);
        this.multiple = multiple;
        tickSubs = new ConditionalSubscriptionHandler(this, this::tickUpdate, 80, this::isFormed);
        customParallelTrait.setDefaultMax(false);
    }

    @Override
    public long getParallel() {
        return Math.max(getMinParallel(), super.getParallel() / MB_PER_PARALLEL);
    }

    @Override
    public void setParallel(long number) {
        super.setParallel(Math.clamp(number, getMinParallel(), getMaxParallel()) * MB_PER_PARALLEL);
    }

    @Override
    public long getMinParallel() {
        return super.getMinParallel() / MB_PER_PARALLEL;
    }

    @Override
    public long getMaxParallel() {
        return super.getMaxParallel() / MB_PER_PARALLEL;
    }

    @Override
    public Component getParallelHint() {
        return WaterPurificationPlantMachine.PARALLEL_HINT;
    }

    private void tickUpdate() {
        WaterPurificationPlantMachine machine = getNetMachine();
        if (machine == null) getRecipeLogic().resetRecipeLogic();
        tickSubs.updateSubscription();
    }

    void calculateVoltage(long input) {
        eut = input * multiple / 2;
    }

    long parallel() {
        WaterPurificationPlantMachine machine = getNetMachine();
        if (machine == null) {
            return 0;
        }
        return Math.min(getParallel() * MB_PER_PARALLEL, (machine.availableEu << 1) / multiple);
    }

    void setWorking(boolean isWorkingAllowed) {
        super.setWorkingEnabled(isWorkingAllowed);
    }

    void onLogicReset() {}

    final void finishFluid(Fluid fluid, long amount) {
        if (amount > 0) pendingFluids.add(AEFluidKey.of(fluid), amount);
    }

    private void finishOutputs(GTRecipe recipe) {
        var outputs = recipe.fluidOutputs;
        if (outputs.isEmpty()) {
            handleRecipeOutput(recipe);
        } else {
            for (int i = 0; i < outputs.size(); i++) {
                pendingFluids.add(outputs.outputKey(i), outputs.amount(i));
            }
        }
        if (!pendingFluids.isEmpty() && !flushPendingFluids()) onChanged();
    }

    final boolean flushPendingFluids() {
        if (pendingFluids.isEmpty()) return true;
        boolean changed = false;
        for (var it = pendingFluids.iterator(); it.hasNext();) {
            var entry = it.next();
            long amount = entry.getLongValue();
            long delivered = outputUpTo(entry.getKey(), amount);
            if (delivered == amount || canVoidRecipeOutputs(FluidRecipeInfo.INSTANCE)) {
                it.remove();
            } else if (delivered > 0) {
                entry.setValue(amount - delivered);
            } else continue;
            changed = true;
        }
        if (changed) onChanged();
        if (pendingFluids.isEmpty()) return true;
        IdleReason.INSUFFICIENT_OUT.setReason(this);
        return false;
    }

    @Override
    public boolean supportLockRecipe() {
        return false;
    }

    @Override
    public void onContentChanges(RecipeHandlerUnit handlerList) {
        if (getRecipeLogic().isIdle()) {
            WaterPurificationPlantMachine machine = getNetMachine();
            if (machine != null && machine.getRecipeLogic().isIdle()) {
                machine.getRecipeLogic().updateTickSubscription();
            }
        }
    }

    @Override
    public Class<WaterPurificationPlantMachine> getProviderClass() {
        return WaterPurificationPlantMachine.class;
    }

    @Override
    public boolean firstTestMachine(WaterPurificationPlantMachine machine) {
        Level level = machine.getLevel();
        if (level != null && isFormed() && machine.isFormed() && testUUID(machine) && GTOUtils.calculateDistance(machine.getPos(), getPos()) < 32) {
            machine.waterPurificationUnitMachineMap.put(this, (getRecipeLogic().isWorking() || getRecipeLogic().isWaiting()) && getRecipeLogic().getLastRecipe() != null);
            return true;
        }
        return false;
    }

    @Override
    public boolean testMachine(WaterPurificationPlantMachine machine) {
        return isFormed() && machine.isFormed();
    }

    @Override
    public boolean cacheMiss() {
        return true;
    }

    @Override
    public void removeNetMachineCache() {
        var plant = netCache.get();
        if (plant != null) {
            plant.waterPurificationUnitMachineMap.removeBoolean(this);
            netCache.clear();
        }
    }

    @Override
    public void onStructureFormed() {
        unit = null;
        super.onStructureFormed();
        if (!isRemote()) {
            netCache.retry();
            getNetMachine();
            tickSubs.initialize(getLevel());
        }
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        removeNetMachineCache();
        unit = null;
    }

    @Override
    public void onUnload() {
        super.onUnload();
        tickSubs.unsubscribe();
        removeNetMachineCache();
    }

    /// 运行时信息，机器 GUI 与便携式扫描仪共用
    void addWorkingText(List<Component> textList) {
        if (!MultiblockPage.isScreenText()) textList.add(successChanceText(getSuccessChance()));
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addLine(WaterPurificationPlantMachine.SUCCESS_CHANCE, MultiblockPage.cached(() -> getRecipeLogic().isWorking() ? Double.doubleToLongBits(Math.min(getSuccessChance(), 100)) : -1,
                bits -> bits == -1 ? NO_VALUE : Component.literal(FormattingUtil.formatNumber2Places(Double.longBitsToDouble(bits)) + "%")));
    }

    static Component successChanceText(double chance) {
        return Component.translatable("gtocore.machine.water_purification_unit.success_chance", FormattingUtil.formatNumber2Places(Math.min(chance, 100))).withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public void customText(List<Component> textList) {
        super.customText(textList);
        if (getRecipeLogic().isWorking()) addWorkingText(textList);
    }

    @Override
    public List<Component> getDataInfo(PortableScannerBehavior.DisplayMode mode) {
        if ((mode == PortableScannerBehavior.DisplayMode.SHOW_ALL || mode == PortableScannerBehavior.DisplayMode.SHOW_MACHINE_INFO) && getRecipeLogic().isWorking()) {
            List<Component> list = new ArrayList<>(3);
            addWorkingText(list);
            return list;
        }
        return Collections.emptyList();
    }

    @Override
    public SoundEntry getSound() {
        return GTSoundEntries.COOLING;
    }

    @Override
    public void setWorkingEnabled(boolean isWorkingAllowed) {}

    @Override
    public RecipeLogic createRecipeLogic(Object @NotNull... args) {
        return new CustomLogic(this);
    }

    private static final class CustomLogic extends RecipeLogic {

        private CustomLogic(WaterPurificationUnitMachine machine) {
            super(machine);
        }

        @Override
        public boolean findAndHandleRecipe() {
            return false;
        }

        @Override
        public void updateTickSubscription() {}

        @Override
        public void serverTick() {}

        @Override
        public void resetRecipeLogic() {
            super.resetRecipeLogic();
            ((WaterPurificationUnitMachine) machine).onLogicReset();
        }

        @Override
        public boolean onRecipeFinish() {
            if (lastRecipe != null) {
                machine.afterWorking();
                ((WaterPurificationUnitMachine) machine).finishOutputs(lastRecipe);
                lastRecipe = null;
            }
            if (suspendAfterFinish) {
                setStatus(SUSPEND);
                suspendAfterFinish = false;
            } else {
                setStatus(IDLE);
            }
            progress = 0;
            duration = 0;
            isActive = false;
            return false;
        }
    }

    @Override
    public NetCache<WaterPurificationPlantMachine> getNetCache() {
        return netCache;
    }
}

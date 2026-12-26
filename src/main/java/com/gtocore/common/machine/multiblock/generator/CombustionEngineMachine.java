package com.gtocore.common.machine.multiblock.generator;

import com.gtocore.common.data.GTOTickTimeMonitors;
import com.gtocore.common.machine.multiblock.part.InfiniteIntakeHatchPartMachine;
import com.gtocore.data.IdleReason;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.multiblock.ElectricMultiblockMachine;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.fluids.store.FluidStorageKeys;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyTooltip;
import com.gregtechceu.gtceu.api.gui.fancy.TooltipsPanel;
import com.gregtechceu.gtceu.api.machine.ConditionalSubscriptionHandler;
import com.gregtechceu.gtceu.api.machine.multiblockpro.composition.StructureParameterKey;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableInventory;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.misc.TickTimeMonitor;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.ActionResult;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.api.transfer.key.IKeyHandler;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.uiwidgets.icon.WidgetIcons;

import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import org.jetbrains.annotations.Nullable;

import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CombustionEngineMachine extends ElectricMultiblockMachine {

    public static final StructureParameterKey EXTENSION = StructureParameterKey.of(Lang.EXTENSION_NAME, Lang.EXTENSION_DESC);
    /** tick 耗时监控（只有被 Jade 查看时才计时）。 */
    private TickTimeMonitor generatorIntakeMonitor = holder.monitorTick(GTOTickTimeMonitors.GENERATOR_INTAKE, this::intake);

    private static final int OXYGEN_INTERVAL = 20;
    private static final int LUBRICANT_INTERVAL = 72;
    private static final KeyIngredient LUBRICANT = KeyIngredient.exact(AEFluidKey.of(GTMaterials.Lubricant.getFluid()));
    private final int tier;
    private final KeyIngredient oxygen;
    private final int oxygenAmount;
    @SaveToDisk(defaultValue = "false")
    @SyncToClient
    private boolean isOxygenBoosted;
    @SaveToDisk(defaultValue = "-1")
    private int lubricantTicks = -1;
    @SaveToDisk(defaultValue = "0")
    private int oxygenTicks;
    @SaveToDisk
    @Nullable
    private BlockPos inputPart;
    @SaveToDisk(defaultValue = "-1")
    private int inputIndex = -1;
    private boolean waitingForFluid;
    @SaveToDisk
    private final NotifiableInventory<AEFluidKey> tank;
    private final ConditionalSubscriptionHandler tankSubs;

    public CombustionEngineMachine(MetaMachineBlockEntity holder, int tier) {
        super(holder);
        this.tier = tier;
        this.oxygen = KeyIngredient.exact(AEFluidKey.of(isExtreme() ? GTMaterials.Oxygen.getFluid(FluidStorageKeys.LIQUID) : GTMaterials.Oxygen.getFluid()));
        this.oxygenAmount = isExtreme() ? 80 : 20;
        this.tank = NotifiableInventory.fluids(this, 1, 128000, IO.IN, IO.NONE);
        tankSubs = new ConditionalSubscriptionHandler(this, generatorIntakeMonitor, 20, () -> isFormed && !isIntakesObstructed());
    }

    @Override
    @Nullable
    public IKeyHandler<AEItemKey> getItemHandlerCap(@Nullable Direction side, boolean useCoverCapability) {
        return null;
    }

    @Override
    @Nullable
    public IKeyHandler<AEFluidKey> getFluidHandlerCap(@Nullable Direction side, boolean useCoverCapability) {
        return null;
    }

    private void intake() {
        var fluid = InfiniteIntakeHatchPartMachine.AIR_MAP.get(getLevel().dimension());
        if (fluid == null) {
            tankSubs.unsubscribe();
            return;
        }
        tank.storage.insert(AEFluidKey.of(fluid), getAssembly().has(EXTENSION) ? 24000 : 8000, false);
        tankSubs.updateSubscription();
    }

    @Override
    public void setWorkingEnabled(boolean workingEnabled) {
        super.setWorkingEnabled(workingEnabled);
        tankSubs.updateSubscription();
    }

    @Override
    public void onStructureFormed() {
        super.onStructureFormed();
        tankSubs.initialize(getLevel());
    }

    private boolean isIntakesObstructed() {
        if (getLevel() == null) return false;
        Direction facing = getFrontFacing();
        boolean permuteXZ = facing.getAxis() == Direction.Axis.Z;
        for (int x = -1; x < 2; x++) {
            for (int y = -1; y < 2; y++) {
                if (x == 0 && y == 0) continue;
                if (!getLevel().getBlockState(getPos().relative(facing).offset(permuteXZ ? x : 0, y, permuteXZ ? 0 : x)).isAir()) return true;
            }
        }
        return false;
    }

    private boolean isExtreme() {
        return tier > GTValues.EV;
    }

    private boolean isBoostAllowed() {
        return getMaxVoltage() >= GTValues.V[tier + 1];
    }

    //////////////////////////////////////
    // ****** Recipe Logic *******//
    //////////////////////////////////////
    @Override
    public long getOverclockVoltage() {
        return getEngineVoltage(isOxygenBoosted);
    }

    private long getEngineVoltage(boolean boosted) {
        int shift = getAssembly().has(EXTENSION) ? 3 : 1;
        return GTValues.V[tier] << (boosted ? shift + 1 : shift);
    }

    @Nullable
    @Override
    protected GTRecipe getRealRecipe(RecipeHandlerUnit unit, GTRecipe recipe) {
        long EUt = recipe.getOutputEUt();
        if (EUt <= 0) {
            IdleReason.NOT_APPLICABLE.setReason(this);
            return null;
        }
        if (lubricantTicks <= 0 && !unit.consume(LUBRICANT, 1, true)) {
            IdleReason.NO_LUBRICANT.setReason(this);
            return null;
        }
        if (isIntakesObstructed()) {
            IdleReason.INTAKE_OBSTRUCTED.setReason(this);
            return null;
        }
        boolean boosted = isBoostAllowed() && (oxygenTicks > 0 || unit.consume(oxygen, oxygenAmount, true));
        recipe = ParallelLogic.accurateContentParallel(this, unit, recipe, getEngineVoltage(boosted) / EUt);
        if (recipe != null && boosted) recipe.euMultiplier(isExtreme() ? 2 : 1.5);
        return recipe;
    }

    @Override
    public void beforeWorking(RecipeHandlerUnit unit, GTRecipe recipe) {
        rememberInput(unit);
        isOxygenBoosted = isBoostedRecipe(recipe);
        if (lubricantTicks < 0) lubricantTicks = 0;
        super.beforeWorking(unit, recipe);
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        isOxygenBoosted = false;
    }

    private static boolean isBoostedRecipe(GTRecipe recipe) {
        return recipe.getOutputEUt() > recipe.definition.getOutputEUt() * recipe.parallels;
    }

    private void rememberInput(RecipeHandlerUnit unit) {
        inputPart = unit.part == null ? null : unit.part.self().getPos();
        inputIndex = 0;
        for (var input : getInputUnits()) {
            if (input == unit) break;
            if (input.color == unit.color && input.part == unit.part) inputIndex++;
        }
    }

    @Nullable
    private RecipeHandlerUnit workingInput(GTRecipe recipe) {
        var unit = recipeLogic.getLastOriginUnit();
        if (unit != null) return unit;
        // 读档或输入组变化后，配方逻辑会清除原输入组引用。同色同仓还可能有多个独立槽。
        int index = inputIndex;
        var inputs = getInputUnits();
        for (int i = 0; i < inputs.size(); i++) {
            var input = inputs.get(i);
            if (input.color != recipe.outputColor) continue;
            if (inputIndex < 0) {
                // 旧存档只有颜色，只有对应唯一输入组时才能确定供液来源。
                if (unit != null) {
                    setIdleReason(ActionResult.FAIL_NO_CAPABILITIES);
                    return null;
                }
                unit = input;
                continue;
            }
            if (inputPart == null ? input.part != null : input.part == null || !inputPart.equals(input.part.self().getPos())) continue;
            if (index-- == 0) return input;
        }
        if (unit != null) rememberInput(unit);
        else setIdleReason(ActionResult.FAIL_NO_CAPABILITIES);
        return unit;
    }

    @Override
    public boolean handleTickRecipe(GTRecipe recipe) {
        if (lubricantTicks < 0) {
            // 旧存档只保存了配方的实际功率和并行数。
            isOxygenBoosted = isBoostedRecipe(recipe);
            lubricantTicks = 0;
        }
        waitingForFluid = false;
        boolean needOxygen = isOxygenBoosted && oxygenTicks == 0;
        if (needOxygen || lubricantTicks == 0) {
            if (!matchTickRecipe(recipe)) return false;
            var unit = workingInput(recipe);
            if (unit == null || !consumeWorkingFluids(unit, needOxygen)) {
                waitingForFluid = true;
                return false;
            }
            if (needOxygen) oxygenTicks = OXYGEN_INTERVAL;
        }
        if (!super.handleTickRecipe(recipe)) return false;
        if (isOxygenBoosted) oxygenTicks--;
        lubricantTicks--;
        return true;
    }

    private boolean consumeWorkingFluids(RecipeHandlerUnit unit, boolean needOxygen) {
        if (lubricantTicks == 0) {
            // 先试算同刻到期的供氧。运行耗材走 consume，不能动样板专用槽。
            if (needOxygen && !unit.consume(oxygen, oxygenAmount, true)) {
                setIdleReason(ActionResult.failInsufficientIn(oxygen, oxygenAmount));
                return false;
            }
            if (!unit.consume(LUBRICANT, 1, false)) {
                IdleReason.NO_LUBRICANT.setReason(this);
                return false;
            }
            // 已扣的润滑油只随成功发电递减，即使后续供氧提交失败，恢复时也不会重复扣。
            lubricantTicks = LUBRICANT_INTERVAL;
        }
        if (needOxygen && !unit.consume(oxygen, oxygenAmount, false)) {
            setIdleReason(ActionResult.failInsufficientIn(oxygen, oxygenAmount));
            return false;
        }
        return true;
    }

    @Override
    public void regressRecipe(RecipeLogic logic) {
        // 缺液时等待原配方恢复，不触发专家模式的断电停机。
        if (!waitingForFluid) super.regressRecipe(logic);
    }

    //////////////////////////////////////
    // ******* GUI ********//
    //////////////////////////////////////
    @Override
    public void customText(List<Component> textList) {
        super.customText(textList);
        if (isBoostAllowed()) {
            if (!isExtreme()) {
                if (recipeLogic.isWorking() && isOxygenBoosted) {
                    textList.add(Component.translatable("gtceu.multiblock.large_combustion_engine.oxygen_boosted"));
                } else {
                    textList.add(Component.translatable("gtceu.multiblock.large_combustion_engine.supply_oxygen_to_boost"));
                }
            } else {
                if (recipeLogic.isWorking() && isOxygenBoosted) {
                    textList.add(Component.translatable("gtceu.multiblock.large_combustion_engine.liquid_oxygen_boosted"));
                } else {
                    textList.add(Component.translatable("gtceu.multiblock.large_combustion_engine.supply_liquid_oxygen_to_boost"));
                }
            }
        } else {
            textList.add(Component.translatable("gtceu.multiblock.large_combustion_engine.boost_disallowed"));
        }
    }

    @Override
    public void attachTooltips(TooltipsPanel tooltipsPanel) {
        super.attachTooltips(tooltipsPanel);
        tooltipsPanel.attachTooltips(IFancyTooltip.covering("gtceu.issue.intake_obstructed", new Basic(() -> WidgetIcons.STATUS_OBSTRUCTED, () -> List.of(Component.translatable("gtceu.multiblock.large_combustion_engine.obstructed").setStyle(Style.EMPTY.withColor(ChatFormatting.RED))), this::isIntakesObstructed, () -> null)));
    }

    @Override
    public int getTier() {
        return this.tier;
    }

    @DataGeneratorScanned
    public static final class Lang {

        @RegisterLanguage(cn = "扩展燃烧室", en = "Auxiliary Combustion Chamber")
        public static final String EXTENSION_NAME = "gtocore.multiblock.combustion_engine.extension";
        @RegisterLanguage(cn = "搭建后进气量变为 3 倍，最大输出功率变为 4 倍，并可在其中额外安装最多 3 个动力仓", en = "When built, air intake is tripled, maximum power output is quadrupled, and up to 3 additional dynamo hatches can be installed in it")
        public static final String EXTENSION_DESC = "gtocore.multiblock.combustion_engine.extension.desc";

        private Lang() {}
    }
}

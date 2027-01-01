package com.gtocore.common.machine.multiblock.water;

import com.gtocore.common.machine.multiblock.part.SensorPartMachine;

import com.gtolib.api.recipe.IdleReason;
import com.gtolib.utils.MathUtil;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IWorkableMultiPart;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableContentHandler;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.IRecipeHandler;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.common.cover.RecipeHandlerControlCover;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.integration.ae2.slot.IConfigurableSlotList;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import appeng.api.config.Actionable;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;

import com.gto.datasynclib.annotations.SaveToDisk;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PHNeutralizationPurificationUnitMachine extends WaterPurificationUnitMachine {

    private static final ItemStack SodiumHydroxide = ChemicalHelper.get(TagPrefix.dust, GTMaterials.SodiumHydroxide);
    private static final Fluid HydrochloricAcid = GTMaterials.HydrochloricAcid.getFluid();

    private static final GenericStack BASE_INPUT = new GenericStack(AEItemKey.of(SodiumHydroxide), 1);
    private static final GenericStack ACID_INPUT = new GenericStack(AEFluidKey.of(HydrochloricAcid), 1);

    @SaveToDisk(defaultValue = "7")
    private float ph = 7;

    @SaveToDisk(defaultValue = "0")
    private long inputCount;

    // 同色可能有多个样板槽。记录开工时的颜色和各输入部件的坐标、槽号，不依赖优先级顺序。
    @SaveToDisk
    @Nullable
    private long[] reagentSources;

    private final List<SensorPartMachine> sensorPartMachines = new ArrayList<>(2);

    public PHNeutralizationPurificationUnitMachine(MetaMachineBlockEntity holder) {
        super(holder, 8);
    }

    @Override
    public void onPartScan(IMultiPart part) {
        super.onPartScan(part);
        if (part instanceof SensorPartMachine sensorPartMachine) {
            sensorPartMachines.add(sensorPartMachine);
        }
    }

    @Override
    public void onStructureFormed() {
        sensorPartMachines.clear();
        super.onStructureFormed();
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        sensorPartMachines.clear();
    }

    @Override
    void addWorkingText(List<Component> textList) {
        textList.add(Component.literal("pH: " + ph));
        super.addWorkingText(textList);
    }

    private boolean isNeutral() {
        return ph >= 6.95 && ph <= 7.05;
    }

    @Override
    double getSuccessChance() {
        return isNeutral() ? 100 : 0;
    }

    @Override
    public void beforeWorking(RecipeHandlerUnit unit, GTRecipe recipe) {
        super.beforeWorking(unit, recipe);
        reagentSources = rememberSources(unit);
        this.unit = reagentInput(unit);
    }

    // 样板内部槽可参与三级水配方，但直接投药时 consume 会跳过它，计数也必须排除。保留原仓以实时响应红石。
    private static RecipeHandlerUnit reagentInput(RecipeHandlerUnit input) {
        for (var handler : input.allHandlers) {
            if (!handler.isOnlyRecipe()) continue;
            var handlers = new ObjectArrayList<>(input.allHandlers);
            handlers.removeIf(IRecipeHandler::isOnlyRecipe);
            return RecipeHandlerUnit.of(IO.IN, handlers);
        }
        return input;
    }

    private long[] rememberSources(RecipeHandlerUnit input) {
        var handlers = new ReferenceOpenHashSet<>(input.allHandlers);
        var sources = new LongArrayList();
        sources.add(input.color);
        for (var source : getCapabilitiesProxy(IO.IN)) {
            if (!(source.part instanceof IWorkableMultiPart part) || source.allHandlers.length == 0) continue;
            if (!handlers.containsAll(List.of(source.allHandlers))) continue;
            int slot = part.getRecipeHandlerUnit() == source ? 0 : part.getRecipeHandlers().indexOf(source);
            if (slot < 0) return LongArrays.EMPTY_ARRAY;
            sources.add(part.self().getPos().asLong());
            sources.add(slot);
            for (var handler : source.allHandlers) handlers.remove(handler);
            if (handlers.isEmpty()) return sources.toLongArray();
        }
        return LongArrays.EMPTY_ARRAY;
    }

    @Override
    public void setInputUnits(List<RecipeHandlerUnit> inputs) {
        super.setInputUnits(inputs);
        if (getRecipeLogic().getLastRecipe() == null) return;
        // 旧存档没有记录分组，只有唯一输入组时才能接续投料。
        if (reagentSources == null) {
            unit = inputs.size() == 1 ? inputs.getFirst() : null;
            reagentSources = unit == null ? LongArrays.EMPTY_ARRAY : rememberSources(unit);
            onChanged();
        } else {
            unit = restoreInput(inputs);
        }
        if (unit != null) unit = reagentInput(unit);
    }

    @Nullable
    private RecipeHandlerUnit restoreInput(List<RecipeHandlerUnit> inputs) {
        if (reagentSources.length < 3 || reagentSources.length % 2 == 0) return null;
        var handlers = new ReferenceOpenHashSet<IRecipeHandler>();
        for (int i = 1; i < reagentSources.length; i += 2) {
            var part = findInputPart(reagentSources[i]);
            if (part == null) return null;
            var slots = part.getRecipeHandlers();
            long slot = reagentSources[i + 1];
            if (slot < 0 || slot >= slots.size()) return null;
            for (var handler : slots.get((int) slot).allHandlers) handlers.add(handler);
        }
        for (var input : inputs) {
            if (input.color == reagentSources[0] && input.allHandlers.length == handlers.size() &&
                    handlers.containsAll(List.of(input.allHandlers)))
                return input;
        }
        return null;
    }

    @Nullable
    private IWorkableMultiPart findInputPart(long pos) {
        for (var source : getCapabilitiesProxy(IO.IN)) {
            if (source.part instanceof IWorkableMultiPart part && part.self().getPos().asLong() == pos) return part;
        }
        return null;
    }

    @Override
    void onLogicReset() {
        reagentSources = null;
    }

    @Override
    public void onWorking() {
        super.onWorking();
        if (getOffsetTimer() % 20 == 0) {
            if (unit != null) {
                int sh = MathUtil.saturatedCast(unit.count(KeyIngredient.exact(BASE_INPUT.what()), true));
                if (sh > 0 && unit.inputItem(SodiumHydroxide.getItem(), sh)) {
                    ph = Math.min(14, ph + sh * 0.01F);
                }
                int hc = MathUtil.saturatedCast(unit.count(KeyIngredient.exact(ACID_INPUT.what()), true));
                if (hc > 0 && unit.inputFluid(HydrochloricAcid, hc)) {
                    ph = Math.max(0.01F, ph - hc * 0.001F);
                }
            }
            sensorPartMachines.forEach(s -> s.update(ph));
        }
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        reagentSources = null;
        if (isNeutral()) finishFluid(WaterPurificationPlantMachine.GradePurifiedWater4, inputCount * 9 / 10);
    }

    // 酸碱在工作中按 pH 投加，开工只检查能否供料。三级水尚未扣除，单槽水仓不能再接收盐酸。
    private static boolean canSupply(IRecipeHandler[] handlers, GenericStack reagent) {
        var key = reagent.what();
        for (var handler : handlers) {
            if (handler.isOnlyRecipe() || handler.isNotConsumable() || !handler.isActive() && !isRedstoneBlocked(handler)) continue;
            var storage = handler.storage(key.getType());
            if (storage != null) {
                if (storage.indexOf(key) >= 0 || storage.insertKey(key, 1, Actionable.SIMULATE) > 0) return true;
            } else if (handler instanceof IConfigurableSlotList slots) {
                if (slots.hasStackInConfig(reagent, false)) return true;
            } else if (handler.available(key.getType(), KeyIngredient.exact(key)) > 0) return true;
        }
        return false;
    }

    // pH 传感器开工后才更新。红石暂时关仓时仍检查供料能力，实际投料继续由输入组判断启用状态。
    private static boolean isRedstoneBlocked(IRecipeHandler handler) {
        if (!(handler instanceof NotifiableContentHandler content)) return false;
        for (var cover : content.getMachine().getCoverContainer().getCovers()) {
            if (cover instanceof RecipeHandlerControlCover control && !control.redstoneAllows()) return true;
        }
        return false;
    }

    @Override
    long prepareRecipe(RecipeHandlerUnit unit) {
        eut = 0;
        inputCount = Math.min(parallel(), unit.getFluidAmount(true, WaterPurificationPlantMachine.GradePurifiedWater3)[0]);
        long outputCount = inputCount * 9 / 10;
        if (outputCount <= 0) return 0;
        if (!canSupply(unit.itemHandlers, BASE_INPUT) || !canSupply(unit.fluidHandlers, ACID_INPUT)) {
            IdleReason.INVALID_INPUT.setReason(this);
            return 0;
        }
        if (!simulateOutputFluid(WaterPurificationPlantMachine.GradePurifiedWater4, outputCount)) return 0;
        recipe = getRecipeBuilder().duration(WaterPurificationPlantMachine.DURATION).inputFluids(WaterPurificationPlantMachine.GradePurifiedWater3, inputCount).buildRawRecipe();
        if (matchRecipe(unit, recipe)) {
            ph = ((float) Math.random() * 5) + 4.5F;
            calculateVoltage(inputCount);
        }
        return eut;
    }
}

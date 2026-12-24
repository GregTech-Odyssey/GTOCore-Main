package com.gtocore.common.machine.multiblock.generator;

import com.gtocore.common.data.GTORecipeDataKeys;
import com.gtocore.common.data.GTORecipeTypes;
import com.gtocore.common.wireless.energy.PortPriorityUI;
import com.gtocore.common.wireless.energy.WirelessIdle;
import com.gtocore.config.GTORules;
import com.gtocore.data.IdleReason;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.feature.multiblock.IArrayMachine;
import com.gtolib.api.machine.feature.multiblock.IStorageMultiblock;
import com.gtolib.api.machine.multiblock.StorageMultiblockMachine;
import com.gtolib.api.scope.MachineScopeTrait;
import com.gtolib.api.wireless.energy.endpoint.EndpointKind;
import com.gtolib.api.wireless.energy.endpoint.EnergyEndpoint;
import com.gtolib.api.wireless.energy.endpoint.EnergyEndpointTrait;
import com.gtolib.api.wireless.energy.view.WirelessText;
import com.gtolib.utils.GTOUtils;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.item.MetaMachineItem;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.ContentList;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.recipe.info.RecipeInfo;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.uiwidgets.multiblock.ControlPanel;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.gto.datasynclib.annotations.SaveToDisk;

import com.hepdd.gtmthings.api.capability.IBindable;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.annotation.ParametersAreNonnullByDefault;

@DataGeneratorScanned
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GeneratorArrayMachine extends StorageMultiblockMachine implements IArrayMachine, IBindable {

    @RegisterLanguage(cn = "无线电网模式", en = "Wireless Network Mode")
    private static final Component WIRELESS_MODE = Component.translatable("gtocore.machine.generator_array.wireless_mode");
    @RegisterLanguage(cn = "无线发电", en = "Wireless Output")
    private static final Component WIRELESS_OUTPUT = Component.translatable("gtocore.machine.generator_array.wireless_output");

    @SaveToDisk
    private final EnergyEndpointTrait portTrait;
    private final EnergyEndpoint port;
    private MachineDefinition machineDefinitionCache;
    @SaveToDisk(defaultValue = "false")
    private boolean isw;
    @SaveToDisk(defaultValue = "0")
    private long eut;

    private static boolean isEligibleRecipeType(GTRecipeType type) {
        return Wrapper.ELIGIBLE_RECIPE_TYPES.contains(type);
    }

    public GeneratorArrayMachine(MetaMachineBlockEntity holder) {
        super(holder, GTORules.GENERATOR_ARRAY_LIMIT.get(), GeneratorArrayMachine::filter);
        this.portTrait = new EnergyEndpointTrait(this, EndpointKind.GENERATOR_ARRAY, 0, () -> this.isw);
        this.port = portTrait.port();
    }

    private static boolean filter(ItemStack itemStack) {
        if (itemStack.getItem() instanceof MetaMachineItem metaMachineItem) {
            MachineDefinition definition = metaMachineItem.getDefinition();
            if (definition instanceof MultiblockMachineDefinition) {
                return false;
            }
            var recipeTypes = definition.getRecipeTypes();
            if (recipeTypes == null) {
                return false;
            }
            for (GTRecipeType type : recipeTypes) {
                if (isEligibleRecipeType(type)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void onMachineChanged() {
        onStorageChanged();
    }

    @Override
    public int getTier() {
        MachineDefinition definition = getMachineDefinition();
        int definitionTier = definition == null ? 0 : definition.getTier();
        if (isw) {
            return definitionTier;
        }
        return Math.min(definitionTier, tier);
    }

    @Override
    public boolean handleTickRecipe(GTRecipe recipe) {
        if (isw) {
            long output = recipe.data.getLong(GTORecipeDataKeys.WIRELESS_EUT);
            return output > 0 && port.depositAll(output, getTier());
        }
        return super.handleTickRecipe(recipe);
    }

    @Override
    public void beforeWorking(RecipeHandlerUnit unit, GTRecipe recipe) {
        super.beforeWorking(unit, recipe);
        eut = isw ? recipe.data.getLong(GTORecipeDataKeys.WIRELESS_EUT) : 0;
    }

    @Override
    public boolean canVoidRecipeOutputs(RecipeInfo capability) {
        return true;
    }

    @Nullable
    @Override
    protected GTRecipe getRealRecipe(RecipeHandlerUnit unit, GTRecipe recipe) {
        if (isEmpty()) {
            IdleReason.MACHINE_STORAGE_EMPTY.setReason(this);
            return null;
        }
        int a = machineStorage.storage.getStackInSlot(0).getCount();
        if (a > 0) {
            long EUt = recipe.getOutputEUt();
            if (EUt > 0) {
                recipe.itemOutputs = ContentList.EMPTY;
                recipe.fluidOutputs = ContentList.EMPTY;
                recipe = ParallelLogic.accurateContentParallel(this, unit, recipe, (long) (GTORules.GENERATOR_ARRAY_MULTIPLY.get() * GTValues.V[getOverclockTier()] * a * GTOUtils.getGeneratorAmperage(getTier()) / EUt));
                if (recipe == null) return null;
                recipe.duration = recipe.duration * GTOUtils.getGeneratorEfficiency(recipe.definition.recipeType, getTier()) / 100;
                if (isw) {
                    recipe.setEUt(0);
                    recipe.mutableData().put(GTORecipeDataKeys.WIRELESS_EUT, EUt * recipe.parallels);
                }
                return recipe;
            }
            IdleReason.NOT_APPLICABLE.setReason(this);
        }
        return null;
    }

    @Override
    public void customText(List<Component> textList) {
        super.customText(textList);
        if (MultiblockPage.isScreenText()) return;
        textList.add(Component.translatable("gtocore.machine.generator_array.wireless").append(" ").append(isw ? Component.translatable("gtocore.machine.on") : Component.translatable("gtocore.machine.off")));
        if (isActive() && isw) {
            GTRecipe r = getRecipeLogic().getLastRecipe();
            if (r != null) {
                textList.add(Component.translatable("gtceu.multiblock.generation_eu", ElectricText.power(eut)));
            }
        }
    }

    @Override
    protected long getScreenEnergyRate(boolean generator) {
        if (isw) return isActive() && getRecipeLogic().getLastRecipe() != null ? eut : 0;
        return super.getScreenEnergyRate(generator);
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addLine(WIRELESS_OUTPUT, MultiblockPage.cached(() -> !isw ? -1L : isActive() && getRecipeLogic().getLastRecipe() != null ? eut : 0L,
                value -> value < 0 ? MultiblockPage.NO_VALUE : WirelessText.power(value, getTier())));
    }

    @Override
    public void addControls(ControlPanel controls) {
        super.addControls(controls);
        controls.addToggle(WIRELESS_MODE, () -> isw, value -> {
            isw = value;
            MachineScopeTrait.changed(this);
            eut = 0;
            requestCheck();
        });
        PortPriorityUI.addTo(controls, portTrait::getPriority, portTrait::setPriority).disabled(() -> !isw, PortPriorityUI.WIRELESS_ONLY);
    }

    @Override
    public Item getStorageItem() {
        return getStorageStack().getItem();
    }

    @Override
    @Nullable
    public UUID getUUID() {
        return getOwnerUUID();
    }

    @Override
    public boolean matchRecipeOutput(GTRecipe recipe) {
        return true;
    }

    @Override
    public boolean matchTickRecipe(GTRecipe recipe) {
        if (!isw) return super.matchTickRecipe(recipe);
        if (port.canDepositAll(recipe.data.getLong(GTORecipeDataKeys.WIRELESS_EUT), getTier())) return true;
        WirelessIdle.reportDeposit(this, port, getTier());
        return false;
    }

    private static class Wrapper {

        private static final Set<GTRecipeType> ELIGIBLE_RECIPE_TYPES = Set.of(GTRecipeTypes.STEAM_TURBINE_FUELS, GTRecipeTypes.GAS_TURBINE_FUELS, GTRecipeTypes.COMBUSTION_GENERATOR_FUELS, GTORecipeTypes.SEMI_FLUID_GENERATOR_FUELS, GTORecipeTypes.ROCKET_ENGINE_FUELS, GTORecipeTypes.NAQUADAH_REACTOR);
    }

    public static double getMultiply() {
        return GTORules.GENERATOR_ARRAY_MULTIPLY.get();
    }

    @Override
    public void setMachineDefinitionCache(final MachineDefinition machineDefinitionCache) {
        this.machineDefinitionCache = machineDefinitionCache;
    }

    @Override
    public MachineDefinition getMachineDefinitionCache() {
        return this.machineDefinitionCache;
    }

    @Override
    public Component getStorageSlotComponent() {
        return IStorageMultiblock.SLOT_GENERATOR;
    }

    @Override
    public Component getStorageSlotLabel() {
        return IStorageMultiblock.SLOT_GENERATOR;
    }
}

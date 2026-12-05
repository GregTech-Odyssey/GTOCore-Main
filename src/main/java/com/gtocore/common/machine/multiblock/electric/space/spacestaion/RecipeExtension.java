package com.gtocore.common.machine.multiblock.electric.space.spacestaion;

import com.gtocore.api.machine.part.GTOPartAbility;
import com.gtocore.data.techtree.MachinesNode;

import com.gtolib.api.machine.feature.multiblock.ICrossRecipeElectricMachine;
import com.gtolib.api.machine.trait.CrossRecipeTrait;
import com.gtolib.utils.MachineUtils;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.machine.feature.ICleanroomProvider;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

import com.gto.datasynclib.annotations.SaveToDisk;

import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;
import java.util.function.ToLongFunction;

public class RecipeExtension extends Extension implements ICrossRecipeElectricMachine {

    private static final PartAbility[] RESEARCH_LOCKED_HATCH_ABILITIES = {
            PartAbility.INPUT_LASER, GTOPartAbility.OVERCLOCK_HATCH, GTOPartAbility.THREAD_HATCH
    };

    private final ReferenceLinkedOpenHashSet<Block> researchLockedHatches = new ReferenceLinkedOpenHashSet<>(4);
    @Nullable
    private Supplier<Component> researchLockedReason;
    @SaveToDisk
    private final CrossRecipeTrait crossRecipeTrait;

    @NotNull
    private ToLongFunction<RecipeExtension> parallel = MachineUtils::getHatchParallel;

    public RecipeExtension(MetaMachineBlockEntity metaMachineBlockEntity) {
        super(metaMachineBlockEntity);
        crossRecipeTrait = createCrossRecipeTrait();
    }

    @Override
    public void onPartScan(@NotNull IMultiPart iMultiPart) {
        super.onPartScan(iMultiPart);
        var block = iMultiPart.self().getBlockState().getBlock();
        for (var ability : RESEARCH_LOCKED_HATCH_ABILITIES) {
            if (ability.isApplicable(block)) {
                researchLockedHatches.add(block);
                return;
            }
        }
    }

    @Override
    public void onStructureFormed() {
        researchLockedHatches.clear();
        researchLockedReason = null;
        super.onStructureFormed();
        if (!researchLockedHatches.isEmpty()) {
            var hatches = Component.empty();
            var blocks = researchLockedHatches.iterator();
            hatches.append(blocks.next().getName());
            while (blocks.hasNext()) {
                hatches.append(", ").append(blocks.next().getName());
            }
            var reason = Component.translatable("gtocore.machine.spacestation.research_locked_hatches",
                    hatches, MachinesNode.LaserSpaceEngineering.getDisplayName());
            researchLockedReason = () -> reason;
        }
    }

    @Override
    public @Nullable ICleanroomProvider getCleanroom() {
        return this;
    }

    public void setParallel(@NotNull ToLongFunction<RecipeExtension> parallel) {
        this.parallel = parallel;
    }

    @Override
    public void attachConfigurators(@NotNull ConfiguratorPanel configuratorPanel) {
        super.attachConfigurators(configuratorPanel);
        crossRecipeTrait.attachConfigurators(configuratorPanel);
    }

    @Override
    public @Nullable GTRecipeDefinition createCustomRecipe(RecipeHandlerUnit unit) {
        return null;
    }

    @Override
    public boolean searchRecipe() {
        return true;
    }

    @Override
    public GTRecipe getRealRecipe(@NotNull RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
        if (!isWorkspaceReady()) {
            setIdleReason(this::getWorkspaceNotReadyReason);
            return null;
        }
        if (researchLockedReason != null && !core.hasLaserBoost()) {
            setIdleReason(researchLockedReason);
            return null;
        }

        return ICrossRecipeElectricMachine.super.getRealRecipe(unit, RecipeModifier.multiplier(recipe, 1, core.getDurationMultiplier()));
    }

    @Override
    public CrossRecipeTrait getCrossRecipeTrait() {
        return crossRecipeTrait;
    }

    private CrossRecipeTrait createCrossRecipeTrait() {
        return new CrossRecipeTrait(this, false, true, machine -> parallel.applyAsLong((RecipeExtension) machine)) {

            @Override
            public double getOverclockFactor() {
                if (overclockHatchPartMachine == null) return 0.55;
                var mul = overclockHatchPartMachine.getCurrentMultiplier();
                if (isWorkspaceReady() && core.getServiceMachineMap().get(SpaceStationEnergyConversionModule.class) != null) {
                    return mul / (mul + 1.0);
                }
                return mul;
            }
        };
    }
}

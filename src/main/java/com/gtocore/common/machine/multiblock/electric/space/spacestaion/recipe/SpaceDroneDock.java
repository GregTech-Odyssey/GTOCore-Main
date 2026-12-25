package com.gtocore.common.machine.multiblock.electric.space.spacestaion.recipe;

import com.gtocore.common.machine.multiblock.electric.space.spacestaion.RecipeExtension;
import com.gtocore.data.IdleReason;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.data.Galaxy;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.item.capability.ElectricItem;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.uipro.Level;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.stacks.KeyVisitor;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@DataGeneratorScanned
public class SpaceDroneDock extends RecipeExtension {

    public SpaceDroneDock(MetaMachineBlockEntity metaMachineBlockEntity) {
        super(metaMachineBlockEntity);
    }

    @Override
    @Nullable
    public GTRecipe getRealRecipe(@NotNull RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
        if (!isWorkspaceReady()) {
            setIdleReason(this::getWorkspaceNotReadyReason);
            return null;
        }
        if (recipe.itemInputs.isEmpty()) return null;
        var match = new BatteryMatch(recipe.itemInputs.ingredient(0));
        unit.forEachKey(AEKeyTypes.ITEMS, true, match);
        if (match.inputKey == null || match.costEU <= 0) {
            IdleReason.DRONE_NO_ENERGY.setReason(this);
            return null;
        }
        recipe.itemInputs = recipe.itemInputs.range(1, recipe.itemInputs.size());
        long maxParallel = Math.max(1L, match.costEU / 600_000L);
        // "0.1 + 6.384 / (1.632 + (消耗的电量(单位：GEU))) ^ 4"
        double base = 1.632 + match.costEU / 1_000_000_000.0;
        base = base * base;
        recipe.durationMultiplier((0.1 + 6.384 / base / base) * core.getDurationMultiplier());
        recipe = ParallelLogic.accurateParallel(this, unit, recipe, maxParallel);
        if (recipe == null) return null;
        recipe.bake();
        recipe.itemInputs = recipe.itemInputs.toBuilder().add(KeyIngredient.exact(match.inputKey), 1).build();
        if (match.outputKey != null) {
            recipe.itemOutputs = recipe.itemOutputs.toBuilder().add(KeyIngredient.exact(match.outputKey), 1).build();
        }
        if (!matchRecipeOutput(recipe)) return null;
        return recipe;
    }

    private static final class BatteryMatch implements KeyVisitor {

        private final KeyIngredient chargeable;
        private AEItemKey inputKey;
        private AEItemKey outputKey;
        private long costEU;

        private BatteryMatch(KeyIngredient chargeable) {
            this.chargeable = chargeable;
        }

        @Override
        public boolean visit(AEKey key, long amount) {
            var itemKey = (AEItemKey) key;
            if (!KeyIngredient.accepts(chargeable, itemKey.uid, itemKey)) return false;
            ItemStack output = itemKey.toStack(1);
            if (GTCapabilityHelper.getElectricItem(output) instanceof ElectricItem electricItem) {
                long charge = electricItem.getCharge();
                if (charge > 0) {
                    costEU = charge;
                    electricItem.setCharge(0);
                    inputKey = itemKey;
                    outputKey = AEItemKey.of(output);
                    return true;
                }
            }
            return false;
        }
    }

    @Override
    public void customText(@NotNull List<Component> list) {
        super.customText(list);
        var level = getLevel();
        if (level == null) return;
        var galaxy = GTODimensions.getGalaxy(level.dimension());
        if (galaxy == null) {
            list.add(Component.translatable(NOT_IN_SPACETIME_DOMAIN));
            return;
        }
        if (!MultiblockPage.isScreenText()) list.add(Component.translatable(CURRENT_GALAXY, Component.translatable(galaxy.getTranslationKey())));
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addReading(CURRENT_GALAXY, MultiblockPage.cachedRef(this::currentGalaxy, galaxy -> Component.translatable(galaxy.getTranslationKey()))).bindLevel(() -> currentGalaxy() == Galaxy.NONE ? Level.WARNING : Level.NORMAL);
    }

    private Galaxy currentGalaxy() {
        var level = getLevel();
        if (level == null) return Galaxy.NONE;
        var galaxy = GTODimensions.getGalaxy(level.dimension());
        return galaxy == null ? Galaxy.NONE : galaxy;
    }

    @RegisterLanguage(cn = "当前空间站所在星系：%s", en = "Current Space Station Galaxy: %s")
    public static final String CURRENT_GALAXY = "gtocore.machine.space_drone_dock.current_galaxy";
    @RegisterLanguage(cn = "空间站不在时空域中", en = "Station Outside Spacetime Domain")
    public static final String NOT_IN_SPACETIME_DOMAIN = "gtocore.machine.space_drone_dock.not_in_spacetime_domain";
    @RegisterLanguage(cn = "无人机电量不足", en = "Drone Out of Power")
    public static final String DRONE_NO_ENERGY = "gtocore.machine.space_drone_dock.drone_no_energy";
}

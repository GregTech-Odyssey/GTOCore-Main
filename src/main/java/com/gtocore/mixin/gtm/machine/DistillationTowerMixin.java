package com.gtocore.mixin.gtm.machine;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IDistillationTower;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.ContentRoll;
import com.gregtechceu.gtceu.api.recipe.handler.PlanScratch;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(value = IDistillationTower.class, remap = false)
public interface DistillationTowerMixin {

    /**
     * @author GTO
     * @reason Allow fluid-only distillation recipes to check layer outputs even when all output hatches are colored
     *         until GTM updates.
     */
    @Overwrite
    default boolean matchRecipeOutput(GTRecipe recipe) {
        var self = (IDistillationTower) this;
        var items = recipe.itemOutputs;
        var fluids = recipe.fluidOutputs;
        if (items.isEmpty() && fluids.isEmpty()) return true;
        boolean distillation = recipe.definition.recipeType == GTRecipeTypes.DISTILLATION_RECIPES;
        if (distillation && items.isEmpty()) {
            return self.applyFluidOutputs(recipe, null, true);
        }
        var p = PlanScratch.acquire();
        try {
            for (var unit : self.getOutputUnits(recipe)) {
                if (unit.fitsOutputs(recipe, p, recipe.scale, true, false)) {
                    if (fluids.isEmpty()) return true;
                    if (!distillation) {
                        if (unit.fitsOutputs(recipe, p, recipe.scale, false, true)) {
                            return true;
                        }
                    } else {
                        return self.applyFluidOutputs(recipe, null, true);
                    }
                }
            }
        } finally {
            PlanScratch.release();
        }
        return false;
    }

    /**
     * @author GTO
     * @reason Allow fluid-only distillation recipes to emit layer outputs even when all output hatches are colored
     *         until GTM updates.
     */
    @Overwrite
    default boolean handleRecipeOutput(GTRecipe recipe) {
        var self = (IDistillationTower) this;
        var items = recipe.itemOutputs;
        var fluids = recipe.fluidOutputs;
        if (items.isEmpty() && fluids.isEmpty()) return true;
        boolean distillation = recipe.definition.recipeType == GTRecipeTypes.DISTILLATION_RECIPES;
        int fluidCount = fluids.size();
        long[] fluidLeft = new long[fluidCount];
        for (int i = 0; i < fluidCount; i++) {
            fluidLeft[i] = ContentRoll.rolled(recipe, fluids, i, ContentRoll.RNG);
        }
        if (distillation && items.isEmpty()) {
            return self.applyFluidOutputs(recipe, fluidLeft, false);
        }
        int itemCount = items.size();
        long[] itemLeft = new long[itemCount];
        for (int i = 0; i < itemCount; i++) {
            itemLeft[i] = ContentRoll.rolled(recipe, items, i, ContentRoll.RNG);
        }
        for (var handler : self.getOutputUnits(recipe)) {
            var item = handler.insertOutputs(items, itemLeft, false);
            if (fluids.isEmpty()) return item;
            if (!distillation) {
                if (handler.insertOutputs(fluids, fluidLeft, true)) {
                    return item;
                }
            } else {
                return self.applyFluidOutputs(recipe, fluidLeft, false) && item;
            }
        }
        return false;
    }
}

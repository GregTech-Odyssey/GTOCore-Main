package com.gtocore.mixin.gtm.machine;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IWorkableMultiController;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.IRecipeHandler;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;

import net.minecraft.server.level.ServerLevel;

import com.suried.gtoutils.schedule.SchedulerRegistry;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

import java.util.*;

@Mixin(value = IWorkableMultiController.class, remap = false)
public interface WorkableMultiControllerMixin {

    /**
     * @author GTO
     * @reason Route colored recipes to matching color or uncolored outputs only, avoiding cross-color leaks until GTM
     *         updates.
     */
    @Overwrite
    default List<RecipeHandlerUnit> getOutputUnits(GTRecipe recipe) {
        var colorMap = ((IWorkableMultiController) this).getOutputColorMap();
        if (recipe.outputColor != -1) {
            var unit = colorMap.get(recipe.outputColor);
            if (unit != null) {
                return Collections.singletonList(unit);
            }
        }
        var uncolored = colorMap.get(-1);
        if (uncolored != null) {
            return Collections.singletonList(uncolored);
        }
        for (var unit : ((IWorkableMultiController) this).getOutputUnits()) {
            if (unit.color == -1) {
                return Collections.singletonList(unit);
            }
        }
        return Collections.emptyList();
    }

    /**
     * @author GTO
     * @reason Preserve independent recipe-search units (pattern/config/proxy/programmable hatches) and colored distinct
     *         hatches until GTM updates.
     */
    @Overwrite
    default void arrangeHandlerList() {
        var self = (IWorkableMultiController) this;
        if (self.self().getLevel() instanceof ServerLevel serverLevel) {
            self.getRecipeLogic().markLastRecipeDirty();
            SchedulerRegistry.of(serverLevel).schedule(self.getRecipeLogic()::updateTickSubscription);
        }
        self.getOutputColorMap().clear();
        var outputs = self.getCapabilitiesProxy(IO.OUT);
        if (outputs.isEmpty()) {
            self.setOutputUnits(Collections.emptyList());
        } else {
            for (var unit : outputs) {
                if (unit.part != null) unit.refreshPriority();
            }
            outputs.sort(RecipeHandlerUnit.TYPE_COMPARATOR);
            Int2ObjectOpenHashMap<List<RecipeHandlerUnit>> colour = new Int2ObjectOpenHashMap<>();
            List<RecipeHandlerUnit> untreated = new ArrayList<>();
            List<RecipeHandlerUnit> distinct = new ArrayList<>();
            for (var handler : RecipeHandlerUnit.filterContent(outputs)) {
                if (handler.part != null) {
                    var color = handler.part.self().getPaintingColor();
                    if (color != -1) {
                        colour.computeIfAbsent(color, k -> new ArrayList<>()).add(handler);
                        continue;
                    }
                }
                untreated.add(handler);
            }
            colour.int2ObjectEntrySet().fastForEach(e -> {
                var handlers = new ReferenceOpenHashSet<IRecipeHandler>();
                for (var list : e.getValue()) {
                    handlers.addAll(Arrays.asList(list.allHandlers));
                }
                var wrapper = e.getValue().getFirst().wrapper(handlers);
                var color = e.getIntKey();
                wrapper.setColor(color);
                distinct.add(wrapper);
                self.getOutputColorMap().put(color, wrapper);
            });
            if (!untreated.isEmpty()) {
                var handlers = new ReferenceOpenHashSet<IRecipeHandler>();
                for (var list : untreated) {
                    handlers.addAll(Arrays.asList(list.allHandlers));
                }
                var wrapper = untreated.getFirst().wrapper(handlers);
                distinct.add(wrapper);
                self.getOutputColorMap().put(-1, wrapper);
            }
            distinct.sort(RecipeHandlerUnit.PRIORITY_COMPARATOR);
            self.setOutputUnits(distinct);
        }
        var inputs = self.getCapabilitiesProxy(IO.IN);
        if (inputs.isEmpty()) {
            self.setInputUnits(Collections.emptyList());
        } else {
            for (var unit : inputs) {
                if (unit.part != null) unit.refreshPriority();
            }
            inputs.sort(RecipeHandlerUnit.TYPE_COMPARATOR);
            Int2ObjectOpenHashMap<Map<IMultiPart, List<RecipeHandlerUnit>>> colour = new Int2ObjectOpenHashMap<>();
            List<RecipeHandlerUnit> untreated = new ArrayList<>();
            List<RecipeHandlerUnit> distinct = new ArrayList<>();
            for (var handler : RecipeHandlerUnit.filterContent(inputs)) {
                if (handler.part != null) {
                    var color = handler.part.self().getPaintingColor();
                    if (color != -1) {
                        colour.computeIfAbsent(color, k -> new Reference2ReferenceLinkedOpenHashMap<>()).computeIfAbsent(handler.part, k -> new ArrayList<>()).add(handler);
                        continue;
                    }
                }
                untreated.add(handler);
            }
            colour.int2ObjectEntrySet().fastForEach(e -> {
                var map = e.getValue();
                var color = e.getIntKey();
                var sharedHandlers = new ReferenceOpenHashSet<IRecipeHandler>();
                var specialUnits = new ArrayList<RecipeHandlerUnit>();
                RecipeHandlerUnit firstShared = null;
                for (var partUnits : map.values()) {
                    if (partUnits.size() == 1) {
                        var unit = partUnits.getFirst();
                        if (unit.isDistinct) {
                            unit.setColor(color);
                            distinct.add(unit);
                            continue;
                        }
                        if (unit.getClass() == RecipeHandlerUnit.class) {
                            if (firstShared == null) firstShared = unit;
                            sharedHandlers.addAll(Arrays.asList(unit.allHandlers));
                            continue;
                        }
                    }
                    specialUnits.addAll(partUnits);
                }
                if (!specialUnits.isEmpty()) {
                    for (var unit : specialUnits) {
                        if (sharedHandlers.isEmpty()) {
                            unit.setColor(color);
                            distinct.add(unit);
                        } else {
                            var handlers = new ReferenceOpenHashSet<IRecipeHandler>(unit.allHandlers.length + sharedHandlers.size());
                            handlers.addAll(Arrays.asList(unit.allHandlers));
                            handlers.addAll(sharedHandlers);
                            var wrapper = unit.wrapper(handlers);
                            wrapper.setColor(color);
                            distinct.add(wrapper);
                        }
                    }
                } else if (firstShared != null) {
                    var wrapper = firstShared.wrapper(sharedHandlers);
                    wrapper.setColor(color);
                    distinct.add(wrapper);
                }
            });
            if (!untreated.isEmpty()) {
                var sharedHandlers = new ReferenceOpenHashSet<IRecipeHandler>();
                var specialUnits = new ArrayList<RecipeHandlerUnit>();
                RecipeHandlerUnit firstShared = null;
                for (var handler : untreated) {
                    if (handler.isDistinct) {
                        handler.setColor(-1);
                        distinct.add(handler);
                    } else if (handler.getClass() == RecipeHandlerUnit.class) {
                        if (firstShared == null) firstShared = handler;
                        sharedHandlers.addAll(Arrays.asList(handler.allHandlers));
                    } else {
                        specialUnits.add(handler);
                    }
                }
                if (!specialUnits.isEmpty()) {
                    for (var unit : specialUnits) {
                        if (sharedHandlers.isEmpty()) {
                            unit.setColor(-1);
                            distinct.add(unit);
                        } else {
                            var handlers = new ReferenceOpenHashSet<IRecipeHandler>(unit.allHandlers.length + sharedHandlers.size());
                            handlers.addAll(Arrays.asList(unit.allHandlers));
                            handlers.addAll(sharedHandlers);
                            var wrapper = unit.wrapper(handlers);
                            wrapper.setColor(-1);
                            distinct.add(wrapper);
                        }
                    }
                } else if (firstShared != null) {
                    var wrapper = firstShared.wrapper(sharedHandlers);
                    wrapper.setColor(-1);
                    distinct.add(wrapper);
                }
            }
            distinct.sort(RecipeHandlerUnit.PRIORITY_COMPARATOR);
            self.setInputUnits(distinct);
        }
    }
}

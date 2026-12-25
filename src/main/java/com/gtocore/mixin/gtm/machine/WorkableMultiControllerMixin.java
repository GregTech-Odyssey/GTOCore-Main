package com.gtocore.mixin.gtm.machine;

import com.gtocore.common.machine.multiblock.part.ProgrammableHatchPartMachine;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IWorkableMultiController;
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
     * @reason Preserve ProgrammableRHL recipe-type overrides when grouped with multi-slot hatches of the same color.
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
            for (var e : colour.int2ObjectEntrySet()) {
                var handlers = new ReferenceOpenHashSet<IRecipeHandler>();
                for (var list : e.getValue()) {
                    handlers.addAll(Arrays.asList(list.allHandlers));
                }
                var wrapper = e.getValue().getFirst().wrapper(handlers);
                var color = e.getIntKey();
                wrapper.setColor(color);
                distinct.add(wrapper);
                self.getOutputColorMap().put(color, wrapper);
            }
            if (!untreated.isEmpty()) {
                var handlers = new ReferenceOpenHashSet<IRecipeHandler>();
                for (var list : untreated) {
                    handlers.addAll(Arrays.asList(list.allHandlers));
                }
                var wrapper = untreated.getFirst().wrapper(handlers);
                distinct.add(wrapper);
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
            for (var e : colour.int2ObjectEntrySet()) {
                var map = e.getValue();
                var color = e.getIntKey();
                var same = new ArrayList<>(map.values());
                same.sort(Comparator.comparingInt(l -> -l.size()));
                var first = same.getFirst();
                for (int i = first.size() - 1; i >= 0; i--) {
                    var handlers = new ReferenceOpenHashSet<IRecipeHandler>();
                    RecipeHandlerUnit template = null;
                    for (var other : same) {
                        var otherList = other.get(Math.min(other.size() - 1, i));
                        handlers.addAll(Arrays.asList(otherList.allHandlers));
                        if (template == null || ProgrammableHatchPartMachine.preferWrapper(otherList, template)) {
                            template = otherList;
                        }
                    }
                    var wrapper = template.wrapper(handlers);
                    wrapper.setColor(color);
                    distinct.add(wrapper);
                }
            }
            if (!untreated.isEmpty()) {
                var it = untreated.iterator();
                while (it.hasNext()) {
                    var handler = it.next();
                    if (handler.isDistinct) {
                        distinct.add(handler);
                        it.remove();
                    }
                }
                if (!untreated.isEmpty()) {
                    var handlers = new ReferenceOpenHashSet<IRecipeHandler>();
                    RecipeHandlerUnit template = null;
                    for (var handler : untreated) {
                        handlers.addAll(Arrays.asList(handler.allHandlers));
                        if (template == null || ProgrammableHatchPartMachine.preferWrapper(handler, template)) {
                            template = handler;
                        }
                    }
                    var wrapper = template.wrapper(handlers);
                    distinct.add(wrapper);
                }
            }
            distinct.sort(RecipeHandlerUnit.PRIORITY_COMPARATOR);
            self.setInputUnits(distinct);
        }
    }
}

package com.gtocore.common.machine.trait;

import com.gtocore.api.machine.RecipeTypeOverrideUnit;
import com.gtocore.common.machine.multiblock.part.ae.AbstractRecipeInternalSlot;
import com.gtocore.common.machine.multiblock.part.ae.MEPatternBufferPartMachineV2;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableContentHandler;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableInventory;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableRecipeHandlerTrait;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.handler.IFilteredHandler;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.IRecipeHandler;
import com.gregtechceu.gtceu.api.recipe.handler.PlanScratch;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.transfer.key.KeyInventory;

import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;

import com.gto.recipesearch.IntLongMap;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiPredicate;

@Getter
public final class InternalSlotRecipeHandler {

    private final List<RecipeHandlerUnit> slotHandlers;

    public InternalSlotRecipeHandler(MEPatternBufferPartMachineV2 buffer, MEPatternBufferPartMachineV2.InternalSlot[] slots) {
        this.slotHandlers = new ArrayList<>(slots.length);
        for (MEPatternBufferPartMachineV2.InternalSlot slot : slots) {
            slotHandlers.add(PatternBufferRHL.of(slot, buffer));
        }
    }

    public abstract static class AbstractRHL<S extends AbstractRecipeInternalSlot> extends RecipeHandlerUnit implements RecipeTypeOverrideUnit {

        protected final S slot;
        @Nullable
        private GTRecipe cachedRuntime;

        protected AbstractRHL(S slot, IMultiPart part, IRecipeHandler... handlers) {
            super(IO.IN, part, handlers);
            this.isDistinct = true;
            this.slot = slot;
            this.priority = IFilteredHandler.HIGH;
        }

        @Override
        public void refreshPriority() {
            this.priority = IFilteredHandler.HIGH;
        }

        protected abstract @Nullable GTRecipeDefinition getCachedRecipe();

        protected abstract void clearCachedRecipe();

        protected boolean isCachedRecipeAvailable(GTRecipeDefinition recipe) {
            return false;
        }

        protected abstract @Nullable GTRecipeType getEffectiveRecipeType(GTRecipeType recipeType);

        protected boolean canProcess() {
            return !slot.isEmpty() && slot.isRecipeProcessingEnabled();
        }

        @Override
        public @Nullable GTRecipeType effectiveRecipeType(GTRecipeType machineType) {
            if (!canProcess()) return null;
            var cachedRecipe = getCachedRecipe();
            if (cachedRecipe != null && isCachedRecipeAvailable(cachedRecipe)) return cachedRecipe.recipeType;
            return getEffectiveRecipeType(machineType);
        }

        protected abstract void onRecipeHandled(GTRecipe recipe);

        @Override
        public abstract RecipeHandlerUnit wrapper(Collection<IRecipeHandler> handlers);

        @Override
        public boolean findRecipe(GTRecipeType recipeType, BiPredicate<RecipeHandlerUnit, GTRecipeDefinition> canHandle) {
            if (!canProcess()) return false;
            var cachedRecipe = getCachedRecipe();
            if (cachedRecipe != null) {
                if (canHandle.test(this, cachedRecipe)) {
                    return true;
                } else if (isCachedRecipeAvailable(cachedRecipe)) {
                    // 缺电/输出满等暂时失败时保留缓存，也不按当前机器模式重搜，否则会串到别的配方
                    // 只读规划，不将复用的运行时对象传给配方修饰或执行逻辑。
                    if (cachedRuntime == null || cachedRuntime.definition != cachedRecipe) cachedRuntime = cachedRecipe.toRuntime();
                    if (matchInputs(cachedRuntime)) return false;
                } else {
                    clearCachedRecipe();
                    cachedRuntime = null;
                }
            } else if (cachedRuntime != null) {
                cachedRuntime = null;
            }
            recipeType = getEffectiveRecipeType(recipeType);
            if (recipeType == null) return false;
            var map = this.getSearchMap(recipeType);
            if (map.isEmpty()) return false;
            return recipeType.search(this, map, canHandle);
        }

        @Override
        public boolean planInputs(GTRecipe recipe, PlanScratch p, long scale, boolean rolled) {
            return canProcess() && super.planInputs(recipe, p, scale, rolled);
        }

        @Override
        public void onCommitted(GTRecipe recipe) {
            super.onCommitted(recipe);
            onRecipeHandled(recipe);
        }
    }

    static class PatternSlotRHL extends AbstractRHL<MEPatternBufferPartMachineV2.InternalSlot> {

        private final boolean patternSearchCacheable;
        @Nullable
        private GTRecipeType patternSearchType;
        private int patternSearchStamp;
        private long patternSearchActiveMask;
        private int @Nullable [] patternSearchKeys;

        PatternSlotRHL(MEPatternBufferPartMachineV2.InternalSlot slot, IMultiPart part, IRecipeHandler... handlers) {
            super(slot, part, handlers);
            boolean cacheable = contentHandlers.length <= Long.SIZE;
            for (var h : contentHandlers) {
                if (!(h instanceof NotifiableContentHandler) && !(h instanceof SlotRecipeHandler)) {
                    cacheable = false;
                    break;
                }
            }
            this.patternSearchCacheable = cacheable;
        }

        private PatternSlotRHL(IRecipeHandler handler, MEPatternBufferPartMachineV2.InternalSlot slot, MEPatternBufferPartMachineV2 buffer) {
            this(slot, buffer, handler, slot.circuitInventory, slot.shareInventory, slot.shareTank, buffer.circuitInventorySimulated, buffer.shareInventory, buffer.shareTank);
        }

        @Override
        protected boolean canProcess() {
            return !slot.isEmpty() && slot.isRecipeActive();
        }

        @Override
        public IntLongMap getSearchMap(@NotNull GTRecipeType type) {
            var map = intIngredientMap;
            var handlers = contentHandlers;
            if (!patternSearchCacheable) {
                map.clear();
                for (var h : handlers) {
                    if (h.isActive()) addInput(map, type, h);
                }
                return map;
            }
            // 读档会推进 KeyInventory 版本，但不触发普通的内容变更通知。
            int stamp = GTRecipeType.searchGeneration();
            long activeMask = 0;
            for (int i = 0; i < handlers.length; i++) {
                var h = handlers[i];
                if (!h.isActive()) continue;
                activeMask |= 1L << i;
                if (h instanceof NotifiableInventory<?> inventory) {
                    stamp += inventory.storage.version();
                } else if (h instanceof SlotRecipeHandler s) {
                    stamp += s.slot.itemInventory.version() + s.slot.fluidInventory.version();
                } else {
                    var n = (NotifiableContentHandler) h;
                    n.getSearchMap(type);
                    stamp += n.searchMapVersion();
                }
            }
            if (patternSearchType == type && patternSearchStamp == stamp && patternSearchActiveMask == activeMask) {
                return map;
            }
            patternSearchKeys = null;
            map.clear();
            for (int i = 0; i < handlers.length; i++) {
                if ((activeMask & (1L << i)) != 0) addInput(map, type, handlers[i]);
            }
            patternSearchType = type;
            patternSearchStamp = stamp;
            patternSearchActiveMask = activeMask;
            return map;
        }

        private static void addInput(IntLongMap map, GTRecipeType type, IRecipeHandler handler) {
            // 同色输入总线的单仓缓存不区分配方类型。非消耗仓保留各自的合并规则。
            if (handler instanceof NotifiableInventory<?> inventory && !inventory.isNotConsumable()) {
                inventory.fillSearchMap(type, map);
            } else {
                handler.addToSearchMap(map, type);
            }
        }

        @Override
        public int[] searchKeys(IntLongMap map) {
            if (!patternSearchCacheable || map != intIngredientMap) return map.toIntArray();
            var keys = patternSearchKeys;
            if (keys == null) patternSearchKeys = keys = map.toIntArray();
            return keys;
        }

        @Override
        protected @Nullable GTRecipeDefinition getCachedRecipe() {
            return slot.recipe;
        }

        @Override
        protected void clearCachedRecipe() {
            slot.setRecipe(null);
        }

        @Override
        protected boolean isCachedRecipeAvailable(GTRecipeDefinition recipe) {
            return slot.machine.isRecipeTypeUsable(recipe.recipeType);
        }

        @Override
        protected GTRecipeType getEffectiveRecipeType(GTRecipeType recipeType) {
            final var type = slot.machine.getEffectiveRecipeType();
            if (type != null && type != recipeType) {
                return type;
            }
            return recipeType;
        }

        @Override
        protected void onRecipeHandled(GTRecipe recipe) {
            // Transient recipes must not clear the pattern's registered recipe and mode.
            if (recipe.definition.registered) slot.setRecipe(recipe.definition);
        }

        @Override
        public RecipeHandlerUnit wrapper(Collection<IRecipeHandler> handlers) {
            return new PatternSlotRHL(slot, null, ProxySlotRecipeHandler.mergedHandlers(handlers));
        }
    }

    final static class PatternBufferRHL extends PatternSlotRHL {

        final SlotRecipeHandler recipeHandler;

        private static PatternBufferRHL of(MEPatternBufferPartMachineV2.InternalSlot slot, MEPatternBufferPartMachineV2 buffer) {
            return new PatternBufferRHL(new SlotRecipeHandler(buffer, slot), slot, buffer);
        }

        private PatternBufferRHL(SlotRecipeHandler handler, MEPatternBufferPartMachineV2.InternalSlot slot, MEPatternBufferPartMachineV2 buffer) {
            super(handler, slot, buffer);
            recipeHandler = handler;
        }
    }

    final static class SlotRecipeHandler extends NotifiableRecipeHandlerTrait {

        final MEPatternBufferPartMachineV2.InternalSlot slot;

        private SlotRecipeHandler(MEPatternBufferPartMachineV2 buffer, MEPatternBufferPartMachineV2.InternalSlot slot) {
            super(buffer);
            this.slot = slot;
            slot.setOnContentsChanged(this::notifyListeners);
        }

        @Override
        public IO getHandlerIO() {
            return IO.IN;
        }

        @Override
        public boolean isActive() {
            return slot.isRecipeActive();
        }

        @Override
        public @Nullable KeyInventory<?> storage(AEKeyType type) {
            if (type == AEKeyTypes.ITEMS) return slot.itemInventory;
            if (type == AEKeyTypes.FLUIDS) return slot.fluidInventory;
            return null;
        }

        @Override
        public void addToSearchMap(@NotNull IntLongMap target, @NotNull GTRecipeType type) {
            fill(type, slot.fluidInventory, target);
            fill(type, slot.itemInventory, target);
        }

        private static void fill(GTRecipeType type, KeyInventory<?> inventory, IntLongMap map) {
            int size = inventory.size();
            for (int i = 0; i < size; i++) {
                long amount = inventory.amountAt(i);
                if (amount > 0) type.convertKey(inventory.rawKeyAt(i), amount, map);
            }
        }

        @Override
        public boolean isOnlyRecipe() {
            return true;
        }
    }
}

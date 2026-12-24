package com.gtocore.common.machine.trait;

import com.gtocore.common.machine.multiblock.part.ae.MEPatternBufferPartMachineV2;
import com.gtocore.common.machine.multiblock.part.ae.MEPatternBufferProxyPartMachineV2;

import com.gtolib.api.machine.trait.ProxyRecipeHandler;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.trait.IRecipeHandlerTrait;
import com.gregtechceu.gtceu.api.recipe.GTRecipeType;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.IRecipeHandler;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;

import com.gto.recipesearch.IntLongMap;

import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public final class ProxySlotRecipeHandler {

    private static final ProxyRecipeHandler[] NO_HANDLERS = new ProxyRecipeHandler[0];
    public static final ProxySlotRecipeHandler DEFAULT = new ProxySlotRecipeHandler();
    @Getter
    private final List<RecipeHandlerUnit> proxySlotHandlers;
    private final ProxyRecipeHandler[] handlers;

    private ProxySlotRecipeHandler() {
        proxySlotHandlers = Collections.emptyList();
        handlers = NO_HANDLERS;
    }

    public ProxySlotRecipeHandler(MEPatternBufferProxyPartMachineV2 machine, MEPatternBufferPartMachineV2 patternBuffer) {
        int slots = patternBuffer.getMaxPatternCount();
        var slotHandlers = patternBuffer.internalRecipeHandler.getSlotHandlers();
        var circuit = new BufferProxyHandler(machine, patternBuffer.circuitInventorySimulated, true, false);
        var sharedItem = new BufferProxyHandler(machine, patternBuffer.shareInventory, true, false);
        var sharedFluid = new BufferProxyHandler(machine, patternBuffer.shareTank, false, true);
        var all = new ProxyRecipeHandler[3 + slots * 4];
        all[0] = circuit;
        all[1] = sharedItem;
        all[2] = sharedFluid;
        int h = 3;
        proxySlotHandlers = new ArrayList<>(slots);
        for (int i = 0; i < slots; ++i) {
            var slotRHL = (InternalSlotRecipeHandler.PatternBufferRHL) slotHandlers.get(i);
            var slot = slotRHL.slot;
            var slotHandler = new BufferProxyHandler(machine, slotRHL.recipeHandler, true, true);
            var slotCircuit = new BufferProxyHandler(machine, slot.circuitInventory, true, false);
            var slotSharedItem = new BufferProxyHandler(machine, slot.shareInventory, true, false);
            var slotSharedFluid = new BufferProxyHandler(machine, slot.shareTank, false, true);
            all[h++] = slotHandler;
            all[h++] = slotCircuit;
            all[h++] = slotSharedItem;
            all[h++] = slotSharedFluid;
            proxySlotHandlers.add(new PatternBufferProxyRHL(machine, slotRHL, slot, slotHandler, circuit, slotCircuit, sharedItem, slotSharedItem, sharedFluid, slotSharedFluid));
        }
        handlers = all;
    }

    public void release() {
        for (var handler : handlers) {
            handler.release();
        }
    }

    // 订阅留在代理上，合并输入时用本体引用去重，避免对同一库存重复预留。
    public static IRecipeHandler[] mergedHandlers(Collection<IRecipeHandler> handlers) {
        for (var member : handlers) {
            if (!(member instanceof BufferProxyHandler)) continue;
            var unique = new ReferenceLinkedOpenHashSet<IRecipeHandler>(handlers.size());
            for (var handler : handlers) {
                unique.add(handler instanceof BufferProxyHandler proxy ? proxy.target() : handler);
            }
            return unique.toArray(new IRecipeHandler[0]);
        }
        return handlers.toArray(new IRecipeHandler[0]);
    }

    private static final class BufferProxyHandler extends ProxyRecipeHandler {

        private BufferProxyHandler(MetaMachine machine, IRecipeHandlerTrait proxy, boolean canHandleItem, boolean canHandleFluid) {
            super(machine, proxy, canHandleItem, canHandleFluid);
        }

        private IRecipeHandler target() {
            return proxy;
        }

        @Override
        public boolean isActive() {
            return proxy.isActive();
        }
    }

    private static final class PatternBufferProxyRHL extends InternalSlotRecipeHandler.PatternSlotRHL {

        @Nullable
        private final InternalSlotRecipeHandler.PatternBufferRHL delegate;

        private PatternBufferProxyRHL(MEPatternBufferProxyPartMachineV2 machine, InternalSlotRecipeHandler.PatternBufferRHL delegate, MEPatternBufferPartMachineV2.InternalSlot slot, BufferProxyHandler slotHandler, BufferProxyHandler circuit, BufferProxyHandler slotCircuit, BufferProxyHandler sharedItem, BufferProxyHandler slotSharedItem, BufferProxyHandler sharedFluid, BufferProxyHandler slotSharedFluid) {
            super(slot, machine, slotHandler, circuit, slotCircuit, sharedItem, slotSharedItem, sharedFluid, slotSharedFluid);
            this.delegate = delegate;
        }

        private PatternBufferProxyRHL(MEPatternBufferPartMachineV2.InternalSlot slot, IRecipeHandler[] handlers) {
            super(slot, null, handlers);
            this.delegate = null;
        }

        @Override
        public IntLongMap getSearchMap(@NotNull GTRecipeType type) {
            return delegate != null ? delegate.getSearchMap(type) : super.getSearchMap(type);
        }

        @Override
        public int[] searchKeys(IntLongMap map) {
            return delegate != null ? delegate.searchKeys(map) : super.searchKeys(map);
        }

        @Override
        public <T> T @NotNull [] getCapabilities(Class<T> capability) {
            return delegate != null ? delegate.getCapabilities(capability) : super.getCapabilities(capability);
        }

        @Override
        public boolean consume(KeyIngredient ing, long amount, boolean simulate) {
            return !slot.machine.isRemoved() && super.consume(ing, amount, simulate);
        }

        @Override
        public RecipeHandlerUnit wrapper(Collection<IRecipeHandler> handlers) {
            return new PatternBufferProxyRHL(slot, mergedHandlers(handlers));
        }
    }
}

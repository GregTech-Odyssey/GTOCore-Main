package com.gtocore.common.machine.multiblock.electric.assembly;

import com.gtocore.common.machine.multiblock.part.HugeBusPartMachine;
import com.gtocore.common.machine.multiblock.part.ae.MEInputBusPartMachineV2;
import com.gtocore.common.machine.multiblock.part.ae.MEInputHatchPartMachineV2;
import com.gtocore.common.machine.multiblock.part.ae.MEStockingBusPartMachineV2;
import com.gtocore.common.machine.multiblock.part.ae.MEStockingHatchPartMachineV2;
import com.gtocore.common.machine.multiblock.part.ae.StatusTrackedMEPartMachine;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEFluidList;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEFluidSlot;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEItemList;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAEItemSlot;
import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAESlot;
import com.gtocore.data.IdleReason;

import com.gtolib.api.ae2.MEStockingRecovery;
import com.gtolib.api.machine.multiblock.ElectricMultiblockMachine;
import com.gtolib.api.recipe.GTORecipeModifiers;
import com.gtolib.api.recipe.extension.RunLimitRecipeExtension;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IAssemblyLine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.pattern.util.RelativeDirection;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.ContentList;
import com.gregtechceu.gtceu.api.recipe.content.ContentRoll;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.ActionResult;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.IRecipeHandlerHolder;
import com.gregtechceu.gtceu.api.recipe.handler.PlanScratch;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.recipe.info.FluidRecipeInfo;
import com.gregtechceu.gtceu.api.recipe.info.ItemRecipeInfo;
import com.gregtechceu.gtceu.api.recipe.modifier.ParallelLogic;
import com.gregtechceu.gtceu.api.transfer.key.KeyInventory;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.integration.ae2.machine.feature.multiblock.IMEStockingPart;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.stacks.KeyVisitor;

import com.gto.datasynclib.annotations.SyncToClient;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import lombok.Generated;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

public final class AdvancedAssemblyLineMachine extends ElectricMultiblockMachine implements IAssemblyLine {

    private static final KeyVisitor PREPARE_ONLY = (key, amount) -> true;

    private final ReferenceArrayList<OrderedSlice<AEItemKey>> itemStackTransfers = new ReferenceArrayList<>();
    private final ReferenceArrayList<OrderedSlice<AEFluidKey>> fluidTankTransfers = new ReferenceArrayList<>();

    @SyncToClient
    private final RenderState renderState = new RenderState(this.getRecipeLogic());

    public AdvancedAssemblyLineMachine(MetaMachineBlockEntity holder) {
        super(holder);
    }

    @Generated
    public IAssemblyLine.RenderState getRenderState() {
        return this.renderState;
    }

    private boolean checkItemInputs(GTRecipe recipe) {
        return checkOrderedInputs(itemStackTransfers, recipe, recipe.itemInputs);
    }

    private boolean checkFluidInputs(GTRecipe recipe) {
        return checkOrderedInputs(fluidTankTransfers, recipe, recipe.fluidInputs);
    }

    private static <K extends AEKey> boolean checkOrderedInputs(ReferenceArrayList<OrderedSlice<K>> machineInputs, GTRecipe recipe, ContentList inputs) {
        int n = inputs.size();
        if (n == 0) return true;
        if (machineInputs.size() < n) return false;
        for (int i = 0; i < n; i++) {
            if (inputs.amount(i) > 0) {
                long total = machineInputs.get(i).inspect(inputs.ingredient(i));
                if (total < 0) return false;
                if (inputs.isConsumable(i) && total < inputs.effective(i, recipe.scale)) return false;
            }
        }
        return true;
    }

    @Nullable
    public static GTRecipe orderedParallel(IRecipeHandlerHolder holder, RecipeHandlerUnit unit, GTRecipe recipe) {
        if (holder instanceof AdvancedAssemblyLineMachine machine) {
            var config = ConfigHolder.INSTANCE.machines;
            var parallelHatch = machine.getParallelHatch();
            long parallel = parallelHatch == null ? 1 : parallelHatch.getCurrentParallel();
            if (config.orderedAssemblyLineItems) parallel = Math.min(parallel, orderedLimit(machine.itemStackTransfers, recipe, recipe.itemInputs));
            if (config.orderedAssemblyLineFluids) parallel = Math.min(parallel, orderedLimit(machine.fluidTankTransfers, recipe, recipe.fluidInputs));
            return ParallelLogic.accurateParallel(holder, unit, recipe, Math.max(1, parallel));
        }
        return GTORecipeModifiers.parallel(holder, unit, recipe);
    }

    private static <K extends AEKey> long orderedLimit(ReferenceArrayList<OrderedSlice<K>> machineInputs, GTRecipe recipe, ContentList inputs) {
        long limit = Long.MAX_VALUE;
        int n = Math.min(inputs.size(), machineInputs.size());
        for (int i = 0; i < n; i++) {
            if (!inputs.isConsumable(i)) continue;
            long each = inputs.effective(i, recipe.scale);
            if (each > 0) limit = Math.min(limit, machineInputs.get(i).totalAmount() / each);
        }
        return limit;
    }

    @Override
    public boolean matchRecipeInput(RecipeHandlerUnit unit, GTRecipe recipe) {
        var config = ConfigHolder.INSTANCE.machines;
        if (config.orderedAssemblyLineItems) {
            if (!checkItemInputs(recipe)) {
                setIdleReason(IdleReason.ORDERED_ITEM);
                return false;
            }
        } else {
            if (!unit.matchInputs(only(recipe, true))) {
                setIdleReason(ActionResult.failInsufficientIn(ItemRecipeInfo.INSTANCE.getName()));
                return false;
            }
        }
        if (config.orderedAssemblyLineFluids) {
            if (!checkFluidInputs(recipe)) {
                setIdleReason(IdleReason.ORDERED_FLUID);
                return false;
            }
        } else {
            if (unit.matchInputs(only(recipe, false))) return true;
            setIdleReason(ActionResult.failInsufficientIn(FluidRecipeInfo.INSTANCE.getName()));
            return false;
        }
        return true;
    }

    @Override
    public boolean handleRecipeInput(RecipeHandlerUnit unit, GTRecipe recipe) {
        boolean unitUsed = false;
        var config = ConfigHolder.INSTANCE.machines;
        RollbackLog rollback = null;
        if (config.orderedAssemblyLineItems) {
            rollback = new RollbackLog();
            if (!consumeOrderedInputs(itemStackTransfers, recipe, recipe.itemInputs, rollback)) {
                rollback.rollback();
                setIdleReason(IdleReason.ORDERED_ITEM);
                return false;
            }
        }
        if (config.orderedAssemblyLineFluids) {
            if (rollback == null) rollback = new RollbackLog();
            if (!consumeOrderedInputs(fluidTankTransfers, recipe, recipe.fluidInputs, rollback)) {
                rollback.rollback();
                setIdleReason(IdleReason.ORDERED_FLUID);
                return false;
            }
        }
        if (!config.orderedAssemblyLineItems) {
            if (!consumeFromUnit(unit, only(recipe, true))) {
                if (rollback != null) rollback.rollback();
                setIdleReason(ActionResult.failInsufficientIn(ItemRecipeInfo.INSTANCE.getName()));
                return false;
            }
            unitUsed = true;
        }
        if (!config.orderedAssemblyLineFluids) {
            if (!consumeFromUnit(unit, only(recipe, false))) {
                if (rollback != null) rollback.rollback();
                setIdleReason(ActionResult.failInsufficientIn(FluidRecipeInfo.INSTANCE.getName()));
                return false;
            }
            unitUsed = true;
        }
        if (unitUsed) unit.onCommitted(recipe);
        RunLimitRecipeExtension.commitIfLimited(this, recipe.definition);
        return true;
    }

    private static GTRecipe only(GTRecipe recipe, boolean items) {
        var r = recipe.copy();
        r.ocLevel = recipe.ocLevel;
        if (items) {
            r.fluidInputs = ContentList.EMPTY;
        } else {
            r.itemInputs = ContentList.EMPTY;
        }
        return r;
    }

    private static boolean consumeFromUnit(RecipeHandlerUnit unit, GTRecipe recipe) {
        if (recipe.itemInputs.isEmpty() && recipe.fluidInputs.isEmpty()) return true;
        var p = PlanScratch.acquire();
        try {
            unit.rollInputs(recipe, p);
            if (!unit.planInputs(recipe, p, recipe.scale, true)) return false;
            if (!unit.commitFallible(p)) return false;
            unit.commitArrays(p);
            return true;
        } finally {
            PlanScratch.release();
        }
    }

    private static <K extends AEKey> boolean consumeOrderedInputs(ReferenceArrayList<OrderedSlice<K>> machineInputs, GTRecipe recipe, ContentList inputs, RollbackLog rollback) {
        int n = inputs.size();
        if (n == 0) return true;
        if (machineInputs.size() < n) return false;
        var needs = new long[n];
        for (int i = 0; i < n; i++) {
            needs[i] = ContentRoll.rolled(recipe, inputs, i, ContentRoll.RNG);
            if (needs[i] > 0 && !machineInputs.get(i).simulateExtract(inputs.ingredient(i), needs[i])) return false;
        }
        for (int i = 0; i < n; i++) {
            if (needs[i] > 0 && !machineInputs.get(i).commitExtract(inputs.ingredient(i), needs[i], rollback)) return false;
        }
        return true;
    }

    @Override
    public Comparator<IMultiPart> getPartSorter() {
        return Comparator.comparing(p -> p.self().getPos(), RelativeDirection.RIGHT.getSorter(getFrontFacing(), getUpwardsFacing(), isFlipped()));
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        itemStackTransfers.clear();
        fluidTankTransfers.clear();
    }

    @Override
    public void onStructureFormed() {
        itemStackTransfers.clear();
        fluidTankTransfers.clear();
        super.onStructureFormed();
    }

    @Override
    public void onPartScan(@NotNull IMultiPart part) {
        super.onPartScan(part);
        switch (part) {
            case ItemBusPartMachine itemBusPart -> {
                var inv = itemBusPart.getInventory();
                if (inv.handlerIO == IO.IN || inv.handlerIO == IO.BOTH) {
                    itemStackTransfers.add(new InventorySlice<>(inv.storage));
                }
            }
            case HugeBusPartMachine hugeBusPartMachine -> itemStackTransfers.add(new InventorySlice<>(hugeBusPartMachine.getInventory().storage));
            case FluidHatchPartMachine fluidHatchPartMachine -> {
                if (fluidHatchPartMachine.tank.handlerIO == IO.IN || fluidHatchPartMachine.tank.handlerIO == IO.BOTH) {
                    fluidTankTransfers.add(new InventorySlice<>(fluidHatchPartMachine.tank.storage));
                }
            }
            case MEInputHatchPartMachineV2 meHatch -> {
                KeyCounter pending = meHatch instanceof MEStockingHatchPartMachineV2 stocking ? stocking.getPendingStockReturns() : null;
                for (var unit : meHatch.getRecipeHandlers()) {
                    for (var handler : unit.fluidHandlers) {
                        if (handler instanceof ExportOnlyAEFluidList list) {
                            fluidTankTransfers.add(new AEFluidSlice(meHatch, list, pending));
                            return;
                        }
                    }
                }
            }
            case MEInputBusPartMachineV2 meBus -> {
                KeyCounter pending = meBus instanceof MEStockingBusPartMachineV2 stocking ? stocking.getPendingStockReturns() : null;
                for (var unit : meBus.getRecipeHandlers()) {
                    for (var handler : unit.itemHandlers) {
                        if (handler instanceof ExportOnlyAEItemList list) {
                            itemStackTransfers.add(new AEItemSlice(meBus, list, pending));
                            return;
                        }
                    }
                }
            }
            default -> {}
        }
    }

    private interface OrderedSlice<K extends AEKey> {

        long inspect(KeyIngredient ingredient);

        long totalAmount();

        boolean simulateExtract(KeyIngredient ingredient, long need);

        boolean commitExtract(KeyIngredient ingredient, long need, RollbackLog rollback);
    }

    private static final class InventorySlice<K extends AEKey> implements OrderedSlice<K> {

        private final KeyInventory<K> storage;

        private InventorySlice(KeyInventory<K> storage) {
            this.storage = storage;
        }

        @Override
        public long inspect(KeyIngredient ingredient) {
            boolean found = false;
            int kind = 0;
            long total = 0;
            int size = storage.size();
            for (int slot = 0; slot < size; slot++) {
                long amount = storage.amountAt(slot);
                if (amount <= 0) continue;
                int uid = storage.uidAt(slot);
                if (!found) {
                    if (!KeyIngredient.accepts(ingredient, uid, storage.rawKeyAt(slot))) return -1;
                    kind = uid;
                    found = true;
                } else if (uid != kind) {
                    return -1;
                }
                total = total > Long.MAX_VALUE - amount ? Long.MAX_VALUE : total + amount;
            }
            return found ? total : -1;
        }

        @Override
        public long totalAmount() {
            long total = 0;
            int size = storage.size();
            for (int slot = 0; slot < size; slot++) {
                long amount = storage.amountAt(slot);
                if (amount > 0) total = total > Long.MAX_VALUE - amount ? Long.MAX_VALUE : total + amount;
            }
            return total;
        }

        @Override
        @SuppressWarnings("unchecked")
        public boolean simulateExtract(KeyIngredient ingredient, long need) {
            boolean matched = false;
            int matchedUid = 0;
            int size = storage.size();
            for (int j = 0; j < size; j++) {
                if (storage.amountAt(j) <= 0) continue;
                int uid = storage.uidAt(j);
                var key = (K) storage.rawKeyAt(j);
                if (!matched) {
                    if (!KeyIngredient.accepts(ingredient, uid, key)) continue;
                    matchedUid = uid;
                    matched = true;
                } else if (uid != matchedUid) {
                    continue;
                }
                need -= storage.extract(j, key, need, true);
                if (need <= 0) return true;
            }
            return false;
        }

        @Override
        @SuppressWarnings("unchecked")
        public boolean commitExtract(KeyIngredient ingredient, long need, RollbackLog rollback) {
            boolean matched = false;
            int matchedUid = 0;
            int size = storage.size();
            for (int j = 0; j < size; j++) {
                if (storage.amountAt(j) <= 0) continue;
                int uid = storage.uidAt(j);
                var key = (K) storage.rawKeyAt(j);
                if (!matched) {
                    if (!KeyIngredient.accepts(ingredient, uid, key)) continue;
                    matchedUid = uid;
                    matched = true;
                } else if (uid != matchedUid) {
                    continue;
                }
                long taken = storage.extract(j, key, need, false);
                if (taken > 0) {
                    int slot = j;
                    rollback.add(() -> storage.insert(slot, key, taken, false));
                    need -= taken;
                    if (need <= 0) return true;
                }
            }
            return false;
        }
    }

    private abstract static class AbstractAESlice<K extends AEKey, S extends ExportOnlyAESlot> implements OrderedSlice<K> {

        protected final StatusTrackedMEPartMachine part;
        protected final AEKeyType keyType;
        @Nullable
        protected final KeyCounter pendingReturns;

        protected AbstractAESlice(StatusTrackedMEPartMachine part, AEKeyType keyType, @Nullable KeyCounter pendingReturns) {
            this.part = part;
            this.keyType = keyType;
            this.pendingReturns = pendingReturns;
        }

        protected abstract boolean isActive();

        protected abstract void prepare();

        protected abstract S[] slots();

        protected abstract long extractSlot(S slot, long amount, boolean simulate);

        protected abstract void addToSlot(S slot, GenericStack stack);

        protected abstract void notifyChanged();

        private boolean ready() {
            if (!isActive()) return false;
            if (part instanceof IMEStockingPart) {
                return part.isWorkingEnabled() && part.isOnline() && part.getMainNode().getGrid() != null;
            }
            return true;
        }

        @Override
        public long inspect(KeyIngredient ingredient) {
            if (!ready()) return -1;
            prepare();
            boolean found = false;
            int kind = 0;
            long total = 0;
            for (var slot : slots()) {
                if (slot.getConfig() == null) continue;
                var stock = slot.getStock();
                if (stock == null || stock.amount() <= 0) continue;
                var key = stock.what();
                if (key.getType() != keyType) continue;
                int uid = key.getUid();
                if (!found) {
                    if (!KeyIngredient.accepts(ingredient, uid, key)) return -1;
                    kind = uid;
                    found = true;
                } else if (uid != kind) {
                    return -1;
                }
                long amount = stock.amount();
                total = total > Long.MAX_VALUE - amount ? Long.MAX_VALUE : total + amount;
            }
            return found ? total : -1;
        }

        @Override
        public long totalAmount() {
            if (!ready()) return 0;
            prepare();
            long total = 0;
            for (var slot : slots()) {
                if (slot.getConfig() == null) continue;
                var stock = slot.getStock();
                if (stock == null || stock.amount() <= 0 || stock.what().getType() != keyType) continue;
                long amount = stock.amount();
                total = total > Long.MAX_VALUE - amount ? Long.MAX_VALUE : total + amount;
            }
            return total;
        }

        @Override
        public boolean simulateExtract(KeyIngredient ingredient, long need) {
            if (!ready()) return false;
            prepare();
            boolean matched = false;
            int matchedUid = 0;
            for (var slot : slots()) {
                if (slot.getConfig() == null) continue;
                var stock = slot.getStock();
                if (stock == null || stock.amount() <= 0) continue;
                var key = stock.what();
                if (key.getType() != keyType) continue;
                int uid = key.getUid();
                if (!matched) {
                    if (!KeyIngredient.accepts(ingredient, uid, key)) continue;
                    matchedUid = uid;
                    matched = true;
                } else if (uid != matchedUid) {
                    continue;
                }
                need -= extractSlot(slot, need, true);
                if (need <= 0) return true;
            }
            return false;
        }

        @Override
        public boolean commitExtract(KeyIngredient ingredient, long need, RollbackLog rollback) {
            if (!ready()) return false;
            prepare();
            boolean matched = false;
            int matchedUid = 0;
            boolean changed = false;
            for (var slot : slots()) {
                if (slot.getConfig() == null) continue;
                var stock = slot.getStock();
                if (stock == null || stock.amount() <= 0) continue;
                var key = stock.what();
                if (key.getType() != keyType) continue;
                int uid = key.getUid();
                if (!matched) {
                    if (!KeyIngredient.accepts(ingredient, uid, key)) continue;
                    matchedUid = uid;
                    matched = true;
                } else if (uid != matchedUid) {
                    continue;
                }
                long taken = extractSlot(slot, need, false);
                if (taken > 0) {
                    changed = true;
                    rollback.add(() -> restoreSlot(slot, key, taken));
                    need -= taken;
                    if (need <= 0) {
                        notifyChanged();
                        return true;
                    }
                }
            }
            if (changed) notifyChanged();
            return false;
        }

        private void restoreSlot(S slot, AEKey key, long amount) {
            if (pendingReturns != null) {
                var grid = part.getMainNode().getGrid();
                var network = grid == null ? null : grid.getStorageService().getInventory();
                long inserted = MEStockingRecovery.restore(pendingReturns, network, part.getActionSource(), part.getThroughputCounter(), key, amount);
                if (inserted > 0) addToSlot(slot, new GenericStack(key, inserted));
                part.onChanged();
            } else {
                addToSlot(slot, new GenericStack(key, amount));
            }
            notifyChanged();
        }
    }

    private static final class AEFluidSlice extends AbstractAESlice<AEFluidKey, ExportOnlyAEFluidSlot> {

        private final ExportOnlyAEFluidList list;

        private AEFluidSlice(MEInputHatchPartMachineV2 part, ExportOnlyAEFluidList list, @Nullable KeyCounter pendingReturns) {
            super(part, AEKeyTypes.FLUIDS, pendingReturns);
            this.list = list;
        }

        @Override
        protected boolean isActive() {
            return list.isActive();
        }

        @Override
        protected void prepare() {
            list.forEachKey(AEKeyTypes.FLUIDS, PREPARE_ONLY);
        }

        @Override
        protected ExportOnlyAEFluidSlot[] slots() {
            return list.getInventory();
        }

        @Override
        protected long extractSlot(ExportOnlyAEFluidSlot slot, long amount, boolean simulate) {
            return slot.extract(amount, simulate, false);
        }

        @Override
        protected void addToSlot(ExportOnlyAEFluidSlot slot, GenericStack stack) {
            slot.addStack(stack);
        }

        @Override
        protected void notifyChanged() {
            list.onContentsChanged();
        }
    }

    private static final class AEItemSlice extends AbstractAESlice<AEItemKey, ExportOnlyAEItemSlot> {

        private final ExportOnlyAEItemList list;

        private AEItemSlice(MEInputBusPartMachineV2 part, ExportOnlyAEItemList list, @Nullable KeyCounter pendingReturns) {
            super(part, AEKeyTypes.ITEMS, pendingReturns);
            this.list = list;
        }

        @Override
        protected boolean isActive() {
            return list.isActive();
        }

        @Override
        protected void prepare() {
            list.forEachKey(AEKeyTypes.ITEMS, PREPARE_ONLY);
        }

        @Override
        protected ExportOnlyAEItemSlot[] slots() {
            return list.getInventory();
        }

        @Override
        protected long extractSlot(ExportOnlyAEItemSlot slot, long amount, boolean simulate) {
            return slot.extract(amount, simulate, false);
        }

        @Override
        protected void addToSlot(ExportOnlyAEItemSlot slot, GenericStack stack) {
            slot.addStack(stack);
        }

        @Override
        protected void notifyChanged() {
            list.onContentsChanged();
        }
    }

    private static final class RollbackLog {

        private final ObjectArrayList<Runnable> actions = new ObjectArrayList<>();

        private void add(Runnable action) {
            actions.add(action);
        }

        private void rollback() {
            for (int i = actions.size() - 1; i >= 0; i--) {
                actions.get(i).run();
            }
            actions.clear();
        }
    }
}

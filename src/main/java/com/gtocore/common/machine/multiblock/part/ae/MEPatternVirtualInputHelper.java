package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.common.machine.noenergy.VirtualIngredientProviderMachine;

import com.gtolib.api.ae2.MyPatternDetailsHelper;
import com.gtolib.api.recipe.RecipeBuilder;
import com.gtolib.utils.RLUtils;

import com.gregtechceu.gtceu.api.machine.trait.NotifiableInventory;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.content.Circuits;
import com.gregtechceu.gtceu.api.transfer.key.KeyInventory;
import com.gregtechceu.gtceu.api.transfer.key.Keys;

import net.minecraft.nbt.StringTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.crafting.pattern.AEProcessingPattern;

import com.hepdd.gtmthings.common.item.VirtualFluidProviderBehavior;
import com.hepdd.gtmthings.common.item.VirtualItemProviderBehavior;
import com.hepdd.gtmthings.common.item.VirtualProviderData;
import com.hepdd.gtmthings.data.CustomItems;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class MEPatternVirtualInputHelper {

    private static final int VIRTUAL_ITEM_MAX_AMOUNT = 64;
    private static final Item VIRTUAL_ITEM_PROVIDER = CustomItems.VIRTUAL_ITEM_PROVIDER.asItem();
    private static final Item VIRTUAL_FLUID_PROVIDER = CustomItems.VIRTUAL_FLUID_PROVIDER.asItem();

    private MEPatternVirtualInputHelper() {}

    static void readRecipeTag(ItemStack stack, Consumer<GTRecipeDefinition> recipeSetter) {
        if (stack.getOrCreateTag().tags.get("recipe") instanceof StringTag stringTag) {
            recipeSetter.accept(RecipeBuilder.get(RLUtils.parse(stringTag.getAsString())));
        }
    }

    static @NotNull IPatternDetails convertPattern(
                                                   @NotNull IPatternDetails pattern,
                                                   Supplier<IGrid> gridGetter,
                                                   Supplier<IActionSource> actionSourceGetter,
                                                   NotifiableInventory<AEItemKey> circuitInventory,
                                                   KeyInventory<AEItemKey> itemStorage,
                                                   KeyInventory<AEFluidKey> fluidStorage,
                                                   @Nullable KeyInventory<AEItemKey> machineShareItems,
                                                   @Nullable KeyInventory<AEFluidKey> machineShareFluids,
                                                   @Nullable MEVirtualInputState virtualInputState,
                                                   @NotNull MEVirtualInputAvailability availability,
                                                   boolean clearAvailability,
                                                   boolean slotWasLocked,
                                                   BooleanSupplier lockOnce) {
        if (virtualInputState != null) virtualInputState.clearVirtualInputs();
        if (clearAvailability) availability.clear();
        if (!(pattern instanceof AEProcessingPattern processingPattern)) {
            return pattern;
        }

        var sparseInput = processingPattern.getSparseInputs();
        var input = new ArrayList<GenericStack>(sparseInput.length);
        int targetItemSlot = 0;
        int targetFluidSlot = 0;
        var locked = false;
        var converted = false;
        var itemFilter = itemStorage.getFilter();
        Set<Object> virtuals = new ReferenceOpenHashSet<>();
        for (var stack : sparseInput) {
            if (stack == null) continue;
            if (!(stack.what() instanceof AEItemKey what) || !isVirtualProvider(what)) {
                input.add(stack);
                continue;
            }
            converted = true;
            var readOnly = what.getReadOnlyStack();
            AEItemKey providerKey = VirtualProviderData.isRequired(readOnly) ? clearRequiredKey(what) : what;

            if (what.getItem() == VIRTUAL_ITEM_PROVIDER) {
                ItemStack virtualItem = VirtualItemProviderBehavior.getVirtualItem(readOnly);
                if (virtualItem.isEmpty()) continue;
                if (virtualItem.getItem() == Circuits.item()) {
                    if (!virtuals.add(Circuits.item())) continue;
                    if (!locked) locked = lockOnce.getAsBoolean();
                    var circuit = AEItemKey.of(virtualItem);
                    if (virtualInputState == null) {
                        circuitInventory.storage.set(0, circuit, 1);
                    } else {
                        virtualInputState.setVirtualCircuit(circuit);
                    }
                    continue;
                }
                var virtualKey = AEItemKey.of(virtualItem);
                if (virtualKey == null || !virtuals.add(virtualKey)) continue;
                long virtualAmount = Math.clamp(stack.amount(), 1L, VIRTUAL_ITEM_MAX_AMOUNT);
                if (hasLocalItem(machineShareItems, itemStorage, slotWasLocked, virtualKey, virtualAmount)) {
                    availability.add(providerKey, virtualAmount, false, -1, false);
                    continue;
                }
                if (!locked) locked = lockOnce.getAsBoolean();
                boolean missing = !isProviderAvailable(providerKey, virtualAmount, gridGetter, actionSourceGetter);
                if (missing) input.add(new GenericStack(requiredKey(providerKey), virtualAmount));
                if (!missing && !clearAvailability && itemStorage.count(virtualKey) >= virtualAmount) {
                    availability.add(providerKey, virtualAmount, false, -1, false);
                    continue;
                }
                int itemSlots = itemStorage.size();
                while (targetItemSlot < itemSlots) {
                    var previous = itemStorage.keyAt(targetItemSlot);
                    if (previous == null || (clearAvailability && !missing && refund(previous, itemStorage.amountAt(targetItemSlot), gridGetter, actionSourceGetter))) break;
                    targetItemSlot++;
                }
                if (targetItemSlot >= itemSlots) {
                    availability.add(providerKey, virtualAmount, false, -1, missing);
                    continue;
                }
                availability.add(providerKey, virtualAmount, false, targetItemSlot, missing);
                if (virtualInputState != null) {
                    virtualInputState.setVirtualItem(targetItemSlot, missing ? null : virtualKey, missing ? 0 : virtualAmount);
                } else if (!missing && (itemFilter == null || itemFilter.matches(virtualKey))) {
                    itemStorage.set(targetItemSlot, virtualKey, virtualAmount);
                }
                targetItemSlot++;
            } else {
                FluidStack virtualFluid = VirtualFluidProviderBehavior.getVirtualFluid(readOnly);
                if (virtualFluid.isEmpty()) continue;
                var fluidKey = Keys.fluid(virtualFluid);
                if (fluidKey == null || !virtuals.add(fluidKey)) continue;
                long fluidAmount = Math.clamp(stack.amount(), 1L, Integer.MAX_VALUE);
                if (hasLocalFluid(machineShareFluids, fluidStorage, slotWasLocked, fluidKey, fluidAmount)) {
                    availability.add(providerKey, fluidAmount, true, -1, false);
                    continue;
                }
                if (!locked) locked = lockOnce.getAsBoolean();
                boolean missing = !isProviderAvailable(providerKey, fluidAmount, gridGetter, actionSourceGetter);
                if (missing) input.add(new GenericStack(requiredKey(providerKey), fluidAmount));
                if (!missing && !clearAvailability && fluidStorage.count(fluidKey) >= fluidAmount) {
                    availability.add(providerKey, fluidAmount, true, -1, false);
                    continue;
                }
                int fluidSlots = fluidStorage.size();
                while (targetFluidSlot < fluidSlots) {
                    var previous = fluidStorage.keyAt(targetFluidSlot);
                    if (previous == null || (clearAvailability && !missing && refund(previous, fluidStorage.amountAt(targetFluidSlot), gridGetter, actionSourceGetter))) break;
                    targetFluidSlot++;
                }
                if (targetFluidSlot >= fluidSlots) {
                    availability.add(providerKey, fluidAmount, true, -1, missing);
                    continue;
                }
                availability.add(providerKey, fluidAmount, true, targetFluidSlot, missing);
                if (virtualInputState != null) {
                    virtualInputState.setVirtualFluid(targetFluidSlot, missing ? null : fluidKey, missing ? 0 : fluidAmount);
                } else if (!missing) {
                    fluidStorage.set(targetFluidSlot, fluidKey, fluidAmount);
                }
                targetFluidSlot++;
            }
        }
        if (!converted || input.isEmpty()) {
            return pattern;
        }
        var stack = PatternDetailsHelper.encodeProcessingPattern(input.toArray(new GenericStack[0]), processingPattern.getSparseOutputs());
        return MyPatternDetailsHelper.decode(AEItemKey.of(stack));
    }

    private static boolean hasLocalItem(@Nullable KeyInventory<AEItemKey> machineShareItems,
                                        KeyInventory<AEItemKey> slotItems, boolean slotWasLocked,
                                        AEItemKey key, long amount) {
        long local = machineShareItems != null ? machineShareItems.count(key) : 0;
        if (local >= amount) return true;
        if (!slotWasLocked) local += slotItems.count(key);
        return local >= amount;
    }

    private static boolean hasLocalFluid(@Nullable KeyInventory<AEFluidKey> machineShareFluids,
                                         KeyInventory<AEFluidKey> slotFluids, boolean slotWasLocked,
                                         AEFluidKey key, long amount) {
        long local = machineShareFluids != null ? machineShareFluids.count(key) : 0;
        if (local >= amount) return true;
        if (!slotWasLocked) local += slotFluids.count(key);
        return local >= amount;
    }

    static boolean isVirtualProvider(AEItemKey key) {
        var item = key.getItem();
        return (item == VIRTUAL_ITEM_PROVIDER || item == VIRTUAL_FLUID_PROVIDER) && VirtualProviderData.hasData(key.getReadOnlyStack());
    }

    private static AEItemKey requiredKey(AEItemKey provider) {
        return AEItemKey.of(VirtualProviderData.setRequired(provider.toStack()));
    }

    private static AEItemKey clearRequiredKey(AEItemKey provider) {
        return AEItemKey.of(VirtualProviderData.clearRequired(provider.toStack()));
    }

    private static boolean isProviderAvailable(AEItemKey key, long requiredAmount,
                                               Supplier<IGrid> gridGetter,
                                               Supplier<IActionSource> actionSourceGetter) {
        IGrid grid = gridGetter.get();
        if (grid == null) return false;
        IActionSource source = actionSourceGetter.get();
        if (source == null) return false;
        long available = grid.getStorageService().getInventory().extract(key, Long.MAX_VALUE, Actionable.SIMULATE, source);
        return VirtualIngredientProviderMachine.realSupply(key, available) >= requiredAmount;
    }

    private static boolean refund(AEKey key, long amount, Supplier<IGrid> gridGetter,
                                  Supplier<IActionSource> actionSourceGetter) {
        IGrid grid = gridGetter.get();
        if (grid == null) return false;
        IActionSource source = actionSourceGetter.get();
        if (source == null) return false;
        var inventory = grid.getStorageService().getInventory();
        if (inventory.insert(key, amount, Actionable.SIMULATE, source) != amount) return false;
        return inventory.insert(key, amount, Actionable.MODULATE, source) == amount;
    }
}

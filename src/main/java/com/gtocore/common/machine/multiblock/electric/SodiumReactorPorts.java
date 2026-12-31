package com.gtocore.common.machine.multiblock.electric;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMaterials;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableInventory;
import com.gregtechceu.gtceu.api.recipe.content.Circuits;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.ItemBusPartMachine;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluids;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

final class SodiumReactorPorts {

    static final int STEAM_PER_WATER = 40;

    private static final class Keys {

        private static final AEItemKey EXCITER = AEItemKey.of(GTOItems.URANIUM_235_EXCITER_FUEL_ROD.get());
        private static final AEItemKey URANIUM = AEItemKey.of(GTOItems.URANIUM_238_BREEDING_ROD.get());
        private static final AEItemKey THORIUM = AEItemKey.of(GTOItems.THORIUM_BREEDING_ROD.get());
        private static final AEFluidKey WATER = AEFluidKey.of(Fluids.WATER);
        private static final AEFluidKey DISTILLED = AEFluidKey.of(GTMaterials.DistilledWater.getFluid());
        private static final AEFluidKey STEAM = AEFluidKey.of(GTOMaterials.HighPressureSteam.getFluid());
        private static final AEFluidKey ALLOY = AEFluidKey.of(GTMaterials.SodiumPotassium.getFluid());
        private static final AEFluidKey HOT_ALLOY = AEFluidKey.of(GTOMaterials.HotSodiumPotassium.getFluid());
    }

    private final ObjectArrayList<ItemBusPartMachine> itemInputs = new ObjectArrayList<>(2);
    private final ObjectArrayList<NotifiableInventory<AEItemKey>> itemOutputs = new ObjectArrayList<>(2);
    private final ObjectArrayList<NotifiableInventory<AEFluidKey>> fluidInputs = new ObjectArrayList<>(3);
    private final ObjectArrayList<NotifiableInventory<AEFluidKey>> fluidOutputs = new ObjectArrayList<>(3);
    private final ObjectArrayList<NotifiableEnergyContainer> dynamos = new ObjectArrayList<>(9);
    private boolean coolingBlocked;

    void scan(IMultiPart part) {
        if (part instanceof ItemBusPartMachine bus) {
            if (bus.getIo() == IO.IN) itemInputs.add(bus);
            else if (bus.getIo() == IO.OUT) itemOutputs.add(bus.getInventory());
        } else if (part instanceof FluidHatchPartMachine hatch) {
            if (hatch.getIo() == IO.IN) fluidInputs.add(hatch.tank);
            else if (hatch.getIo() == IO.OUT) fluidOutputs.add(hatch.tank);
        } else if (part instanceof EnergyHatchPartMachine hatch && hatch.getIo() == IO.OUT) {
            dynamos.add(hatch.energyContainer);
        }
    }

    void clear() {
        itemInputs.clear();
        itemOutputs.clear();
        fluidInputs.clear();
        fluidOutputs.clear();
        dynamos.clear();
        resetCooling();
    }

    // 只认物品输入总线上的虚拟或实体电路。多处设置时，编号必须相同。
    int circuitNumber() {
        int number = 0;
        for (int i = 0; i < itemInputs.size(); i++) {
            var bus = itemInputs.get(i);
            int virtual = Circuits.get(bus.getCircuitInventory().storage, 0);
            if (virtual >= 0) {
                if (virtual < 1 || virtual > 16 || number != 0 && number != virtual) return 0;
                number = virtual;
            }
            var inventory = bus.getInventory().storage;
            for (int slot = 0; slot < inventory.size(); slot++) {
                int physical = Circuits.configOf(inventory.keyAt(slot));
                if (physical < 0) continue;
                if (physical < 1 || physical > 16 || number != 0 && number != physical) return 0;
                number = physical;
            }
        }
        return number;
    }

    // 结构只允许普通物品总线。在同一服务端刻先模拟完整批次，再从相同的本地库存扣料。
    int load(int rods) {
        int exciters = SodiumReactorLogic.exciters(rods);
        if (takeRods(Keys.EXCITER, exciters, true) < exciters) return 0;
        AEItemKey fuel = Keys.URANIUM;
        if (takeRods(fuel, rods, true) < rods) {
            fuel = Keys.THORIUM;
            if (takeRods(fuel, rods, true) < rods) return 0;
        }
        takeRods(Keys.EXCITER, exciters, false);
        takeRods(fuel, rods, false);
        return fuel == Keys.URANIUM ? 1 : 2;
    }

    private int takeRods(AEItemKey key, int count, boolean simulate) {
        int left = count;
        for (int i = 0; i < itemInputs.size() && left > 0; i++) {
            left -= (int) itemInputs.get(i).getInventory().storage.extract(key, left, simulate);
        }
        return count - left;
    }

    int emit(Item item, int count) {
        var key = AEItemKey.of(item);
        int left = count;
        for (int i = 0; i < itemOutputs.size() && left > 0; i++) {
            left -= (int) itemOutputs.get(i).storage.insert(key, left, false);
        }
        return count - left;
    }

    private int drain(AEFluidKey key, int amount) {
        int left = amount;
        for (int i = 0; i < fluidInputs.size() && left > 0; i++) {
            var tank = fluidInputs.get(i);
            if (tank.isLocked() && tank.getLockedKey() != key) continue;
            left -= (int) tank.storage.extract(key, left, false);
        }
        return amount - left;
    }

    // 先填同种流体及锁定的单槽仓，再占用空仓。溢出销毁不计为可用容量。
    private long output(AEFluidKey key, long amount, boolean simulate) {
        long left = amount;
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < fluidOutputs.size() && left > 0; i++) {
                var tank = fluidOutputs.get(i);
                if (tank.isLocked() && tank.getLockedKey() != key) continue;
                boolean reserved = tank.isLocked() || tank.storage.keyAt(0) == key || tank.storage.lockedAt(0) == key;
                if (reserved != (pass == 0)) continue;
                left -= tank.storage.insert(key, left, simulate);
            }
        }
        return amount - left;
    }

    void resetCooling() {
        coolingBlocked = false;
    }

    boolean coolingBlocked() {
        return coolingBlocked;
    }

    int coolWater(int requested) {
        int room = (int) (output(Keys.STEAM, (long) requested * STEAM_PER_WATER, true) / STEAM_PER_WATER);
        coolingBlocked |= room < requested;
        int used = drain(Keys.WATER, room);
        used += drain(Keys.DISTILLED, room - used);
        return (int) (output(Keys.STEAM, (long) used * STEAM_PER_WATER, false) / STEAM_PER_WATER);
    }

    int coolAlloy(int requested) {
        int room = (int) output(Keys.HOT_ALLOY, requested, true);
        coolingBlocked |= room < requested;
        return (int) output(Keys.HOT_ALLOY, drain(Keys.ALLOY, room), false);
    }

    long generate(long requested) {
        long left = requested;
        for (int i = 0; i < dynamos.size() && left > 0; i++) {
            var dynamo = dynamos.get(i);
            long limit = Math.min(dynamo.getEnergyCanBeInserted(), dynamo.getOutputVoltage() * dynamo.getOutputAmperage());
            left -= dynamo.addEnergy(Math.min(left, limit));
        }
        return requested - left;
    }
}

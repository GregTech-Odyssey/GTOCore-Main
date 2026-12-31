package com.gtocore.common.machine.multiblock.electric;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableInventory;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.EnergyHatchPartMachine;
import com.gregtechceu.gtceu.common.machine.multiblock.part.FluidHatchPartMachine;

import net.minecraft.world.level.material.Fluids;

import appeng.api.stacks.AEFluidKey;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

final class AqueousReactorPorts {

    private static final int STEAM_PER_WATER = 160;
    private static final int STEAM_SAMPLE_TICKS = 10;

    // 首次实际冷却时材料和流体已完成注册。
    private static final class Coolant {

        private static final AEFluidKey WATER = AEFluidKey.of(Fluids.WATER);
        private static final AEFluidKey DISTILLED = AEFluidKey.of(GTMaterials.DistilledWater.getFluid());
        private static final AEFluidKey STEAM = AEFluidKey.of(GTMaterials.Steam.getFluid());
    }

    private final ObjectArrayList<NotifiableInventory<AEFluidKey>> inputs = new ObjectArrayList<>(2);
    private final ObjectArrayList<NotifiableInventory<AEFluidKey>> outputs = new ObjectArrayList<>(2);
    private final ObjectArrayList<NotifiableEnergyContainer> dynamos = new ObjectArrayList<>(6);
    private NotifiableInventory<AEFluidKey> spentTank;
    private int sampleTicks;
    private int sampleSteamMb;
    private boolean sampleBlocked;
    private double steamBucketsPerSecond;
    private boolean steamBlocked;
    private boolean missingWater;

    void scan(IMultiPart part) {
        if (part instanceof FluidHatchPartMachine hatch) {
            if (hatch.getIo() == IO.IN) inputs.add(hatch.tank);
            else if (hatch.getIo() == IO.OUT) outputs.add(hatch.tank);
        } else if (part instanceof EnergyHatchPartMachine hatch && hatch.getIo() == IO.OUT) {
            dynamos.add(hatch.energyContainer);
        }
    }

    void clear() {
        inputs.clear();
        outputs.clear();
        dynamos.clear();
        spentTank = null;
        sampleTicks = sampleSteamMb = 0;
        steamBucketsPerSecond = 0;
        sampleBlocked = steamBlocked = false;
        missingWater = false;
    }

    boolean takeBatch(AEFluidKey fuel) {
        return extract(fuel, 1000, true) == 1000 && extract(fuel, 1000, false) == 1000;
    }

    boolean hasCoolant() {
        return extract(Coolant.WATER, 1, true) > 0 || extract(Coolant.DISTILLED, 1, true) > 0;
    }

    // 仅有单槽流体仓。优先复用已有乏液或锁定的仓，哪怕本刻尚未烧完 1 mB 也为其留位。
    boolean reserveSpent(AEFluidKey spent) {
        spentTank = null;
        for (int i = 0; i < outputs.size(); i++) {
            var tank = outputs.get(i);
            if (tank.isLocked() && tank.getLockedKey() != spent) continue;
            if (tank.storage.insert(spent, 1, true) != 1) continue;
            if (tank.isLocked() || tank.storage.keyAt(0) == spent || tank.storage.lockedAt(0) == spent) {
                spentTank = tank;
                return true;
            }
            if (spentTank == null) spentTank = tank;
        }
        return spentTank != null;
    }

    void emitSpent(AEFluidKey spent) {
        spentTank.storage.insert(spent, 1, false);
    }

    private int extract(AEFluidKey key, int amount, boolean simulate) {
        int left = amount;
        for (int i = 0; i < inputs.size() && left > 0; i++) {
            var tank = inputs.get(i);
            if (tank.isLocked() && tank.getLockedKey() != key) continue;
            left -= (int) tank.storage.extract(key, left, simulate);
        }
        return amount - left;
    }

    // 使用内部库存的实际可接收量，不计流体输出仓的溢出销毁选项。
    private int insertSteam(int amount, boolean simulate) {
        int left = amount;
        for (int i = 0; i < outputs.size() && left > 0; i++) {
            var tank = outputs.get(i);
            if (tank == spentTank || tank.isLocked() && tank.getLockedKey() != Coolant.STEAM) continue;
            left -= (int) tank.storage.insert(Coolant.STEAM, left, simulate);
        }
        return amount - left;
    }

    int cool(int water) {
        int steamRoom = water > 0 ? insertSteam(water * STEAM_PER_WATER, true) / STEAM_PER_WATER : 0;
        int used = 0;
        if (steamRoom > 0) {
            int ordinary = extract(Coolant.WATER, steamRoom, false);
            used = ordinary + extract(Coolant.DISTILLED, steamRoom - ordinary, false);
            sampleSteamMb += insertSteam(used * STEAM_PER_WATER, false);
        }
        missingWater = used < steamRoom;

        // 仅按半秒发布一次实际排汽量和受阻状态。无输出的刻也计入统计。
        sampleBlocked |= steamRoom < water;
        if (++sampleTicks == STEAM_SAMPLE_TICKS) {
            steamBucketsPerSecond = sampleSteamMb * 20.0 / (STEAM_SAMPLE_TICKS * 1000);
            steamBlocked = sampleBlocked;
            sampleTicks = sampleSteamMb = 0;
            sampleBlocked = false;
        }
        return used;
    }

    double steamBucketsPerSecond() {
        return steamBucketsPerSecond;
    }

    boolean steamBlocked() {
        return steamBlocked;
    }

    boolean missingWater() {
        return missingWater;
    }

    private static long available(NotifiableEnergyContainer dynamo) {
        return Math.min(dynamo.getEnergyCanBeInserted(), dynamo.getOutputVoltage() * dynamo.getOutputAmperage());
    }

    long generate(long eu) {
        long left = eu;
        for (int i = 0; i < dynamos.size() && left > 0; i++) {
            var dynamo = dynamos.get(i);
            left -= dynamo.addEnergy(Math.min(left, available(dynamo)));
        }
        return eu - left;
    }
}

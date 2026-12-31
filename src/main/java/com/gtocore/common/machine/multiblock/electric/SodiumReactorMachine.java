package com.gtocore.common.machine.multiblock.electric;

import com.gtocore.api.gui.HeatThermometer;
import com.gtocore.common.data.GTOItems;

import com.gtolib.api.scope.MachineScopeTrait;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.config.ConfigHolder;

import net.minecraft.world.level.Level;

import com.gto.datasynclib.annotations.SaveToDisk;

import com.suried.gtoutils.schedule.Cadence;

import java.util.Arrays;

/** 一批燃料共用堆温和增殖进度。电路和燃料种类只在装入新批次时读取。 */
public final class SodiumReactorMachine extends FissionReactorControllerMachine implements HeatThermometer.ReactorDisplay {

    private static final double WATER_PER_DEGREE = 48;
    private static final double ALLOY_PER_DEGREE = 0.3;
    private final SodiumReactorPorts ports = new SodiumReactorPorts();

    @SaveToDisk(defaultValue = "0")
    private int rods;
    @SaveToDisk(defaultValue = "0")
    private int fuelKind;
    @SaveToDisk(defaultValue = "0")
    private double breeding;
    @SaveToDisk(defaultValue = "20")
    private double temperature = SodiumReactorLogic.AMBIENT;
    @SaveToDisk(defaultValue = "0")
    private double energyRemainder;
    // 只有流体已扣除、产物已排出时才拥有冷量。以 mB 记录余量，跨刻及换棒时不丢失。
    @SaveToDisk(defaultValue = "0")
    private double alloyCredit;
    @SaveToDisk(defaultValue = "0")
    private double waterCredit;
    // 旧存档的废料和增殖芯余量分别与待排激发棒、受激棒一一对应。
    @SaveToDisk(key = "pendingScrap", defaultValue = "0")
    private int pendingExciters;
    @SaveToDisk(key = "pendingCores", defaultValue = "0")
    private int pendingBreeders;

    private double heating;
    private double ambientLoss;
    private double cooling;
    private double speed;
    private double breedingRate;
    private long generated;
    private boolean powerBlocked;
    private boolean missingCoolant;
    private boolean coolingBlocked;
    private final int[] waterHistory = new int[20];
    private final int[] alloyHistory = new int[20];
    private int historyIndex;
    private int waterTotal;
    private int alloyTotal;

    public SodiumReactorMachine(MetaMachineBlockEntity holder) {
        super(holder);
        new MachineScopeTrait<>(this, (scope, self) -> scope.when(self::formed,
                formed -> formed.repeat(Cadence.EVERY_TICK, this::reactorTick)));
    }

    @Override
    public void onStructureFormed() {
        ports.clear();
        super.onStructureFormed();
    }

    @Override
    public void onPartScan(IMultiPart part) {
        ports.scan(part);
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        ports.clear();
        clearReadings();
        waterTotal = alloyTotal = historyIndex = 0;
        Arrays.fill(waterHistory, 0);
        Arrays.fill(alloyHistory, 0);
    }

    private void clearReadings() {
        heating = ambientLoss = cooling = speed = breedingRate = 0;
        generated = 0;
        powerBlocked = missingCoolant = coolingBlocked = false;
    }

    private boolean ensureFuel() {
        if (rods != 0) return true;
        int count = ports.circuitNumber();
        if (count == 0) return false;
        int kind = ports.load(count);
        if (kind == 0) return false;
        rods = count;
        fuelKind = kind;
        breeding = SodiumReactorLogic.initial(rods);
        return true;
    }

    private void reactorTick() {
        if (!isFormed() || isRemoved()) return;
        clearReadings();
        if (rods != 0 && breeding == 100) discharge();
        if (!isWorkingEnabled() || spentBlocked() || !ensureFuel()) {
            if (waterTotal != 0 || alloyTotal != 0) sampleCoolant(0, 0);
            if (temperature > SodiumReactorLogic.AMBIENT) {
                ambientLoss = Math.min(2, (temperature - SodiumReactorLogic.AMBIENT) * 20);
                temperature -= ambientLoss / 20;
                onChanged();
            }
            return;
        }

        heating = SodiumReactorLogic.heating(rods, breeding);
        exchangeHeat();
        double next = SodiumReactorLogic.advance(rods, fuelKind, breeding, speed);
        double fraction = next == 100 ? Math.min(1, remainingSeconds() * 20) : 1;
        breedingRate = (next - breeding) * 20;
        breeding = next;
        double eu = SodiumReactorLogic.power(rods, temperature) * fraction + energyRemainder;
        long requested = (long) eu;
        energyRemainder = eu - requested;
        generated = ports.generate(requested);
        powerBlocked = generated < requested;
        temperature += (heating - cooling) * fraction / 20;
        onChanged();
        if (SodiumReactorLogic.explodes(temperature)) {
            detonate();
            return;
        }
        if (breeding == 100) {
            pendingExciters = exciterCount();
            pendingBreeders = rods;
            discharge();
        }
    }

    // 先使用上次已完成换热的余量。两条冷却路线共享每秒 20 K 的上限，钠钾优先，水补足差额。
    private void exchangeHeat() {
        double demand = SodiumReactorLogic.coolingDemand(temperature, heating);
        double scale = exciterCount() / 20.0;
        double alloyUnit = scale * ALLOY_PER_DEGREE;
        double waterUnit = scale * WATER_PER_DEGREE;
        ports.resetCooling();
        int alloy = 0;
        int water = 0;
        if (alloyCredit < demand * alloyUnit) {
            alloy = ports.coolAlloy((int) Math.ceil(demand * alloyUnit - alloyCredit));
            alloyCredit += alloy;
        }
        double alloyCooling = Math.min(demand, alloyCredit / alloyUnit);
        alloyCredit = Math.max(0, alloyCredit - alloyCooling * alloyUnit);
        double left = demand - alloyCooling;
        if (waterCredit < left * waterUnit) {
            water = ports.coolWater((int) Math.ceil(left * waterUnit - waterCredit));
            waterCredit += water;
        }
        double waterCooling = Math.min(left, waterCredit / waterUnit);
        waterCredit = Math.max(0, waterCredit - waterCooling * waterUnit);
        cooling = alloyCooling + waterCooling;
        speed = SodiumReactorLogic.speed(temperature, heating, waterCooling, alloyCooling);
        boolean insufficient = cooling + 1.0e-8 < demand;
        coolingBlocked = insufficient && ports.coolingBlocked();
        missingCoolant = insufficient && !coolingBlocked;
        sampleCoolant(water, alloy);
    }

    private void sampleCoolant(int water, int alloy) {
        waterTotal += water - waterHistory[historyIndex];
        alloyTotal += alloy - alloyHistory[historyIndex];
        waterHistory[historyIndex] = water;
        alloyHistory[historyIndex] = alloy;
        if (++historyIndex == waterHistory.length) historyIndex = 0;
    }

    private void discharge() {
        int before = pendingExciters + pendingBreeders;
        if (pendingExciters > 0) pendingExciters -= ports.emit(GTOItems.BURNT_URANIUM_FUEL_ROD.get(), pendingExciters);
        if (pendingBreeders > 0) {
            var spent = fuelKind == 1 ? GTOItems.BURNT_URANIUM_FUEL_ROD : GTOItems.BURNT_THORIUM_FUEL_ROD;
            pendingBreeders -= ports.emit(spent.get(), pendingBreeders);
        }
        if (spentBlocked() && before == pendingExciters + pendingBreeders) return;
        if (!spentBlocked()) rods = fuelKind = 0;
        onChanged();
    }

    private void detonate() {
        var level = getLevel();
        var pos = getPos();
        level.removeBlock(pos, false);
        level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 48,
                ConfigHolder.INSTANCE.machines.doesExplosionDamagesTerrain ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
    }

    @Override
    public boolean useKelvin() {
        return true;
    }

    @Override
    public double temperatureC() {
        return temperature;
    }

    @Override
    public int temperatureLimitC() {
        return SodiumReactorLogic.LIMIT;
    }

    @Override
    public int normalTemperatureC() {
        return SodiumReactorLogic.OPERATING;
    }

    @Override
    public double heatingRateC() {
        return heating;
    }

    @Override
    public double ambientLossC() {
        return ambientLoss;
    }

    @Override
    public double coolingRateC() {
        return cooling;
    }

    int fuelType() {
        return fuelKind;
    }

    int rodCount() {
        return rods;
    }

    int exciterCount() {
        return SodiumReactorLogic.exciters(rods);
    }

    double breedingPercent() {
        return breeding;
    }

    double neutronSpeed() {
        return speed;
    }

    double breedingRate() {
        return breedingRate;
    }

    double remainingSeconds() {
        return SodiumReactorLogic.remainingSeconds(rods, fuelKind, breeding, speed);
    }

    double generatedEUt() {
        return generated;
    }

    double waterMbPerSecond() {
        return waterTotal;
    }

    double alloyMbPerSecond() {
        return alloyTotal;
    }

    boolean reacting() {
        return breedingRate > 0 && isWorkingEnabled();
    }

    boolean spentBlocked() {
        return pendingExciters != 0 || pendingBreeders != 0;
    }

    boolean powerBlocked() {
        return powerBlocked;
    }

    boolean coolingBlocked() {
        return coolingBlocked;
    }

    boolean missingCoolant() {
        return missingCoolant;
    }
}

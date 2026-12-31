package com.gtocore.common.machine.multiblock.electric;

import com.gtocore.api.gui.HeatThermometer;
import com.gtocore.common.data.GTOMaterials;

import com.gtolib.api.scope.MachineScopeTrait;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;

import appeng.api.stacks.AEFluidKey;

import com.gto.datasynclib.annotations.SaveToDisk;

import com.suried.gtoutils.schedule.Cadence;

import java.util.Arrays;

/** 均相堆独立结算热量、堆压和实际送出的电量。配方页仅展示额定工况。 */
public final class AqueousReactorMachine extends FissionReactorControllerMachine implements HeatThermometer.ReactorDisplay {

    private static final double RELIEF_PRESSURE = 20;
    private static final double RELIEF_MPA_PER_TICK = 5.0 / 20;
    static final int MIN_REACTION_PERCENT = 25;
    static final int MAX_REACTION_PERCENT = 100;
    private static final int BATCH = 1000;
    private final AqueousReactorPorts ports = new AqueousReactorPorts();

    // 保留两种燃料原有的存档键，已装入的一批只能烧完，不能手动退料。
    @SaveToDisk(defaultValue = "0")
    private int fuelKind;
    @SaveToDisk(defaultValue = "0")
    private double fuelI;
    @SaveToDisk(defaultValue = "0")
    private double fuelII;
    @SaveToDisk(defaultValue = "0")
    private double heat;
    @SaveToDisk(defaultValue = "0.1")
    private double pressure = 0.1;
    // 旧版以 0 表示停止，存档会省略该字段。首次成型时将其迁移到电源开关。
    @SaveToDisk
    private double reaction;
    @SaveToDisk(defaultValue = "100")
    private double coolant = 100;
    @SaveToDisk(defaultValue = "false")
    private boolean cooling;
    @SaveToDisk(defaultValue = "false")
    private boolean relief;
    @SaveToDisk(defaultValue = "false")
    private boolean venting;
    @SaveToDisk(defaultValue = "0")
    private double waterRemainder;
    @SaveToDisk(defaultValue = "0")
    private double energyRemainder;

    private double burned;
    private long generated;
    private boolean spentBlocked;
    private boolean powerBlocked;
    private int runningTicks;
    private double reactionHeating;
    private double ambientLoss;
    private double waterCooling;
    private double heatBeforeTick;
    private double pressureBeforeTick;
    private int vaporizedWater;
    private final int[] waterHistory = new int[20];
    private int waterIndex;
    private int waterTotal;

    public AqueousReactorMachine(MetaMachineBlockEntity holder) {
        super(holder);
        new MachineScopeTrait<>(this, (scope, self) -> scope.when(self::formed,
                formed -> formed.repeat(Cadence.EVERY_TICK, this::reactorTick)));
    }

    @Override
    public void onStructureFormed() {
        ports.clear();
        super.onStructureFormed();
        if (!isRemote() && reaction != reactionPercent()) {
            if (reaction == 0 && fuelRemainingMb() > 0) setWorkingEnabled(false);
            setReactionPercent(reactionPercent());
        }
    }

    @Override
    public void onPartScan(IMultiPart part) {
        ports.scan(part);
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        ports.clear();
        burned = generated = waterTotal = runningTicks = 0;
        reactionHeating = ambientLoss = waterCooling = 0;
        heatBeforeTick = pressureBeforeTick = vaporizedWater = 0;
        spentBlocked = powerBlocked = false;
        Arrays.fill(waterHistory, 0);
    }

    private AqueousReactorLogic logic() {
        return fuelKind == 1 ? AqueousReactorLogic.TYPE_I : AqueousReactorLogic.TYPE_II;
    }

    private static final class Fluids {

        private static final AEFluidKey I = AEFluidKey.of(GTOMaterials.HomogeneousFissionFuel1.getFluid());
        private static final AEFluidKey II = AEFluidKey.of(GTOMaterials.HomogeneousFissionFuel2.getFluid());
        private static final AEFluidKey SPENT_I = AEFluidKey.of(GTOMaterials.SpentHomogeneousFissionFuel1.getFluid());
        private static final AEFluidKey SPENT_II = AEFluidKey.of(GTOMaterials.SpentHomogeneousFissionFuel2.getFluid());
    }

    private boolean loadBatch(int kind) {
        if (!ports.takeBatch(kind == 1 ? Fluids.I : Fluids.II)) return false;
        double temperature = temperatureC();
        fuelKind = kind;
        heat = logic().heat(temperature);
        if (kind == 1) fuelI += BATCH;
        else fuelII += BATCH;
        onChanged();
        return true;
    }

    private boolean refuel() {
        if (fuelKind != 0 && loadBatch(fuelKind)) return true;
        if (temperatureC() >= 100) return false;
        if (fuelKind == 0) return loadBatch(2) || loadBatch(1);
        return loadBatch(3 - fuelKind);
    }

    private void reactorTick() {
        if (!isFormed() || isRemoved()) return;
        boolean enabled = isWorkingEnabled();
        burned = 0;
        generated = 0;
        powerBlocked = spentBlocked = false;
        if (enabled && fuelRemainingMb() <= 0) {
            enabled = refuel();
        }
        if (fuelKind == 0 && heat == 0 && waterTotal == 0 && pressure < RELIEF_PRESSURE) {
            if (cooling && !ports.hasCoolant()) setCoolingEnabled(false);
            return;
        }
        var model = logic();
        var spent = fuelKind == 1 ? Fluids.SPENT_I : Fluids.SPENT_II;
        boolean hasOutlet = fuelKind != 0 && ports.reserveSpent(spent);
        spentBlocked = enabled && !hasOutlet;
        double coefficient = enabled && hasOutlet ? react(model, spent) : 0;
        // 只平滑运行指示。实际燃耗、温压与发电始终按本刻的结果结算。
        if (burned > 0) runningTicks = 10;
        else if (!enabled) runningTicks = 0;
        else if (runningTicks > 0) runningTicks--;

        // 停堆仍有余热，必须继续结算汽化、增压、泄压和爆炸。
        int water = cool(model, coefficient);
        double nextHeat = model.nextHeat(heat, coefficient, water);
        double rate = model.degreesPerSecond(heat, nextHeat);
        reactionHeating = rate * coefficient;
        ambientLoss = rate * 0.2 * heat;
        waterCooling = rate * 0.4 * water / model.waterPerTick;
        // 仅保留压力计需要的本刻输入。悬停读数不参与堆压结算。
        heatBeforeTick = heat;
        pressureBeforeTick = pressure;
        vaporizedWater = water;
        double nextPressure = model.nextPressure(heat, pressure, water, generated);
        if (model.explodes(nextHeat, nextPressure)) {
            detonate(nextPressure);
            return;
        }
        // 超过阈值才开阀。已在排压时，恰好降到 20 MPa 仍需继续排到阈值以下。
        if (relief && (nextPressure > RELIEF_PRESSURE || venting && nextPressure == RELIEF_PRESSURE)) {
            nextPressure -= RELIEF_MPA_PER_TICK;
            venting = nextPressure >= RELIEF_PRESSURE;
        } else {
            venting = false;
        }
        if (nextHeat < 1.0e-10) nextHeat = 0;
        if (heat != nextHeat || pressure != nextPressure || burned > 0 || water > 0) {
            heat = nextHeat;
            pressure = nextPressure;
            onChanged();
        }
    }

    /** 只有最后一刻的燃料余量限制反应。动力仓收不下的整 EU 不累积，降压只计实际入仓量。 */
    private double react(AqueousReactorLogic model, AEFluidKey spent) {
        double remaining = fuelRemainingMb();
        double demand = model.burn(heat, pressure);
        double load = Math.min(1, remaining / demand);
        double exact = model.power(heat, pressure) * load + energyRemainder;
        long requested = (long) exact;
        generated = ports.generate(requested);
        powerBlocked = generated < requested;
        energyRemainder = exact - requested;
        burned = Math.min(remaining, demand * load);
        double left = remaining - burned;
        if (left < 1.0e-9) left = 0;
        // 单刻最大燃耗不足 1 mB。余量跨过整数边界时排出刚耗完的 1 mB。
        if (Math.ceil(left) < Math.ceil(remaining)) ports.emitSpent(spent);
        if (fuelKind == 1) fuelI = left;
        else fuelII = left;
        return reactionPercent() * 0.01 * load;
    }

    private int cool(AqueousReactorLogic model, double coefficient) {
        int request = 0;
        int limit = cooling ? model.vaporizationLimit(heat, coefficient) : 0;
        if (limit > 0 && coolant > 0) {
            double flow = model.waterPerTick * coolant * 0.01 + waterRemainder;
            int whole = (int) (flow + 1.0e-9);
            waterRemainder = Math.max(0, flow - whole);
            request = Math.min(whole, limit);
        }
        int water = ports.cool(request);
        // 即使还没沸腾、流量为零或蒸汽仓已满，失去水源也要撤销启用状态。
        if (cooling && !ports.hasCoolant()) {
            setCoolingEnabled(false);
            return water;
        }
        waterTotal += water - waterHistory[waterIndex];
        waterHistory[waterIndex] = water;
        if (++waterIndex == waterHistory.length) waterIndex = 0;
        return water;
    }

    private void detonate(double explosionPressure) {
        fuelKind = 0;
        fuelI = fuelII = heat = energyRemainder = waterRemainder = 0;
        pressure = 0.1;
        onChanged();
        AqueousReactorExplosion.explode(this, AqueousReactorLogic.explosionStrength(explosionPressure));
    }

    boolean coolantAvailable() {
        return isFormed() && ports.hasCoolant();
    }

    boolean coolingEnabled() {
        return cooling;
    }

    void setCoolingEnabled(boolean enabled) {
        if (isRemote() || cooling == enabled || enabled && !coolantAvailable()) return;
        cooling = enabled;
        if (!cooling) {
            waterRemainder = waterCooling = waterTotal = 0;
            Arrays.fill(waterHistory, 0);
        }
        onChanged();
    }

    private static double clampReaction(double percent) {
        return Math.clamp(percent, MIN_REACTION_PERCENT, MAX_REACTION_PERCENT);
    }

    void setReactionPercent(double percent) {
        if (!Double.isFinite(percent)) return;
        reaction = Math.round(clampReaction(percent) * 10) / 10.0;
        onChanged();
    }

    void setCoolantPercent(double percent) {
        if (!cooling || !coolantAvailable() || !Double.isFinite(percent)) return;
        coolant = Math.round(Math.max(0, Math.min(200, percent)) * 10) / 10.0;
        onChanged();
    }

    void setAutoRelief(boolean enabled) {
        relief = enabled;
        if (!enabled) venting = false;
        onChanged();
    }

    @Override
    public double temperatureC() {
        return logic().temperature(heat);
    }

    @Override
    public int temperatureLimitC() {
        return AqueousReactorLogic.EXPLOSION_TEMPERATURE;
    }

    @Override
    public int normalTemperatureC() {
        return logic().normalTemperature;
    }

    @Override
    public double heatingRateC() {
        return reactionHeating;
    }

    @Override
    public double ambientLossC() {
        return ambientLoss;
    }

    @Override
    public double coolingRateC() {
        return waterCooling;
    }

    double fuelRemainingMb() {
        return fuelKind == 1 ? fuelI : fuelKind == 2 ? fuelII : 0;
    }

    int fuelType() {
        return fuelKind;
    }

    double reactionPercent() {
        return clampReaction(reaction);
    }

    double coolantPercent() {
        return coolant;
    }

    double pressureMPa() {
        return pressure;
    }

    double thermalPressureRate() {
        return 0.5 * logic().thermalPressureFactor(heatBeforeTick);
    }

    double coolingPressureRate() {
        return 0.5 * vaporizedWater / logic().waterPerTick;
    }

    double generationPressureLoss() {
        return logic().generationPressureLoss(pressureBeforeTick, generated);
    }

    boolean autoRelief() {
        return relief;
    }

    boolean reacting() {
        return runningTicks > 0 && isWorkingEnabled();
    }

    double burnMbPerSecond() {
        return burned * 20;
    }

    double waterMbPerSecond() {
        return waterTotal;
    }

    double generatedEUt() {
        return generated;
    }

    double steamBucketsPerSecond() {
        return ports.steamBucketsPerSecond();
    }

    boolean steamBlocked() {
        return ports.steamBlocked();
    }

    boolean missingWater() {
        return cooling && ports.missingWater();
    }

    boolean spentBlocked() {
        return spentBlocked;
    }

    boolean powerBlocked() {
        return powerBlocked;
    }
}

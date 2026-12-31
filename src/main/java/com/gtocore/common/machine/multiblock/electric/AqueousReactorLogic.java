package com.gtocore.common.machine.multiblock.electric;

/** 均相堆按温度系数 X 结算，0 对应环境温度，1 对应该燃料的正常工作温度。 */
enum AqueousReactorLogic {

    TYPE_I(820, 580, 1160, 29, 16_384, 900, 4096),
    TYPE_II(420, 280, 140, 28, 12_288, 600, 3072);

    private static final double LOG_FOUR = Math.log(4);
    static final int EXPLOSION_TEMPERATURE = 920;
    private static final double EXPLOSION_PRESSURE = 25;

    final int normalTemperature;
    final double waterPerTick;
    private final double coldScale;
    private final double workingScale;
    private final double overheatScale;
    private final double boilingHeat;
    private final double maxHeat;
    private final int heatingTicks;
    private final int ratedPower;
    private final double fuelPerTick;

    AqueousReactorLogic(int normalTemperature, int coldScale, int overheatScale,
                        int heatingSeconds, int ratedPower, int secondsPerBucket, int waterPerSecond) {
        this.normalTemperature = normalTemperature;
        this.coldScale = coldScale;
        this.boilingHeat = 80.0 / coldScale;
        this.workingScale = (normalTemperature - 100) / (1 - boilingHeat);
        this.overheatScale = overheatScale;
        this.maxHeat = heat(EXPLOSION_TEMPERATURE);
        this.heatingTicks = heatingSeconds * 20;
        this.ratedPower = ratedPower;
        this.fuelPerTick = 1000.0 / (secondsPerBucket * 20);
        this.waterPerTick = waterPerSecond / 20.0;
    }

    double heat(double temperature) {
        if (temperature <= 100) return (temperature - 20) / coldScale;
        if (temperature < normalTemperature) return boilingHeat + (temperature - 100) / workingScale;
        return 1 + (temperature - normalTemperature) / overheatScale;
    }

    double temperature(double x) {
        if (x <= boilingHeat) return 20 + coldScale * x;
        if (x < 1) return 100 + workingScale * (x - boilingHeat);
        return normalTemperature + overheatScale * (x - 1);
    }

    // 各温区的 X 与摄氏度换算斜率不同。跨过温区边界时按本刻实际温差分摊三项贡献。
    double degreesPerSecond(double x, double nextX) {
        double scale;
        if (x <= boilingHeat && nextX <= boilingHeat) scale = coldScale;
        else if (x >= 1 && nextX >= 1) scale = overheatScale;
        else if (x >= boilingHeat && x <= 1 && nextX >= boilingHeat && nextX <= 1) scale = workingScale;
        else scale = (temperature(nextX) - temperature(x)) / (nextX - x);
        return scale * 20 / heatingTicks;
    }

    double power(double x, double pressure) {
        double offset = (pressure - 23) / 22.9;
        return ratedPower * x * Math.max(0, 1 - offset * offset);
    }

    double burn(double x, double pressure) {
        double offset = pressure - 18;
        double squared = offset * offset;
        double temperatureFactor = 0.2 + 0.8 * Math.log1p(3 * x) / LOG_FOUR;
        return fuelPerTick * temperatureFactor * (0.95 + 0.1 * squared / (25 + squared));
    }

    // 本刻汽化只能动用沸点以上的热量，计入反应升温和环境散热。
    int vaporizationLimit(double x, double coefficient) {
        if (x <= boilingHeat) return 0;
        double available = (x - boilingHeat) * heatingTicks + coefficient - 0.2 * x;
        return Math.max(0, (int) (waterPerTick * available / 0.4));
    }

    double nextHeat(double x, double coefficient, double water) {
        return Math.max(0, x + (coefficient - 0.2 * x - 0.4 * water / waterPerTick) / heatingTicks);
    }

    double thermalPressureFactor(double x) {
        return Math.max(0, (x - boilingHeat) / (1 - boilingHeat));
    }

    double generationPressureLoss(double pressure, double generatedEU) {
        return (pressure - 0.1) / 22.9 * generatedEU / ratedPower;
    }

    // 与温度更新共用本刻开始时的 X。先判定爆炸，再由控制器执行自动泄压。
    double nextPressure(double x, double pressure, double water, double generatedEU) {
        double thermal = thermalPressureFactor(x);
        double loss = generationPressureLoss(pressure, generatedEU);
        return Math.max(0.1, pressure + (0.5 * (thermal + water / waterPerTick) - loss) / 20);
    }

    boolean explodes(double x, double pressure) {
        return x >= maxHeat || pressure >= EXPLOSION_PRESSURE;
    }

    static float explosionStrength(double pressure) {
        double ratio = Math.min(1, pressure / EXPLOSION_PRESSURE);
        return (float) (8 + 16 * ratio * ratio);
    }
}

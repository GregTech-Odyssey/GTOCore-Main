package com.gtocore.common.machine.multiblock.electric;

/** 钠冷堆以增殖程度（百分数）存档，升温与冷却速率均为 ℃/s。 */
public final class SodiumReactorLogic {

    static final int AMBIENT = 20;
    public static final int OPERATING = 1600;
    static final int LIMIT = 1660;
    private static final int PEAK = 60;
    private static final int SLOW = 65;

    private SodiumReactorLogic() {}

    public static int exciters(int rods) {
        if (rods == 0) return 0;
        return rods <= 8 ? 1 : 2;
    }

    static double initial(int rods) {
        int count = exciters(rods);
        return count == 0 ? 0 : 100.0 * count / (count + rods);
    }

    static double heating(int rods, double b) {
        if (rods == 0) return 0;
        if (b <= PEAK) {
            double offset = (PEAK - b) / (PEAK - initial(rods));
            return 16 - 8 * offset * offset;
        }
        double offset = (b - PEAK) / (100 - PEAK);
        return 16 - 2 * offset * offset;
    }

    static double coolingDemand(double temperature, double heat) {
        return Math.clamp((temperature - OPERATING) * 20 + heat, 0, 20);
    }

    static double speed(double temperature, double heat, double waterCooling, double alloyCooling) {
        if (heat <= 0) return 0;
        // 散热超过本刻产热时，按两种介质的实际散热占比分摊减速上限。
        double reduction = (0.25 * waterCooling + 0.10 * alloyCooling) / Math.max(heat, waterCooling + alloyCooling);
        return (1 + (temperature - AMBIENT) / (OPERATING - AMBIENT)) / 1.8 * (1 - reduction);
    }

    public static double power(int rods, double temperature) {
        return exciters(rods) * 24 * 2048 * (temperature - AMBIENT) / (LIMIT - AMBIENT);
    }

    static boolean explodes(double temperature) {
        return temperature > LIMIT;
    }

    // 每个百分点的耗时权重从初值处的 1 线性增至 65% 处的 3，之后保持 3。
    // 对权重积分后均匀推进，再反解增殖程度，保证同种燃料在速度为 1 时的寿命与棒数无关。
    private static double progress(double start, double b) {
        double width = SLOW - start;
        if (b >= SLOW) return 2 * width + 3 * (b - SLOW);
        double delta = b - start;
        return delta + delta * delta / width;
    }

    public static int durationSeconds(int type) {
        return type == 1 ? 1800 : 2700;
    }

    /** 配方页按理想工作温度、单一介质带走全部热量的工况估算。 */
    public static double operatingSpeed(boolean water) {
        return water ? speed(OPERATING, 1, 1, 0) : speed(OPERATING, 1, 0, 1);
    }

    static double advance(int rods, int type, double b, double speed) {
        if (rods == 0 || speed <= 0 || b >= 100) return b;
        double start = initial(rods);
        double target = progress(start, 100);
        double next = progress(start, b) + target * speed / (20 * durationSeconds(type));
        if (next >= target - 1.0e-9) return 100;
        double width = SLOW - start;
        if (next >= 2 * width) return SLOW + (next - 2 * width) / 3;
        return start + width * (Math.sqrt(1 + 4 * next / width) - 1) / 2;
    }

    static double remainingSeconds(int rods, int type, double b, double speed) {
        if (rods == 0 || speed <= 0 || b >= 100) return 0;
        double start = initial(rods);
        double target = progress(start, 100);
        return (target - progress(start, b)) * durationSeconds(type) / (target * speed);
    }
}

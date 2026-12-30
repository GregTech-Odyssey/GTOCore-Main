package com.gtocore.common.machine.generator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

final class WindTurbineBalance {

    static final int GENERATION_INTERVAL = 20;
    static final float SPIN_PER_WIND = 0.05F;
    static final float SPIN_STEP = 0.04F;

    private WindTurbineBalance() {}

    static AABB rotorBounds(BlockPos machine, Direction facing) {
        AABB center = new AABB(machine.relative(facing.getOpposite()));
        return facing.getAxis() == Direction.Axis.Z ? center.inflate(1, 1, 0) : center.inflate(0, 1, 1);
    }

    static float windSpeed(int height, float weatherMultiplier, float gust) {
        if (height <= 0) return 0;
        return (float) (weatherMultiplier * Math.sqrt(height + 4 * weatherMultiplier * gust));
    }

    static int ratedWind(int outputTier) {
        return 10 + 10 * outputTier;
    }

    static float targetSpin(float wind, int minWind, int ratedWind) {
        return wind < minWind ? 0 : SPIN_PER_WIND * Math.min(wind, ratedWind);
    }

    static int power(float spin, int ratedWind, long voltage, long amperage, int efficiencyPercent) {
        float fraction = spin * efficiencyPercent / (100 * SPIN_PER_WIND * ratedWind);
        return Math.round(voltage * amperage * Math.min(1, fraction));
    }

    static double averagePower(int generated) {
        return (double) generated / GENERATION_INTERVAL;
    }

    static double wear(float wind, int maxWind, int unbreakingFactor) {
        float excessRatio = Math.max(0, wind - maxWind) / maxWind;
        int damage = 1 + (int) Math.ceil(Math.min(12, 8 * excessRatio * excessRatio));
        return (double) damage / unbreakingFactor;
    }

    static int damage(double wear, int generated, int offered, float roll) {
        // 不足一点的磨损按概率扣除，避免低负载和耐久附魔被向上取整抵消。
        double expected = wear * generated / offered;
        int whole = (int) expected;
        return roll < expected - whole ? whole + 1 : whole;
    }
}

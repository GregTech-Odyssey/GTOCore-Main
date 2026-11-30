package com.gtocore.common.machine.multiblock.steam;

import com.gtocore.config.GTORules;

final class SteamCrackingPerformance {

    static final int FULL_EFFICIENCY_BATCHES = GTORules.RECIPE_TIER.level() * 20;
    private static final int MIN_TEMPERATURE = GTORules.RECIPE_TIER.level() * 150 + 150;
    private static final int MAX_TEMPERATURE = GTORules.RECIPE_TIER.level() * 300 + 600;

    private SteamCrackingPerformance() {}

    static int parallelLimit(double temperature) {
        return (int) Math.pow(4, (clampTemperature(temperature) - MIN_TEMPERATURE) / 300.0);
    }

    static int efficiencyPercent(int completedBatches) {
        return 40 + 65 * Math.clamp(completedBatches, 0, FULL_EFFICIENCY_BATCHES) / FULL_EFFICIENCY_BATCHES;
    }

    static long severeAmount(long total, double temperature) {
        return (long) (total * (clampTemperature(temperature) - MIN_TEMPERATURE) / (MAX_TEMPERATURE - MIN_TEMPERATURE));
    }

    private static double clampTemperature(double temperature) {
        return Math.clamp(temperature, MIN_TEMPERATURE, MAX_TEMPERATURE);
    }
}

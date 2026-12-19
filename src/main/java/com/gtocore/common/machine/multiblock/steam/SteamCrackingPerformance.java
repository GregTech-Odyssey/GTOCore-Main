package com.gtocore.common.machine.multiblock.steam;

import com.gtocore.config.GTORules;

public final class SteamCrackingPerformance {

    public static final int PARALLEL_TEMPERATURE_STEP = 150 + GTORules.RECIPE_TIER.level() * 150;
    static final int FULL_EFFICIENCY_BATCHES = GTORules.RECIPE_TIER.level() * 20;
    private static final int MIN_TEMPERATURE = GTORules.RECIPE_TIER.level() * 150 + 150;
    private static final int MAX_TEMPERATURE = GTORules.RECIPE_TIER.level() * 300 + 600;
    private static final int EFFICIENCY_BONUS = switch (GTORules.RECIPE_TIER.get()) {
        case EASY -> 90;
        case EXPERT -> 40;
        case NORMAL, CUSTOM -> 55;
    };

    private SteamCrackingPerformance() {}

    public static int minTemperature() {
        return MIN_TEMPERATURE;
    }

    public static int maxTemperature() {
        return MAX_TEMPERATURE;
    }

    public static int fullEfficiencyBatches() {
        return FULL_EFFICIENCY_BATCHES;
    }

    public static int parallelLimit(double temperature) {
        return (int) Math.pow(4, (clampTemperature(temperature) - MIN_TEMPERATURE) / PARALLEL_TEMPERATURE_STEP);
    }

    public static int efficiencyPercent(int completedBatches) {
        return 40 + EFFICIENCY_BONUS * Math.clamp(completedBatches, 0, FULL_EFFICIENCY_BATCHES) / FULL_EFFICIENCY_BATCHES;
    }

    static long severeAmount(long total, double temperature) {
        return (long) (total * (clampTemperature(temperature) - MIN_TEMPERATURE) / (MAX_TEMPERATURE - MIN_TEMPERATURE));
    }

    private static double clampTemperature(double temperature) {
        return Math.clamp(temperature, MIN_TEMPERATURE, MAX_TEMPERATURE);
    }
}

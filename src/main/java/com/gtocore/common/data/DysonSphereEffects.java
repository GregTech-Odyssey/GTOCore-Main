package com.gtocore.common.data;

import com.gtocore.common.saved.DysonSphereSavaedData;
import com.gtocore.config.GTOConfig;
import com.gtocore.config.GTOConfig.DysonSphereMode;

import com.gtolib.api.data.Dimension;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/** 戴森球只遮蔽行星及其轨道的日光，夜间与方块光源不受影响。 */
public final class DysonSphereEffects {

    private DysonSphereEffects() {}

    /** 只在服务端解析配置，客户端使用所在维度的同步结果。 */
    static DysonSphereMode serverMode(Level level) {
        var mode = GTOConfig.INSTANCE.gamePlay.dysonSphereMode;
        if (mode != DysonSphereMode.EXEMPT_OVERWORLD) return mode;
        return level.dimension() == Level.OVERWORLD ? DysonSphereMode.OFF : DysonSphereMode.FULL;
    }

    /** 世界亮度与白天配方共享同一份遮光量，不受当前观察者所属队伍影响。 */
    public static int logicalModules(Level level) {
        if (!isPlanet(level)) return 0;
        if (level.isClientSide) return StarMapDysonSync.logical(level);
        return serverMode(level) == DysonSphereMode.FULL ? DysonSphereSavaedData.worldDeployed(level.dimension()) : 0;
    }

    private static boolean isPlanet(Level level) {
        var dimension = Dimension.getIncludingOrbits(level.dimension());
        var body = dimension == null ? null : dimension.getBody();
        return body != null && !body.isStar();
    }

    private static float daylight(Level level, float partialTick) {
        return Mth.clamp(Mth.cos(level.getSunAngle(partialTick)) * 2 + 0.5f, 0, 1);
    }

    public static float transmission(Level level, float partialTick) {
        float sunlight = sunlightTransmission(level);
        return sunlight == 1 ? 1 : 1 - (1 - sunlight) * daylight(level, partialTick);
    }

    /** 晨昏散射来自太阳，遮蔽比例不随日光亮度衰退而恢复。 */
    public static float sunlightTransmission(Level level) {
        int visible = level.isClientSide ? StarMapDysonSync.visible(level) : logicalModules(level);
        return visible == 0 || !isPlanet(level) ? 1 : sunlightTransmission(visible);
    }

    static float sunlightTransmission(int launched) {
        return 1 - Math.clamp(launched / (float) StarMapDysonSync.COMPLETE, 0, 1);
    }

    static float transmission(int launched, float daylight) {
        return 1 - (1 - sunlightTransmission(launched)) * daylight;
    }

    public static int skyDarken(Level level, int original) {
        int modules = logicalModules(level);
        if (modules == 0) return original;
        return skyDarken(original, transmission(modules, daylight(level, 1)));
    }

    static int skyDarken(int original, float transmission) {
        return original + Math.round((15 - original) * (1 - transmission));
    }
}

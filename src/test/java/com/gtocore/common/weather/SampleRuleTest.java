package com.gtocore.common.weather;

import com.gtolib.api.galaxy.SampleRule;

import org.junit.jupiter.api.Test;

import static com.gtolib.api.galaxy.SampleRule.*;
import static org.junit.jupiter.api.Assertions.*;

class SampleRuleTest {

    @Test
    void kelvinBoundariesAreCheckedBeforeRounding() {
        assertTrue(POLAR_COLD.accepts(Math.nextDown(160.0)));
        assertFalse(POLAR_COLD.accepts(160));
        assertTrue(LUNAR_COLD.accepts(Math.nextDown(200.0)));
        assertFalse(LUNAR_COLD.accepts(200));
        assertFalse(IO_HEAT.accepts(Math.nextDown(500.0)));
        assertTrue(IO_HEAT.accepts(500));
        for (var rule : SampleRule.values()) {
            assertFalse(rule.accepts(Double.NaN));
            assertFalse(rule.accepts(Double.NEGATIVE_INFINITY));
            assertFalse(rule.accepts(Double.POSITIVE_INFINITY));
        }
    }

    @Test
    void lavaOnTheTargetAndOutsideTheSearchAreExcluded() {
        assertFalse(LAVA.accepts(-1));
        assertFalse(LAVA.accepts(0));
        assertTrue(LAVA.accepts(1));
        assertTrue(LAVA.accepts(4));
        assertFalse(LAVA.accepts(5));
    }

    @Test
    void geologicalBandIncludesBothVeinLimitsButNotTheSurfaceIndicatorAlone() {
        assertFalse(CANYON_Y.accepts(19));
        assertTrue(CANYON_Y.accepts(20));
        assertTrue(CANYON_Y.accepts(60));
        assertFalse(CANYON_Y.accepts(61));
        assertFalse(SCHEELITE.accepts(1));
        assertTrue(SCHEELITE.accepts(2));
        assertFalse(DEEP_Y.accepts(0));
        assertTrue(DEEP_Y.accepts(-1));
        assertFalse(COVER.accepts(7));
        assertTrue(COVER.accepts(8));
    }
}

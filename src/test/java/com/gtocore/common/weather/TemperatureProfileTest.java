package com.gtocore.common.weather;

import com.gtolib.api.temperature.TemperatureProfile;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TemperatureProfileTest {

    @Test
    void lunarShadeIsAccessibleAtNoonAndDeepRockIsIndependentOfSurfaceConditions() {
        var moon = new TemperatureProfile(100, 390, 0.12, 0);
        double shaded = moon.ambientKelvin(1, 0, 0, 0, 1);
        assertTrue(shaded < 160);
        assertTrue(moon.ambientKelvin(1, 0, 0, 0, 5) > shaded);
        assertEquals(245, moon.ambientKelvin(1, 0, 0, 0, 8));
        assertEquals(245, moon.ambientKelvin(0, 0, 0, 0, 8));
        assertEquals(245, moon.ambientKelvin(0, 0, 0, 0, 50));
    }

    @Test
    void polarShadeAndDustCanCoolMartianRockWithoutWaitingForNight() {
        var mars = new TemperatureProfile(130, 210, 0.25, 0);
        assertEquals(198, mars.ambientKelvin(1, 0, -12, 0, 0));
        assertTrue(mars.ambientKelvin(1, 0, -12, 0, 1) < 160);
        assertEquals(155, mars.ambientKelvin(0.5, 3, -12, 0, 0));
        assertEquals(170, mars.ambientKelvin(0.5, 3, -12, 0, 12));
    }

    @Test
    void altitudeAndBiomeEffectsFadeWithDepthAndNeverCrossAbsoluteZero() {
        var earth = new TemperatureProfile(283.15, 303.15, 0.65, 0.0065);
        double low = earth.ambientKelvin(1, 0, 0, 0, 4);
        assertEquals(low - 0.65, earth.ambientKelvin(1, 0, 0, 200, 4), 1e-8);
        assertEquals(low + 5, earth.ambientKelvin(1, 0, 10, 0, 4), 1e-8);
        assertEquals(0, new TemperatureProfile(3, 3, 0, 0).ambientKelvin(0, 6, 0, 0, 0));
    }
}

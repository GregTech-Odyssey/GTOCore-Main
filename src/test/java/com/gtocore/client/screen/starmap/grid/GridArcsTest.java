package com.gtocore.client.screen.starmap.grid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GridArcsTest {

    @Test
    void detoursAroundShortCrossingWithoutMovingEndpoints() {
        var arcs = new GridArcs(2);
        arcs.begin(320, 260);
        arcs.add(0, 20, 130, 300, 130, 0, 0);
        arcs.add(1, 160, 104, 160, 156, 0, 0);
        arcs.finish(0);
        assertEquals(20, arcs.x(0, 0));
        assertEquals(300, arcs.x(0, GridArcs.STEPS));
        assertEquals(130, arcs.y(0, GridArcs.STEPS));
        assertTrue(Math.abs(arcs.y(0, GridArcs.STEPS / 2) - 130) > 26);
        assertTrue(arcs.length(0, GridArcs.STEPS) > 280);
    }

    @Test
    void denseRoutesRemainStableWhenTheCameraStops() {
        var arcs = new GridArcs(256);
        arcs.begin(640, 360);
        for (int i = 0; i < 256; i++) {
            arcs.add(i, 20, 25 + i, 620, 280 - i, 0, 0);
        }
        arcs.finish(1);
        float mid = arcs.y(250, GridArcs.STEPS / 2);
        assertTrue(arcs.active(250));
        assertTrue(arcs.length(250, GridArcs.STEPS) >= Math.hypot(600, 245));
        arcs.finish(500);
        assertEquals(mid, arcs.y(250, GridArcs.STEPS / 2));
        arcs.begin(640, 360);
        arcs.add(250, 20, 275, 620, 30, 0, 0);
        arcs.finish(2000);
        assertFalse(arcs.active(249));
        assertEquals(152.5f, arcs.y(250, GridArcs.STEPS / 2), 0.01f);
    }

    @Test
    void zoomMovesTheEndpointsAndDropsCollapsedLinks() {
        var arcs = new GridArcs(2);
        for (int i = 0; i <= 20; i++) {
            arcs.begin(420, 240);
            arcs.add(0, 30, 110, 370 - 10 * i, 160, 0, -30);
            arcs.add(1, 200, 40, 200, 140 - i * 5, 0, 0);
            arcs.finish(i * 16);
            assertEquals(370 - 10 * i, arcs.x(0, GridArcs.STEPS));
            for (int j = 1; j <= GridArcs.STEPS; j++) {
                assertTrue(arcs.length(0, j) > arcs.length(0, j - 1));
            }
            assertEquals(i < 20, arcs.active(1));
        }
    }
}

package com.gtocore.common.machine;

import com.gtolib.api.machine.impl.crystal.CrystalChamberStructure;
import com.gtolib.utils.MultiBlockFileReader;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrbitalCrystalChamberTest {

    private static final String[][] LAYERS = MultiBlockFileReader.load(CrystalChamberStructure.PATTERN).pattern();
    private static final int SIDE = 11;
    private static final int WIDTH = 15;
    private static final int AREA = WIDTH * SIDE;

    private static char cell(int x, int y, int z) {
        return LAYERS[y][z].charAt(x);
    }

    private static boolean placed(int x, int y, int z) {
        return " .p".indexOf(cell(x, y, z)) < 0;
    }

    @Test
    void everyBlockSharesAtLeastThreeFacesWithTheChamber() {
        for (int y = 0; y < LAYERS.length; y++) {
            for (int z = 0; z < SIDE; z++) {
                for (int x = 0; x < WIDTH; x++) {
                    if (!placed(x, y, z)) continue;
                    int faces = 0;
                    if (x > 0 && placed(x - 1, y, z)) faces++;
                    if (x + 1 < WIDTH && placed(x + 1, y, z)) faces++;
                    if (y > 0 && placed(x, y - 1, z)) faces++;
                    if (y + 1 < LAYERS.length && placed(x, y + 1, z)) faces++;
                    if (z > 0 && placed(x, y, z - 1)) faces++;
                    if (z + 1 < SIDE && placed(x, y, z + 1)) faces++;
                    if (faces < 3) fail("Exposed block at " + x + ", " + y + ", " + z + " touches only " + faces + " blocks");
                }
            }
        }
    }

    @Test
    void entireChamberIsConnectedToItsSingleDockController() {
        var solid = new boolean[LAYERS.length * AREA];
        int count = 0;
        int controllers = 0;
        int terminals = 0;
        int hatches = 0;
        for (int y = 0; y < LAYERS.length; y++) {
            for (int z = 0; z < SIDE; z++) {
                for (int x = 0; x < WIDTH; x++) {
                    char block = cell(x, y, z);
                    if (block == 'X') controllers++;
                    if (block == 'F') terminals++;
                    if (block == 'E') hatches++;
                    if (!placed(x, y, z)) continue;
                    solid[y * AREA + z * WIDTH + x] = true;
                    count++;
                }
            }
        }
        assertEquals(1000, count, "Installed blocks including both docking rings");
        assertEquals(1, controllers);
        assertEquals(1, terminals);
        assertEquals(1, hatches);
        assertEquals('X', cell(14, 3, 7));
        assertEquals('F', cell(5, 3, 8));
        assertEquals('E', cell(6, 3, 8));
        int[] queue = new int[count];
        queue[0] = 3 * AREA + 7 * WIDTH + 14;
        solid[queue[0]] = false;
        int tail = 1;
        for (int head = 0; head < tail; head++) {
            int p = queue[head];
            if (p % WIDTH > 0) tail = visit(solid, queue, tail, p - 1);
            if (p % WIDTH < WIDTH - 1) tail = visit(solid, queue, tail, p + 1);
            if (p % AREA >= WIDTH) tail = visit(solid, queue, tail, p - WIDTH);
            if (p % AREA < AREA - WIDTH) tail = visit(solid, queue, tail, p + WIDTH);
            if (p >= AREA) tail = visit(solid, queue, tail, p - AREA);
            if (p < solid.length - AREA) tail = visit(solid, queue, tail, p + AREA);
        }
        assertEquals(count, tail, "Disconnected parts of the shell or cooling circuit");
    }

    @Test
    void eachRingHasFourSocketsAndAnOpenPassage() {
        int sockets = 0;
        for (int y = 0; y <= 6; y++) {
            for (int z = 2; z <= 8; z++) {
                int distance = Math.max(Math.abs(y - 3), Math.abs(z - 5));
                boolean socket = Math.abs(y - 3) + Math.abs(z - 5) == 2 && distance == 2;
                assertEquals(distance < 2, cell(z, y, 0) == 'p');
                assertEquals(socket, cell(z, y, 0) == 'a');
                assertEquals(socket, cell(z, y, 1) == 'd');
                assertEquals(socket, cell(SIDE, y, z) == 'a');
                for (int x = SIDE; x < WIDTH; x++) {
                    char block = cell(x, y, z);
                    assertEquals(distance < 2, block == 'p');
                    if (distance == 2) assertNotEquals(' ', block);
                    if (block == 'a') {
                        sockets++;
                        assertEquals(SIDE, x);
                        assertEquals(2, Math.abs(y - 3) + Math.abs(z - 5));
                    }
                }
            }
        }
        assertEquals(4, sockets);
    }

    @Test
    void bothEntrancesReachTheRecessedControlsWithoutFlying() {
        for (int lane = 4; lane <= 6; lane++) {
            for (int x = 5; x < WIDTH; x++) assertWalkable(x, lane);
            for (int z = 0; z <= 7; z++) assertWalkable(lane, z);
        }
        assertEquals('p', cell(14, 3, 6));
        for (int y = 0; y <= 3; y++) assertEquals(' ', cell(6, y, 9));
        assertEquals('.', cell(5, 5, 5));
        assertEquals('G', cell(5, 6, 5));
    }

    private static void assertWalkable(int x, int z) {
        assertTrue(placed(x, 1, z));
        for (int y = 2; y <= 4; y++) assertEquals('p', cell(x, y, z));
    }

    private static int visit(boolean[] solid, int[] queue, int tail, int p) {
        if (solid[p]) {
            solid[p] = false;
            queue[tail++] = p;
        }
        return tail;
    }

    @Test
    void rotatingCrystalHasClearanceAndGlassOnAllSides() {
        for (int y = 7; y < 18; y++) {
            for (int z = 0; z < SIDE; z++) {
                for (int x = 0; x < SIDE; x++) {
                    int dx = Math.abs(x - 5);
                    int dz = Math.abs(z - 5);
                    if (Math.max(dx, dz) < 3) assertEquals('.', cell(x, y, z));
                    if (Math.max(dx, dz) == 3 && Math.min(dx, dz) < 3) assertEquals('G', cell(x, y, z));
                }
            }
        }
    }
}

package com.gtocore.client.screen.starmap.grid;

import java.util.Arrays;

/** Reusable pixel paths. Only the camera-dependent geometry enters the routing cache. */
final class GridArcs {

    static final int STEPS = 16;
    private static final int STRIDE = STEPS + 1;
    private static final int EXACT_LIMIT = 16;
    private static final int COLS = 96, ROWS = 64;
    private final short[] occupancy = new short[COLS * ROWS];
    private static final float[] BENDS = { 0, 0.12f, -0.12f, 0.25f, -0.25f, 0.42f, -0.42f, 0.65f, -0.65f };
    private final float[] x, y, lengths;
    private final float[] startX, startY, endX, endY, liftX, liftY, target, bend;
    private final float[] candidateX = new float[STRIDE], candidateY = new float[STRIDE];
    private final int[] order;
    private final boolean[] enabled, previous;
    private int count, width, height;
    private boolean dirty;
    private long last;

    GridArcs(int capacity) {
        x = new float[capacity * STRIDE];
        y = new float[x.length];
        lengths = new float[x.length];
        startX = new float[capacity];
        startY = new float[capacity];
        endX = new float[capacity];
        endY = new float[capacity];
        liftX = new float[capacity];
        liftY = new float[capacity];
        target = new float[capacity];
        bend = new float[capacity];
        order = new int[capacity];
        enabled = new boolean[capacity];
        previous = new boolean[capacity];
    }

    void begin(int width, int height) {
        count = 0;
        dirty = width != this.width || height != this.height;
        this.width = width;
        this.height = height;
        Arrays.fill(enabled, false);
    }

    void add(int line, float ax, float ay, float bx, float by, float ox, float oy) {
        float dx = bx - ax, dy = by - ay;
        if (dx * dx + dy * dy < 9) return;
        dirty |= startX[line] != ax || startY[line] != ay || endX[line] != bx || endY[line] != by || liftX[line] != ox || liftY[line] != oy;
        startX[line] = ax;
        startY[line] = ay;
        endX[line] = bx;
        endY[line] = by;
        liftX[line] = ox;
        liftY[line] = oy;
        enabled[line] = true;
        order[count++] = line;
    }

    boolean active(int line) {
        return enabled[line];
    }

    float x(int line, int step) {
        return x[line * STRIDE + step];
    }

    float y(int line, int step) {
        return y[line * STRIDE + step];
    }

    float length(int line, int step) {
        return lengths[line * STRIDE + step];
    }

    void finish(long now) {
        dirty |= !Arrays.equals(enabled, previous);
        boolean dense = count > EXACT_LIMIT;
        if (dirty) {
            if (dense) Arrays.fill(occupancy, (short) 0);
            for (int i = 0; i < count; i++) {
                int line = order[i];
                if (!previous[line]) target[line] = 0;
                sample(line, target[line]);
                if (dense) cells(1);
                store(line);
            }
            // Try both sides of each chord against the other projected paths, including shared hubs.
            for (int pass = 0; pass < (dense ? 1 : 2); pass++) {
                for (int i = 0; i < count; i++) {
                    int line = order[i];
                    if (dense) {
                        sample(line, target[line]);
                        cells(-1);
                    }
                    float best = Float.MAX_VALUE, choice = 0;
                    for (float candidate : BENDS) {
                        float cost = candidate * candidate * 24 + (candidate == target[line] ? 0 : 0.8f);
                        if (cost >= best) continue;
                        sample(line, candidate);
                        cost += dense ? cells(0) : penalty(line, count, best - cost);
                        if (cost < best) {
                            best = cost;
                            choice = candidate;
                        }
                    }
                    target[line] = choice;
                    sample(line, choice);
                    if (dense) cells(1);
                    store(line);
                }
            }
        }
        float t = (float) (1 - Math.exp(-Math.max(0, now - last) / 85.0));
        last = now;
        for (int i = 0; i < count; i++) {
            int line = order[i];
            if (!dirty && bend[line] == target[line]) continue;
            float delta = target[line] - bend[line];
            bend[line] = !previous[line] || Math.abs(delta) < 0.001f ? target[line] : bend[line] + delta * t;
            sample(line, bend[line]);
            store(line);
            int base = line * STRIDE;
            for (int k = base + 1; k <= base + STEPS; k++) {
                float dx = x[k] - x[k - 1], dy = y[k] - y[k - 1];
                lengths[k] = lengths[k - 1] + (float) Math.sqrt(dx * dx + dy * dy);
            }
        }
        System.arraycopy(enabled, 0, previous, 0, enabled.length);
    }

    private void sample(int line, float bend) {
        float dx = endX[line] - startX[line], dy = endY[line] - startY[line];
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        float offset = Math.min(1, Math.min(width, height) * 0.45f / length) * bend;
        for (int i = 1; i < STEPS; i++) {
            float t = i / (float) STEPS, arc = 4 * t * (1 - t);
            candidateX[i] = startX[line] + dx * t + (liftX[line] - dy * offset) * arc;
            candidateY[i] = startY[line] + dy * t + (dx * offset + liftY[line]) * arc;
        }
        candidateX[0] = startX[line];
        candidateY[0] = startY[line];
        candidateX[STEPS] = endX[line];
        candidateY[STEPS] = endY[line];
    }

    private void store(int line) {
        System.arraycopy(candidateX, 0, x, STRIDE * line, STRIDE);
        System.arraycopy(candidateY, 0, y, STRIDE * line, STRIDE);
    }

    // Large networks use a screen occupancy grid instead of testing every pair of segments.
    // Skip the ends so that a busy node does not repel its own connections.
    private int cells(int change) {
        int cost = 0, previousCell = -1;
        float sx = COLS / (float) Math.max(1, width), sy = ROWS / (float) Math.max(1, height);
        for (int i = 2; i < STEPS; i++) {
            float ax = candidateX[i - 1] * sx, ay = candidateY[i - 1] * sy;
            float dx = candidateX[i] * sx - ax, dy = candidateY[i] * sy - ay;
            int steps = Math.clamp((int) Math.max(Math.abs(dx), Math.abs(dy)) + 1, 1, 24);
            for (int j = 0; j < steps; j++) {
                int col = (int) (ax + dx * j / steps), row = (int) (ay + dy * j / steps);
                if (col < 0 || row < 0 || col >= COLS || row >= ROWS) {
                    cost += 10;
                    continue;
                }
                int cell = row * COLS + col;
                if (cell == previousCell) continue;
                previousCell = cell;
                if (change == 0) cost += occupancy[cell];
                else occupancy[cell] += (short) change;
            }
        }
        return cost;
    }

    private float penalty(int line, int routed, float limit) {
        float cost = 0;
        for (int i = 1; i <= STEPS; i++) {
            float ax = candidateX[i - 1], ay = candidateY[i - 1], bx = candidateX[i], by = candidateY[i];
            if (bx < 0 || by < 0 || bx > width || by > height) cost += 12;
            if (cost >= limit) return cost;
            for (int j = 0; j < routed; j++) {
                if (order[j] == line) continue;
                int base = order[j] * STRIDE;
                for (int k = base + 1; k <= base + STEPS; k++) {
                    float cx = x[k - 1], cy = y[k - 1], dx = x[k], dy = y[k];
                    if (Math.max(ax, bx) < Math.min(cx, dx) - 3 || Math.min(ax, bx) > Math.max(cx, dx) + 3 ||
                            Math.max(ay, by) < Math.min(cy, dy) - 3 || Math.min(ay, by) > Math.max(cy, dy) + 3)
                        continue;
                    if (side(ax, ay, bx, by, cx, cy) * side(ax, ay, bx, by, dx, dy) < 0 &&
                            side(cx, cy, dx, dy, ax, ay) * side(cx, cy, dx, dy, bx, by) < 0)
                        cost += 80;
                    if (i < STEPS && k < base + STEPS && Math.abs(bx - dx) < 3 && Math.abs(by - dy) < 3) cost += 4;
                    if (cost >= limit) return cost;
                }
            }
        }
        return cost;
    }

    private static float side(float ax, float ay, float bx, float by, float px, float py) {
        return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
    }
}

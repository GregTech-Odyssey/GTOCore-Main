package com.gtocore.client.screen.starmap.base;

import com.gtolib.api.galaxy.OrbitCamera;

import net.minecraft.client.renderer.RenderType;

import java.util.Random;

/** Seeded dust and galaxy filaments. Only OrbitScene's catalog nodes participate in picking. */
final class DeepSky {

    static final int CORE_X = 13_000, CORE_Y = 6500;
    private static final int LOCAL = 6144, DUST = LOCAL + 48 * 96, COUNT = DUST + 4096;
    private static final int STEPS = 384;
    private static final float[] CIRCLE = new float[STEPS * 2];
    private final float[] points = new float[COUNT * 3], projected = new float[3];
    private final int[] colors = new int[COUNT];

    static {
        for (int i = 0; i < STEPS; i++) {
            double angle = i * Math.PI * 2 / STEPS;
            CIRCLE[2 * i] = (float) Math.cos(angle);
            CIRCLE[2 * i + 1] = (float) Math.sin(angle);
        }
    }

    DeepSky() {
        var random = new Random(0xC05A05L);
        spiral(random, 0, LOCAL, CORE_X, CORE_Y, 0, 46_000, 0, 0);
        for (int i = 0; i < 48; i++) {
            double angle = i % 6 * Math.PI / 3 + i * 0.017;
            double radius = 74_000 + i / 6 * 30_000 + random.nextGaussian() * 9000;
            spiral(random, LOCAL + 96 * i, 96, radius * Math.cos(angle), radius * Math.sin(angle),
                    radius * Math.sin(i % 6 * 3.7 + i * 0.035) * 0.48, 9000 + random.nextDouble() * 21000,
                    random.nextDouble() * Math.PI, random.nextDouble() * Math.PI);
        }
        for (int i = DUST; i < COUNT; i++) {
            int arm = random.nextInt(6);
            double t = random.nextDouble() * 7;
            double angle = arm * Math.PI / 3 + (arm + 6 * t) * 0.017;
            double r = 74_000 + t * 30_000;
            double scatter = 8000 + random.nextDouble() * 32_000;
            points[i * 3] = (float) (r * Math.cos(angle) + random.nextGaussian() * scatter);
            points[i * 3 + 1] = (float) (r * Math.sin(angle) + random.nextGaussian() * scatter);
            points[i * 3 + 2] = (float) (r * Math.sin(arm * 3.7 + (arm + 6 * t) * 0.035) * 0.48 + random.nextGaussian() * scatter);
            colors[i] = i % 3 == 0 ? 0xB984F9 : 0x63ACFF;
        }
    }

    private void spiral(Random random, int start, int count, double x, double y, double z, double size, double tilt, double turn) {
        double ct = Math.cos(tilt), st = Math.sin(tilt), cr = Math.cos(turn), sr = Math.sin(turn);
        for (int i = start; i < start + count; i++) {
            double r = Math.pow(random.nextDouble(), 1.4);
            double angle = i % 4 * Math.PI / 2 + Math.log(r + 0.16) * 3.1 + random.nextGaussian() * 0.21;
            double a = size * (r * Math.cos(angle) + random.nextGaussian() * 0.042);
            double b = size * (r * Math.sin(angle) + random.nextGaussian() * 0.042);
            double c = size * random.nextGaussian() * (0.025 + 0.055 * Math.exp(-9 * r));
            points[i * 3] = (float) (x + a * cr - (b * ct - c * st) * sr);
            points[i * 3 + 1] = (float) (y + a * sr + (b * ct - c * st) * cr);
            points[i * 3 + 2] = (float) (z + b * st + c * ct);
            colors[i] = r < 0.15 ? 0xFFDC9C : i % 7 == 0 ? 0xF2A7ED : i % 3 == 0 ? 0xA6F7FF : 0x728AE9;
        }
    }

    void draw(OrbitCamera camera, PixelPen pen) {
        float span = camera.span();
        if (span < 650) return;
        var buffer = pen.graphics().bufferSource().getBuffer(RenderType.gui());
        var matrix = pen.graphics().pose().last().pose();
        float fade = Math.min(1, (span - 650) / 6000);
        for (int i = 0; i < COUNT; i++) {
            if (i == LOCAL && span < 12_000 || i == DUST && span < 45_000) break;
            if (camera.project(points[i * 3], points[i * 3 + 1], points[i * 3 + 2], projected) == 0) continue;
            int x = pen.x(projected[0]), y = pen.y(projected[1]);
            if (!pen.touches(x, y, x + 1, y + 1)) continue;
            float light = Math.min(1.6f, 3 * span / projected[2]);
            int alpha = (int) ((i % 11 == 0 ? 142 : 72) * light * fade);
            if (i >= DUST) alpha = Math.round(alpha * Math.min(0.75f, (span - 45_000) / 150_000));
            if (i < LOCAL && span > 65_000) alpha = Math.round(alpha * 65_000 / span);
            if (i % 5 == 0) PixelEllipse.quad(buffer, matrix, x - 2, y - 2, x + 3, y + 3, (alpha / 9 << 24) | colors[i]);
            PixelEllipse.quad(buffer, matrix, x, y, x + 1, y + 1, alpha << 24 | colors[i]);
        }
        pen.graphics().flush();
    }

    void ring(OrbitCamera camera, PixelPen pen, float x, float y, float z, float radius, int color) {
        var buffer = pen.graphics().bufferSource().getBuffer(RenderType.gui());
        var matrix = pen.graphics().pose().last().pose();
        int lastX = Integer.MIN_VALUE, lastY = Integer.MIN_VALUE;
        for (int i = 0; i < CIRCLE.length; i += 2) {
            if (camera.project(x + CIRCLE[i] * radius, y + CIRCLE[i + 1] * radius, z, projected) == 0) continue;
            int sx = pen.x(projected[0]), sy = pen.y(projected[1]);
            if (sx == lastX && sy == lastY || !pen.touches(sx, sy, sx + 1, sy + 1)) continue;
            lastX = sx;
            lastY = sy;
            PixelEllipse.quad(buffer, matrix, sx, sy, sx + 1, sy + 1, color);
        }
    }

    void trajectory(OrbitCamera camera, PixelPen pen, float x, float y, float z, float tx, float ty, float tz, long millis) {
        float dx = tx - x, dy = ty - y, dz = tz - z;
        float lift = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.8f;
        float phase = millis % 2200 / 2200f;
        var buffer = pen.graphics().bufferSource().getBuffer(RenderType.gui());
        var matrix = pen.graphics().pose().last().pose();
        for (int i = 0; i <= 128; i++) {
            float t = i / 128f;
            if (camera.project(x + t * dx, y + t * dy, z + t * (dz + lift * (1 - t)), projected) == 0) continue;
            int sx = pen.x(projected[0]), sy = pen.y(projected[1]);
            if (!pen.touches(sx, sy, sx + 1, sy + 1)) continue;
            float trail = phase - t;
            int alpha = trail >= 0 && trail < 0.15f ? 255 - (int) (trail * 1200) : 76;
            PixelEllipse.quad(buffer, matrix, sx, sy, sx + 1, sy + 1, alpha << 24 | 0x87F7FF);
        }
        pen.graphics().flush();
    }

    void glow(PixelPen pen, int x, int y, int radius, int color) {
        var buffer = pen.graphics().bufferSource().getBuffer(RenderType.gui());
        var matrix = pen.graphics().pose().last().pose();
        int r = radius * 3;
        for (int row = -r; row <= r; row++) {
            int w = (int) Math.sqrt(r * r - row * row);
            for (int band = 1; band <= 4; band++) {
                int half = w * band / 4;
                int alpha = (int) (12f * (1 - Math.abs(row) / (float) r));
                PixelEllipse.quad(buffer, matrix, x - half, y + row, x + half + 1, y + row + 1, alpha << 24 | color & 0xFFFFFF);
            }
        }
        pen.graphics().flush();
    }
}

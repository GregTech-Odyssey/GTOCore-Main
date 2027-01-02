package com.gtocore.client.screen.starmap.base;

import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.galaxy.OrbitCamera;
import com.gtolib.api.galaxy.ProjectedOrbit;

import com.gregtechceu.gtceu.uipro.view.PlanarView;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Wireless overlay. Sprite positions are separate from connection endpoints during a level-of-detail change. */
@OnlyIn(Dist.CLIENT)
public final class GridProjection {

    private static final float HIDDEN = -65536;
    private static final float RADIUS = 145;
    private final StarGeometry geometry;
    private final StarCatalog catalog;
    private final OrbitCamera camera;
    private final PlanarView canvas;
    private final DeepSky sky = new DeepSky();
    private final ProjectedOrbit ring = new ProjectedOrbit();
    private final float[] point = new float[3];
    private final float[] stars;
    private final int[] starSize;
    private final int earth;
    private float gatewayX, gatewayY;
    private int gatewaySize;
    private float[] xyz = new float[0], x = new float[0], y = new float[0], depth = new float[0];
    private boolean realms;
    private long elapsed, last;

    public GridProjection(StarGeometry geometry, OrbitCamera camera, PlanarView canvas) {
        this.geometry = geometry;
        this.catalog = geometry.catalog();
        this.camera = camera;
        earth = catalog.indexOf(GTODimensions.OVERWORLD);
        this.canvas = canvas;
        stars = new float[catalog.systemCount() * 2];
        starSize = new int[catalog.systemCount()];
    }

    public boolean realms() {
        return realms;
    }

    public void realms(boolean value) {
        realms = value;
    }

    public float coordinate(int body, int axis) {
        return xyz[body * 3 + axis];
    }

    public float x(int body) {
        return x[body];
    }

    public float y(int body) {
        return y[body];
    }

    public boolean remote(int body) {
        return realms != catalog.isRealm(body);
    }

    public void sync() {
        if (x.length != catalog.size()) {
            int n = catalog.size();
            xyz = new float[n * 3];
            x = new float[n];
            y = new float[n];
            depth = new float[n];
        }
        geometry.beginProjection(stars, depth);
        for (int i = 0; i < catalog.bodyCount(); i++) {
            var b = catalog.bodies.get(i);
            var center = catalog.systemPosition(b.system);
            float r = b.stellar ? 0 : catalog.ringRadius(b.system, b.order);
            float moon = b.isMoon() ? Math.max(b.orbitRadius, StarGeometry.MOON_FIRST + b.moon * StarGeometry.MOON_STEP) : 0;
            xyz[3 * i] = center.x() + r * (b.isMoon() ? b.parentCos : b.cos) + moon * b.cos;
            xyz[3 * i + 1] = center.y() + r * (b.isMoon() ? b.parentSin : b.sin) + moon * b.sin;
            xyz[3 * i + 2] = center.z();
        }
        positionRealms();
    }

    private void positionRealms() {
        int count = catalog.realmCount();
        for (int i = 0; i < count; i++) {
            int index = (catalog.bodyCount() + i) * 3;
            double angle = Math.PI * 2 * (i / (double) count + elapsed / 480000.0);
            xyz[index] = RADIUS * (float) Math.sin(angle);
            xyz[index + 1] = -RADIUS * (float) Math.cos(angle);
        }
    }

    public void project(long now, boolean pause) {
        if (realms && !pause && last != 0) {
            elapsed = (elapsed + Math.min(100, now - last)) % 480000;
            positionRealms();
        }
        last = now;
        if (realms && earth >= 0) {
            float scale = camera.project(0, 0, 0, point);
            gatewayX = point[0];
            gatewayY = point[1];
            gatewaySize = scale > 0 ? diameter(30, scale, 12) : 0;
        }
        for (int s = 0; s < starSize.length; s++) {
            var c = catalog.systemPosition(s);
            float scale = realms ? 0 : camera.project(c.x(), c.y(), c.z(), point);
            stars[s * 2] = scale > 0 ? point[0] : HIDDEN;
            stars[s * 2 + 1] = scale > 0 ? point[1] : HIDDEN;
            starSize[s] = scale > 0 ? diameter(24, scale, 8) : 0;
        }
        for (int i = 0; i < x.length; i++) projectBody(i);
        for (int a = 0; a < catalog.anchorCount(); a++) {
            var anchor = catalog.anchors.get(a);
            var pos = catalog.systemPosition(anchor.system);
            float r = catalog.ringRadius(anchor.system, anchor.order);
            float scale = realms ? 0 : camera.project(pos.x() + anchor.cos * r, pos.y() + anchor.sin * r, pos.z(), point);
            geometry.projectAnchor(a, scale > 0.15f ? point[0] : HIDDEN, scale > 0.15f ? point[1] : HIDDEN);
        }
    }

    private void projectBody(int i) {
        if (remote(i)) {
            // A portal has no physical bearing. Give it a stable position on the opposite layer.
            int slot = realms ? catalog.system(i) : i - catalog.bodyCount();
            double angle = (slot + 1) * 2.399963;
            x[i] = canvas.viewportWidth() * (0.5f + (float) Math.cos(angle) * 2);
            y[i] = canvas.viewportHeight() * (0.5f + (float) Math.sin(angle) * 2);
            hide(i);
            return;
        }
        float scale = camera.project(xyz[3 * i], xyz[3 * i + 1], xyz[3 * i + 2], point);
        if (scale == 0) {
            // OrbitCamera leaves the rotated bearing in the output for points behind the near plane.
            float d = Math.max(0.001f, Math.max(Math.abs(point[0]), Math.abs(point[1])));
            x[i] = canvas.viewportWidth() * (0.5f + point[0] * 2 / d);
            y[i] = canvas.viewportHeight() * (0.5f + point[1] * 2 / d);
            hide(i);
            return;
        }
        x[i] = point[0];
        y[i] = point[1];
        depth[i] = point[2];
        boolean moon = catalog.isMoon(i);
        float px = x[i], py = y[i];
        float detail = 1;
        if (!realms && !catalog.isStellar(i)) {
            int system = catalog.system(i);
            px = geometry.starX(system);
            py = geometry.starY(system);
            if (moon) {
                var body = catalog.bodies.get(i);
                var center = catalog.systemPosition(system);
                float r = catalog.ringRadius(system, body.order);
                if (camera.project(center.x() + r * body.parentCos, center.y() + r * body.parentSin, center.z(), point) > 0) {
                    px = point[0];
                    py = point[1];
                }
                detail = OrbitCanvas.smooth(0.18f, 0.52f, scale);
                x[i] = px + (x[i] - px) * detail;
                y[i] = py + (y[i] - py) * detail;
            }
            float spread = OrbitCanvas.smooth(0.018f, 0.075f, scale);
            detail *= spread;
            if (spread < 1 && starSize[system] > 0) {
                x[i] = geometry.starX(system) + (x[i] - geometry.starX(system)) * spread;
                y[i] = geometry.starY(system) + (y[i] - geometry.starY(system)) * spread;
            }
        }
        int size = catalog.isStellar(i) ? starSize[catalog.system(i)] : Math.round(diameter(moon ? 10 : 18, scale, moon ? 5 : 8) * detail);
        if (size < 3) hide(i);
        else geometry.projectBody(i, x[i], y[i], px, py, size);
    }

    private void hide(int body) {
        geometry.projectBody(body, HIDDEN, HIDDEN, HIDDEN, HIDDEN, 0);
    }

    private static int diameter(int size, float scale, int min) {
        return Math.max(min, Math.round(size * Math.min(2.5f, (float) Math.sqrt(scale))));
    }

    public void draw(PixelPen pen, BodyDecorator decorator) {
        if (realms) {
            ring.project(camera, 0, 0, 0, RADIUS, canvas.viewportWidth(), canvas.viewportHeight());
            DeepSky.ring(ring, pen, 0xA9BD85FF);
            if (gatewaySize > 0) pen.sprite(StarSprites.body(catalog, earth), pen.x(gatewayX), pen.y(gatewayY), gatewaySize, StarSprites.NO_TINT);
            return;
        }
        sky.draw(camera, pen);
        for (int s = 0; s < starSize.length; s++) {
            var pos = catalog.systemPosition(s);
            if (camera.span() < 12000) {
                for (int j = 0; j < catalog.ringCount(s); j++) {
                    ring.project(camera, pos.x(), pos.y(), pos.z(), catalog.ringRadius(s, j), canvas.viewportWidth(), canvas.viewportHeight());
                    DeepSky.ring(ring, pen, decorator.orbitColor(s, j, 0x605580AE));
                }
            }
            int size = starSize[s];
            int sx = pen.x(geometry.starX(s)), sy = pen.y(geometry.starY(s));
            if (size == 0 || !pen.touches(sx - size, sy - size, sx + size, sy + size)) continue;
            sky.glow(pen, sx, sy, size / 2, catalog.systemColor(s));
            pen.sprite(StarSprites.system(catalog, s), sx, sy, size, StarSprites.NO_TINT);
            if (size <= 10 || catalog.systemBodyCount(s) == 0) pen.label(catalog.systemName(s), sx, sy + size / 2 + 3, catalog.systemColor(s));
        }
    }

    /** Project the arch apex in the same coordinate space as the bodies, before routing around other lines. */
    public void arch(int a, int b, float[] offset) {
        float dx = xyz[b * 3] - xyz[a * 3], dy = xyz[b * 3 + 1] - xyz[a * 3 + 1], dz = xyz[b * 3 + 2] - xyz[a * 3 + 2];
        float height = 0.2f * (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (camera.project(xyz[a * 3] + dx * 0.5f, xyz[a * 3 + 1] + dy * 0.5f, xyz[a * 3 + 2] + dz * 0.5f + height, point) <= 0) return;
        float limit = Math.min(canvas.viewportWidth(), canvas.viewportHeight()) * 0.22f;
        offset[0] = Math.clamp(point[0] - (x[a] + x[b]) * 0.5f, -limit, limit);
        offset[1] = Math.clamp(point[1] - (y[a] + y[b]) * 0.5f, -limit, limit);
    }

    public int systemAt(float sx, float sy) {
        if (realms && gatewaySize > 0 && Math.abs(sx - gatewayX) <= gatewaySize / 2f && Math.abs(sy - gatewayY) <= gatewaySize / 2f) {
            return catalog.system(earth);
        }
        if (!realms) {
            for (int i = 0; i < starSize.length; i++) {
                float dx = geometry.starX(i) - sx, dy = geometry.starY(i) - sy;
                int r = Math.max(7, starSize[i] / 2);
                if (starSize[i] > 0 && dx * dx + dy * dy <= r * r) return i;
            }
        }
        return -1;
    }

    public int orbitAt(float sx, float sy) {
        if (realms || camera.span() >= 12000) return -1;
        float best = 25;
        int hit = -1;
        for (int i = 0; i < catalog.bodyCount(); i++) {
            if (catalog.isMoon(i) || catalog.isStellar(i) || catalog.orbit(i) == null) continue;
            int s = catalog.system(i);
            var pos = catalog.systemPosition(s);
            ring.project(camera, pos.x(), pos.y(), pos.z(), catalog.ringRadius(s, catalog.order(i)), canvas.viewportWidth(), canvas.viewportHeight());
            float d = ring.distanceSquared(sx, sy);
            if (d < best) {
                best = d;
                hit = i;
            }
        }
        return hit;
    }
}

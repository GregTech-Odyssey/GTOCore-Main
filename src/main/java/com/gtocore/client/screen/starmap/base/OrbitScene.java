package com.gtocore.client.screen.starmap.base;

import com.gtocore.common.data.StarMapDysonSync;

import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.galaxy.OrbitCamera;
import com.gtolib.api.galaxy.ProjectedOrbit;
import com.gtolib.api.galaxy.UniversePosition;

import com.gregtechceu.gtceu.uipro.animation.UIClock;
import com.gregtechceu.gtceu.uipro.canvas.CanvasItem;
import com.gregtechceu.gtceu.uipro.canvas.CanvasLayer;
import com.gregtechceu.gtceu.uipro.canvas.CanvasPainter;
import com.gregtechceu.gtceu.uipro.canvas.CanvasRect;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import it.unimi.dsi.fastutil.ints.IntArrays;
import it.unimi.dsi.fastutil.ints.IntComparator;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.function.IntConsumer;

final class OrbitScene implements CanvasLayer {

    private static final float SYSTEM_SPAN = 12_000;
    private final ProjectedOrbit[][] rings;
    private final ProjectedOrbit moonRing = new ProjectedOrbit();
    @Nullable
    OrbitCanvas.OrbitMap[] orbits;

    private final OrbitCanvas canvas;
    private final OrbitCamera camera;
    private final StarCatalog catalog;
    private final BodyDecorator decorator;
    private final PixelPen pen = new PixelPen();
    private final DysonShell dyson = new DysonShell();
    private final DeepSky sky = new DeepSky();
    private final Node[] nodes;
    private final int[] order;
    private final int[] labels;
    private int labelCount;
    private final IntComparator farFirst;
    private final float[] point = new float[3];
    private final int stars, anchors;
    private int visible;

    OrbitScene(OrbitCanvas canvas, OrbitCamera camera, StarCatalog catalog, BodyDecorator decorator) {
        this.canvas = canvas;
        this.camera = camera;
        this.catalog = catalog;
        this.decorator = decorator;
        stars = catalog.size();
        anchors = stars + catalog.systemCount();
        nodes = new Node[anchors + catalog.anchorCount()];
        order = new int[nodes.length];
        labels = new int[nodes.length * 3];
        farFirst = (a, b) -> Float.compare(nodes[b].depth, nodes[a].depth);
        rings = new ProjectedOrbit[catalog.systemCount()][];
        for (int s = 0; s < catalog.systemCount(); s++) {
            rings[s] = new ProjectedOrbit[catalog.ringCount(s)];
            for (int j = 0; j < rings[s].length; j++) rings[s][j] = new ProjectedOrbit();
            var pos = catalog.systemPosition(s);
            var star = new Node(-1, s, -1, pos.x(), pos.y(), pos.z());
            nodes[stars + s] = star;
            for (int k = 0; k < catalog.systemBodyCount(s); k++) {
                int i = catalog.systemBody(s, k);
                var body = catalog.bodies.get(i);
                if (body.stellar) {
                    star.body = i;
                    nodes[i] = star;
                    continue;
                }
                float ring = catalog.ringRadius(s, body.order);
                float x = pos.x() + (body.isMoon() ? body.parentCos : body.cos) * ring;
                float y = pos.y() + (body.isMoon() ? body.parentSin : body.sin) * ring;
                float moon = body.isMoon() ? Math.max(body.orbitRadius, StarGeometry.MOON_FIRST + body.moon * StarGeometry.MOON_STEP) : 0;
                nodes[i] = new Node(i, -1, -1, x + body.cos * moon, y + body.sin * moon, pos.z());
                nodes[i].moonRadius = moon;
            }
        }
        for (int i = catalog.bodyCount(); i < stars; i++) {
            var pos = UniversePosition.realm(catalog.dimension(i).location());
            nodes[i] = new Node(i, -1, -1, pos.x(), pos.y(), pos.z());
        }
        for (int a = 0; a < catalog.anchorCount(); a++) {
            var anchor = catalog.anchors.get(a);
            var pos = catalog.systemPosition(anchor.system);
            float r = catalog.ringRadius(anchor.system, anchor.order);
            nodes[anchors + a] = new Node(-1, -1, a, pos.x() + r * anchor.cos, pos.y() + r * anchor.sin, pos.z());
        }
    }

    void system(int index, boolean animated) {
        nodes[stars + index].focus(catalog.systemRadius(index) * 1.15f, animated);
    }

    void locate(int body, boolean animated) {
        nodes[body].focus(catalog.isMoon(body) ? 110 : 240, animated);
    }

    void activate(CanvasItem item, IntConsumer select, Runnable close) {
        var node = (Node) item;
        if (node.system >= 0 && (node.body < 0 || !node.detailed())) {
            close.run();
            if (camera.span() <= catalog.systemRadius(node.system) * 1.2f && !node.detailed()) node.focus(240, true);
            else system(node.system, true);
        } else if (node.anchor >= 0) {
            close.run();
            node.focus(180, true);
        } else {
            select.accept(node.body);
        }
    }

    void project() {
        visible = 0;
        for (int i = 0; i < nodes.length; i++) {
            if (i < stars && catalog.isStellar(i)) continue;
            var n = nodes[i];
            float scale = camera.project(n.x, n.y, n.z, point);
            boolean star = n.system >= 0, moon = n.moonRadius > 0;
            if (scale == 0) {
                n.depth = 0;
                continue;
            }
            n.sx = Math.round(point[0]);
            n.sy = Math.round(point[1]);
            n.depth = point[2];
            if (!star && (scale < (moon ? 0.42f : 0.018f) || camera.span() > SYSTEM_SPAN)) continue;
            n.scale = scale;
            int base = star ? 24 : moon ? 10 : 18;
            n.size = Math.max(star ? 10 : moon ? 5 : 7, Math.round(base * Math.min(3, (float) Math.sqrt(scale))));
            if (star && !n.detailed()) n.size = camera.span() > 100_000 ? 6 : 12;
            if (n.sx < -n.size || n.sy < -n.size || n.sx > canvas.viewportWidth() + n.size || n.sy > canvas.viewportHeight() + n.size) continue;
            order[visible++] = i;
        }
        IntArrays.quickSort(order, 0, visible, farFirst);
        if (camera.span() > SYSTEM_SPAN) return;
        for (int s = 0; s < rings.length; s++) {
            var star = nodes[stars + s];
            for (int j = 0; j < rings[s].length; j++) {
                rings[s][j].project(camera, star.x, star.y, star.z, catalog.ringRadius(s, j), canvas.viewportWidth(), canvas.viewportHeight());
            }
        }
    }

    @Override
    @Nullable
    public CanvasItem pick(float x, float y) {
        var node = pickNode(x, y);
        if (node != null || orbits == null || camera.span() > SYSTEM_SPAN) return node;
        float best = 25, closestBody = Float.POSITIVE_INFINITY;
        OrbitCanvas.OrbitMap hit = null;
        for (var orbit : orbits) {
            if (orbit == null) continue;
            int body = orbit.body();
            if (catalog.isMoon(body) || catalog.isStellar(body)) continue;
            float distance = rings[catalog.system(body)][catalog.order(body)].distanceSquared(x, y);
            if (distance > best) continue;
            var target = nodes[body];
            float dx = x - target.sx, dy = y - target.sy;
            float bodyDistance = target.depth == 0 ? Float.POSITIVE_INFINITY : dx * dx + dy * dy;
            if (hit != null && distance == best && bodyDistance >= closestBody) continue;
            hit = orbit;
            best = distance;
            closestBody = bodyDistance;
        }
        return hit;
    }

    void openOrbit(CanvasItem item) {
        if (orbits == null || !(item instanceof Node node) || node.body < 0 || node.body >= orbits.length) return;
        var orbit = orbits[node.body];
        if (orbit != null) orbit.open().run();
    }

    @Nullable
    private Node pickNode(float x, float y) {
        for (int k = visible - 1; k >= 0; k--) {
            var n = nodes[order[k]];
            float dx = x - n.sx, dy = y - n.sy, r = n.size * 0.5f;
            if (dx * dx + dy * dy <= r * r) return n;
        }
        float best = 36;
        Node nearest = null;
        for (int k = visible - 1; k >= 0; k--) {
            var n = nodes[order[k]];
            float dx = x - n.sx, dy = y - n.sy, d = dx * dx + dy * dy;
            if (d < best) {
                nearest = n;
                best = d;
            }
        }
        return nearest;
    }

    float depthAt(float x, float y) {
        var n = pickNode(x, y);
        return n == null ? 0 : n.depth;
    }

    @Override
    public void draw(CanvasPainter painter, @Nullable CanvasItem hovered) {
        painter.flush();
        pen.begin(painter.graphics(), canvas);
        sky.draw(camera, pen);
        var level = Minecraft.getInstance().level;
        var galaxy = level == null ? null : GTODimensions.getGalaxy(level.dimension());
        int launched = level == null ? 0 : StarMapDysonSync.launched(level);
        int highlight = hovered instanceof Node n ? n.body : hovered instanceof OrbitCanvas.OrbitMap orbit ? orbit.body() : -1;
        if (hovered instanceof Node target && catalog.current() >= 0 && target != nodes[catalog.current()]) {
            var here = nodes[catalog.current()];
            if (camera.span() > SYSTEM_SPAN && catalog.focusSystem() >= 0) here = nodes[stars + catalog.focusSystem()];
            if (here != target) sky.trajectory(camera, pen, here.x, here.y, here.z, target.x, target.y, target.z, UIClock.millis());
        }
        if (camera.span() <= SYSTEM_SPAN) {
            for (int s = 0; s < catalog.systemCount(); s++) {
                for (int j = 0; j < catalog.ringCount(s); j++) {
                    boolean lit = catalog.system(highlight) == s && catalog.order(highlight) == j;
                    sky.ring(rings[s][j], pen, lit ? catalog.systemColor(s) : 0x605580AE);
                }
            }
            for (int k = 0; k < visible; k++) {
                var n = nodes[order[k]];
                if (n.moonRadius == 0) continue;
                var body = catalog.bodies.get(n.body);
                moonRing.project(camera, n.x - body.cos * n.moonRadius, n.y - body.sin * n.moonRadius, n.z, n.moonRadius, canvas.viewportWidth(), canvas.viewportHeight());
                sky.ring(moonRing, pen, 0x535891A2);
            }
            pen.graphics().flush();
        }
        for (int k = 0; k < visible; k++) {
            var n = nodes[order[k]];
            int x = pen.x(n.sx), y = pen.y(n.sy), r = n.size / 2;
            boolean selected = n.body >= 0 && decorator.isSelected(n.body);
            if (n.system >= 0) {
                boolean shell = launched > 0 && galaxy != null && catalog.systems.get(n.system).galaxy == galaxy && n.detailed();
                sky.glow(pen, x, y, r, catalog.systemColor(n.system));
                if (shell) {
                    dyson.prepare(launched, UIClock.millis());
                    dyson.draw(pen, x, y, n.size, true);
                }
                boolean locked = orbits == null && !n.detailed() && !catalog.isSystemUnlocked(n.system);
                pen.sprite(StarSprites.system(catalog, n.system), x, y, n.size, locked ? 0xFF88889B : StarSprites.NO_TINT);
                if (locked && camera.span() <= 100_000) pen.marker(StarSprites.MARKER_LOCK, x + r, y - r);
                if (shell) dyson.draw(pen, x, y, n.size, false);
            } else if (n.anchor >= 0) {
                pen.sprite(StarSprites.anchor(catalog, n.anchor), x, y, n.size, decorator.anchorTint(n.anchor));
            } else {
                pen.sprite(StarSprites.body(catalog, n.body), x, y, n.size, decorator.tint(n.body));
            }
            if (n == hovered || selected) pen.outline(x - r - 2, y - r - 2, x + r + 2, y + r + 2, selected ? 0xFFFFFFFF : 0xFF80EEFF);
            if (n.body >= 0 && n.detailed()) decorator.drawAfter(pen.graphics(), n.body, x, y, n.size, n == hovered);
            if (n.body >= 0 && n.body == catalog.current() || camera.span() > SYSTEM_SPAN && n.system >= 0 && n.system == catalog.focusSystem()) pen.marker(StarSprites.MARKER_HERE, x, y - r - 8);
        }
        labelCount = 0;
        if (hovered instanceof Node n) n.label(true);
        for (int k = visible - 1; k >= 0; k--) {
            var n = nodes[order[k]];
            if (n != hovered) n.label(false);
        }
        pen.end();
    }

    private final class Node implements CanvasItem {

        final int system, anchor;
        final float x, y, z;
        final List<Component> systemTip;
        int body, sx, sy, size;
        float depth, scale, moonRadius;

        Node(int body, int system, int anchor, float x, float y, float z) {
            this.body = body;
            this.system = system;
            this.anchor = anchor;
            this.x = x;
            this.y = y;
            this.z = z;
            if (system < 0) {
                systemTip = Collections.emptyList();
            } else {
                var coordinates = Component.literal("X %d   Y %d   Z %d".formatted(Math.round(x), Math.round(y), Math.round(z)));
                var subtitle = decorator.systemSubtitle(system);
                systemTip = subtitle == null ? List.of(catalog.systemName(system), coordinates) : List.of(catalog.systemName(system), coordinates, subtitle);
            }
        }

        void focus(float span, boolean animated) {
            camera.focus(x, y, z, span, UIClock.millis(), animated);
        }

        boolean detailed() {
            return scale >= 0.18f;
        }

        void label(boolean hovered) {
            boolean current = body >= 0 && body == catalog.current();
            boolean lit = hovered || current || body >= 0 && decorator.isSelected(body);
            if (!lit && (system >= 0 ? camera.span() > 100_000 && system != catalog.focusSystem() : scale < (moonRadius > 0 ? 0.85f : 0.055f))) return;
            var name = system >= 0 ? catalog.systemName(system) : anchor >= 0 ? catalog.anchorName(anchor) : catalog.name(body);
            int color = current ? UITheme.MAP_CURRENT : lit ? 0xFFFFFFFF : system >= 0 ? catalog.systemColor(system) :
                    anchor >= 0 ? UITheme.MAP_LABEL_DIM : decorator.labelColor(body, UITheme.MAP_LABEL);
            int top = sy + size / 2 + 4;
            int half = pen.width(name) / 2 + 3;
            for (int i = 0; i < labelCount; i += 3) {
                if (Math.abs(top - labels[i + 2]) < 12 && sx + half > labels[i] && sx - half < labels[i + 1]) return;
            }
            labels[labelCount++] = sx - half;
            labels[labelCount++] = sx + half;
            labels[labelCount++] = top;
            pen.label(name, pen.x(sx), pen.y(top), color);
        }

        @Override
        public CanvasRect bounds() {
            float r = Math.max(6, size * 0.5f);
            return CanvasRect.of(sx - r, sy - r, 2 * r, 2 * r);
        }

        @Override
        public void drawShape(CanvasPainter painter, boolean hovered) {}

        @Override
        public List<Component> tooltip() {
            if (system >= 0 && (!detailed() || body < 0)) return systemTip;
            return anchor >= 0 ? decorator.anchorTooltip(anchor) : decorator.tooltip(body);
        }
    }
}

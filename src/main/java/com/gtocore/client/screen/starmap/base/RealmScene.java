package com.gtocore.client.screen.starmap.base;

import com.gtocore.client.screen.starmap.rocket.RocketLang;

import com.gtolib.api.data.Dimension;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.galaxy.OrbitCamera;
import com.gtolib.api.galaxy.ProjectedOrbit;

import com.gregtechceu.gtceu.uipro.animation.UIClock;
import com.gregtechceu.gtceu.uipro.canvas.CanvasItem;
import com.gregtechceu.gtceu.uipro.canvas.CanvasLayer;
import com.gregtechceu.gtceu.uipro.canvas.CanvasPainter;
import com.gregtechceu.gtceu.uipro.canvas.CanvasRect;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.IntConsumer;

/** An Earth gateway and eight portal slots. Extra maps never displace the named realms. */
final class RealmScene implements CanvasLayer {

    private static final int PAGE_SIZE = 8;
    private static final int SPAN = 148;
    private static final int RADIUS = 112;
    private static final long PERIOD = 8 * 60_000L;
    static final float REVEAL = 0.42f;
    static final float MAX_SPAN = 245;
    private static final int EARTH = 0xFF8FDFFF;

    final OrbitCamera camera = new OrbitCamera();
    private final OrbitCanvas canvas;
    private final StarCatalog catalog;
    private final BodyDecorator decorator;
    private final PixelPen pen = new PixelPen();
    private final float[] point = new float[3];
    private final Portal earth;
    private final Portal[] portals;
    private final Portal[] order = new Portal[PAGE_SIZE + 1];
    private final ProjectedOrbit ring = new ProjectedOrbit();
    private long lastFrame, elapsed;
    private float progress = 1, spread;
    private int count;
    boolean paused;
    private final StarLabels.Placement labels = new StarLabels.Placement(PAGE_SIZE + 1);
    private int start, end;

    RealmScene(OrbitCanvas canvas, StarCatalog catalog, BodyDecorator decorator) {
        this.canvas = canvas;
        this.catalog = catalog;
        this.decorator = decorator;
        camera.rotate(-0.18f, -0.14f);
        earth = new Portal(catalog.indexOf(GTODimensions.OVERWORLD), 0, EARTH, true);
        portals = new Portal[catalog.realmCount()];
        for (int i = 0; i < portals.length; i++) {
            int body = catalog.bodyCount() + i;
            var dim = catalog.dimensionData(body);
            int slot = i % PAGE_SIZE;
            int color = 0xFFB6ADFE;
            if (dim == Dimension.THE_END) {
                slot = 0;
                color = 0xFFCA96FF;
            } else if (dim == Dimension.OTHERSIDE) {
                slot = 2;
                color = 0xFF60DFDC;
            } else if (dim == Dimension.THE_NETHER) {
                slot = 4;
                color = 0xFFFF705F;
            } else if (dim == Dimension.ALFHEIM) {
                slot = 6;
                color = 0xFF8CE9A8;
            } else if (dim == Dimension.ANCIENT_WORLD) {
                slot = 5;
                color = 0xFFFFBF64;
            } else if (dim == Dimension.VOID) {
                slot = 1;
                color = 0xFF9C9BB8;
            } else if (dim == Dimension.FLAT) {
                slot = 7;
                color = 0xFFBDDC83;
            } else if (dim == Dimension.CREATE) {
                slot = 3;
                color = 0xFFEFA772;
            }
            portals[i] = new Portal(body, slot, color, false);
        }
        locate(catalog.current());
    }

    void locate(int body) {
        int page = catalog.isRealm(body) ? (body - catalog.bodyCount()) / PAGE_SIZE : 0;
        start = page * PAGE_SIZE;
        end = Math.min(start + PAGE_SIZE, portals.length);
        camera.focus(0, 0, 0, SPAN, UIClock.millis(), false);
    }

    int pages() {
        return (portals.length + PAGE_SIZE - 1) / PAGE_SIZE;
    }

    int page() {
        return start / PAGE_SIZE;
    }

    void turnPage(int delta) {
        int next = page() + delta;
        if (next >= 0 && next < pages()) locate(catalog.bodyCount() + next * PAGE_SIZE);
    }

    void activate(CanvasItem item, IntConsumer select) {
        if (item == earth) canvas.system(earth.body >= 0 ? catalog.system(earth.body) : 0);
        else select.accept(((Portal) item).body);
    }

    void transition(OrbitScene space, float progress) {
        this.progress = progress;
        int to = earthDiameter(camera.project(0, 0, 0, point));
        int from = space.approachEarth(OrbitCanvas.smooth(0, REVEAL, progress), point);
        earth.size = Math.round(from + (to - from) * OrbitCanvas.smooth(0, 1, progress));
        if (progress < REVEAL) {
            earth.position(point[2]);
        } else {
            camera.approach(0, 0, 0, SPAN, 1 - OrbitCanvas.smooth(REVEAL, 1, progress));
        }
    }

    private static int earthDiameter(float scale) {
        return 2 * Math.clamp(Math.round(19 * (float) Math.sqrt(scale)), 10, 26);
    }

    void project(long now, float progress) {
        this.progress = progress;
        float scale = camera.project(0, 0, 0, point);
        if (progress == 1) earth.size = earthDiameter(scale);
        earth.position(scale == 0 ? 0 : point[2]);
        spread = OrbitCanvas.smooth(REVEAL, 0.96f, progress);
        ring.project(camera, 0, 0, 0, RADIUS * spread, canvas.viewportWidth(), canvas.viewportHeight());
        if (lastFrame != 0 && progress == 1 && !paused && !canvas.holdRing()) elapsed = (elapsed + now - lastFrame) % PERIOD;
        lastFrame = now;
        double angle = elapsed * (2 * Math.PI / PERIOD);
        float sin = (float) Math.sin(angle), cos = (float) Math.cos(angle);
        count = 0;
        if (earth.depth > 0) order[count++] = earth;
        for (int i = start; i < end; i++) {
            var p = portals[i];
            p.project(sin, cos);
            if (p.depth == 0) continue;
            int j = count++;
            while (j > 0 && order[j - 1].depth < p.depth) {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = p;
        }
    }

    @Override
    @Nullable
    public CanvasItem pick(float x, float y) {
        for (int i = count - 1; i >= 0; i--) {
            if (order[i].contains(x, y)) return order[i];
        }
        return null;
    }

    float depthAt(float x, float y) {
        var p = (Portal) pick(x, y);
        return p == null ? 0 : p.depth;
    }

    @Override
    public void draw(CanvasPainter painter, @Nullable CanvasItem hovered) {
        painter.flush();
        pen.begin(painter.graphics(), canvas);
        float tint = OrbitCanvas.smooth(0.28f, 0.78f, progress);
        if (tint > 0) pen.graphics().fillGradient(pen.clipLeft(), pen.clipTop(), pen.clipRight(), pen.clipBottom(),
                Math.round(191 * tint) << 24 | 0x110E28, Math.round(206 * tint) << 24 | 0x081627);
        float phase = (float) UIClock.phase(3200);
        if (progress < REVEAL) {
            earth.draw(null, phase);
            pen.end();
            return;
        }
        if (spread > 0.1f) DeepSky.ring(ring, pen, Math.round(124 * spread) << 24 | 0xAD9DF9);
        for (int i = start; i < end; i++) portals[i].link(phase);
        pen.graphics().flush();
        for (int i = 0; i < count; i++) {
            if (order[i] != earth || spread == 1) order[i].draw(hovered, phase);
        }
        if (spread < 1) earth.draw(hovered, phase);
        labels.clear();
        if (hovered instanceof Portal p) p.label();
        for (int i = count - 1; i >= 0; i--) {
            if (order[i] != hovered) order[i].label();
        }
        pen.end();
    }

    private final class Portal implements CanvasItem {

        final int body, color;
        final float x, y, delay;
        final boolean gateway, linked;
        final Component name;
        @Nullable
        final List<Component> returnTip;
        @Nullable
        StarSprites.Sprite sprite;
        int sx, sy, size;
        float depth, open;

        Portal(int body, int slot, int color, boolean gateway) {
            this.body = body;
            double angle = slot * Math.PI / 4;
            x = (float) Math.sin(angle) * RADIUS;
            y = (float) -Math.cos(angle) * RADIUS;
            delay = slot % 4 * 0.025f;
            this.color = color;
            this.gateway = gateway;
            var dim = gateway ? Dimension.OVERWORLD : catalog.dimensionData(body);
            linked = dim == Dimension.THE_NETHER || dim == Dimension.THE_END || dim == Dimension.ALFHEIM || dim == Dimension.OTHERSIDE;
            if (gateway) {
                name = StarCatalog.planetName(GTODimensions.OVERWORLD);
                returnTip = List.of(name, RocketLang.RETURN_TO_SOL);
            } else {
                var id = catalog.dimension(body).location();
                name = id.getNamespace().equals("gtocore") && id.getPath().startsWith("instance/") ?
                        Component.translatable(RocketLang.INSTANCE, id.getPath().substring(9, Math.min(17, id.getPath().length()))) : catalog.name(body);
                returnTip = null;
            }
        }

        void project(float sin, float cos) {
            open = OrbitCanvas.smooth(REVEAL + delay, 0.925f + delay, progress);
            float scale = camera.project((x * cos - y * sin) * open, (x * sin + y * cos) * open, 0, point);
            float base = Math.clamp(10 * (float) Math.sqrt(scale), 6f, 18f);
            size = scale == 0 ? 0 : 2 * Math.min(18, Math.round(base * (float) Math.sqrt(open * 3 * camera.span() / point[2])));
            position(point[2]);
        }

        void position(float distance) {
            depth = size == 0 ? 0 : distance;
            sx = Math.round(point[0]);
            sy = Math.round(point[1]);
        }

        boolean contains(float mx, float my) {
            float dx = sx - mx, dy = sy - my;
            float r = size * 0.5f + 4;
            return depth > 0 && dx * dx + dy * dy <= r * r;
        }

        void link(float phase) {
            if (!linked || depth == 0 || earth.depth == 0) return;
            var buffer = pen.graphics().bufferSource().getBuffer(RenderType.gui());
            var matrix = pen.graphics().pose().last().pose();
            for (int i = 0; i < 24; i++) {
                float t = i / 24f;
                int px = pen.x(earth.sx + (sx - earth.sx) * t);
                int py = pen.y(earth.sy + (sy - earth.sy) * t);
                float distance = Math.abs(t - phase);
                int alpha = Math.round(open * (60 + 155 * Math.max(0, 1 - Math.min(distance, 1 - distance) * 8)));
                PixelEllipse.quad(buffer, matrix, px, py, px + 1, py + 1, alpha << 24 | color & 0xFFFFFF);
            }
        }

        void draw(@Nullable CanvasItem hovered, float phase) {
            int px = pen.x(sx), py = pen.y(sy), r = size / 2 + 4;
            if (depth == 0 || !pen.touches(px - r, py - r, px + r, py + r)) return;
            boolean selected = body >= 0 && decorator.isSelected(body);
            float power = gateway ? OrbitCanvas.smooth(0.26f, 0.47f, progress) : open;
            pen.ellipse(px, py, r, 1, Math.round(255 * power) << 24 | color & 0xFFFFFF, hovered == this || selected ? 1 : 2);
            int pulse = (int) (phase * 6);
            pen.ellipse(px, py, r + 1 + pulse, 1, Math.round((100 - pulse * 16) * power) << 24 | color & 0xFFFFFF, 3);
            if (sprite == null) {
                if (gateway && body < 0) sprite = StarSprites.planet(Dimension.OVERWORLD.getIcon(), StarGeometry.PLANET_TEXELS);
                else if (!gateway && catalog.dimensionData(body) == null) sprite = StarSprites.planet(Dimension.VOID.getIcon(), StarGeometry.PLANET_TEXELS);
                else sprite = StarSprites.body(catalog, body);
            }
            pen.sprite(sprite, px, py, size, gateway ? StarSprites.NO_TINT : decorator.tint(body));
            if (progress < 0.85f) return;
            if (body >= 0 && catalog.current() == body) pen.marker(StarSprites.MARKER_HERE, px, py - r - 8);
            if (selected || hovered == this) pen.outline(px - r, py - r, px + r, py + r, selected ? 0xFFFFFFFF : 0xFF80EEFF);
        }

        void label() {
            if (depth == 0 || (gateway ? spread : open) < 0.75f) return;
            boolean current = body >= 0 && body == catalog.current();
            int ink = current ? UITheme.MAP_CURRENT : color;
            int half = pen.width(name) / 2 + 3;
            int x = Math.max(half, Math.min(canvas.viewportWidth() - half, sx));
            if (sx < -size || sx > canvas.viewportWidth() + size) return;
            if (!tryLabel(x, sy + size / 2 + 8, half, ink)) {
                tryLabel(x, sy - size / 2 - (current ? 32 : 17), half, ink);
            }
        }

        private boolean tryLabel(int x, int top, int half, int ink) {
            if (top < 1 || top + 10 > canvas.viewportHeight()) return false;
            for (int i = 0; i < count; i++) {
                var other = order[i];
                int r = other.size / 2 + 4;
                if (other != this && Math.abs(x - other.sx) < half + r && Math.abs(top + 4 - other.sy) < r + 5) return false;
            }
            return labels.draw(pen, name, x, top, ink);
        }

        @Override
        public CanvasRect bounds() {
            int r = size / 2 + 4;
            return CanvasRect.of(sx - r, sy - r, r * 2, r * 2);
        }

        @Override
        public void drawShape(CanvasPainter painter, boolean hovered) {}

        @Override
        public List<Component> tooltip() {
            return returnTip != null ? returnTip : decorator.tooltip(body);
        }
    }
}

package com.gtocore.client.screen.starmap.grid;

import com.gtocore.client.screen.starmap.base.PixelPen;
import com.gtocore.client.screen.starmap.base.StarCatalog;
import com.gtocore.common.wireless.energy.map.GridFormat;

import com.gtolib.api.wireless.energy.view.GridView;

import com.gregtechceu.gtceu.uipro.canvas.CanvasItem;
import com.gregtechceu.gtceu.uipro.canvas.CanvasLayer;
import com.gregtechceu.gtceu.uipro.canvas.CanvasPainter;
import com.gregtechceu.gtceu.uipro.canvas.CanvasRect;
import com.gregtechceu.gtceu.uipro.render.UIDraw;
import com.gregtechceu.gtceu.uipro.render.UIText;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;

import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import org.jetbrains.annotations.Nullable;

/** One edge marker per connected remote system, or per realm. Directions are relative to the visible endpoint. */
@OnlyIn(Dist.CLIENT)
final class GridEdgeChips implements CanvasLayer {

    private static final Component[] ARROWS = { Component.literal("◀"), Component.literal("▶"), Component.literal("▲"), Component.literal("▼") };
    private static final int HEIGHT = 23, GAP = 3;
    private static final int PORTAL = 0xFFC28DFF;
    private static final Component GATE = Component.literal("◇");
    private final GridMapClient client;
    private final GridModel model;
    private final StarCatalog catalog;
    private final PixelPen pen;
    private final Chip[] chips = new Chip[GridView.MAX_NODES + 2];
    private final Chip[] byNode = new Chip[GridView.MAX_NODES];
    private final Chip[] systems;
    private final boolean[] outside = new boolean[GridView.MAX_NODES];
    private int count;

    GridEdgeChips(GridMapClient client) {
        this.client = client;
        this.model = client.model();
        this.catalog = client.catalog();
        this.pen = client.pen();
        systems = new Chip[catalog.systemCount()];
        for (int i = 0; i < chips.length; i++) chips[i] = new Chip();
    }

    int edgeOf(@Nullable CanvasItem item) {
        return item instanceof Chip c ? c.body : -1;
    }

    int lineOf(@Nullable CanvasItem item) {
        return item instanceof Chip c ? c.line : -1;
    }

    void prepare() {
        var canvas = client.canvas();
        count = 0;
        java.util.Arrays.fill(systems, null);
        java.util.Arrays.fill(byNode, null);
        for (int n = 0; n < model.nodeCount(); n++) {
            int body = model.body(n);
            if (body < 0) continue;
            float x = model.worldX(body), y = model.worldY(body);
            outside[n] = client.projection().remote(body) || x < canvas.unobstructedLeft() || x > canvas.unobstructedLeft() + canvas.unobstructedWidth() ||
                    y < 0 || y > canvas.viewportHeight() - 30;
            model.endpoint(n, x, y, outside[n]);
        }
        for (int l = 0; l < model.lineCount(); l++) {
            if (!client.links().isShown(l)) continue;
            int a = model.node(model.lineA(l)), b = model.node(model.lineB(l));
            if (outside[a] == outside[b]) continue;
            boolean reverse = outside[a];
            var chip = marker(reverse ? a : b);
            float incoming = reverse ? model.flowAB(l) : model.flowBA(l);
            float outgoing = reverse ? model.flowBA(l) : model.flowAB(l);
            if (chip.line < 0 || incoming + outgoing > chip.peak || client.isEmphasized(l)) {
                chip.line = l;
                chip.peak = client.isEmphasized(l) ? Float.MAX_VALUE : incoming + outgoing;
            }
            chip.incoming += incoming;
            chip.outgoing += outgoing;
        }
        include(client.selected());
        include(catalog.current());
        for (int i = 0; i < count; i++) layout(chips[i], i);
        for (int n = 0; n < model.nodeCount(); n++) {
            var chip = byNode[n];
            if (chip == null) continue;
            int body = model.body(n);
            float x = model.worldX(body), y = model.worldY(body);
            float distance = Math.max(Math.max(canvas.unobstructedLeft() - x, x - canvas.unobstructedLeft() - canvas.unobstructedWidth()),
                    Math.max(-y, y - canvas.viewportHeight() + 30));
            float t = client.projection().remote(body) ? 1 : Math.clamp(distance / 44, 0f, 1f);
            t = t * t * (3 - 2 * t);
            model.endpoint(n, t == 1 ? chip.x : x + (chip.x - x) * t, t == 1 ? chip.y : y + (chip.y - y) * t, true);
        }
    }

    private void include(int body) {
        int node = model.node(body);
        if (node >= 0 && outside[node]) marker(node);
    }

    private Chip marker(int node) {
        if (byNode[node] != null) return byNode[node];
        int body = model.body(node), s = catalog.system(body);
        var chip = s < 0 ? null : systems[s];
        if (chip == null) {
            chip = chips[count++];
            chip.body = body;
            chip.line = -1;
            chip.incoming = chip.outgoing = chip.peak = 0;
            chip.portal = client.projection().remote(body);
            if (s >= 0) systems[s] = chip;
        }
        byNode[node] = chip;
        return chip;
    }

    private void layout(Chip c, int index) {
        var canvas = client.canvas();
        var area = client.obstructions();
        int left = canvas.unobstructedLeft() + GAP;
        int right = left + canvas.unobstructedWidth() - 2 * GAP;
        int bottom = canvas.viewportHeight() - 32;
        float cx = (left + right) * 0.5f, cy = bottom * 0.5f;
        float dx = model.worldX(c.body) - cx, dy = model.worldY(c.body) - cy;
        float ratio = Math.max(0.001f, Math.max(Math.abs(dx) / Math.max(1, cx - left), Math.abs(dy) / Math.max(1, cy)));
        c.x = cx + dx / ratio;
        c.y = cy + dy / ratio;
        c.refresh();
        c.arrow = Math.abs(dx) >= Math.abs(dy) ? dx < 0 ? 0 : 1 : dy < 0 ? 2 : 3;
        c.shown = false;
        if (right - left < c.width || bottom <= HEIGHT + GAP) return;
        int x = Math.clamp(Math.round(c.x) - c.width / 2, left, right - c.width);
        int y = Math.clamp(Math.round(c.y) - HEIGHT / 2, GAP, bottom - HEIGHT);
        for (int step = 0; step < 21; step++) {
            int shift = (step + 1) / 2 * (step % 2 == 0 ? 1 : -1);
            int l = x + (c.arrow >= 2 ? shift * (c.width + GAP) : 0);
            int t = y + (c.arrow < 2 ? shift * (HEIGHT + GAP) : 0);
            if (l < left || t < GAP || l + c.width > right || t + HEIGHT > bottom) continue;
            l += area.left();
            t += area.top();
            if (!area.fits(l, t, l + c.width, t + HEIGHT) || overlaps(l, t, c.width, index)) continue;
            c.left = l;
            c.top = t;
            c.x = l - area.left() + c.width * 0.5f;
            c.y = t - area.top() + HEIGHT * 0.5f;
            c.shown = true;
            break;
        }
    }

    private boolean overlaps(int l, int t, int w, int count) {
        for (int k = 0; k < count; k++) {
            var c = chips[k];
            if (c.shown && Math.abs(t - c.top) < HEIGHT + GAP && l < c.left + c.width + GAP && l + w + GAP > c.left) return true;
        }
        return false;
    }

    @Override
    public void draw(CanvasPainter painter, @Nullable CanvasItem hovered) {
        pen.begin(painter.graphics(), client.canvas());
        for (int i = 0; i < count; i++) {
            var c = chips[i];
            if (!c.shown) continue;
            int color = c == hovered ? UITheme.SELECTION_COLOR : c.portal ? PORTAL : UITheme.MAP_CURRENT;
            UIDraw.bevel(pen.graphics(), c.left, c.top, c.width, HEIGHT, color, color, GridStyle.plate());
            pen.left(c.portal ? GATE : ARROWS[c.arrow], c.left + GAP, c.top + 2, color);
            pen.left(c.name, c.left + 14, c.top + 2, UITheme.MAP_LABEL);
            pen.left(c.rate, c.left + GAP, c.top + 12, color);
        }
        pen.end();
    }

    @Override
    public CanvasItem pick(float x, float y) {
        float sx = client.canvas().viewportX() + x, sy = client.canvas().viewportY() + y;
        for (int i = 0; i < count; i++) {
            var c = chips[i];
            if (c.shown && sx >= c.left && sx < c.left + c.width && sy >= c.top && sy < c.top + HEIGHT) return c;
        }
        return null;
    }

    private final class Chip implements CanvasItem {

        private int body, line, arrow, left, top, width, previous = -1, generation;
        private float x, y, incoming, outgoing, peak, lastIn, lastOut;
        private boolean shown, portal;
        private Component name, rate;

        void refresh() {
            if (previous == body && incoming == lastIn && outgoing == lastOut && generation == UIText.generation()) return;
            previous = body;
            lastIn = incoming;
            lastOut = outgoing;
            generation = UIText.generation();
            int system = catalog.system(body);
            name = system >= 0 ? catalog.systemName(system) : catalog.name(body);
            rate = Component.literal("↓ ").append(GridFormat.power(incoming)).append("  ↑ ").append(GridFormat.power(outgoing));
            width = Math.max(17 + UIText.width(name), 2 * GAP + UIText.width(rate));
        }

        @Override
        public CanvasRect bounds() {
            return CanvasRect.of(0, 0, 0, 0);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawShape(CanvasPainter painter, boolean hovered) {}
    }
}

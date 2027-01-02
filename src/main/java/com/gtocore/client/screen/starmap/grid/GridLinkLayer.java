package com.gtocore.client.screen.starmap.grid;

import com.gtocore.client.screen.starmap.base.PixelPen;

import com.gtolib.api.wireless.energy.view.GridView;

import com.gregtechceu.gtceu.uipro.animation.UIClock;
import com.gregtechceu.gtceu.uipro.canvas.CanvasItem;
import com.gregtechceu.gtceu.uipro.canvas.CanvasLayer;
import com.gregtechceu.gtceu.uipro.canvas.CanvasPainter;
import com.gregtechceu.gtceu.uipro.canvas.CanvasRect;
import com.gregtechceu.gtceu.uipro.render.UISegments;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;

import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

/**
 * 全部线路：按流量分档定粗细与颜色，满载画琥珀色标记，悬停或卡片里悬停的线加粗并加白芯，选中天体时无关线压暗；也负责线路的命中测试。
 */
@OnlyIn(Dist.CLIENT)
final class GridLinkLayer implements CanvasLayer {

    private static final int RANKS = GridStyle.LEVELS + 2;
    private static final int PICK_REACH = 5, TIE = 2;

    private final GridMapClient client;
    private final GridModel model;
    private final PixelPen pen;
    final GridArcs arcs = new GridArcs(GridView.MAX_LINES);
    private final float[] range = new float[2], offset = new float[2];
    private final int[] rank = new int[GridView.MAX_LINES];
    private final LineItem[] items = new LineItem[GridView.MAX_LINES];
    private List<Component> tip = Collections.emptyList();
    private int tipLine = -1, tipStamp = -1;

    GridLinkLayer(GridMapClient client) {
        this.client = client;
        this.model = client.model();
        this.pen = client.pen();
        for (int l = 0; l < items.length; l++) items[l] = new LineItem(l);
    }

    int lineOf(@Nullable CanvasItem item) {
        return item instanceof LineItem line && line.layer() == this ? line.index : -1;
    }

    boolean isStablyShown(int line) {
        if (!model.isPlaced(line)) return false;
        if (model.level(line) != GridStyle.IDLE || client.view().toggles().isIdleLines()) return true;
        int selected = client.selected();
        return selected >= 0 && model.touches(line, selected);
    }

    boolean isShown(int line) {
        if (!model.isPlaced(line)) return false;
        if (model.level(line) != GridStyle.IDLE || client.view().toggles().isIdleLines()) return true;
        int selected = client.selected();
        return selected >= 0 && model.touches(line, selected) || client.isEmphasized(line);
    }

    void prepare() {
        var canvas = client.canvas();
        arcs.begin(canvas.viewportWidth(), canvas.viewportHeight() - 28);
        for (int l = 0; l < model.lineCount(); l++) {
            if (!isShown(l)) continue;
            int a = model.lineA(l), b = model.lineB(l);
            if (model.marked(a) && model.marked(b) || client.projection().remote(a) && client.projection().remote(b)) continue;
            float ax = model.endX(a), ay = model.endY(a), bx = model.endX(b), by = model.endY(b);
            if (!UISegments.clip(ax, ay, bx, by, 0, 0, canvas.viewportWidth(), canvas.viewportHeight(), range)) continue;
            float dx = bx - ax, dy = by - ay;
            offset[0] = 0;
            offset[1] = -Math.min(48, (float) Math.sqrt(dx * dx + dy * dy) * 0.14f);
            if (!model.marked(a) && !model.marked(b)) client.projection().arch(a, b, offset);
            arcs.add(l, ax, ay, bx, by, offset[0], offset[1]);
        }
        arcs.finish(UIClock.millis());
    }

    boolean crosses(int line, int l, int t, int r, int b) {
        if (!arcs.active(line)) return false;
        float ox = client.canvas().viewportX(), oy = client.canvas().viewportY();
        for (int k = 1; k <= GridArcs.STEPS; k++) {
            if (UISegments.clip(ox + arcs.x(line, k - 1), oy + arcs.y(line, k - 1), ox + arcs.x(line, k), oy + arcs.y(line, k),
                    l, t, r, b, range))
                return true;
        }
        return false;
    }

    int width(int line) {
        if (client.isDimmed(line)) return 1;
        return GridStyle.width(model.level(line)) + (client.isEmphasized(line) ? 1 : 0);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void draw(CanvasPainter painter, @Nullable CanvasItem hovered) {
        int count = model.lineCount();
        for (int l = 0; l < count; l++) {
            rank[l] = !arcs.active(l) ? -1 : client.isEmphasized(l) ? RANKS - 1 : client.isDimmed(l) ? 0 : model.level(l) + 1;
        }
        pen.begin(painter.graphics(), client.canvas());
        pen.beginFine();
        for (int r = 0; r < RANKS; r++) {
            for (int l = 0; l < count; l++) {
                if (rank[l] == r) drawLine(l);
            }
        }
        painter.flush();
        pen.endFine();
        pen.end();
    }

    private void drawLine(int line) {
        boolean dimmed = client.isDimmed(line);
        int level = model.level(line), width = width(line);
        boolean portal = client.catalog().isRealm(model.lineA(line)) != client.catalog().isRealm(model.lineB(line));
        int color = dimmed ? UITheme.MAP_LINK_DIM : portal && level != GridStyle.CORE ? 0xFFBD89FF : GridStyle.color(level);
        if (!dimmed) stroke(line, width + 3, 0xAA070B19);
        stroke(line, width, color);
        if (!dimmed && client.isEmphasized(line)) stroke(line, 1, GridStyle.HOVER_CORE);
        else if (!dimmed && level == GridStyle.CORE) stroke(line, 1, UITheme.MAP_LINK_CORE);
    }

    private void stroke(int line, int width, int color) {
        int x = pen.fineX(arcs.x(line, 0)), y = pen.fineY(arcs.y(line, 0));
        for (int k = 1; k <= GridArcs.STEPS; k++) {
            int nx = pen.fineX(arcs.x(line, k)), ny = pen.fineY(arcs.y(line, k));
            pen.fineLine(x, y, nx, ny, width, color);
            x = nx;
            y = ny;
        }
    }

    @Override
    @Nullable
    public CanvasItem pick(float x, float y) {
        var canvas = client.canvas();
        float scale = canvas.scale();
        client.geometry().update(scale);
        float best = Float.MAX_VALUE;
        int found = -1, current = client.hoveredLine();
        for (int l = 0; l < model.lineCount(); l++) {
            if (!isShown(l)) continue;
            float distance = worldDistance(l, x, y) * scale;
            if (distance <= Math.max(width(l), PICK_REACH) && distance < best) {
                best = distance;
                found = l;
            }
        }
        if (current >= 0 && current != found && current < model.lineCount() && isShown(current) &&
                worldDistance(current, x, y) * scale <= Math.min(best + TIE, Math.max(width(current), PICK_REACH))) {
            found = current;
        }
        return found < 0 ? null : items[found];
    }

    float screenDistance(int line, float worldX, float worldY) {
        if (line < 0 || line >= model.lineCount() || !model.isPlaced(line)) return Float.MAX_VALUE;
        return worldDistance(line, worldX, worldY) * client.canvas().scale();
    }

    private float worldDistance(int line, float x, float y) {
        if (!arcs.active(line)) return Float.MAX_VALUE;
        float best = Float.MAX_VALUE;
        for (int i = 1; i <= GridArcs.STEPS; i++) {
            best = Math.min(best, distance(x, y, arcs.x(line, i - 1), arcs.y(line, i - 1), arcs.x(line, i), arcs.y(line, i)));
        }
        return best;
    }

    private static float distance(float px, float py, float ax, float ay, float bx, float by) {
        float dx = bx - ax, dy = by - ay, length = dx * dx + dy * dy;
        float t = length <= 0 ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / length));
        float ex = ax + t * dx - px, ey = ay + t * dy - py;
        return (float) Math.sqrt(ex * ex + ey * ey);
    }

    List<Component> hoverLines(int line) {
        if (line >= model.lineCount() || !model.isPlaced(line)) return Collections.emptyList();
        if (line != tipLine || tipStamp != model.stamp()) {
            tipLine = line;
            tipStamp = model.stamp();
            tip = GridTips.line(client.catalog(), model, line);
        }
        return tip;
    }

    private final class LineItem implements CanvasItem {

        private final int index;

        private LineItem(int index) {
            this.index = index;
        }

        private GridLinkLayer layer() {
            return GridLinkLayer.this;
        }

        @Override
        public CanvasRect bounds() {
            if (index >= model.lineCount() || !model.isPlaced(index)) return CanvasRect.of(0, 0, 0, 0);
            float l = Float.MAX_VALUE, t = Float.MAX_VALUE, r = -Float.MAX_VALUE, b = -Float.MAX_VALUE;
            for (int k = 0; k <= GridArcs.STEPS; k++) {
                l = Math.min(l, arcs.x(index, k));
                t = Math.min(t, arcs.y(index, k));
                r = Math.max(r, arcs.x(index, k));
                b = Math.max(b, arcs.y(index, k));
            }
            return CanvasRect.of(l - PICK_REACH, t - PICK_REACH, r - l + 2 * PICK_REACH, b - t + 2 * PICK_REACH);
        }

        @Override
        public boolean hitTest(float x, float y) {
            return pick(x, y) == this;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawShape(CanvasPainter painter, boolean hovered) {}

        @Override
        public int blockColor() {
            return UITheme.MAP_LINK_MID;
        }
    }
}

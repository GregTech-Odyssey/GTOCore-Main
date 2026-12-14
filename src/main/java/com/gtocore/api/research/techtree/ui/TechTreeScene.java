package com.gtocore.api.research.techtree.ui;

import com.gtocore.api.research.ResearchTag;
import com.gtocore.api.research.TeamResearchSavedData;
import com.gtocore.api.research.techtree.TechNode;
import com.gtocore.api.research.techtree.TechTreeManager;
import com.gtocore.api.research.techtree.TechTreeSavedData;
import com.gtocore.integration.emi.research.TechNodeEmiStack;

import com.gtolib.GTOCore;

import com.gregtechceu.gtceu.uipro.animation.ColorMath;
import com.gregtechceu.gtceu.uipro.animation.UIClock;
import com.gregtechceu.gtceu.uipro.canvas.CanvasGrid;
import com.gregtechceu.gtceu.uipro.canvas.CanvasItem;
import com.gregtechceu.gtceu.uipro.canvas.CanvasLayer;
import com.gregtechceu.gtceu.uipro.canvas.CanvasLod;
import com.gregtechceu.gtceu.uipro.canvas.CanvasPainter;
import com.gregtechceu.gtceu.uipro.canvas.CanvasRect;
import com.gregtechceu.gtceu.uipro.canvas.CanvasRoute;
import com.gregtechceu.gtceu.uipro.canvas.CanvasView;
import com.gregtechceu.gtceu.uipro.canvas.ItemLayer;
import com.gregtechceu.gtceu.uipro.render.UIPixels;
import com.gregtechceu.gtceu.uipro.render.UIText;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import appeng.api.client.AEKeyRendering;
import appeng.api.identity.IdentityKeyIntMap;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * 科技树在画布上的内容（只在客户端建）。
 * 坐标就是 {@link TechTreeLayout} 的布局坐标（世界单位），节点 {@link #NODE_SIZE} 见方；连线的走法由布局算好（{@link TechTreeAutoLayout}）。
 * <p>
 * 节点状态：已解锁、可解锁（静态高亮）、未解锁；另外数据中心正在研究的节点用青色呼吸，全树只有它会动，一眼能找到。
 */
final class TechTreeScene {

    static final int NODE_WIDTH = TechTreeAutoLayout.NODE_WIDTH;
    static final int NODE_HEIGHT = TechTreeAutoLayout.NODE_HEIGHT;
    private static final int HEADER_HEIGHT = 15;
    private static final int FOOTER_HEIGHT = 20;
    private static final int ICON_DRAW_SIZE = 32;
    private static final int PEDESTAL_SIZE = 36;
    private static final int ICON_X_OFFSET = (NODE_WIDTH - ICON_DRAW_SIZE) / 2;
    private static final int ICON_Y_OFFSET = HEADER_HEIGHT + 4;
    private static final int PEDESTAL_X_OFFSET = (NODE_WIDTH - PEDESTAL_SIZE) / 2;
    private static final int PEDESTAL_Y_OFFSET = HEADER_HEIGHT + 2;
    private static final int TAG_ICON_SIZE = 16;
    private static final int TAG_ICON_GAP = 2;
    private static final int MAX_VISIBLE_TAGS = 3;
    private static final Reference2ObjectOpenHashMap<ResearchTag, ResourceLocation> INVERTED_TAG_TEXTURES = new Reference2ObjectOpenHashMap<>();
    private static final float LINE_WIDTH = 2;
    private static final float BORDER_WIDTH = 1;
    private static final float TIER_MARGIN = 20;
    private static final int TIER_HEADER_HEIGHT = 12;
    private static final float TIER_HEADER_WORLD = 12;
    private static final int TIER_CROSS_ARM = 3;

    private TechTreeScene() {}

    static void clearInvertedTagTextures() {
        INVERTED_TAG_TEXTURES.clear();
    }

    @OnlyIn(Dist.CLIENT)
    private static ResourceLocation invertedTagTexture(ResearchTag tag, ResourceLocation fallback) {
        var cached = INVERTED_TAG_TEXTURES.get(tag);
        if (cached != null) return cached;
        var mc = Minecraft.getInstance();
        var resource = mc.getResourceManager().getResource(fallback).orElse(null);
        if (resource == null) {
            INVERTED_TAG_TEXTURES.put(tag, fallback);
            return fallback;
        }
        try (var stream = resource.open()) {
            var image = NativeImage.read(stream);
            int width = image.getWidth(), height = image.getHeight();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int px = image.getPixelRGBA(x, y);
                    if ((px >>> 24) != 0) {
                        image.setPixelRGBA(x, y, (px & 0xFF000000) | (~px & 0x00FFFFFF));
                    }
                }
            }
            var dynamicId = GTOCore.id("dynamic/researchtag_inv/" + tag.getName());
            mc.getTextureManager().register(dynamicId, new DynamicTexture(image));
            INVERTED_TAG_TEXTURES.put(tag, dynamicId);
            return dynamicId;
        } catch (IOException ignored) {
            INVERTED_TAG_TEXTURES.put(tag, fallback);
            return fallback;
        }
    }

    /** 节点在世界坐标里的范围。 */
    static CanvasRect nodeRect(TechTreeManager manager, TechNode node) {
        var layout = manager.getLayout();
        return CanvasRect.of(layout.getX(node), layout.getY(node), NODE_WIDTH, NODE_HEIGHT);
    }

    /** 往画布里加这棵树的三层内容（{@link CanvasView#setScene} 的回调，只在客户端执行）。 */
    static void build(CanvasView canvas, TechTreeView view) {
        var manager = view.getManager();
        var layout = manager.getLayout();
        var nodes = layout.orderedNodes();
        var indices = new IdentityKeyIntMap<TechNode>(nodes.size());
        indices.defaultReturnValue(-1);
        var items = new ItemLayer<NodeItem>();
        for (int i = 0; i < nodes.size(); i++) {
            var node = nodes.get(i);
            indices.put(node, i);
            items.add(new NodeItem(view, node, i, TechTreeView.encodeNode(node), nodeRect(manager, node)));
        }
        for (var item : items.items()) item.resolvePrerequisites(indices);
        var tiers = new TierBands(canvas, layout, items.bounds());
        canvas.addLayer(tiers.bands);
        canvas.addLayer(new EdgeLayer(view, layout, indices));
        canvas.addLayer(items);
        canvas.addLayer(tiers.headers);
    }

    // ==================== 数据等级分区 ====================

    /** 数据等级分区：整个画布按等级切成竖向色带（首尾两条延伸到无穷），深浅交替；标题条始终贴在视口顶部，文字按 1 倍像素画。 */
    private static final class TierBands {

        private final CanvasView canvas;
        private final List<TechTreeLayout.TierRegion> regions;
        private final float[] separators;
        private final Component[] labels;
        private final Component[] shortLabels;
        @Nullable
        private final CanvasRect bounds;

        private TierBands(CanvasView canvas, TechTreeLayout layout, @Nullable CanvasRect nodes) {
            this.canvas = canvas;
            this.regions = layout.tierRegions();
            int count = regions.size();
            this.separators = new float[Math.max(0, count - 1)];
            for (int i = 0; i < separators.length; i++) separators[i] = layout.tierSeparators().getInt(i);
            this.labels = new Component[count];
            this.shortLabels = new Component[count];
            for (int i = 0; i < count; i++) {
                String tier = Integer.toString(regions.get(i).tier());
                labels[i] = Component.translatable(TechNodeDetails.TIER).append(" " + tier);
                shortLabels[i] = Component.literal(tier);
            }
            this.bounds = nodes == null || count < 2 ? null :
                    CanvasRect.of(nodes.x(), nodes.y() - TIER_MARGIN - TIER_HEADER_WORLD, nodes.width(), nodes.height() + 2 * TIER_MARGIN + TIER_HEADER_WORLD);
        }

        @OnlyIn(Dist.CLIENT)
        private void toScreen(CanvasPainter painter) {
            float scale = painter.scale();
            var view = canvas.visibleRect();
            var pose = painter.graphics().pose();
            pose.scale(1 / scale, 1 / scale, 1);
            pose.translate(-UIPixels.snap(canvas.viewportX() - view.x() * scale), -UIPixels.snap(canvas.viewportY() - view.y() * scale), 0);
        }

        private boolean shown() {
            return bounds != null;
        }

        private int[] laneEdges(float scale, CanvasRect view, int vx, int vw) {
            int count = regions.size();
            int[] xs = new int[count + 1];
            xs[0] = vx;
            xs[count] = vx + vw;
            for (int i = 1; i < count; i++) xs[i] = Mth.clamp(Math.round(vx + (separators[i - 1] - view.x()) * scale), vx, vx + vw);
            return xs;
        }

        private final CanvasLayer bands = new CanvasLayer() {

            @Override
            @OnlyIn(Dist.CLIENT)
            public void draw(CanvasPainter painter, @Nullable CanvasItem hovered) {
                var style = TechTreeStyle.get();
                var pose = painter.graphics().pose();
                var view = canvas.visibleRect();
                int vx = canvas.viewportX(), vy = canvas.viewportY(), vw = canvas.viewportWidth(), vh = canvas.viewportHeight();
                painter.flush();
                pose.pushPose();
                toScreen(painter);
                if (shown()) {
                    int[] xs = laneEdges(painter.scale(), view, vx, vw);
                    for (int i = 0; i < regions.size(); i++) {
                        painter.fill(xs[i], vy, xs[i + 1], vy + vh, (i & 1) == 0 ? style.tierBandEven : style.tierBandOdd);
                    }
                    painter.flush();
                }
                Backdrop.draw(painter, style, view, vx, vy, vw, vh);
                pose.popPose();
            }

            @Override
            @Nullable
            public CanvasRect bounds() {
                return bounds;
            }
        };

        private final CanvasLayer headers = new CanvasLayer() {

            @Override
            @OnlyIn(Dist.CLIENT)
            public void draw(CanvasPainter painter, @Nullable CanvasItem hovered) {
                if (!shown()) return;
                var style = TechTreeStyle.get();
                var graphics = painter.graphics();
                var pose = graphics.pose();
                var font = Minecraft.getInstance().font;
                int vx = canvas.viewportX(), vy = canvas.viewportY(), vw = canvas.viewportWidth(), visibleRight = vx + canvas.unobstructedWidth();
                painter.flush();
                pose.pushPose();
                toScreen(painter);
                int count = regions.size();
                int[] xs = laneEdges(painter.scale(), canvas.visibleRect(), vx, vw);
                for (int i = 0; i < count; i++) {
                    painter.fill(xs[i], vy, xs[i + 1], vy + TIER_HEADER_HEIGHT, (i & 1) == 0 ? style.tierHeaderEven : style.tierHeaderOdd);
                    if (i > 0 && xs[i] > vx && xs[i] < vx + vw) painter.fill(xs[i], vy, xs[i] + 1, vy + TIER_HEADER_HEIGHT - 1, style.tierHeaderDivider);
                }
                painter.fill(vx, vy + TIER_HEADER_HEIGHT - 1, vx + vw, vy + TIER_HEADER_HEIGHT, style.tierHeaderShade);
                painter.flush();
                boolean first = true;
                for (int i = 0; i < count; i++) {
                    int left = xs[i] + 1, right = Math.min(xs[i + 1] - 1, visibleRight);
                    if (right - left < 4) continue;
                    var label = first && font.width(labels[i]) + 4 <= right - left ? labels[i] : shortLabels[i];
                    first = false;
                    int textWidth = font.width(label);
                    if (textWidth + 2 > right - left) continue;
                    UIText.drawLeft(graphics, label, left + (right - left - textWidth + 1) / 2, UIText.centerY(vy, TIER_HEADER_HEIGHT), style.tierHeaderText);
                }
                pose.popPose();
            }
        };
    }

    /** 背景几何网格：两级大格（细格不画）的线与交点十字，都比底色亮；依赖连线比底色暗，两者不会混。 */
    private static final class Backdrop {

        private static final int MAX_CROSSES = 4096;
        @Nullable
        private static TechTreeStyle gridStyle;
        @Nullable
        private static CanvasGrid grid;

        @OnlyIn(Dist.CLIENT)
        static void draw(CanvasPainter painter, TechTreeStyle style, CanvasRect view, int vx, int vy, int vw, int vh) {
            if (gridStyle != style || grid == null) {
                gridStyle = style;
                grid = new CanvasGrid(UISizes.CANVAS_GRID_SIZE, UISizes.CANVAS_GRID_MIN_PIXELS, 4, style.gridLine & 0xFFFFFF, style.gridLine);
            }
            float scale = painter.scale(), ox = view.x(), oy = view.y();
            grid.draw(painter, scale, ox, oy, vx, vy, vw, vh);
            int lineAlpha = Math.max(1, style.gridLine >>> 24), crossAlpha = style.gridCross >>> 24;
            for (var level : grid.levels(scale)) {
                int alpha = crossAlpha * (level.color() >>> 24) / lineAlpha;
                if (alpha <= 0) continue;
                int color = alpha << 24 | (style.gridCross & 0xFFFFFF);
                float cell = level.cellSize();
                long firstX = (long) Math.floor(ox / cell), lastX = (long) Math.ceil((ox + view.width()) / cell);
                long firstY = (long) Math.floor(oy / cell), lastY = (long) Math.ceil((oy + view.height()) / cell);
                if ((lastX - firstX + 1) * (lastY - firstY + 1) > MAX_CROSSES) continue;
                int skip = level.skipEvery();
                for (long i = firstX; i <= lastX; i++) {
                    float sx = UIPixels.snap(vx + (i * cell - ox) * scale);
                    if (sx - TIER_CROSS_ARM < vx || sx + TIER_CROSS_ARM >= vx + vw) continue;
                    for (long j = firstY; j <= lastY; j++) {
                        if (skip > 0 && Math.floorMod(i, skip) == 0 && Math.floorMod(j, skip) == 0) continue;
                        float sy = UIPixels.snap(vy + (j * cell - oy) * scale);
                        if (sy - TIER_CROSS_ARM < vy || sy + TIER_CROSS_ARM >= vy + vh) continue;
                        painter.fill(sx - TIER_CROSS_ARM, sy, sx, sy + 1, color);
                        painter.fill(sx + 1, sy, sx + 1 + TIER_CROSS_ARM, sy + 1, color);
                        painter.fill(sx, sy - TIER_CROSS_ARM, sx + 1, sy + 1 + TIER_CROSS_ARM, color);
                    }
                }
            }
            painter.flush();
        }
    }

    // ==================== 依赖连线 ====================

    /** 一条依赖：前置、节点在本树里的序号，折线（布局算好），与包围盒。 */
    private record Edge(int from, int to, float[] points, CanvasRect bounds) {}

    /**
     * 依赖连线。同一节点发出（或汇入同一节点）的线合用一段轨道，重叠的部分后画的盖住先画的：
     * 按颜色的重要程度排序后画（未满足 → 前置已解锁 → 可解锁 → 已解锁），状态变了才重排。
     * 悬停节点与选中节点（打开着详情的）的依赖呼吸高亮，最后画。
     */
    private static final class EdgeLayer implements CanvasLayer {

        private final TechTreeView view;
        private final Reference2IntOpenHashMap<TechNode> indices;
        private final Edge[] edges;
        /// 按绘制顺序排好的连线，及排序时的状态快照
        private final Edge[] drawOrder;
        @Nullable
        private Object orderStates;
        @Nullable
        private final CanvasRect bounds;

        private EdgeLayer(TechTreeView view, TechTreeLayout layout, Reference2IntOpenHashMap<TechNode> indices) {
            this.view = view;
            this.indices = indices;
            var routed = layout.edges();
            this.edges = new Edge[routed.size()];
            CanvasRect union = null;
            for (int i = 0; i < edges.length; i++) {
                var edge = routed.get(i);
                var bounds = CanvasRoute.bounds(edge.points(), LINE_WIDTH);
                edges[i] = new Edge(indices.getInt(edge.from()), indices.getInt(edge.to()), edge.points(), bounds);
                union = CanvasRect.union(union, bounds);
            }
            this.drawOrder = edges.clone();
            this.bounds = union;
        }

        @Override
        @Nullable
        public CanvasRect bounds() {
            return bounds;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void draw(CanvasPainter painter, @Nullable CanvasItem hovered) {
            var states = view.statesSnapshot();
            if (states != orderStates) {
                orderStates = states;
                Arrays.sort(drawOrder, (a, b) -> Integer.compare(priority(a), priority(b)));
            }
            int hoveredIndex = hovered instanceof NodeItem item ? item.index : -1;
            var selected = view.selectedNode();
            int selectedIndex = selected == null ? -1 : indices.getInt(selected);
            for (var edge : drawOrder) {
                if (edge.to != hoveredIndex && edge.to != selectedIndex && painter.isVisible(edge.bounds)) painter.path(edge.points, LINE_WIDTH, color(edge, false));
            }
            if (hoveredIndex < 0 && selectedIndex < 0) return;
            for (var edge : drawOrder) {
                if ((edge.to == hoveredIndex || edge.to == selectedIndex) && painter.isVisible(edge.bounds)) painter.path(edge.points, LINE_WIDTH, color(edge, true));
            }
        }

        /** 绘制先后：越重要越靠后（盖在合用的轨道上）。 */
        private int priority(Edge edge) {
            byte from = view.state(edge.from), to = view.state(edge.to);
            if (to == TechTreeView.UNLOCKED) return 3;
            if (to == TechTreeView.AVAILABLE && from == TechTreeView.UNLOCKED) return 2;
            return from == TechTreeView.UNLOCKED ? 1 : 0;
        }

        private int color(Edge edge, boolean highlighted) {
            var style = TechTreeStyle.get();
            int color = switch (priority(edge)) {
                case 3 -> style.unlockedDependencyLine;
                case 2 -> style.availableDependencyLine;
                case 1 -> style.prerequisiteUnlockedDependencyLine;
                default -> style.defaultDependencyLine;
            };
            return highlighted ? UIClock.mix(style.hoveredDependencyLineColor, color) : color;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawMinimap(CanvasPainter painter) {
            for (var edge : edges) painter.path(edge.points, LINE_WIDTH * 2, TechTreeStyle.get().defaultDependencyLine);
        }
    }

    // ==================== 节点 ====================

    /** 一个节点：状态色底、1 像素边框、图标；未解锁的图标蒙一层灰；正在研究的呼吸；前置被悬停节点依赖时边框呼吸高亮。 */
    static final class NodeItem implements CanvasItem {

        private final TechTreeView view;
        private final TechNode node;
        private final int index;
        private final int code;
        private final CanvasRect rect;
        private final CanvasRect pedestalRect;
        @Nullable
        private final String cwuLabel;
        private final ResearchTag[] requiredTags;
        private final ResourceLocation[] requiredTagTextures;
        private final long[] requiredTagAmounts;
        @Nullable
        private final String extraTagsLabel;
        @Nullable
        private String fittedTitle;
        private int extraTagsWidth = -1;
        /// 各前置在本树里的序号（别的树的为 -1）
        private int[] prerequisiteIndices = new int[0];
        /// 悬停提示的缓存键：节点状态快照（服务端下发，内容变了才换对象）、客户端解锁数据的修改计数、是否正在研究
        @Nullable
        private Object tooltipStates;
        private int tooltipModCount = -1;
        private boolean tooltipResearching;
        private List<Component> tooltip = List.of();

        private NodeItem(TechTreeView view, TechNode node, int index, int code, CanvasRect rect) {
            this.view = view;
            this.node = node;
            this.index = index;
            this.code = code;
            this.rect = rect;
            this.pedestalRect = CanvasRect.of(rect.x() + PEDESTAL_X_OFFSET, rect.y() + PEDESTAL_Y_OFFSET, PEDESTAL_SIZE, PEDESTAL_SIZE);
            var req = node.getRequirements();
            long cwu = req == null ? 0L : req.getCwuNeeded();
            this.cwuLabel = cwu > 0L ? FormattingUtil.formatNumberReadable(cwu) + " CWU" : null;
            if (req == null || req.getMaterialNeeded().isEmpty()) {
                this.requiredTags = new ResearchTag[0];
                this.requiredTagTextures = new ResourceLocation[0];
                this.requiredTagAmounts = new long[0];
                this.extraTagsLabel = null;
            } else {
                var sorted = new ArrayList<>(req.getMaterialNeeded().keySet());
                sorted.sort(Comparator.comparing(ResearchTag::getName));
                int shown = Math.min(sorted.size(), MAX_VISIBLE_TAGS);
                this.requiredTags = new ResearchTag[shown];
                this.requiredTagTextures = new ResourceLocation[shown];
                this.requiredTagAmounts = new long[shown];
                for (int i = 0; i < shown; i++) {
                    var tag = sorted.get(i);
                    this.requiredTags[i] = tag;
                    this.requiredTagTextures[i] = GTOCore.id("textures/gui/researchtags/" + tag.getName() + ".png");
                    this.requiredTagAmounts[i] = req.getMaterialNeeded().getLong(tag);
                }
                int extra = sorted.size() - shown;
                this.extraTagsLabel = extra > 0 ? "+" + extra : null;
            }
        }

        TechNode node() {
            return node;
        }

        private void resolvePrerequisites(IdentityKeyIntMap<TechNode> indices) {
            prerequisiteIndices = new int[node.prerequisites.size()];
            for (int i = 0; i < prerequisiteIndices.length; i++) prerequisiteIndices[i] = indices.getInt(node.prerequisites.get(i));
        }

        @Override
        public CanvasRect bounds() {
            return rect;
        }

        /** 数据中心正在研究它（还没解锁）。 */
        private boolean isResearching() {
            return view.isResearching(code) && view.state(index) != TechTreeView.UNLOCKED;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawShape(CanvasPainter painter, boolean hovered) {
            var style = TechTreeStyle.get();
            byte state = view.state(index);
            int fill, border;
            if (isResearching()) {
                float t = UIClock.pulse();
                fill = ColorMath.lerp(style.researchingNodeFillLow, style.researchingNodeFillHigh, t);
                border = ColorMath.lerp(style.researchingNodeBorderLow, style.researchingNodeBorderHigh, t);
            } else {
                switch (state) {
                    case TechTreeView.UNLOCKED -> {
                        fill = style.unlockedNodeFill;
                        border = style.unlockedNodeBorder;
                    }
                    case TechTreeView.AVAILABLE -> {
                        fill = style.availableNodeFill;
                        border = style.availableNodeBorder;
                    }
                    default -> {
                        fill = style.lockedNodeFill;
                        border = style.lockedNodeBorder;
                    }
                }
            }
            // 悬停或选中节点的前置：边框与高亮的连线一起呼吸
            var selected = view.selectedNode();
            if ((painter.hovered() instanceof NodeItem other && other != this && other.node.prerequisites.contains(node)) ||
                    (selected != null && selected != node && selected.prerequisites.contains(node))) {
                border = UIClock.mix(style.hoveredDependencyLineColor, border);
            }
            painter.fill(rect, fill);
            float x0 = rect.x(), y0 = rect.y(), x1 = x0 + NODE_WIDTH, y1 = y0 + NODE_HEIGHT;
            float headerBottom = y0 + HEADER_HEIGHT;
            float footerTop = y1 - FOOTER_HEIGHT;
            painter.fill(x0 + 1, y0 + 1, x1 - 1, headerBottom, style.cardHeaderOverlay);
            painter.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, style.cardBevelLight);
            painter.fill(x0 + 1, headerBottom, x1 - 1, headerBottom + 1, style.cardDivider);
            painter.fill(pedestalRect, style.cardIconPedestal);
            painter.fill(x0 + 1, footerTop - 1, x1 - 1, footerTop, style.cardDivider);
            painter.fill(x0 + 1, footerTop, x1 - 1, y1 - 1, style.cardFooterFill);
            painter.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, style.cardBevelDark);

            var player = view.player();
            var ctx = player == null ? null : TeamResearchSavedData.getOrCreateContext(player);
            var req = node.getRequirements();

            if (state != TechTreeView.UNLOCKED && req != null && req.getCwuNeeded() > 0L) {
                long acc = ctx == null ? 0L : ctx.techNodeAccCWU().getLong(node);
                boolean eurekaDone = ctx != null && req.getEureka() != null && ctx.hasScanned(req.getEureka());
                float accRatio = Mth.clamp((float) acc / req.getCwuNeeded(), 0f, 1f);
                float bonusRatio = eurekaDone ? Mth.clamp(req.getEurekaProgress(), 0f, 1f - accRatio) : 0f;
                if (accRatio > 0f || bonusRatio > 0f || isResearching()) {
                    float barX0 = x0 + 2, barX1 = x1 - 2, barY0 = footerTop - 4, barY1 = footerTop - 1;
                    float barW = barX1 - barX0;
                    painter.fill(barX0, barY0, barX1, barY1, style.cardProgressTrack);
                    if (accRatio > 0f) painter.fill(barX0, barY0, barX0 + barW * accRatio, barY1, style.cwuBarFill);
                    if (bonusRatio > 0f) painter.fill(barX0 + barW * accRatio, barY0, barX0 + barW * (accRatio + bonusRatio), barY1, style.cardEurekaDone);
                }
            }

            if (requiredTags.length > 0) {
                float lineY = footerTop + 1 + TAG_ICON_SIZE;
                float cursorX = x1 - 4;
                for (int i = requiredTags.length - 1; i >= 0; i--) {
                    boolean met = state == TechTreeView.UNLOCKED || (ctx != null && ctx.researchPoints().getOrDefault(requiredTags[i], 0L) >= requiredTagAmounts[i]);
                    float ix = cursorX - TAG_ICON_SIZE;
                    painter.fill(ix, lineY, cursorX, lineY + 1, met ? style.cardTagMet : style.cardTagUnmet);
                    cursorX = ix - TAG_ICON_GAP;
                }
            }

            painter.outline(rect, BORDER_WIDTH, border);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawContent(CanvasPainter painter, boolean hovered) {
            if (painter.lod() != CanvasLod.FULL) return;
            var graphics = painter.graphics();
            var mc = Minecraft.getInstance();
            var font = mc.font;
            var style = TechTreeStyle.get();
            int x0 = (int) rect.x(), y0 = (int) rect.y();

            if (fittedTitle == null) {
                fittedTitle = UIText.fit(node.getDisplayName().getString(), NODE_WIDTH - 8);
                if (extraTagsLabel != null) extraTagsWidth = font.width(extraTagsLabel);
            }
            int titleY = UIText.centerY(y0 + 1, HEADER_HEIGHT - 1);
            graphics.drawString(font, fittedTitle, x0 + 4, titleY, style.cardTitleText, false);

            int ix = x0 + ICON_X_OFFSET, iy = y0 + ICON_Y_OFFSET;
            if (node.icon != null) {
                var pose = graphics.pose();
                pose.pushPose();
                pose.translate(ix, iy, 0);
                pose.scale(2f, 2f, 1f);
                AEKeyRendering.drawInGui(mc, graphics, 0, 0, node.icon);
                pose.popPose();
            } else {
                graphics.drawString(font, "?", ix + 13, iy + 12, style.nodeIconFallback, false);
            }

            int footerTop = y0 + NODE_HEIGHT - FOOTER_HEIGHT;
            int footerTextY = UIText.centerY(footerTop, FOOTER_HEIGHT - 1);
            if (cwuLabel != null) {
                graphics.drawString(font, cwuLabel, x0 + 5, footerTextY, style.cardFooterCwuText, false);
            }
            if (requiredTags.length > 0) {
                byte state = view.state(index);
                var player = view.player();
                var ctx = player == null ? null : TeamResearchSavedData.getOrCreateContext(player);
                int iconY = footerTop + 1;
                int cursorX = x0 + NODE_WIDTH - 4;
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                for (int i = requiredTags.length - 1; i >= 0; i--) {
                    boolean met = state == TechTreeView.UNLOCKED || (ctx != null && ctx.researchPoints().getOrDefault(requiredTags[i], 0L) >= requiredTagAmounts[i]);
                    int tx = cursorX - TAG_ICON_SIZE;
                    var tex = invertedTagTexture(requiredTags[i], requiredTagTextures[i]);
                    if (!met) RenderSystem.setShaderColor(0.70f, 0.70f, 0.70f, 0.92f);
                    graphics.blit(tex, tx, iconY, 0, 0, TAG_ICON_SIZE, TAG_ICON_SIZE, TAG_ICON_SIZE, TAG_ICON_SIZE);
                    if (!met) RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
                    cursorX = tx - TAG_ICON_GAP;
                }
                if (extraTagsLabel != null && extraTagsWidth > 0) {
                    graphics.drawString(font, extraTagsLabel, cursorX - extraTagsWidth + 1, footerTextY, style.cardFooterText, false);
                }
            }
        }

        /** 未解锁的图标蒙一层灰、悬停提亮（所有节点的蒙层抬到图标之上一次提交）。 */
        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawOverlay(CanvasPainter painter, boolean hovered) {
            if (painter.lod() != CanvasLod.FULL) return;
            var style = TechTreeStyle.get();
            if (view.state(index) == TechTreeView.LOCKED && !isResearching()) {
                painter.fill(pedestalRect, style.lockedNodeOverlay);
            }
            if (hovered) {
                painter.fill(rect.inflate(-painter.atLeastPixel(BORDER_WIDTH)), style.nodeHoverOverlay);
            }
        }

        @Override
        public int blockColor() {
            var style = TechTreeStyle.get();
            if (isResearching()) return style.researchingNodeBorderHigh;
            return switch (view.state(index)) {
                case TechTreeView.UNLOCKED -> style.unlockedNodeBorder;
                case TechTreeView.AVAILABLE -> style.availableNodeBorder;
                default -> style.lockedNodeBorder;
            };
        }

        @Override
        public boolean isSelected() {
            return view.isSelected(code);
        }

        @Override
        public List<Component> tooltip() {
            var states = view.statesSnapshot();
            int modCount = TechTreeSavedData.getModCount();
            boolean researching = isResearching();
            if (states != tooltipStates || modCount != tooltipModCount || researching != tooltipResearching) {
                tooltipStates = states;
                tooltipModCount = modCount;
                tooltipResearching = researching;
                tooltip = createTooltip(view.state(index), researching);
            }
            return tooltip;
        }

        private List<Component> createTooltip(byte state, boolean researching) {
            var style = TechTreeStyle.get();
            var lines = new ArrayList<Component>(5 + node.prerequisites.size());
            int stateColor = TechTreeView.stateTooltipColor(state);
            lines.add(node.getDisplayName().withStyle(s -> s.withColor(stateColor)));
            var desc = node.desc();
            if (desc != null) lines.add(desc.withStyle(s -> s.withColor(style.tooltipDescription)));
            lines.add(Component.translatable(TechTreeView.stateKey(state)).withStyle(s -> s.withColor(stateColor)));
            if (researching) lines.add(Component.translatable(TechTreeView.STATUS_RESEARCHING).withStyle(s -> s.withColor(style.tooltipResearching)));
            if (!node.prerequisites.isEmpty()) {
                lines.add(Component.translatable(TechTreeView.PREREQUISITES).withStyle(s -> s.withColor(style.tooltipPrerequisites)));
                var player = view.player();
                var team = player == null ? null : TechTreeSavedData.getTeamUUID(player);
                for (int i = 0; i < prerequisiteIndices.length; i++) {
                    var prerequisite = node.prerequisites.get(i);
                    // 本树的前置用服务端下发的状态；别的树的前置只能看客户端的解锁数据
                    boolean unlocked = prerequisiteIndices[i] >= 0 ? view.state(prerequisiteIndices[i]) == TechTreeView.UNLOCKED :
                            team != null && TechTreeSavedData.isUnlocked(team, prerequisite);
                    var line = Component.literal(unlocked ? " ✔ " : " ✘ ").append(prerequisite.getDisplayName());
                    if (prerequisite.getManager() != node.getManager()) {
                        line.append(" (").append(TechTreeManager.getTreeName(prerequisite.getManager())).append(")");
                    }
                    lines.add(line.withStyle(s -> s.withColor(unlocked ? style.tooltipUnlocked : style.tooltipLocked)));
                }
            }
            lines.add(TechTreeView.CLICK_FOR_DETAILS.copy().withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }

        @Override
        @Nullable
        public Object ingredient() {
            return new TechNodeEmiStack(node);
        }
    }
}

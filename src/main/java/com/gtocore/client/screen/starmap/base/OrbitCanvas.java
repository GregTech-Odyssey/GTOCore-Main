package com.gtocore.client.screen.starmap.base;

import com.gtocore.client.screen.starmap.rocket.RocketLang;

import com.gtolib.api.galaxy.OrbitCamera;
import com.gtolib.api.galaxy.client.DestinationPanel;

import com.gregtechceu.gtceu.api.gui.GuiTextures;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.animation.UIClock;
import com.gregtechceu.gtceu.uipro.canvas.CanvasItem;
import com.gregtechceu.gtceu.uipro.canvas.CanvasLayer;
import com.gregtechceu.gtceu.uipro.canvas.CanvasPainter;
import com.gregtechceu.gtceu.uipro.canvas.CanvasRect;
import com.gregtechceu.gtceu.uipro.canvas.CanvasView;
import com.gregtechceu.gtceu.uipro.elements.Button;
import com.gregtechceu.gtceu.uipro.elements.Dock;
import com.gregtechceu.gtceu.uipro.render.UIText;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uipro.view.ZoomBar;
import com.gregtechceu.gtceu.uipro.window.CardHost;
import com.gregtechceu.gtceu.uipro.window.Popup;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** Keep the UI canvas in screen pixels. All movement takes place in the 3D camera. */
@OnlyIn(Dist.CLIENT)
public final class OrbitCanvas extends CanvasView {

    private static final int DOCK_ROOM = 32 + UISizes.DOCK_BUTTON_SIZE + 2 * UISizes.DOCK_PADDING;
    private static final int FAVORITES_CARD = Integer.MAX_VALUE;
    private final CardHost cards;
    private final OrbitCamera space = new OrbitCamera();
    private final OrbitScene scene;
    private final RealmScene realms;
    private final Layers layers = new Layers();
    private final Runnable close;
    @Nullable
    private UIElement previous, next, spin;
    private OrbitCamera camera = space;
    private long lastPan;

    public OrbitCanvas(int width, int height, StarCatalog catalog, BodyDecorator decorator, IntConsumer select, @Nullable IntFunction<Popup> details) {
        super("starmap", width, height);
        setFrame(false, 0);
        setResizable(false);
        setRememberView(false);
        setGrid(null);
        setAllowPan(false);
        setLodThresholds(0, 0);
        scene = new OrbitScene(this, space, catalog, decorator);
        realms = new RealmScene(this, catalog, decorator);
        cards = new CardHost("starmap.details", id -> {
            if (id != FAVORITES_CARD) return details == null ? null : details.apply(id);
            return DestinationPanel.popup(catalog, decorator, scene.orbits, body -> {
                if (details != null) layers.switchTo(catalog.isRealm(body));
                select.accept(body);
            });
        });
        close = cards::close;
        addFloatingCard(cards);
        setScene(view -> view.addLayer(layers));
        addOverlay(layerDock());
        layers.initial(catalog.isRealm(catalog.current()));
        setInitialView(view -> {
            setView(0, 0, 1, false);
            if (catalog.isMoon(catalog.current())) scene.locate(catalog.current(), false);
            else if (catalog.systemCount() > 0) scene.system(Math.max(0, catalog.focusSystem()), false);
            else fitContent(false);
        });
        setOnClientItemClick((item, button, x, y) -> {
            if (layers.moving()) return;
            if (camera == realms.camera) {
                if (button == 0) realms.activate(item, select);
            } else if (button == 0 && item instanceof OrbitMap orbit) orbit.open().run();
            else if (button == 0) scene.activate(item, select, close);
            else if (button == 1) scene.openOrbit(item);
        });
        setOnClientBackgroundClick((x, y, button) -> {
            if (button == 0 && !layers.moving()) close.run();
        });
    }

    public CardHost cards() {
        return cards;
    }

    private Dock layerDock() {
        int size = UISizes.DOCK_BUTTON_SIZE;
        var favorites = Button.text(UIText.width(RocketLang.FAVORITES) + 2 * UISizes.TEXT_PADDING + 8, size, RocketLang.FAVORITES)
                .setSelected(() -> cards.getArgument() == FAVORITES_CARD)
                .setOnClientClick(() -> cards.toggle(FAVORITES_CARD)).clientDisabled(layers::moving);
        var dock = new Dock().addGroup(ZoomBar.dockRow().addChild(favorites));
        if (realms.pages() == 0) return dock;
        var row = ZoomBar.dockRow();
        var toggle = Button.text(UIText.width(RocketLang.REALMS) + 2 * UISizes.TEXT_PADDING + 8, size, RocketLang.REALMS)
                .setSelected(() -> layers.target).setOnClientClick(() -> layers.switchTo(!layers.target));
        if (realms.pages() > 1) {
            previous = ZoomBar.dockRow().addChild(Button.icon(size, UITheme.ARROW_LEFT)
                    .setOnClientClick(() -> turnPage(-1)).clientDisabled(() -> realms.page() == 0));
            next = ZoomBar.dockRow().addChild(Button.icon(size, UITheme.ARROW_RIGHT)
                    .setOnClientClick(() -> turnPage(1)).clientDisabled(() -> realms.page() + 1 == realms.pages()));
            row.addChildren(previous, toggle, next);
        } else {
            row.addChild(toggle);
        }
        spin = ZoomBar.dockRow().addChild(Button.icon(size, GuiTextures.TOOL_PAUSE)
                .bindClientIcon(() -> realms.paused ? GuiTextures.TOOL_START : GuiTextures.TOOL_PAUSE)
                .setOnClientClick(() -> realms.paused = !realms.paused));
        row.addChild(spin);
        return dock.addGroup(row);
    }

    private void turnPage(int delta) {
        if (layers.moving()) return;
        close.run();
        realms.turnPage(delta);
    }

    public record OrbitMap(int body, ResourceLocation dimension, Component name, List<Component> tooltip, Runnable open) implements CanvasItem {

        private static final CanvasRect EMPTY = CanvasRect.of(0, 0, 0, 0);

        @Override
        public CanvasRect bounds() {
            return EMPTY;
        }

        @Override
        public void drawShape(CanvasPainter painter, boolean hovered) {}
    }

    public void setOrbitMaps(OrbitMap[] orbits, int viewedBody) {
        scene.orbits = orbits;
        if (layers.target || viewedBody < 0) return;
        if (viewedBody >= orbits.length) {
            realms.locate(viewedBody);
            layers.initial(true);
        } else setInitialView(view -> {
            setView(0, 0, 1, false);
            scene.locate(viewedBody, false);
        });
    }

    public void system(int index) {
        boolean entering = layers.target;
        layers.switchTo(false);
        scene.system(index, !entering);
    }

    public void galaxy() {
        boolean entering = layers.target;
        layers.switchTo(false);
        space.focus(DeepSky.CORE_X, DeepSky.CORE_Y, 0, 52_000, UIClock.millis(), !entering);
    }

    public void locate(int body) {
        if (layers.target) realms.locate(body);
        else scene.locate(body, !layers.moving());
    }

    @Override
    public void fitContent(boolean animated) {
        boolean entering = layers.target;
        layers.switchTo(false);
        space.focus(0, 0, 0, OrbitCamera.MAX_SPAN, UIClock.millis(), animated && !entering);
    }

    @Override
    protected boolean keepCenterOnResize() {
        return false;
    }

    @Override
    protected void prepareView(int mouseX, int mouseY) {
        super.prepareView(mouseX, mouseY);
        long now = UIClock.millis();
        layers.advance(now);
        lastPan = layers.moving() ? now : StarNavigator.pan(this, Minecraft.getInstance().screen, lastPan);
        int w = unobstructedWidth(), h = Math.max(1, viewportHeight() - DOCK_ROOM);
        float cx = unobstructedLeft() + w * 0.5f, cy = h * 0.5f;
        space.viewport(cx, cy, Math.min(w, h) * 0.5f);
        realms.camera.viewport(cx, cy, Math.min(w * 0.5f, h * 0.59f));
        camera.advance(now);
        if (layers.moving()) {
            realms.transition(scene, layers.progress);
        }
        if (camera == space) scene.project(layers.progress);
        else realms.project(now, layers.progress);
    }

    @Override
    public void panBy(float dx, float dy) {
        if (!layers.moving()) camera.pan(dx, dy);
    }

    @Override
    protected boolean onViewPress(double x, double y, int button) {
        camera.stop();
        return super.onViewPress(x, y, button);
    }

    @Override
    protected void onViewDrag(double x, double y, int button, double dragX, double dragY) {
        if (!gesture.drag(x, y) || layers.moving()) return;
        float dx = (float) gesture.stepX(x), dy = (float) gesture.stepY(y);
        if (button == 0) {
            float sensitivity = 3f / Math.max(1, viewportHeight());
            camera.rotate(dx * sensitivity, dy * sensitivity);
        } else {
            camera.pan(-dx, -dy);
        }
    }

    @Override
    protected boolean onViewWheel(double x, double y, double delta) {
        if (isOverChild(x, y)) return true;
        zoom(delta > 0 ? 1 : -1, (float) x - viewportX(), (float) y - viewportY());
        return true;
    }

    private void zoom(int direction, float x, float y) {
        if (layers.moving()) return;
        float factor = direction > 0 ? 0.75f : 4f / 3;
        if (camera == space) {
            camera.zoom(factor, x, y, scene.depthAt(x, y));
            scene.project(0);
        } else {
            camera.zoom(Math.min(factor, RealmScene.MAX_SPAN / camera.span()), x, y, realms.depthAt(x, y));
            realms.project(UIClock.millis(), 1);
        }
    }

    @Override
    public void zoomStep(int direction) {
        zoom(direction, unobstructedLeft() + unobstructedWidth() * 0.5f, (viewportHeight() - DOCK_ROOM) * 0.5f);
    }

    @Override
    public boolean canZoomIn() {
        return camera.span() > OrbitCamera.MIN_SPAN;
    }

    @Override
    public boolean canZoomOut() {
        return camera.span() < (camera == space ? OrbitCamera.MAX_SPAN : RealmScene.MAX_SPAN);
    }

    float skyZoom() {
        return 1 + 0.46f * smooth(0, 1, layers.progress);
    }

    boolean holdRing() {
        return getHovered() != null || gesture.isPressed() || obstructedRight() > 0;
    }

    static float smooth(float from, float to, float value) {
        float t = Math.clamp((value - from) / (to - from), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    /** Both projections meet at Earth. Reversing the toggle retraces the same camera path. */
    private final class Layers implements CanvasLayer {

        private boolean target;
        private float progress;
        private long lastFrame;

        void initial(boolean showRealms) {
            setTarget(showRealms);
            progress = target ? 1 : 0;
            camera = target ? realms.camera : space;
        }

        void switchTo(boolean showRealms) {
            if (target == showRealms) return;
            camera.stop();
            close.run();
            setTarget(showRealms);
            lastFrame = UIClock.millis();
        }

        private void setTarget(boolean showRealms) {
            target = showRealms;
            if (spin != null) spin.setDisplay(target);
            if (previous != null && next != null) {
                previous.setDisplay(target);
                next.setDisplay(target);
            }
        }

        boolean moving() {
            return progress != (target ? 1 : 0);
        }

        void advance(long now) {
            if (!moving()) return;
            float delta = (now - lastFrame) / 1580f;
            lastFrame = now;
            progress = Math.clamp(progress + (target ? delta : -delta), 0f, 1f);
            camera = progress < RealmScene.REVEAL ? space : realms.camera;
        }

        @Override
        @Nullable
        public CanvasItem pick(float x, float y) {
            if (moving()) return null;
            return camera == space ? scene.pick(x, y) : realms.pick(x, y);
        }

        @Override
        public void draw(CanvasPainter painter, @Nullable CanvasItem hovered) {
            if (camera == space) scene.draw(painter, hovered);
            if (progress > 0) realms.draw(painter, hovered);
        }
    }
}

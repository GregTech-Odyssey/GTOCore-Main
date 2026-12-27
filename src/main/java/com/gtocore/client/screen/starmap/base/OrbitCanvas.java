package com.gtocore.client.screen.starmap.base;

import com.gtolib.api.galaxy.OrbitCamera;

import com.gregtechceu.gtceu.uipro.animation.UIClock;
import com.gregtechceu.gtceu.uipro.canvas.CanvasItem;
import com.gregtechceu.gtceu.uipro.canvas.CanvasPainter;
import com.gregtechceu.gtceu.uipro.canvas.CanvasRect;
import com.gregtechceu.gtceu.uipro.canvas.CanvasView;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;
import java.util.function.IntConsumer;

/** Keep the UI canvas in screen pixels. All movement takes place in the 3D camera. */
@OnlyIn(Dist.CLIENT)
public final class OrbitCanvas extends CanvasView {

    private final OrbitCamera camera = new OrbitCamera();
    private final OrbitScene scene;
    private long lastPan;

    public OrbitCanvas(int width, int height, StarCatalog catalog, BodyDecorator decorator, IntConsumer select, Runnable close) {
        super("starmap", width, height);
        setFrame(false, 0);
        setResizable(false);
        setRememberView(false);
        setGrid(null);
        setAllowPan(false);
        setLodThresholds(0, 0);
        scene = new OrbitScene(this, camera, catalog, decorator);
        setScene(view -> view.addLayer(scene));
        setInitialView(view -> {
            setView(0, 0, 1, false);
            if (catalog.isMoon(catalog.current()) || catalog.isRealm(catalog.current())) scene.locate(catalog.current(), false);
            else if (catalog.systemCount() > 0) scene.system(Math.max(0, catalog.focusSystem()), false);
            else fitContent(false);
        });
        setOnClientItemClick((item, button, x, y) -> {
            if (button == 0 && item instanceof OrbitMap orbit) orbit.open().run();
            else if (button == 0) scene.activate(item, select, close);
            else if (button == 1) scene.openOrbit(item);
        });
        setOnClientBackgroundClick((x, y, button) -> {
            if (button == 0) close.run();
        });
    }

    public record OrbitMap(int body, List<Component> tooltip, Runnable open) implements CanvasItem {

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
        if (viewedBody >= 0) setInitialView(view -> {
            setView(0, 0, 1, false);
            scene.locate(viewedBody, false);
        });
    }

    public void system(int index) {
        scene.system(index, true);
    }

    public void galaxy() {
        camera.focus(DeepSky.CORE_X, DeepSky.CORE_Y, 0, 52_000, UIClock.millis(), true);
    }

    public void locate(int body) {
        scene.locate(body, true);
    }

    @Override
    public void fitContent(boolean animated) {
        camera.focus(0, 0, 0, OrbitCamera.MAX_SPAN, UIClock.millis(), animated);
    }

    @Override
    protected boolean keepCenterOnResize() {
        return false;
    }

    @Override
    protected void prepareView(int mouseX, int mouseY) {
        super.prepareView(mouseX, mouseY);
        lastPan = StarNavigator.pan(this, Minecraft.getInstance().screen, lastPan);
        int w = unobstructedWidth(), h = Math.max(1, viewportHeight() - 32);
        camera.viewport(unobstructedLeft() + w * 0.5f, h * 0.5f, Math.min(w, h) * 0.5f);
        camera.advance(UIClock.millis());
        scene.project();
    }

    @Override
    public void panBy(float dx, float dy) {
        camera.pan(dx, dy);
    }

    @Override
    protected boolean onViewPress(double x, double y, int button) {
        camera.stop();
        return super.onViewPress(x, y, button);
    }

    @Override
    protected void onViewDrag(double x, double y, int button, double dragX, double dragY) {
        if (!gesture.drag(x, y)) return;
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
        camera.zoom(direction > 0 ? 0.75f : 4f / 3, x, y, scene.depthAt(x, y));
        scene.project();
    }

    @Override
    public void zoomStep(int direction) {
        zoom(direction, unobstructedLeft() + unobstructedWidth() * 0.5f, (viewportHeight() - 32) * 0.5f);
    }

    @Override
    public boolean canZoomIn() {
        return camera.span() > OrbitCamera.MIN_SPAN;
    }

    @Override
    public boolean canZoomOut() {
        return camera.span() < OrbitCamera.MAX_SPAN;
    }
}

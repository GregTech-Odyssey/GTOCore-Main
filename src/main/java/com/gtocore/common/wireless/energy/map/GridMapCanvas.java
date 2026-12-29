package com.gtocore.common.wireless.energy.map;

import com.gtolib.api.galaxy.OrbitCamera;

import com.gregtechceu.gtceu.uipro.animation.UIClock;
import com.gregtechceu.gtceu.uipro.canvas.CanvasView;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Keep UI positions in logical pixels, including when a node card changes the usable viewport. */
public final class GridMapCanvas extends CanvasView {

    private final OrbitCamera camera = new OrbitCamera();
    private Runnable project;
    private Runnable overview;
    private float zoomX, zoomY, target;
    private long last;
    private boolean realms;

    GridMapCanvas(int width, int height) {
        super("gridmap", width, height);
        setAllowPan(false);
    }

    public OrbitCamera camera() {
        return camera;
    }

    public void install(Runnable project, Runnable overview) {
        this.project = project;
        this.overview = overview;
    }

    public void focus(float x, float y, float z, float radius, boolean animated, boolean realms) {
        long now = UIClock.millis();
        if (this.realms != realms && last != 0) {
            camera.focus(x, y, z, Math.max(OrbitCamera.MIN_SPAN, radius * 0.32f), now, false);
            animated = true;
        }
        this.realms = realms;
        target = 0;
        camera.focus(x, y, z, radius, now, animated);
    }

    @Override
    public void fitContent(boolean animated) {
        if (overview != null) overview.run();
    }

    @Override
    protected boolean keepCenterOnResize() {
        return false;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected void prepareView(int mouseX, int mouseY) {
        super.prepareView(mouseX, mouseY);
        long now = UIClock.millis();
        int w = unobstructedWidth(), h = Math.max(1, viewportHeight() - 32);
        camera.viewport(unobstructedLeft() + w * 0.5f, h * 0.5f, Math.min(w, h) * 0.5f);
        camera.advance(now);
        if (target > 0) {
            float span = camera.span();
            double remaining = Math.log(target / span);
            float factor = Math.abs(remaining) < 0.002 ? target / span :
                    (float) Math.exp(remaining * (1 - Math.exp(-Math.max(0, now - last) / 72.0)));
            camera.zoom(factor, zoomX, zoomY, 0);
            if (Math.abs(remaining) < 0.002) target = 0;
        }
        last = now;
        if (project != null) project.run();
    }

    @Override
    public void panBy(float dx, float dy) {
        camera.pan(dx, dy);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected boolean onViewPress(double x, double y, int button) {
        target = 0;
        camera.stop();
        return super.onViewPress(x, y, button);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected void onViewDrag(double x, double y, int button, double dragX, double dragY) {
        if (!gesture.drag(x, y)) return;
        float dx = (float) gesture.stepX(x), dy = (float) gesture.stepY(y);
        if (button == 0) {
            float scale = 3f / Math.max(1, viewportHeight());
            camera.rotate(dx * scale, dy * scale);
        } else camera.pan(-dx, -dy);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected boolean onViewWheel(double x, double y, double delta) {
        if (!isOverChild(x, y)) zoom(delta > 0 ? 1 : -1, (float) x - viewportX(), (float) y - viewportY());
        return true;
    }

    private void zoom(int direction, float x, float y) {
        camera.stop();
        zoomX = x;
        zoomY = y;
        float span = target > 0 ? target : camera.span();
        target = Math.clamp(span * (direction > 0 ? 0.75f : 4f / 3), OrbitCamera.MIN_SPAN, maximum());
    }

    private float maximum() {
        return realms ? 480 : OrbitCamera.MAX_SPAN;
    }

    @Override
    public void zoomStep(int direction) {
        zoom(direction, unobstructedLeft() + unobstructedWidth() * 0.5f, (viewportHeight() - 32) * 0.5f);
    }

    @Override
    public boolean hasMinimap() {
        return false;
    }

    @Override
    public boolean canZoomIn() {
        return camera.span() > OrbitCamera.MIN_SPAN;
    }

    @Override
    public boolean canZoomOut() {
        return camera.span() < maximum();
    }
}

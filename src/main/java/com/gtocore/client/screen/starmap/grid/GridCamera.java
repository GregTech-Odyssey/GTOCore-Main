package com.gtocore.client.screen.starmap.grid;

import com.gtocore.client.screen.starmap.base.GridProjection;
import com.gtocore.client.screen.starmap.base.StarCatalog;
import com.gtocore.client.screen.starmap.base.StarNavigator;
import com.gtocore.common.wireless.energy.map.GridMapCanvas;
import com.gtocore.common.wireless.energy.map.GridMapNavigator;

import com.gtolib.api.data.Galaxy;
import com.gtolib.api.galaxy.OrbitCamera;
import com.gtolib.api.wireless.energy.view.GridView;

import com.gregtechceu.gtceu.uipro.view.PlanarView;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import org.jetbrains.annotations.Nullable;

/**
 * 电网星图的镜头：定位、星系切换、对准线路与节点；取景中心按扣掉汇总面板与弹框后的可用区计算，折叠的卫星先放大到展开档再居中。
 */
@OnlyIn(Dist.CLIENT)
final class GridCamera implements GridMapNavigator {

    private int system = -1;
    private final GridMapClient client;
    private final GridMapCanvas canvas;
    private final StarCatalog catalog;
    private final GridProjection projection;
    private final GridModel model;
    private final StarNavigator navigator;
    private final Reference2IntOpenHashMap<Galaxy> galaxySystems = new Reference2IntOpenHashMap<>();

    GridCamera(GridMapClient client, GridMapCanvas canvas) {
        this.client = client;
        this.canvas = canvas;
        this.catalog = client.catalog();
        this.projection = client.projection();
        canvas.install(client::project, this::overview);
        this.model = client.model();
        this.navigator = new StarNavigator(canvas, client.geometry());
        galaxySystems.defaultReturnValue(-1);
        for (var galaxy : Galaxy.all()) {
            if (galaxy == Galaxy.NONE) continue;
            for (int s = 0; s < catalog.systemCount(); s++) {
                if (catalog.systemName(s).getContents() instanceof TranslatableContents contents && contents.getKey().equals(galaxy.getTranslationKey())) {
                    galaxySystems.put(galaxy, s);
                }
            }
        }
    }

    void system(int index, boolean animated) {
        if (index < 0) return;
        system = index;
        projection.realms(false);
        var center = catalog.systemPosition(index);
        canvas.focus(center.x(), center.y(), center.z(), catalog.systemRadius(index) * 1.18f, animated, false);
    }

    private void overview() {
        system = -1;
        projection.realms(false);
        canvas.focus(0, 0, 0, OrbitCamera.MAX_SPAN, true, false);
    }

    @Override
    public boolean realms() {
        return projection.realms();
    }

    @Override
    public void toggleRealms() {
        if (realms()) {
            system(Math.max(0, system >= 0 ? system : catalog.focusSystem()), false);
        } else {
            projection.realms(true);
            canvas.focus(0, 0, 0, 190, false, true);
        }
    }

    void locate(int body, boolean animated) {
        if (body < 0) return;
        boolean realm = catalog.isRealm(body);
        boolean sameLayer = realms() == realm;
        projection.realms(realm);
        if (!realm) system = catalog.system(body);
        canvas.focus(projection.coordinate(body, 0), projection.coordinate(body, 1), projection.coordinate(body, 2),
                realm ? 115 : catalog.isMoon(body) ? 110 : 240, animated && sameLayer, realm);
    }

    void reveal(int body) {
        if (body < 0) return;
        var geo = client.geometry();
        if (geo.pixels(body) == 0 || geo.x(body) < canvas.unobstructedLeft() + 36 || geo.x(body) > canvas.unobstructedLeft() + canvas.unobstructedWidth() - 36 ||
                geo.y(body) < 30 || geo.y(body) > canvas.viewportHeight() - 55)
            locate(body, true);
    }

    void initialView(PlanarView planar) {
        planar.setView(0, 0, 1, false);
        var focus = GridView.dimension(client.view().focusDimRef());
        int body = focus == null ? -1 : catalog.indexOf(focus);
        if (body >= 0) locate(body, false);
        else if (catalog.isRealm(catalog.current())) toggleRealms();
        else if (catalog.focusSystem() >= 0) system(catalog.focusSystem(), false);
        else if (catalog.systemCount() > 0) system(0, false);
    }

    void fitAnchor(int anchor) {
        int s = catalog.anchorSystem(anchor);
        var pos = catalog.systemPosition(s);
        float radius = catalog.ringRadius(s, catalog.anchorOrder(anchor));
        canvas.focus(pos.x(), pos.y(), pos.z(), radius * 1.25f, true, false);
    }

    void pan(@Nullable Screen screen) {
        navigator.pan(screen);
    }

    @Override
    public boolean hasGalaxy(Galaxy galaxy) {
        return galaxySystems.getInt(galaxy) >= 0;
    }

    @Override
    public boolean isGalaxyShown(Galaxy galaxy) {
        int system = galaxySystems.getInt(galaxy);
        return !realms() && system >= 0 && this.system == system && canvas.camera().span() <= catalog.systemRadius(system) * 1.4f;
    }

    @Override
    public void showGalaxy(Galaxy galaxy) {
        int system = galaxySystems.getInt(galaxy);
        system(system, !realms());
    }

    @Override
    public void locateCurrent() {
        if (catalog.current() >= 0) locate(catalog.current(), true);
        else canvas.fitContent(true);
    }

    @Override
    public void focusLine(int line) {
        if (line < 0 || line >= model.lineCount() || !model.isPlaced(line)) return;
        client.pin(line);
        int a = model.lineA(line), b = model.lineB(line);
        if (catalog.isRealm(a) != catalog.isRealm(b)) {
            locate(projection.remote(a) ? a : b, true);
            return;
        }
        boolean realm = catalog.isRealm(a);
        boolean sameLayer = realms() == realm;
        projection.realms(realm);
        system = catalog.system(a) == catalog.system(b) ? catalog.system(a) : -1;
        float x = projection.coordinate(a, 0), y = projection.coordinate(a, 1), z = projection.coordinate(a, 2);
        float dx = projection.coordinate(b, 0) - x, dy = projection.coordinate(b, 1) - y, dz = projection.coordinate(b, 2) - z;
        float span = Math.max(105, (float) Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.78f);
        canvas.focus(x + dx / 2, y + dy / 2, z + dz / 2, span, sameLayer, realm);
    }

    @Override
    public void focusNode(int node) {
        int body = model.body(node);
        if (!client.decorator().isPicking() && client.selection().open(body)) reveal(body);
    }
}

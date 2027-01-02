package com.gtocore.client.screen.starmap.rocket;

import com.gtocore.client.screen.starmap.base.OrbitCanvas;
import com.gtocore.client.screen.starmap.base.StarCatalog;
import com.gtocore.client.screen.starmap.base.StarSky;
import com.gtocore.common.data.CelestialOrbits;

import com.gtolib.api.adastra.PlanetTravel;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.misc.PlanetManagement;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.uipro.ILayoutHost;
import com.gregtechceu.gtceu.uipro.ILocalUI;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.window.CardHost;
import com.gregtechceu.gtceu.uipro.window.Popup;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.lowdragmc.lowdraglib.gui.widget.Widget;
import earth.terrarium.adastra.common.menus.PlanetsMenu;
import earth.terrarium.adastra.common.network.NetworkHandler;
import earth.terrarium.adastra.common.network.messages.ServerboundLandOnSpaceStationPacket;
import earth.terrarium.adastra.common.network.messages.ServerboundLandPacket;
import org.jetbrains.annotations.Nullable;

/**
 * 火箭星图的根：全屏画布（所有星系同屏）、底部视图工具条、右侧星球详情卡片，背景是方块星点。
 */
@OnlyIn(Dist.CLIENT)
final class RocketMapHost extends UIElement implements ILocalUI, ILayoutHost {

    private final PlanetsMenu planets;
    private final StarCatalog catalog;
    private final RocketDecorator decorator;
    private final OrbitCanvas canvas;
    private final RocketMapDock dock;
    private final CardHost details;
    private final StarSky sky = new StarSky();
    @Nullable
    private RocketMapScreen screen;

    RocketMapHost(PlanetsMenu planets, int width, int height) {
        this.planets = planets;
        StarCatalog.CatalogFilter disabled = dimension -> planets.disabledPlanets().contains(dimension.location());
        var filter = disabled.or(StarCatalog.CatalogFilter.UNREACHABLE);
        this.catalog = CelestialOrbits.hasClientSeed() ? StarCatalog.rocket(filter, CelestialOrbits.clientSeed()) : StarCatalog.build(filter);
        var here = planets.player().level().dimension();
        if (catalog.current() < 0 && GTODimensions.isVoid(here)) catalog.addExtraRealm(here);
        setClientSideWidget();
        layout(l -> l.size(width, height));
        decorator = new RocketDecorator(catalog, planets, this::selectedBody);
        canvas = new OrbitCanvas(width, height, catalog, decorator, this::select, this::createDetails);
        details = canvas.cards();
        dock = new RocketMapDock(this, canvas, details, rocketText(), width);
        canvas.addOverlay(dock);
        addChild(canvas);
    }

    void bind(RocketMapScreen screen) {
        this.screen = screen;
    }

    void resize(int width, int height) {
        layout(l -> l.size(width, height));
        canvas.setPreferredSize(width, height);
        dock.resize(width);
    }

    StarCatalog catalog() {
        return catalog;
    }

    RocketDecorator decorator() {
        return decorator;
    }

    PlanetsMenu planets() {
        return planets;
    }

    private Component rocketText() {
        var travel = PlanetTravel.of(planets);
        return travel != null ? Component.translatable(travel.source().getTranslationKey(), travel.tier()) : RocketLang.NO_ROCKET;
    }

    private int selectedBody() {
        return details.getArgument();
    }

    private void select(int body) {
        if (details.toggle(body)) canvas.locate(body);
    }

    @Nullable
    private Popup createDetails(int index) {
        if (catalog.isRealm(index)) return Popup.of(() -> catalog.name(index), column -> RocketDetails.buildRealm(column, this, index));
        if (index < 0 || index >= catalog.bodyCount()) return null;
        var popup = Popup.of(() -> catalog.name(index), column -> RocketDetails.build(column, this, index));
        if (catalog.isStellar(index)) popup.setContentWidth(RocketDetails.dysonContentWidth());
        return popup;
    }

    void land(int body) {
        var surface = catalog.observation(body);
        if (surface != null) {
            if (surface.system != 0 && decorator.reachable(body)) PlanetTravel.requestLanding(surface);
            return;
        }
        ResourceKey<Level> dimension = catalog.dimension(body);
        if (dimension == null) return;
        if (!GTCEu.isDev()) {
            PlanetManagement.checkPlanetIsUnlocked(dimension);
            if (!PlanetManagement.isClientUnlocked(dimension)) {
                planets.player().displayClientMessage(Component.translatable("gtocore.ununlocked"), false);
                leave();
                return;
            }
        }
        NetworkHandler.CHANNEL.sendToServer(new ServerboundLandPacket(dimension, true));
        leave();
    }

    void landOnStation(ResourceKey<Level> orbit, ChunkPos position) {
        NetworkHandler.CHANNEL.sendToServer(new ServerboundLandOnSpaceStationPacket(orbit, position));
        leave();
    }

    void construct(int body) {
        var dimension = catalog.dimension(body);
        var orbit = catalog.orbit(body);
        if (dimension == null || orbit == null) return;
        int owned = planets.getOwnedAndTeamSpaceStations(orbit).size();
        planets.constructSpaceStation(dimension, Component.translatable("text.ad_astra.text.space_station_name", owned + 1));
        leave();
    }

    private void leave() {
        if (screen != null) screen.onClose();
    }

    @Override
    public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        sky.draw(graphics, getPositionX(), getPositionY(), getSizeWidth(), getSizeHeight(), canvas);
        super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
    }

    @Override
    public void onContentResized(Widget root) {}
}

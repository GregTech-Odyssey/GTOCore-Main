package com.gtocore.client.screen.starmap.rocket;

import com.gtocore.client.screen.starmap.base.OrbitCanvas;
import com.gtocore.client.screen.starmap.base.StarCatalog;
import com.gtocore.client.screen.starmap.base.StarSky;
import com.gtocore.common.data.CelestialOrbits;

import com.gtolib.api.adastra.PlanetTravel;
import com.gtolib.api.misc.PlanetManagement;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.uipro.ILayoutHost;
import com.gregtechceu.gtceu.uipro.ILocalUI;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.elements.Button;
import com.gregtechceu.gtceu.uipro.elements.Dock;
import com.gregtechceu.gtceu.uipro.elements.InfoIcon;
import com.gregtechceu.gtceu.uipro.elements.TextLine;
import com.gregtechceu.gtceu.uipro.render.UIText;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uipro.view.ZoomBar;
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
    private final CardHost details;
    private final StarSky sky = new StarSky();
    @Nullable
    private RocketMapScreen screen;

    RocketMapHost(PlanetsMenu planets, int width, int height) {
        this.planets = planets;
        StarCatalog.CatalogFilter disabled = dimension -> planets.disabledPlanets().contains(dimension.location());
        var filter = disabled.or(StarCatalog.CatalogFilter.UNREACHABLE);
        this.catalog = CelestialOrbits.hasClientSeed() ? StarCatalog.rocket(filter, CelestialOrbits.clientSeed()) : StarCatalog.build(filter);
        setClientSideWidget();
        layout(l -> l.size(width, height));
        details = new CardHost("starmap.details", this::createDetails);
        decorator = new RocketDecorator(catalog, planets, details::getArgument);
        canvas = new OrbitCanvas(width, height, catalog, decorator, this::select, details::close);
        var row = ZoomBar.dockRow();
        row.addChild(Button.text(54, UISizes.DOCK_BUTTON_SIZE, RocketLang.GALAXY).setOnClientClick(() -> {
            details.close();
            canvas.galaxy();
        }));
        for (int s = 0; s < catalog.systemCount(); s++) {
            int system = s;
            var button = Button.text(64, UISizes.DOCK_BUTTON_SIZE, catalog.systemName(s)).setOnClientClick(() -> {
                details.close();
                canvas.system(system);
            });
            button.tooltips(decorator.systemSubtitle(s));
            row.addChild(button);
        }
        canvas.addFloatingCard(details);
        var rocketText = rocketText();
        var rocket = TextLine.constant(UIText.width(rocketText) + 2, rocketText).bindClientColor(UITheme::panelText);
        var dock = new Dock().addGroup(row).addGroup(ZoomBar.of(canvas, true).zoom(false).fit(RocketLang.UNIVERSE).build());
        if (width >= 390 + rocket.getSizeWidth()) dock.addGroup(rocket);
        dock.addGroup(InfoIcon.info(rocketText, RocketLang.HELP, RocketLang.ORBIT, RocketLang.HELP_KEYS));
        canvas.addOverlay(dock);
        addChild(canvas);
    }

    void bind(RocketMapScreen screen) {
        this.screen = screen;
    }

    void resize(int width, int height) {
        layout(l -> l.size(width, height));
        canvas.setPreferredSize(width, height);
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

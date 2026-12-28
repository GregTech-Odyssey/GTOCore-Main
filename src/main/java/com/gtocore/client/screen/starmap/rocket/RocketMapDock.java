package com.gtocore.client.screen.starmap.rocket;

import com.gtocore.client.screen.starmap.base.OrbitCanvas;
import com.gtocore.client.screen.starmap.base.StarNavigator;

import com.gregtechceu.gtceu.uipro.LayoutStyle;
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

import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class RocketMapDock extends Dock {

    private static final int MAX_TABS = 3;
    private static final int MAX_TAB_WIDTH = 96;
    private static final int ARROWS_WIDTH = 2 * (UISizes.DOCK_BUTTON_SIZE + UISizes.GAP);

    private final UIElement systems = ZoomBar.dockRow();
    private final UIElement previous = ZoomBar.dockRow();
    private final UIElement next = ZoomBar.dockRow();
    private final UIElement[] tabs;
    private final TextLine rocket;
    private final int fixedWidth, tabWidth;
    private int resizeAnchor, pageStart, pageSize;

    RocketMapDock(RocketMapHost host, OrbitCanvas canvas, CardHost details, Component rocketText, int width) {
        var catalog = host.catalog();
        var galaxy = Button.text(54, UISizes.DOCK_BUTTON_SIZE, RocketLang.GALAXY).setOnClientClick(() -> {
            details.close();
            canvas.galaxy();
        });
        addGroup(ZoomBar.dockRow().addChildren(galaxy, systems));
        addGroup(ZoomBar.of(canvas, true).zoom(false).fit(RocketLang.UNIVERSE).build());
        rocket = TextLine.constant(UIText.width(rocketText) + 2, rocketText).bindClientColor(UITheme::panelText);
        rocket.setDisplay(false);
        addGroup(ZoomBar.dockRow().addChildren(rocket, InfoIcon.info(rocketText, RocketLang.HELP, RocketLang.ORBIT, RocketLang.HELP_KEYS)));
        // Measure the permanent controls and separators before filling the system row.
        fixedWidth = getSize().width + 2 * UISizes.DOCK_MARGIN;

        tabs = new UIElement[catalog.systemCount()];
        int widest = StarNavigator.NAV_BUTTON_WIDTH;
        for (int s = 0; s < tabs.length; s++) {
            widest = Math.max(widest, UIText.width(catalog.systemName(s)) + 2 * UISizes.TEXT_PADDING);
        }
        tabWidth = Math.min(MAX_TAB_WIDTH, widest);
        resizeAnchor = Math.max(0, catalog.focusSystem());
        previous.addChild(Button.icon(UISizes.DOCK_BUTTON_SIZE, UITheme.ARROW_LEFT).setOnClientClick(() -> turnPage(-1)).clientDisabled(() -> pageStart == 0));
        next.addChild(Button.icon(UISizes.DOCK_BUTTON_SIZE, UITheme.ARROW_RIGHT).setOnClientClick(() -> turnPage(1)).clientDisabled(() -> pageStart + pageSize >= tabs.length));
        systems.addChild(previous);
        for (int s = 0; s < tabs.length; s++) {
            int system = s;
            var button = Button.text(LayoutStyle.AUTO, UISizes.DOCK_BUTTON_SIZE, catalog.systemName(s)).setOnClientClick(() -> {
                resizeAnchor = system;
                details.close();
                canvas.system(system);
            });
            button.tooltips(catalog.systemName(s), host.decorator().systemSubtitle(s));
            tabs[s] = UIElement.column(tabWidth).layout(l -> l.flexShrink(1)).addChild(button);
            systems.addChild(tabs[s]);
        }
        systems.addChild(next);
        resize(width);
    }

    void resize(int width) {
        int available = width - fixedWidth;
        int stride = tabWidth + UISizes.GAP;
        boolean paging = tabs.length > MAX_TABS || tabs.length > 1 && tabs.length * stride - UISizes.GAP > available;
        int tabRoom = available - (paging ? ARROWS_WIDTH : 0);
        int size = paging ? Math.clamp((tabRoom + UISizes.GAP) / stride, 1, MAX_TABS) : tabs.length;
        if (size != pageSize) {
            pageSize = size;
            pageStart = resizeAnchor / pageSize * pageSize;
        }
        batchStructure(() -> {
            systems.layout(l -> l.maxWidth(available));
            previous.setDisplay(paging);
            next.setDisplay(paging);
            rocket.setDisplay(pageSize * stride + rocket.getLayoutStyle().getDeclaredWidth() <= tabRoom);
            showPage();
        });
    }

    private void turnPage(int direction) {
        int target = pageStart + direction * pageSize;
        if (target < 0 || target >= tabs.length) return;
        pageStart = target;
        resizeAnchor = target;
        batchStructure(this::showPage);
    }

    private void showPage() {
        // Backfill the last page so the arrows stay under the pointer.
        int first = Math.min(pageStart, tabs.length - pageSize);
        for (int s = 0; s < tabs.length; s++) {
            tabs[s].setDisplay(s >= first && s < first + pageSize);
        }
    }

    @Override
    public boolean mouseWheelMove(double mouseX, double mouseY, double wheelDelta) {
        if (wheelDelta == 0 || !systems.isMouseOverElement(mouseX, mouseY)) return false;
        turnPage(wheelDelta > 0 ? -1 : 1);
        return true;
    }
}

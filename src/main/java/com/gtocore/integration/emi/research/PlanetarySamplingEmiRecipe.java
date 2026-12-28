package com.gtocore.integration.emi.research;

import com.gtocore.common.data.GTOItems;

import com.gtolib.GTOCore;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.galaxy.SampleRegistry;
import com.gtolib.api.galaxy.SampleSite;

import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.TextWidget;
import dev.emi.emi.api.widget.WidgetHolder;

public final class PlanetarySamplingEmiRecipe extends BasicEmiRecipe {

    private static final EmiRecipeCategory CATEGORY = new EmiRecipeCategory(GTOCore.id("planetary_sampling"), EmiStack.of(GTOItems.SAMPLE_TUBE.get()));
    private static final int SLOT = UISizes.SLOT_SIZE;
    private static final int SLOT_Y = 26;
    private static final int INPUT_X = 16;
    private static final int TARGET_X = 69;
    private static final int OUTPUT_X = 122;

    private final SampleSite site;
    private final Landscape landscape;

    private PlanetarySamplingEmiRecipe(SampleSite site) {
        super(CATEGORY, GTOCore.id("/planetary_sampling/" + BuiltInRegistries.ITEM.getKey(site.sample()).getPath()), 156,
                65 + (site.route().size() + site.alternative().size() + (site.alternative().isEmpty() ? 0 : 2)) * 11);
        this.site = site;
        landscape = site.planet() == GTODimensions.MOON ? Landscape.MOON : site.planet() == GTODimensions.MARS ? Landscape.MARS :
                site.planet() == GTODimensions.IO ? Landscape.IO : Landscape.EARTH;
        inputs.add(EmiStack.of(GTOItems.SAMPLE_TUBE.get()));
        catalysts.add(EmiStack.of(site.target().asItem()));
        outputs.add(EmiStack.of(site.sample()));
    }

    public static void register(EmiRegistry registry) {
        registry.addCategory(CATEGORY);
        for (var site : SampleRegistry.SITES) registry.addRecipe(new PlanetarySamplingEmiRecipe(site));
    }

    @Override
    public boolean supportsRecipeTree() {
        return false;
    }

    @Override
    public boolean hideCraftable() {
        return true;
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addDrawable(0, 0, width, height, this::drawPanel);
        var heading = site.biome() == null ? site.planetName() : Component.empty().append(site.planetName()).append(" · ").append(site.siteName());
        line(widgets, heading, 10, landscape.accent);
        int y = 59;
        if (!site.alternative().isEmpty()) {
            line(widgets, Component.translatable("gtocore.sampling.surface"), y, landscape.accent);
            y += 11;
        }
        for (var rule : site.route()) {
            line(widgets, rule.requirement(), y, 0xFFE8F0F5);
            y += 11;
        }
        if (!site.alternative().isEmpty()) {
            line(widgets, Component.translatable("gtocore.sampling.or_buried"), y, landscape.accent);
            y += 11;
            for (var rule : site.alternative()) {
                line(widgets, rule.requirement(), y, 0xFFE8F0F5);
                y += 11;
            }
        }
        widgets.addSlot(inputs.getFirst(), INPUT_X, SLOT_Y).drawBack(false);
        widgets.addSlot(catalysts.getFirst(), TARGET_X, SLOT_Y).drawBack(false);
        widgets.addSlot(outputs.getFirst(), OUTPUT_X, SLOT_Y).drawBack(false).recipeContext(this);
    }

    private void line(WidgetHolder widgets, Component label, int y, int color) {
        var text = label.getVisualOrderText();
        var font = Minecraft.getInstance().font;
        int length = font.width(text);
        if (length <= width - 12) {
            widgets.addText(text, width / 2, y, color, false).horizontalAlign(TextWidget.Alignment.CENTER);
            return;
        }
        float scale = (width - 12f) / length;
        widgets.addDrawable(6, y, width - 12, 10, (graphics, mouseX, mouseY, delta) -> {
            graphics.pose().pushPose();
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, text, 0, 0, color, false);
            graphics.pose().popPose();
        });
    }

    private void drawPanel(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        UITheme.PANEL.draw(graphics, mouseX, mouseY, 0, 0, width, height);
        UITheme.DISPLAY_SCREEN.draw(graphics, mouseX, mouseY, 3, 3, width - 6, height - 6);
        landscape.draw(graphics);
        UITheme.ITEM_SLOT.draw(graphics, mouseX, mouseY, INPUT_X, SLOT_Y, SLOT, SLOT);
        UITheme.ITEM_SLOT.draw(graphics, mouseX, mouseY, OUTPUT_X, SLOT_Y, SLOT, SLOT);

        int color = landscape.accent;
        int centerY = SLOT_Y + SLOT / 2;
        for (int x = INPUT_X + SLOT + 4; x < TARGET_X - 6; x += 5) {
            graphics.fill(x, centerY, x + 3, centerY + 1, color);
        }
        drawArrow(graphics, centerY);
        for (int i = 0; i < 4; i++) {
            int dx = (i & 1) == 0 ? 1 : -1;
            int dy = (i & 2) == 0 ? 1 : -1;
            int x = TARGET_X + SLOT / 2 - 11 * dx;
            int y = SLOT_Y + SLOT / 2 - 11 * dy;
            graphics.fill(x, y, x + 5 * dx, y + dy, color);
            graphics.fill(x, y, x + dx, y + 5 * dy, color);
        }
    }

    private void drawArrow(GuiGraphics graphics, int y) {
        int start = TARGET_X + SLOT + 6;
        int tip = OUTPUT_X - 5;
        int progress = (int) (Util.getMillis() % 1000 * (tip - start) / 1000);
        graphics.fill(start, y, tip, y + 1, landscape.ridge);
        if (progress > 0) graphics.fill(start, y, start + progress, y + 1, landscape.accent);
        for (int i = 0; i < 5; i++) {
            graphics.fill(tip - i - 1, y - i, tip - i + 1, y - i + 1, landscape.accent);
            graphics.fill(tip - i - 1, y + i, tip - i + 1, y + i + 1, landscape.accent);
        }
    }

    private enum Landscape {

        EARTH(0xFFB2E997, 0xFF6EAD61, 0xFF604731,
                8, 9, 10, 10, 9, 8, 6, 6, 5, 4, 4, 5, 6, 7, 8, 8, 7, 6, 6, 5, 5, 6, 8, 9, 10, 11, 10, 9, 8, 7),
        MOON(0xFF90E2F2, 0xFF647D91, 0xFF394F63,
                9, 8, 6, 5, 5, 6, 8, 10, 9, 7, 5, 4, 4, 5, 6, 5, 4, 4, 5, 7, 10, 11, 9, 7, 6, 5, 5, 6, 8, 9),
        MARS(0xFFFFB476, 0xFFAA6046, 0xFF693E38,
                12, 12, 8, 6, 6, 5, 5, 7, 11, 11, 11, 8, 5, 4, 4, 4, 5, 6, 6, 10, 10, 7, 6, 6, 5, 5, 6, 8, 13, 13),
        IO(0xFFFFDE73, 0xFFBB8439, 0xFF653431,
                6, 7, 9, 12, 12, 10, 7, 6, 5, 4, 4, 6, 8, 11, 13, 10, 12, 9, 6, 5, 5, 4, 6, 7, 9, 8, 6, 5, 4, 4);

        private final int accent;
        private final int ridge;
        private final int ground;
        private final int[] heights;

        Landscape(int accent, int ridge, int ground, int... heights) {
            this.accent = accent;
            this.ridge = ridge;
            this.ground = ground;
            this.heights = heights;
        }

        private void draw(GuiGraphics graphics) {
            for (int i = 0; i < heights.length; i++) {
                int x = 4 + i * 5;
                int y = 56 - heights[i];
                graphics.fill(x, y, Math.min(x + 5, 152), y + 2, ridge);
                graphics.fill(x, y + 2, Math.min(x + 5, 152), 56, ground);
            }
            graphics.fill(9, 22, 10, 25, accent);
            graphics.fill(8, 23, 11, 24, accent);
            graphics.fill(32, 20, 33, 21, UITheme.SCREEN_LABEL);
            graphics.fill(48, 26, 49, 27, accent);
            graphics.fill(59, 21, 60, 22, UITheme.SCREEN_LABEL);
            graphics.fill(100, 24, 101, 25, UITheme.SCREEN_LABEL);
            graphics.fill(111, 20, 112, 23, accent);
            graphics.fill(110, 21, 113, 22, accent);
            graphics.fill(135, 21, 136, 22, UITheme.SCREEN_LABEL);
            graphics.fill(146, 30, 147, 31, accent);
        }
    }
}

package com.gtocore.integration.emi.research;

import com.gtocore.common.data.GTOItems;

import com.gtolib.GTOCore;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.galaxy.SampleDiagram;
import com.gtolib.api.galaxy.SampleRegistry;
import com.gtolib.api.galaxy.SampleSite;

import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.TextWidget;
import dev.emi.emi.api.widget.WidgetHolder;

public final class PlanetarySamplingEmiRecipe extends BasicEmiRecipe {

    private static final EmiRecipeCategory CATEGORY = new EmiRecipeCategory(GTOCore.id("planetary_sampling"), EmiStack.of(GTOItems.SAMPLE_TUBE.get()));
    private static final int WIDTH = 188;
    private static final int SLOT = UISizes.SLOT_SIZE;
    private static final int SLOT_Y = 26;
    private static final int INPUT_X = 16;
    private static final int TARGET_X = (WIDTH - SLOT) / 2;
    private static final int OUTPUT_X = WIDTH - INPUT_X - SLOT;
    private static final int GROUND_Y = 56;
    private static final int MARGIN = 18;
    private static final int DIAGRAM_Y = GROUND_Y + 3 + SampleDiagram.ROW;

    private final SampleSite site;
    private final Landscape landscape;
    private final ResourceLocation underground;

    private PlanetarySamplingEmiRecipe(SampleSite site) {
        super(CATEGORY, GTOCore.id("/planetary_sampling/" + BuiltInRegistries.ITEM.getKey(site.sample()).getPath()), WIDTH,
                DIAGRAM_Y + 5 + SampleDiagram.height(site));
        this.site = site;
        if (site.planet() == GTODimensions.GLACIO) {
            landscape = Landscape.GLACIO;
            var strip = site.sample() == GTOItems.GLACIO_SNOW_SAMPLE.get() ? GTOItems.LUNAR_WASTELAND_SAMPLE : GTOItems.LUNAR_HIGHLAND_SAMPLE;
            underground = GTOCore.id("textures/gui/planetary_sampling/" + strip.getId().getPath() + ".png");
        } else {
            underground = GTOCore.id("textures/gui" + id.getPath() + ".png");
            landscape = site.planet() == GTODimensions.MOON ? Landscape.MOON : site.planet() == GTODimensions.MARS ? Landscape.MARS :
                    site.planet() == GTODimensions.IO ? Landscape.IO : Landscape.EARTH;
        }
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
        addGeology(widgets);
        var heading = site.biome() == null ? site.planetName() : Component.empty().append(site.planetName()).append(" · ").append(site.siteName());
        centered(widgets, heading, 10, landscape.accent);
        centered(widgets, site.target().getName(), GROUND_Y + 3, landscape.accent);
        if (!site.route().isEmpty()) {
            var diagram = SampleDiagram.recipe(site, width - 2 * MARGIN, landscape.accent, landscape.ground);
            int left = (width - diagram.width()) / 2;
            widgets.addDrawable(0, DIAGRAM_Y, width, SampleDiagram.height(site),
                    (graphics, mouseX, mouseY, delta) -> diagram.draw(graphics, left, 0, mouseX, mouseY - DIAGRAM_Y));
        }
        widgets.addSlot(inputs.getFirst(), INPUT_X, SLOT_Y).drawBack(false);
        widgets.addSlot(catalysts.getFirst(), TARGET_X, SLOT_Y).drawBack(false);
        widgets.addSlot(outputs.getFirst(), OUTPUT_X, SLOT_Y).drawBack(false).recipeContext(this);
    }

    private void addGeology(WidgetHolder widgets) {
        // Stretch only the empty center of the 148 px strip. Keep the illustrated edges at native scale.
        int h = Math.min(52, height - GROUND_Y - 4);
        int y = height - 4 - h;
        widgets.addTexture(underground, 4, y, 48, h, 0, 0, 48, h, 148, h);
        widgets.addTexture(underground, 52, y, width - 104, h, 48, 0, 52, h, 148, h);
        widgets.addTexture(underground, width - 52, y, 48, h, 100, 0, 48, h, 148, h);
    }

    private void centered(WidgetHolder widgets, Component label, int y, int color) {
        int x = y < GROUND_Y ? 6 : MARGIN;
        int available = width - 2 * x;
        var text = label.getVisualOrderText();
        var font = Minecraft.getInstance().font;
        int length = font.width(text);
        if (length <= available) {
            widgets.addText(text, width / 2, y, color, false).horizontalAlign(TextWidget.Alignment.CENTER);
            return;
        }
        float scale = (float) available / length;
        widgets.addDrawable(x, y, available, 10, (graphics, mouseX, mouseY, delta) -> {
            graphics.pose().pushPose();
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, text, 0, 0, color, false);
            graphics.pose().popPose();
        });
    }

    private void drawPanel(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        UITheme.PANEL.draw(graphics, mouseX, mouseY, 0, 0, width, height);
        UITheme.DISPLAY_SCREEN.draw(graphics, mouseX, mouseY, 3, 3, width - 6, height - 6);
        landscape.draw(graphics, height - 4);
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
        GLACIO(0xFFBCF8FF, 0xFF82C5D5, 0xFF284460,
                5, 8, 11, 14, 10, 7, 5, 4, 6, 8, 10, 7, 5, 4, 4, 5, 6, 7, 6, 5, 4, 6, 9, 13, 11, 8, 6, 5, 7, 9),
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

        private void draw(GuiGraphics graphics, int bottom) {
            for (int i = 0; i < heights.length; i++) {
                int x = 4 + i * 6;
                int y = GROUND_Y - heights[i];
                graphics.fill(x, y, x + 6, y + 2, ridge);
                graphics.fill(x, y + 2, x + 6, bottom, ground);
            }
            graphics.fill(9, 22, 10, 25, accent);
            graphics.fill(8, 23, 11, 24, accent);
            graphics.fill(32, 20, 33, 21, UITheme.SCREEN_LABEL);
            graphics.fill(56, 26, 57, 27, accent);
            graphics.fill(69, 21, 70, 22, UITheme.SCREEN_LABEL);
            graphics.fill(122, 24, 123, 25, UITheme.SCREEN_LABEL);
            graphics.fill(133, 20, 134, 23, accent);
            graphics.fill(132, 21, 135, 22, accent);
            graphics.fill(167, 21, 168, 22, UITheme.SCREEN_LABEL);
            graphics.fill(178, 30, 179, 31, accent);
        }
    }
}

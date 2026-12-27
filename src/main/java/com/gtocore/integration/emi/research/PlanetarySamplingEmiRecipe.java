package com.gtocore.integration.emi.research;

import com.gtocore.common.data.GTOItems;

import com.gtolib.GTOCore;
import com.gtolib.api.galaxy.EarthSurvey;

import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import com.gto.registrate.util.entry.ItemEntry;

import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.TextWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import earth.terrarium.adastra.common.registry.ModBlocks;

public final class PlanetarySamplingEmiRecipe extends BasicEmiRecipe {

    private static final EmiRecipeCategory CATEGORY = new EmiRecipeCategory(GTOCore.id("planetary_sampling"), EmiStack.of(GTOItems.SAMPLE_TUBE.get()));
    private static final int SLOT = UISizes.SLOT_SIZE;
    private static final int SLOT_Y = 26;
    private static final int INPUT_X = 16;
    private static final int TARGET_X = 69;
    private static final int OUTPUT_X = 122;

    private final Component site;
    private final Landscape landscape;

    private PlanetarySamplingEmiRecipe(Landscape landscape, String siteKey, Block target, ItemEntry<?> sample) {
        super(CATEGORY, GTOCore.id("/planetary_sampling/" + sample.getId().getPath()), 156, 60);
        this.landscape = landscape;
        site = Component.translatable(siteKey);
        inputs.add(EmiStack.of(GTOItems.SAMPLE_TUBE.get()));
        catalysts.add(EmiStack.of(target.asItem()));
        outputs.add(EmiStack.of(sample.get()));
    }

    public static void register(EmiRegistry registry) {
        registry.addCategory(CATEGORY);
        registry.addRecipe(new PlanetarySamplingEmiRecipe(Landscape.EARTH, "gtocore.dimension.overworld", EarthSurvey.TARGET, GTOItems.EARTH_GEOLOGICAL_SAMPLE));
        registry.addRecipe(new PlanetarySamplingEmiRecipe(Landscape.MOON, "biome.gtocore.lunar_highlands", ModBlocks.MOON_STONE.get(), GTOItems.LUNAR_HIGHLAND_SAMPLE));
        registry.addRecipe(new PlanetarySamplingEmiRecipe(Landscape.MOON, "gtocore.sampling.lunar_wastelands", ModBlocks.MOON_SAND.get(), GTOItems.LUNAR_WASTELAND_SAMPLE));
        registry.addRecipe(new PlanetarySamplingEmiRecipe(Landscape.MOON, "gtocore.sampling.lunar_deep", ModBlocks.MOON_DEEPSLATE.get(), GTOItems.LUNAR_DEEPSLATE_SAMPLE));
        registry.addRecipe(new PlanetarySamplingEmiRecipe(Landscape.MARS, "gtocore.sampling.martian_wastelands", ModBlocks.MARS_SAND.get(), GTOItems.MARTIAN_SAND_SAMPLE));
        registry.addRecipe(new PlanetarySamplingEmiRecipe(Landscape.MARS, "gtocore.sampling.martian_canyon", ModBlocks.MARS_STONE.get(), GTOItems.MARTIAN_ROCK_SAMPLE));
        registry.addRecipe(new PlanetarySamplingEmiRecipe(Landscape.MARS, "gtocore.sampling.martian_poles", Blocks.SNOW_BLOCK, GTOItems.MARTIAN_SNOW_SAMPLE));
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
        widgets.addText(site, width / 2, 10, landscape.accent, false).horizontalAlign(TextWidget.Alignment.CENTER);
        widgets.addSlot(inputs.getFirst(), INPUT_X, SLOT_Y).drawBack(false);
        widgets.addSlot(catalysts.getFirst(), TARGET_X, SLOT_Y).drawBack(false);
        widgets.addSlot(outputs.getFirst(), OUTPUT_X, SLOT_Y).drawBack(false).recipeContext(this);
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
                12, 12, 8, 6, 6, 5, 5, 7, 11, 11, 11, 8, 5, 4, 4, 4, 5, 6, 6, 10, 10, 7, 6, 6, 5, 5, 6, 8, 13, 13);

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

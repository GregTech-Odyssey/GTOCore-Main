package com.gtocore.integration.emi.rune;

import com.gtocore.common.data.machines.MythicBotanyMachines;
import com.gtocore.common.machine.magic.rune.CentralRuneHolderMachine;

import com.gtolib.utils.RLUtils;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import org.jetbrains.annotations.Nullable;
import vazkii.botania.api.recipe.RuneRitualRecipe;
import vazkii.botania.common.rune.RuneRitualRecipes;

import java.util.ArrayList;
import java.util.List;

/**
 * 符文仪式的 EMI 分类：沿用原模组的仪式背景，按坐标摆放中心符文与支托上的符文，
 * 底部一排放置投入材料与产出，并在左下绘制魔力条。
 */
public final class RuneRitualEmiCategory extends EmiRecipeCategory {

    public static final RuneRitualEmiCategory CATEGORY = new RuneRitualEmiCategory();

    private static final ResourceLocation BACKGROUND = RLUtils.fromNamespaceAndPath("mythicbotany", "textures/gui/jei_ritual.png");
    private static final ResourceLocation MANA_BAR = RLUtils.fromNamespaceAndPath("botania", "textures/gui/mana_hud.png");
    private static final int BASE_WIDTH = 136;
    private static final int BASE_HEIGHT = 196;
    private static final int RUNE_STEP = 14;
    private static final int RUNE_SLOT = 14;
    private static final int WIDTH = BASE_WIDTH + 11 * (RUNE_STEP - 12);
    private static final int HEIGHT = BASE_HEIGHT + 11 * (RUNE_STEP - 12);
    private static final int CENTER_X = 2 + 5 * RUNE_STEP + RUNE_SLOT / 2;
    private static final int INPUT_Y = 138 + 11 * (RUNE_STEP - 12);
    private static final int OUTPUT_Y = 170 + 11 * (RUNE_STEP - 12);
    private static final int MANA_X = 28;
    private static final int MANA_Y = 189 + 11 * (RUNE_STEP - 12);

    private RuneRitualEmiCategory() {
        super(RLUtils.fromNamespaceAndPath("mythicbotany", "rune_ritual"), EmiStack.of(MythicBotanyMachines.CENTRAL_RUNE_HOLDER.asStack()));
    }

    @Override
    public Component getName() {
        return Component.translatable("emi.category.mythicbotany.rune_ritual");
    }

    public static void register(EmiRegistry registry) {
        registry.addCategory(CATEGORY);
        for (RuneRitualRecipe recipe : registry.getRecipeManager().getAllRecipesFor(RuneRitualRecipes.RUNE_RITUAL_TYPE.get())) {
            registry.addRecipe(new RuneRitualEmiRecipe(recipe));
        }
    }

    private static final class RuneRitualEmiRecipe implements EmiRecipe {

        private final RuneRitualRecipe recipe;
        private final List<EmiIngredient> inputs = new ArrayList<>();
        private final List<EmiIngredient> catalysts = new ArrayList<>();
        private final List<EmiStack> outputs = new ArrayList<>();

        private RuneRitualEmiRecipe(RuneRitualRecipe recipe) {
            this.recipe = recipe;
            this.inputs.add(EmiIngredient.of(recipe.getCenterRune()));
            this.catalysts.add(EmiStack.of(MythicBotanyMachines.RUNE_HOLDER.asStack()));
            this.catalysts.add(EmiStack.of(MythicBotanyMachines.CENTRAL_RUNE_HOLDER.asStack()));
            for (RuneRitualRecipe.RunePosition rune : recipe.getRunes()) {
                if (rune.isConsumed()) {
                    this.inputs.add(EmiIngredient.of(rune.getRune()));
                } else {
                    this.catalysts.add(EmiIngredient.of(rune.getRune()));
                }
            }
            for (Ingredient input : recipe.getInputs()) {
                this.inputs.add(EmiIngredient.of(input));
            }
            if (recipe.getSpecialInput() != null) {
                for (Ingredient input : recipe.getSpecialInput().getJeiInputItems()) {
                    this.inputs.add(EmiIngredient.of(input));
                }
            }
            for (ItemStack output : recipe.getOutputs()) {
                this.outputs.add(EmiStack.of(output));
            }
            if (recipe.getSpecialOutput() != null) {
                for (ItemStack stack : recipe.getSpecialOutput().getJeiOutputItems()) {
                    this.outputs.add(EmiStack.of(stack));
                }
            }
        }

        @Override
        public EmiRecipeCategory getCategory() {
            return CATEGORY;
        }

        @Override
        public @Nullable ResourceLocation getId() {
            return recipe.getId();
        }

        @Override
        public List<EmiIngredient> getInputs() {
            return inputs;
        }

        @Override
        public List<EmiIngredient> getCatalysts() {
            return catalysts;
        }

        @Override
        public List<EmiStack> getOutputs() {
            return outputs;
        }

        @Override
        public int getDisplayWidth() {
            return WIDTH;
        }

        @Override
        public int getDisplayHeight() {
            return HEIGHT;
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addTexture(BACKGROUND, 0, 0, WIDTH, HEIGHT, 0, 0, BASE_WIDTH, BASE_HEIGHT, 256, 256);

            addRune(widgets, new RuneRitualRecipe.RunePosition(recipe.getCenterRune(), 0, 0, true));
            for (RuneRitualRecipe.RunePosition rune : recipe.getRunes()) {
                addRune(widgets, rune);
            }

            List<EmiIngredient> inputList = new ArrayList<>();
            for (Ingredient input : recipe.getInputs()) {
                inputList.add(EmiIngredient.of(input));
            }
            if (recipe.getSpecialInput() != null) {
                for (Ingredient input : recipe.getSpecialInput().getJeiInputItems()) {
                    inputList.add(EmiIngredient.of(input));
                }
            }
            int startInX = CENTER_X - inputList.size() * 9;
            for (int i = 0; i < inputList.size(); i++) {
                widgets.addSlot(inputList.get(i), startInX + i * 18, INPUT_Y);
            }

            int startOutX = CENTER_X - outputs.size() * 9;
            for (int i = 0; i < outputs.size(); i++) {
                widgets.addSlot(outputs.get(i), startOutX + i * 18, OUTPUT_Y).recipeContext(this);
            }

            if (recipe.getMana() > 0) {
                widgets.addDrawable(0, 0, WIDTH, HEIGHT, (gui, mouseX, mouseY, delta) -> renderManaBar(gui, MANA_X, MANA_Y, 0x0000FF, 0.75F, recipe.getMana(),
                        (int) Math.min(Integer.MAX_VALUE, CentralRuneHolderMachine.MAX_MANA)));
                widgets.addTooltipText(List.of(Component.translatable("emi.mythicbotany.rune_ritual.mana",
                        recipe.getMana(), (recipe.getMana() + 19L) / 20L)), MANA_X, MANA_Y, 102, 5);
            }
        }

        private static void renderManaBar(GuiGraphics gui, int x, int y, int color, float alpha, int mana, int maxMana) {
            RenderSystem.setShaderColor(1F, 1F, 1F, alpha);
            gui.blit(MANA_BAR, x, y, 0, 0, 102, 5);
            int percentage = maxMana <= 0 ? 0 : Math.max(0, (int) ((double) mana / (double) maxMana * 100));
            if (percentage == 0 && mana > 0) {
                percentage = 1;
            }
            gui.blit(MANA_BAR, x + 1, y + 1, 0, 5, 100, 3);
            float red = (color >> 16 & 0xFF) / 255F;
            float green = (color >> 8 & 0xFF) / 255F;
            float blue = (color & 0xFF) / 255F;
            RenderSystem.setShaderColor(red, green, blue, alpha);
            gui.blit(MANA_BAR, x + 1, y + 1, 0, 5, Math.min(100, percentage), 3);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        }

        private void addRune(WidgetHolder widgets, RuneRitualRecipe.RunePosition rune) {
            int x = 2 + RUNE_STEP * (rune.getX() + 5);
            int y = 2 + RUNE_STEP * (-rune.getZ() + 5);
            widgets.addSlot(EmiIngredient.of(rune.getRune()), x, y)
                    .customBackground(BACKGROUND, 0, 0, RUNE_SLOT, RUNE_SLOT)
                    .drawBack(false)
                    .appendTooltip(Component.translatable(rune.getX() == 0 && rune.getZ() == 0 ? "tooltip.mythicbotany.rune_central" : "tooltip.mythicbotany.rune_offset", rune.getX(), rune.getZ()))
                    .appendTooltip(Component.translatable(rune.isConsumed() ? "tooltip.mythicbotany.rune_consume" : "tooltip.mythicbotany.rune_keep"));
        }
    }
}

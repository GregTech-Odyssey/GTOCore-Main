package com.gtocore.data.recipe.classified;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.common.data.GTORecipeDataKeys;
import com.gtocore.common.machine.multiblock.electric.SodiumReactorLogic;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.ui.EnergyTierPreview;
import com.gregtechceu.gtceu.api.recipe.ui.RecipeTierPreview;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

import java.util.List;

import static com.gtocore.common.data.GTORecipeTypes.AQUEOUS_REACTOR_RECIPES;
import static com.gtocore.common.data.GTORecipeTypes.FISSION_REACTOR_RECIPES;
import static com.gtocore.common.data.GTORecipeTypes.SODIUM_REACTOR_RECIPES;

final class FissionReactor {

    // 预览工厂属于全局列表，配方重载时不重复登记。
    static {
        if (GTCEu.isClientSide()) {
            RecipeTierPreview.register(recipe -> recipe.recipeType == AQUEOUS_REACTOR_RECIPES || recipe.recipeType == SODIUM_REACTOR_RECIPES ?
                    new ReactorPreview(recipe) : null);
        }
    }

    public static void init() {
        // 客户端额定配方按总功率展示。EUt 会推算单安电压，需在其后标明实际电压等级。
        if (GTCEu.isClientSide()) {
            AQUEOUS_REACTOR_RECIPES.addToMainCategory(AQUEOUS_REACTOR_RECIPES.recipeBuilder("homogeneous_fission_fuel_2")
                    .inputFluids(GTOMaterials.HomogeneousFissionFuel2, 1000)
                    .outputFluids(GTOMaterials.SpentHomogeneousFissionFuel2, 1000)
                    .EUt(-12_288)
                    .tier(GTValues.HV)
                    .duration(600 * 20)
                    .build());

            AQUEOUS_REACTOR_RECIPES.addToMainCategory(AQUEOUS_REACTOR_RECIPES.recipeBuilder("homogeneous_fission_fuel_1")
                    .inputFluids(GTOMaterials.HomogeneousFissionFuel1, 1000)
                    .outputFluids(GTOMaterials.SpentHomogeneousFissionFuel1, 1000)
                    .EUt(-16_384)
                    .tier(GTValues.HV)
                    .duration(900 * 20)
                    .build());

            for (int rods = 1; rods <= 16; rods++) {
                sodiumBatch(rods, true);
                sodiumBatch(rods, false);
            }
        }

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_uranium_dual")
                .inputItems(GTOItems.REACTOR_URANIUM_DUAL)
                .outputItems(GTOItems.DEPLETED_REACTOR_URANIUM_DUAL)
                .EUt(40)
                .duration(144000)
                .addData(GTORecipeDataKeys.FR_HEAT, 5)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_uranium_quad")
                .inputItems(GTOItems.REACTOR_URANIUM_QUAD)
                .outputItems(GTOItems.DEPLETED_REACTOR_URANIUM_QUAD)
                .EUt(50)
                .duration(180000)
                .addData(GTORecipeDataKeys.FR_HEAT, 6)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_naquadah_simple")
                .inputItems(GTOItems.REACTOR_NAQUADAH_SIMPLE)
                .outputItems(GTOItems.DEPLETED_REACTOR_NAQUADAH_SIMPLE)
                .EUt(300)
                .duration(320000)
                .addData(GTORecipeDataKeys.FR_HEAT, 7)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_uranium_simple")
                .inputItems(GTOItems.REACTOR_URANIUM_SIMPLE)
                .outputItems(GTOItems.DEPLETED_REACTOR_URANIUM_SIMPLE)
                .EUt(30)
                .duration(112000)
                .addData(GTORecipeDataKeys.FR_HEAT, 4)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_thorium_dual")
                .inputItems(GTOItems.REACTOR_THORIUM_DUAL)
                .outputItems(GTOItems.DEPLETED_REACTOR_THORIUM_DUAL)
                .EUt(80)
                .duration(172800)
                .addData(GTORecipeDataKeys.FR_HEAT, 2)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_mox_quad")
                .inputItems(GTOItems.REACTOR_MOX_QUAD)
                .outputItems(GTOItems.DEPLETED_REACTOR_MOX_QUAD)
                .EUt(30)
                .duration(128000)
                .addData(GTORecipeDataKeys.FR_HEAT, 8)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_thorium_quad")
                .inputItems(GTOItems.REACTOR_THORIUM_QUAD)
                .outputItems(GTOItems.DEPLETED_REACTOR_THORIUM_QUAD)
                .EUt(100)
                .duration(216000)
                .addData(GTORecipeDataKeys.FR_HEAT, 3)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_mox_dual")
                .inputItems(GTOItems.REACTOR_MOX_DUAL)
                .outputItems(GTOItems.DEPLETED_REACTOR_MOX_DUAL)
                .EUt(20)
                .duration(100800)
                .addData(GTORecipeDataKeys.FR_HEAT, 7)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_mox_simple")
                .inputItems(GTOItems.REACTOR_MOX_SIMPLE)
                .outputItems(GTOItems.DEPLETED_REACTOR_MOX_SIMPLE)
                .EUt(10)
                .duration(78400)
                .addData(GTORecipeDataKeys.FR_HEAT, 6)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_naquadah_quad")
                .inputItems(GTOItems.REACTOR_NAQUADAH_QUAD)
                .outputItems(GTOItems.DEPLETED_REACTOR_NAQUADAH_QUAD)
                .EUt(700)
                .duration(720000)
                .addData(GTORecipeDataKeys.FR_HEAT, 9)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_naquadah_dual")
                .inputItems(GTOItems.REACTOR_NAQUADAH_DUAL)
                .outputItems(GTOItems.DEPLETED_REACTOR_NAQUADAH_DUAL)
                .EUt(500)
                .duration(480000)
                .addData(GTORecipeDataKeys.FR_HEAT, 8)
                .save();

        FISSION_REACTOR_RECIPES.recipeBuilder("reactor_thorium_simple")
                .inputItems(GTOItems.REACTOR_THORIUM_SIMPLE)
                .outputItems(GTOItems.DEPLETED_REACTOR_THORIUM_SIMPLE)
                .EUt(60)
                .duration(134400)
                .addData(GTORecipeDataKeys.FR_HEAT, 1)
                .save();
    }

    // 只登记整批用棒关系。冷却剂按实际换热量消耗，运行及出料仍由控制器结算。
    private static void sodiumBatch(int rods, boolean uranium) {
        int exciters = SodiumReactorLogic.exciters(rods);
        int ticks = (int) Math.round(20 * SodiumReactorLogic.durationSeconds(uranium ? 1 : 2) / SodiumReactorLogic.operatingSpeed(false));
        double power = SodiumReactorLogic.power(rods, SodiumReactorLogic.OPERATING);
        var builder = SODIUM_REACTOR_RECIPES.recipeBuilder((uranium ? "uranium_" : "thorium_") + rods)
                .circuitMeta(rods)
                .inputItems(GTOItems.URANIUM_235_EXCITER_FUEL_ROD, exciters)
                .inputItems(uranium ? GTOItems.URANIUM_238_BREEDING_ROD : GTOItems.THORIUM_BREEDING_ROD, rods)
                .outputItems(GTOItems.BURNT_URANIUM_FUEL_ROD, uranium ? exciters + rods : exciters)
                .EUt(-Math.round(power))
                .tier(GTValues.EV)
                .duration(ticks)
                .addData(GTORecipeDataKeys.EU, Math.round(power * ticks));
        if (!uranium) builder.outputItems(GTOItems.BURNT_THORIUM_FUEL_ROD, rods);
        SODIUM_REACTOR_RECIPES.addToMainCategory(builder.build());
    }

    // 多安发电按控制器等级换算电流，不按总功率推算单安电压。
    private record ReactorPreview(GTRecipeDefinition recipe) implements RecipeTierPreview {

        private static final List<Component> LABELS = List.of(Component.translatable("gtceu.recipe.info.eu_generation"),
                Component.translatable("gtceu.recipe.info.total_eu"));

        @Override
        public int minTier() {
            return recipe.tier;
        }

        @Override
        public int maxTier() {
            return recipe.tier;
        }

        @Override
        public Component tierName(int tier) {
            return Component.literal(GTValues.VN[tier]).withStyle(EnergyTierPreview.tierFormats(tier));
        }

        @Override
        public List<Component> tooltip() {
            return List.of(ElectricText.flowOf(recipe.getOutputEUt(), recipe.tier));
        }

        @Override
        public boolean hasStepper() {
            return false;
        }

        @Override
        public boolean supportsPerfect() {
            return false;
        }

        @Override
        public int duration(int tier, boolean perfect) {
            return recipe.duration;
        }

        @Override
        public List<Component> rowLabels() {
            return LABELS;
        }

        @Override
        public Component rowValue(int row, int tier, boolean perfect) {
            long eu = recipe.getOutputEUt();
            if (row == 1) {
                // 钠冷堆的每刻功率有小数，按整批取整，避免累积误差。
                return ElectricText.energyExact(recipe.recipeType == SODIUM_REACTOR_RECIPES ? recipe.data.getLong(GTORecipeDataKeys.EU) : eu * recipe.duration);
            }
            var detail = ElectricText.power(eu).append("\n").append(ElectricText.flowOf(eu, recipe.tier));
            return ElectricText.powerReadable(eu).withStyle(style -> style.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, detail)));
        }
    }
}

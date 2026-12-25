package com.gtocore.integration.emi.space;

import com.gtocore.api.data.RocketFuels;
import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.machines.MultiBlockG;

import com.gtolib.GTOCore;

import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTDimensionMarkers;
import com.gregtechceu.gtceu.integration.emi.recipe.FrontLitEmiStack;

import net.minecraft.network.chat.Component;
import net.minecraftforge.fluids.FluidStack;

import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;

public class SatelliteEmiCategory extends EmiRecipeCategory {

    static final EmiRecipeCategory CATEGORY = new SatelliteEmiCategory();

    private SatelliteEmiCategory() {
        super(GTOCore.id("satellite"), EmiStack.of(GTOItems.PLANET_DATA_CHIP));
    }

    @Override
    public Component getName() {
        return Component.translatable("gtocore.satellite_control_center.emi.launch_satellite");
    }

    public static void register(EmiRegistry registry) {
        registry.addCategory(CATEGORY);
        registry.addWorkstation(CATEGORY, new FrontLitEmiStack(MultiBlockG.SATELLITE_CONTROL_CENTER.asStack()));
        for (var entry : RocketFuels.SATELLITE_TARGETS) {
            var dimMarker = GTRegistries.DIMENSION_MARKERS.getOrDefault(entry.getLocation(), GTDimensionMarkers.OVERWORLD);
            if (dimMarker.getIcon().isEmpty()) {
                GTOCore.LOGGER.warn("Skipping satellite EMI recipe for {} because its dimension marker icon is empty", entry.getLocation());
                continue;
            }
            registry.addRecipe(SatelliteEmiRecipe.fromInputOutput(GTOCore.id("satellite/launch_satellite/" + entry.getKey()), dimMarker, b -> b.inputItems(RocketFuels.getRocket(entry.getTier()))
                    .inputFluids(new FluidStack(RocketFuels.getFuel(entry.getTier()), 16000))));
        }
    }
}

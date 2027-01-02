package com.gtocore.common.machine.multiblock.electric.space;

import com.gtocore.common.saved.DysonSphereSavaedData;
import com.gtocore.data.IdleReason;

import com.gtolib.api.data.GTODimensions;
import com.gtolib.utils.MachineUtils;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.api.transfer.key.Keys;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import earth.terrarium.adastra.api.planets.PlanetApi;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class SpaceProbeSurfaceReceptionMachine extends DysonSphereConsumerMachine {

    public SpaceProbeSurfaceReceptionMachine(MetaMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    public GTRecipe getRealRecipe(@NotNull RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
        if (!PlanetApi.API.isSpace(getLevel())) {
            IdleReason.ONLY_IN_SPACE.setReason(this);
            return null;
        }
        recipe = RecipeModifier.perfectOverclocking(this, unit, recipe);
        if (recipe == null) return null;
        var team = DysonSphereSavaedData.team(getOwnerUUID());
        if (team == null) return recipe;
        var sphere = DysonSphereSavaedData.find(team, GTODimensions.getGalaxy(getDimension()));
        if (sphere == null || sphere.inUse()) return recipe;
        int multiplier = sphere.deployed() / 100;
        var outputs = recipe.fluidOutputs;
        if (multiplier < 2 || outputs.isEmpty() || outputs.chance(0) == 0) return recipe;
        long amount = Keys.multiply(outputs.amount(0), multiplier);
        if (amount <= outputs.amount(0)) return recipe;
        recipe.fluidOutputs = outputs.withAmount(0, amount);
        return usingSphere(recipe, team, multiplier * 100);
    }

    @Override
    public boolean handleTickRecipe(GTRecipe recipe) {
        if (super.handleTickRecipe(recipe)) {
            Level level = getLevel();
            if (level == null) return false;
            if (getOffsetTimer() % 20 == 0) {
                BlockPos pos = MachineUtils.getOffsetPos(8, 28, getFrontFacing(), getPos());
                for (int i = -4; i < 5; i++) {
                    for (int j = -4; j < 5; j++) {
                        if (!level.canSeeSky(pos.offset(i, 0, j))) {
                            IdleReason.SKY_OBSTRUCTED.setReason(this);
                            return false;
                        }
                    }
                }
                return true;
            }
            return true;
        }
        return false;
    }

    @Override
    public void customText(@NotNull List<Component> textList) {
        super.customText(textList);
        if (!MultiblockPage.isScreenText()) textList.add(Component.translatable("gtocore.machine.dyson_sphere.amount", moduleCount()));
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addReading("gtocore.machine.dyson_sphere.amount", MultiblockPage.numberText(this::moduleCount, ""));
    }
}

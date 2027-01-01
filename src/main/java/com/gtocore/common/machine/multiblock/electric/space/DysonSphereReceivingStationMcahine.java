package com.gtocore.common.machine.multiblock.electric.space;

import com.gtocore.common.data.GTOFluids;
import com.gtocore.common.saved.DysonSphereSavaedData;
import com.gtocore.common.saved.DysonSphereSavaedData.Sphere;
import com.gtocore.data.IdleReason;

import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.scope.MachineScopeTrait;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.handler.ICustomRecipeLogicHolder;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

import com.suried.gtoutils.scope.Poll;
import com.suried.gtoutils.scope.Scope;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class DysonSphereReceivingStationMcahine extends DysonSphereConsumerMachine implements ICustomRecipeLogicHolder {

    public DysonSphereReceivingStationMcahine(MetaMachineBlockEntity holder) {
        super(holder);
    }

    @Override
    void watchSphere(Scope scope, MachineScopeTrait<DysonSphereConsumerMachine> self) {
        scope.watch(() -> {
            if (!self.formed()) return 0;
            Poll.every(20);
            return signalStrength(getDamage());
        }, strength -> updateSignal());
    }

    @Override
    public void customText(@NotNull List<Component> textList) {
        super.customText(textList);
        if (MultiblockPage.isScreenText()) return;
        var sphere = sphere();
        textList.add(Component.translatable("gtocore.machine.dyson_sphere.amount", sphere == null ? 0 : sphere.count()));
        textList.add(Component.translatable("gtocore.machine.dyson_sphere.voltage", ElectricText.power(sphere != null && sphere.deployed() > 0 ? getOverclockVoltage() : 0)));
        textList.add(Component.translatable("gtocore.machine.fission_reactor.damaged", sphere == null ? 0 : sphere.damage()).append("%"));
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addReading("gtocore.machine.dyson_sphere.amount", MultiblockPage.numberText(this::moduleCount, ""));
        page.addReading("gtocore.machine.dyson_sphere.voltage", MultiblockPage.cached(() -> {
            var sphere = sphere();
            return sphere != null && sphere.deployed() > 0 ? getOverclockVoltage() : 0L;
        }, ElectricText::power));
        page.addReading("gtocore.machine.fission_reactor.damaged", MultiblockPage.percentText(this::getDamage))
                .bindLevel(() -> getDamage() > 60 ? com.gregtechceu.gtceu.uipro.Level.WARNING : com.gregtechceu.gtceu.uipro.Level.NORMAL);
    }

    private int getDamage() {
        var sphere = sphere();
        return sphere == null ? 0 : sphere.damage();
    }

    @Override
    public GTRecipeDefinition createCustomRecipe(RecipeHandlerUnit unit) {
        var team = DysonSphereSavaedData.team(getOwnerUUID());
        if (team == null) {
            IdleReason.DYSON_SPHERE_NO_OWNER.setReason(this);
            return null;
        }
        var sphere = DysonSphereSavaedData.find(team, GTODimensions.getGalaxy(getDimension()));
        if (sphere == null || sphere.count() == 0) {
            IdleReason.DYSON_SPHERE_EMPTY.setReason(this);
            return null;
        }
        if (sphere.folded()) {
            IdleReason.DYSON_SPHERE_FOLDED.setReason(this);
            return null;
        }
        if (sphere.inUse()) {
            IdleReason.DYSON_SPHERE_IN_USE.setReason(this);
            return null;
        }
        int distance = GTODimensions.getPlanetDistances(getDimension());
        if (distance == 0) {
            IdleReason.ONLY_ON_PLANET.setReason(this);
            return null;
        }
        int modules = sphere.deployed();
        return getRecipeBuilder().duration(20)
                .CWUt(Math.max(1, modules * distance / 10))
                .EUt(-GTValues.V[GTValues.MAX] * modules * (50 - Math.max(0, sphere.damage() - 60)) / 50)
                .inputFluids(GTOFluids.GELID_CRYOTHEUM.get(), Math.max(1, (int) Math.sqrt(modules)))
                .build();
    }

    @Override
    protected GTRecipe getRealRecipe(RecipeHandlerUnit unit, GTRecipe recipe) {
        recipe = super.getRealRecipe(unit, recipe);
        if (recipe == null) return null;
        var team = DysonSphereSavaedData.team(getOwnerUUID());
        var sphere = DysonSphereSavaedData.find(team, GTODimensions.getGalaxy(getDimension()));
        return sphere == null ? null : usingSphere(recipe, team, sphere.deployed());
    }

    @Override
    public long requestCWU(long cwut, boolean simulate) {
        var recipeLogic = getRecipeLogic();
        if (simulate && recipeLogic.isWorking() && recipeLogic.getProgress() >= recipeLogic.getMaxProgress()) {
            return cwut;
        }
        return getComputationProvider().requestCWU(cwut, simulate);
    }

    @Override
    void onSphereFinished(Sphere sphere) {
        if (GTValues.RNG.nextFloat() >= 0.01F * (1 + (double) sphere.count() / 128)) return;
        if (sphere.damage() > 99) {
            sphere.setData(sphere.count() - 1, 0);
        } else {
            sphere.setData(sphere.count(), sphere.damage() + 1);
        }
    }

    @Override
    public int getOutputSignal(@Nullable Direction side) {
        if (!isFormed() || side != getFrontFacing().getOpposite()) {
            return 0;
        }
        return signalStrength(getDamage());
    }

    private static int signalStrength(int damage) {
        if (damage <= 60) {
            return 0;
        }
        return Math.min(15, (15 * (damage - 60) + 39) / 40);
    }

    @Override
    public boolean canConnectRedstone(@NotNull Direction side) {
        return side == getFrontFacing();
    }

    @Override
    public boolean keepSubscribing() {
        return true;
    }

    @Override
    public boolean alwaysSearchRecipe() {
        return true;
    }
}

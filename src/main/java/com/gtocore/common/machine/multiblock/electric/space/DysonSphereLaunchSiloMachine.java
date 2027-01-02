package com.gtocore.common.machine.multiblock.electric.space;

import com.gtocore.common.data.StarMapDysonSync;
import com.gtocore.common.saved.DysonSphereSavaedData;
import com.gtocore.common.saved.DysonSphereSavaedData.Sphere;
import com.gtocore.data.IdleReason;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.machine.multiblock.ElectricMultiblockMachine;
import com.gtolib.api.scope.MachineScopeTrait;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.uipro.data.SyncValue;
import com.gregtechceu.gtceu.uipro.elements.Button;
import com.gregtechceu.gtceu.uiwidgets.multiblock.ControlPanel;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import com.gto.datasynclib.annotations.SaveToDisk;

import com.suried.gtoutils.scope.Poll;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@DataGeneratorScanned
public final class DysonSphereLaunchSiloMachine extends ElectricMultiblockMachine {

    @RegisterLanguage(en = "Fold", cn = "收起")
    private static final Component FOLD = Component.translatable("gtocore.machine.dyson_sphere.fold");

    @RegisterLanguage(en = "Deploy", cn = "展开")
    private static final Component DEPLOY = Component.translatable("gtocore.machine.dyson_sphere.deploy");

    @RegisterLanguage(en = "Folding stops power generation and probe bonuses. Modules and damage are preserved.", cn = "收起后停止发电与探测增产，保留模块和损伤。")
    private static final Component FOLD_HINT = Component.translatable("gtocore.machine.dyson_sphere.fold_hint");

    @RegisterLanguage(en = "Only members of the silo owner's team can do this.", cn = "仅发射井所有者及其队友可操作。")
    private static final Component NOT_TEAM = Component.translatable("gtocore.machine.dyson_sphere.not_team");

    private ResourceKey<Level> dimension;

    @SaveToDisk
    @Nullable
    private UUID launchTeam;

    @SaveToDisk(defaultValue = "false")
    private boolean launchParty;

    public DysonSphereLaunchSiloMachine(MetaMachineBlockEntity holder) {
        super(holder);
        new MachineScopeTrait<>(this, (scope, self) -> {
            scope.watch(self::team, team -> recipeLogic.updateTickSubscription());
            scope.watch(() -> {
                if (!self.formed()) return false;
                Poll.every(20);
                var sphere = sphere();
                return sphere != null && sphere.count() >= StarMapDysonSync.COMPLETE;
            }, full -> {
                if (!full) recipeLogic.updateTickSubscription();
            });
        });
    }

    private ResourceKey<Level> getDimension() {
        if (dimension == null) {
            var currentDimension = Objects.requireNonNull(getLevel()).dimension();
            dimension = GTODimensions.isOverworld(currentDimension) ? Level.OVERWORLD : currentDimension;
        }
        return dimension;
    }

    @Nullable
    private Sphere sphere() {
        if (isRemote()) return null;
        return DysonSphereSavaedData.find(DysonSphereSavaedData.team(getOwnerUUID()), GTODimensions.getGalaxy(getDimension()));
    }

    @Override
    public GTRecipe getRealRecipe(@NotNull RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
        if (!GTODimensions.isPlanet(getDimension()) || GTODimensions.getGalaxy(getDimension()) == null) {
            IdleReason.ONLY_ON_PLANET.setReason(this);
            return null;
        }
        var team = DysonSphereSavaedData.team(getOwnerUUID());
        if (team == null) {
            IdleReason.DYSON_SPHERE_NO_OWNER.setReason(this);
            return null;
        }
        var sphere = DysonSphereSavaedData.find(team, GTODimensions.getGalaxy(getDimension()));
        if (sphere != null && sphere.count() >= StarMapDysonSync.COMPLETE) {
            IdleReason.DYSON_SPHERE_COMPLETE.setReason(this, sphere.count());
            return null;
        }
        int distance = GTODimensions.getPlanetDistances(getDimension());
        if (distance > 0) recipe.duration = recipe.duration * distance / 4;
        return RecipeModifier.overclocking(this, unit, recipe, 1, 1, 0.85);
    }

    @Override
    public void beforeWorking(@NotNull RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
        launchTeam = DysonSphereSavaedData.team(getOwnerUUID());
        launchParty = launchTeam != null && !launchTeam.equals(getOwnerUUID());
        super.beforeWorking(unit, recipe);
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        var recipe = getRecipeLogic().getLastRecipe();
        if (recipe != null) DysonSphereSavaedData.finishLaunch(launchTeam, GTODimensions.getGalaxy(getDimension()), recipe.parallels, launchParty);
        launchTeam = null;
        launchParty = false;
    }

    @Override
    public void onStructureInvalid() {
        super.onStructureInvalid();
        launchTeam = null;
        launchParty = false;
    }

    @Override
    public void addControls(ControlPanel controls) {
        super.addControls(controls);
        var button = Button.of(Button.WIDTH);
        var folded = button.addSyncValue(SyncValue.ofBool(() -> {
            var sphere = sphere();
            return sphere != null && sphere.folded();
        }));
        button.bindClientText(() -> (folded.getValue() ? DEPLOY : FOLD).getString());
        controls.addServerButton(Component.translatable("gtceu.dyson_sphere"), button, this::toggleFolded, FOLD_HINT);
    }

    private void toggleFolded(Player player) {
        var team = DysonSphereSavaedData.team(getOwnerUUID());
        if (team == null || !team.equals(DysonSphereSavaedData.team(player.getUUID()))) {
            player.displayClientMessage(NOT_TEAM, true);
            return;
        }
        var sphere = DysonSphereSavaedData.find(team, GTODimensions.getGalaxy(getDimension()));
        if (sphere == null || sphere.count() == 0) {
            player.displayClientMessage(IdleReason.DYSON_SPHERE_EMPTY.reason(), true);
        } else if (sphere.inUse()) {
            player.displayClientMessage(IdleReason.DYSON_SPHERE_IN_USE.reason(), true);
        } else {
            sphere.setFolded(!sphere.folded());
        }
    }

    @Override
    public void customText(@NotNull List<Component> textList) {
        super.customText(textList);
        var sphere = sphere();
        if (sphere != null && sphere.inUse()) textList.add(Component.translatable("gtceu.multiblock.large_miner.working"));
        if (!MultiblockPage.isScreenText()) textList.add(Component.translatable("gtocore.machine.dyson_sphere.amount", sphere == null ? 0 : sphere.count()));
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addReading("gtocore.machine.dyson_sphere.amount", MultiblockPage.numberText(() -> {
            var sphere = sphere();
            return sphere == null ? 0 : sphere.count();
        }, ""));
    }
}

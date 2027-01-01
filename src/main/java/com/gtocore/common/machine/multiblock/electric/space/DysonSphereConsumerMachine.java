package com.gtocore.common.machine.multiblock.electric.space;

import com.gtocore.common.saved.DysonSphereSavaedData;
import com.gtocore.common.saved.DysonSphereSavaedData.Sphere;
import com.gtocore.data.IdleReason;

import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.machine.multiblock.ElectricMultiblockMachine;
import com.gtolib.api.scope.MachineScopeTrait;
import com.gtolib.gtm.RecipeLogicExt;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import com.gto.datasynclib.annotations.SaveToDisk;

import com.suried.gtoutils.schedule.Cadence;
import com.suried.gtoutils.scope.Scope;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

abstract class DysonSphereConsumerMachine extends ElectricMultiblockMachine {

    private final MachineScopeTrait<DysonSphereConsumerMachine> scopeTrait;
    private ResourceKey<Level> dimension;
    @Nullable
    private GTRecipe sphereRecipe;
    @Nullable
    private UUID candidateTeam;
    private int candidateModules;
    @Nullable
    private Sphere heldSphere;
    private boolean waitingForSphere;

    @SaveToDisk(defaultValue = "false")
    private boolean use;

    @SaveToDisk
    @Nullable
    private UUID activeTeam;

    @SaveToDisk(defaultValue = "false")
    private boolean activeParty;

    @SaveToDisk(defaultValue = "0")
    private int requiredModules;

    DysonSphereConsumerMachine(MetaMachineBlockEntity holder) {
        super(holder);
        scopeTrait = new MachineScopeTrait<>(this, (scope, self) -> {
            watchSphere(scope, self);
            scope.watch(self::team, team -> recipeLogic.updateTickSubscription());
            scope.when(() -> self.formed() && self.get(machine -> machine.waitingForSphere),
                    waiting -> waiting.repeat(Cadence.every(20), recipeLogic::updateTickSubscription));
        });
    }

    void watchSphere(Scope scope, MachineScopeTrait<DysonSphereConsumerMachine> self) {}

    final ResourceKey<Level> getDimension() {
        if (dimension == null) {
            var current = Objects.requireNonNull(getLevel()).dimension();
            dimension = GTODimensions.isOverworld(current) ? Level.OVERWORLD : current;
        }
        return dimension;
    }

    @Nullable
    final Sphere sphere() {
        if (isRemote()) return null;
        return DysonSphereSavaedData.find(DysonSphereSavaedData.team(getOwnerUUID()), GTODimensions.getGalaxy(getDimension()));
    }

    final int moduleCount() {
        var sphere = sphere();
        return sphere == null ? 0 : sphere.count();
    }

    // 匹配标记只跟随本次运行时配方，不写入共享定义、配方数据或存档。
    final GTRecipe usingSphere(GTRecipe recipe, UUID team, int modules) {
        sphereRecipe = recipe;
        candidateTeam = team;
        candidateModules = modules;
        return recipe;
    }

    @Override
    public final RecipeLogic createRecipeLogic(Object... args) {
        return new Logic(this);
    }

    private void setWaitingForSphere(boolean waiting) {
        if (waitingForSphere == waiting) return;
        waitingForSphere = waiting;
        MachineScopeTrait.changed(this);
    }

    private void releaseSphere() {
        if (heldSphere != null) {
            heldSphere.release(this);
            heldSphere = null;
        }
    }

    private void clearUse() {
        releaseSphere();
        use = false;
        activeTeam = null;
        activeParty = false;
        requiredModules = 0;
        setWaitingForSphere(false);
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        if (heldSphere != null && heldSphere.heldBy(this)) onSphereFinished(heldSphere);
        clearUse();
    }

    void onSphereFinished(Sphere sphere) {}

    private static final class Logic extends RecipeLogicExt {

        private final DysonSphereConsumerMachine consumer;

        private Logic(DysonSphereConsumerMachine consumer) {
            super(consumer);
            this.consumer = consumer;
        }

        @Override
        public boolean checkMatchedRecipeAvailable(RecipeHandlerUnit unit, GTRecipeDefinition match) {
            try {
                return super.checkMatchedRecipeAvailable(unit, match);
            } finally {
                consumer.sphereRecipe = null;
                consumer.candidateTeam = null;
                consumer.candidateModules = 0;
            }
        }

        @Override
        public boolean setupRecipe(RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
            if (consumer.sphereRecipe != recipe) {
                consumer.clearUse();
                return super.setupRecipe(unit, recipe);
            }
            var team = consumer.candidateTeam;
            if (team == null || !team.equals(DysonSphereSavaedData.team(getOwnerUUID()))) return false;
            var sphere = DysonSphereSavaedData.find(team, GTODimensions.getGalaxy(consumer.getDimension()));
            if (sphere == null || sphere.deployed() < consumer.candidateModules || !sphere.acquire(consumer)) return false;
            consumer.heldSphere = sphere;
            consumer.activeTeam = team;
            consumer.activeParty = !team.equals(getOwnerUUID());
            consumer.requiredModules = consumer.candidateModules;
            consumer.use = true;
            boolean started = false;
            try {
                started = super.setupRecipe(unit, recipe);
                return started;
            } finally {
                if (!started) consumer.clearUse();
            }
        }

        @Override
        public void resetRecipeLogic() {
            consumer.clearUse();
            super.resetRecipeLogic();
        }

        @Override
        public void unsubscribe() {
            super.unsubscribe();
            // 暂停和区块卸载只释放运行时占用，保留已扣料的配方及其原归属。
            consumer.releaseSphere();
        }

        @Override
        public void updateTickSubscription() {
            if (isRemoved() || status == SUSPEND || !consumer.isRecipeLogicAvailable() || !consumer.scopeTrait.isOpen()) {
                consumer.setWaitingForSphere(false);
                unsubscribe();
                return;
            }
            if (lastRecipe == null && consumer.heldSphere == null && consumer.use) consumer.clearUse();
            // 旧档探测器的 use=true 已保存增产后的输出，但没有开工队伍。直接续跑，不重新加成或绑定现队。
            if (lastRecipe != null && status != IDLE && consumer.use && consumer.activeTeam != null && consumer.heldSphere == null) {
                var galaxy = GTODimensions.getGalaxy(consumer.getDimension());
                var sphere = DysonSphereSavaedData.findForResume(consumer.activeTeam, galaxy);
                int required = consumer.requiredModules;
                // 空球可能因重启而缺失。个人进度和仍存在的队伍可以补建，解散后的归档无法自行补建或展开。
                if (required <= 0 || (sphere == null && consumer.activeParty && DysonSphereSavaedData.disbandedParty(consumer.activeTeam)) ||
                        (sphere != null && sphere.archived() && (sphere.folded() || sphere.count() < required))) {
                    resetRecipeLogic();
                    return;
                }
                if (sphere == null || !sphere.acquireForResume(consumer, required)) {
                    unsubscribe();
                    consumer.setWaitingForSphere(true);
                    if (!isWaiting()) {
                        // setStatus 会同步回调本方法，由内层设置等待原因。
                        setWaiting(null);
                        return;
                    }
                    if (sphere == null || sphere.count() == 0) IdleReason.DYSON_SPHERE_EMPTY.setReason(consumer);
                    else if (sphere.folded()) IdleReason.DYSON_SPHERE_FOLDED.setReason(consumer);
                    else if (sphere.count() < required) IdleReason.DYSON_SPHERE_SHORT.setReason(consumer, required, sphere.count());
                    else IdleReason.DYSON_SPHERE_IN_USE.setReason(consumer);
                    return;
                }
                consumer.heldSphere = sphere;
            }
            consumer.setWaitingForSphere(false);
            super.updateTickSubscription();
        }
    }
}

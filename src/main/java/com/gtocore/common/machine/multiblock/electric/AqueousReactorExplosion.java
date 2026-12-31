package com.gtocore.common.machine.multiblock.electric;

import com.gtocore.common.data.GTOBlocks;

import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMedicalConditions;
import com.gregtechceu.gtceu.config.ConfigHolder;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class AqueousReactorExplosion {

    private AqueousReactorExplosion() {}

    static void explode(AqueousReactorMachine machine, float strength) {
        if (!(machine.getLevel() instanceof ServerLevel level) || machine.isRemoved()) return;
        var controller = machine.getPos();
        var back = machine.getFrontFacing().getOpposite();
        var pipe = controller.relative(back);
        var core = controller.relative(back, 2);
        boolean damageTerrain = ConfigHolder.INSTANCE.machines.doesExplosionDamagesTerrain;

        // 原版先判遮挡再炸方块。成型时先让下层反应槽及其通往控制器的管道破裂，避免爆心被实心方块封死。
        if (damageTerrain && machine.isFormed() && level.getBlockState(core).is(GTOBlocks.SOLUTION_CHAMBER.get()) &&
                level.getBlockState(pipe).is(GTBlocks.CASING_STEEL_PIPE.get())) {
            level.removeBlock(core, false);
            level.removeBlock(pipe, false);
        }
        level.removeBlock(controller, false);

        // 原版命中表包含被完全遮挡的玩家。爆炸前记录可见性，避免事后穿过已炸毁的墙，也不以击退量判断。
        var center = Vec3.atCenterOf(core);
        double radius = strength * 2.0;
        var exposed = level.getEntitiesOfClass(ServerPlayer.class, new AABB(core).inflate(radius),
                player -> player.distanceToSqr(center) < radius * radius && Explosion.getSeenPercent(center, player) > 0);
        var explosion = level.explode(null, center.x, center.y, center.z, strength,
                damageTerrain ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
        var hits = explosion.getHitPlayers();
        for (var player : exposed) {
            if (!hits.containsKey(player)) continue;
            var tracker = GTCapabilityHelper.getMedicalConditionTracker(player);
            if (tracker != null) tracker.progressCondition(GTMedicalConditions.CARCINOGEN, 10_000);
        }
    }
}

package com.gtocore.client.overlay;

import com.gtocore.eio_travel.api.ITravelTarget;
import com.gtocore.eio_travel.api.TravelRegistry;
import com.gtocore.eio_travel.api.TravelTargetType;
import com.gtocore.eio_travel.client.travel.TeammateHeadRenderer;
import com.gtocore.eio_travel.logic.TravelHandler;
import com.gtocore.eio_travel.logic.TravelSavedData;
import com.gtocore.eio_travel.logic.TravelUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;

import com.hepdd.gtmthings.utils.TeamUtil;
import com.suried.gtoutils.spatial.BlockRange;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class TravelTargetsClientHandler {

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(TravelTargetsClientHandler::renderLevel);
    }

    public static void renderLevel(RenderLevelStageEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        LocalPlayer player = Minecraft.getInstance().player;
        if (level == null || player == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) {
            return;
        }

        if (!TravelHandler.canTeleport(player)) {
            return;
        }

        boolean itemTeleport = TravelHandler.canItemTeleport(player);
        TravelSavedData data = TravelSavedData.getTravelData(Minecraft.getInstance().level);
        @Nullable
        ITravelTarget anchorTarget = TravelHandler.getTeleportAnchorTarget(player).orElse(null);
        @Nullable
        Player activeTeammate = TravelHandler.getTeleportTeammateTarget(player, anchorTarget);
        @Nullable
        ITravelTarget activeTarget = activeTeammate == null ? anchorTarget : null;
        var staff = TravelHandler.getHeldStaff(player);
        int mask = TravelTargetType.getMask(staff);
        boolean showHidden = TravelTargetType.showsHidden(staff);
        var targets = data.getTravelTargetsWithin(player.blockPosition(), BlockRange.sphere(TravelHandler.maxTargetRange() + 2));
        var minecraft = Minecraft.getInstance();
        var buffers = minecraft.renderBuffers().bufferSource();
        var poseStack = event.getPoseStack();
        var projectedView = minecraft.gameRenderer.getMainCamera().getPosition();
        poseStack.pushPose();
        poseStack.translate(-projectedView.x, -projectedView.y, -projectedView.z);

        // 查询结果是本帧独有的列表，原地保留可见目标，避免为第二遍重复检查传送空间。
        int count = 0;
        double activeDistance = -1;
        for (int i = 0; i < targets.size(); i++) {
            var target = targets.get(i);
            if (!TravelUtils.isTargetEnabled(target, mask, showHidden)) continue;
            double range = itemTeleport ? target.getItem2BlockRange() : target.getBlock2BlockRange();
            double distanceSquared = target.getPos().distToCenterSqr(player.position());
            if (range * range < distanceSquared || distanceSquared < TravelHandler.MIN_TELEPORTATION_DISTANCE_SQUARED || TravelUtils.gto$isTeleportPositionAndSurroundingClear(level, target.getPos()).isEmpty()) {
                continue;
            }
            if (target == activeTarget) {
                activeDistance = distanceSquared;
                continue;
            }
            if (i != count) targets.set(count, target);
            count++;
            TravelRegistry.getRenderer(target).render(target, event.getLevelRenderer(), poseStack, distanceSquared, false);
        }

        // Oculus 会按渲染类型重排同批顶点。先提交背景，再画名称和图标，瞄准目标独立置顶。
        if (count > 0) {
            buffers.endBatch();
            boolean labels = false;
            for (int i = 0; i < count; i++) {
                var target = targets.get(i);
                labels |= TravelRegistry.getRenderer(target).renderLabel(target, poseStack, target.getPos().distToCenterSqr(player.position()), false);
            }
            if (labels) buffers.endBatch();
        }
        if (activeDistance >= 0) {
            var renderer = TravelRegistry.getRenderer(activeTarget);
            renderer.render(activeTarget, event.getLevelRenderer(), poseStack, activeDistance, true);
            buffers.endBatch();
            if (renderer.renderLabel(activeTarget, poseStack, activeDistance, true)) buffers.endBatch();
        }

        if (itemTeleport && TravelTargetType.TEAMMATE.isEnabled(mask)) {
            UUID team = TeamUtil.getTeamUUID(player.getUUID());
            boolean rendered = false;
            for (AbstractClientPlayer other : level.players()) {
                if (!TravelHandler.isTeammateTarget(player, team, other)) continue;
                TeammateHeadRenderer.render(other, poseStack, event.getPartialTick(), other.distanceToSqr(player), other == activeTeammate);
                rendered = true;
            }
            if (rendered) buffers.endBatch();
        }
        poseStack.popPose();
    }
}

package com.gtocore.client.overlay;

import com.gtocore.client.renderer.RenderHelper;
import com.gtocore.common.item.TesseractTargetMarker;
import com.gtocore.common.machine.tesseract.AdvancedTesseractMachine;
import com.gtocore.common.machine.tesseract.TesseractDirectedTarget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.awt.*;
import java.util.Collections;
import java.util.List;

import static com.gregtechceu.gtceu.utils.GTUtil.getClientLevel;

public class TesseractClientHandler {

    private static final float HUE_RED = 0.0f;
    private static final float HUE_PURPLE = 0.8333f;

    private static float lerpHue(float percent) {
        return HUE_RED + percent * (HUE_PURPLE - HUE_RED);
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(TesseractClientHandler::renderLevel);
        MinecraftForge.EVENT_BUS.addListener(TesseractClientHandler::clientTick);
        MinecraftForge.EVENT_BUS.addListener(TesseractClientHandler::onInteractionKeyPressed);
    }

    public static void renderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS || Minecraft.getInstance().player == null) return;
        var item = Minecraft.getInstance().player.getMainHandItem();
        List<TesseractDirectedTarget> directed = TesseractTargetMarker.isTesseractTargetMarker(item) ?
                TesseractTargetMarker.getOrderedTargets(item) : Collections.emptyList();
        var highlights = AdvancedTesseractMachine.HIGHLIGHTS.elementSet();
        if (directed.isEmpty() && highlights.isEmpty()) return;
        queueDirectedHighlights(event, directed);
        for (var faces : highlights) queueBlockHighlights(event, faces);
        RenderHelper.flushHighlights();
        var bufferSource = event.getLevelRenderer().renderBuffers.bufferSource();
        boolean hasLabels = renderDirectedLabels(event, directed, bufferSource);
        for (var faces : highlights) hasLabels |= renderBlockLabels(event, faces, bufferSource);
        if (hasLabels) bufferSource.endBatch();
    }

    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            List.copyOf(AdvancedTesseractMachine.HIGHLIGHTS.elementSet()).forEach(AdvancedTesseractMachine.HIGHLIGHTS::remove);
        }
    }

    private static void queueDirectedHighlights(RenderLevelStageEvent event, List<TesseractDirectedTarget> faces) {
        if (faces.isEmpty()) return;
        var level = getClientLevel();
        var poseStack = event.getPoseStack();
        var totalLength = faces.size() * 2;
        for (int i = 0; i < faces.size(); i++) {
            var face = faces.get(i);
            if (face.pos().dimension() != level.dimension()) continue;
            var order = i + 1;
            int rgb = Color.HSBtoRGB(lerpHue(order / ((float) totalLength * 2)), 1.0f, 1.0f);
            float r = (rgb >> 16 & 255) / 255f;
            float g = (rgb >> 8 & 255) / 255f;
            float b = (rgb & 255) / 255f;

            var faceMinX = face.pos().pos().getX() + (face.face() == Direction.EAST ? 1.0 : 0.0);
            var faceMinY = face.pos().pos().getY() + (face.face() == Direction.UP ? 1.0 : 0.0);
            var faceMinZ = face.pos().pos().getZ() + (face.face() == Direction.SOUTH ? 1.0 : 0.0);
            var faceMaxX = faceMinX + (face.face().getAxis() == Direction.Axis.X ? 0.0 : 1.0);
            var faceMaxY = faceMinY + (face.face().getAxis() == Direction.Axis.Y ? 0.0 : 1.0);
            var faceMaxZ = faceMinZ + (face.face().getAxis() == Direction.Axis.Z ? 0.0 : 1.0);

            RenderHelper.queueHighlightBox(
                    event.getCamera(),
                    poseStack,
                    r, g, b, 0.16f,
                    r, g, b, 0.4f,
                    6,
                    false,
                    faceMinX, faceMinY, faceMinZ,
                    faceMaxX, faceMaxY, faceMaxZ);
        }
    }

    private static boolean renderDirectedLabels(RenderLevelStageEvent event, List<TesseractDirectedTarget> faces, MultiBufferSource bufferSource) {
        var level = getClientLevel();
        var poseStack = event.getPoseStack();
        boolean rendered = false;
        var totalLength = faces.size() * 2;
        for (int i = 0; i < faces.size(); i++) {
            var face = faces.get(i);
            if (face.pos().dimension() != level.dimension()) continue;
            var order = i + 1;
            int rgb = Color.HSBtoRGB(lerpHue(order / ((float) totalLength * 2)), 1.0f, 1.0f);

            var faceMinX = face.pos().pos().getX() + (face.face() == Direction.EAST ? 1.0 : 0.0);
            var faceMinY = face.pos().pos().getY() + (face.face() == Direction.UP ? 1.0 : 0.0);
            var faceMinZ = face.pos().pos().getZ() + (face.face() == Direction.SOUTH ? 1.0 : 0.0);
            var faceMaxX = faceMinX + (face.face().getAxis() == Direction.Axis.X ? 0.0 : 1.0);
            var faceMaxY = faceMinY + (face.face().getAxis() == Direction.Axis.Y ? 0.0 : 1.0);
            var faceMaxZ = faceMinZ + (face.face().getAxis() == Direction.Axis.Z ? 0.0 : 1.0);

            RenderHelper.renderSeeThroughText(
                    event.getCamera(),
                    poseStack,
                    (faceMinX + faceMaxX) / 2.0,
                    (faceMinY + faceMaxY) / 2.0,
                    (faceMinZ + faceMaxZ) / 2.0,
                    rgb,
                    String.valueOf(order),
                    bufferSource);
            rendered = true;
        }
        return rendered;
    }

    private static void queueBlockHighlights(RenderLevelStageEvent event, List<GlobalPos> packedPositions) {
        if (packedPositions.isEmpty()) return;
        var level = getClientLevel();
        var poseStack = event.getPoseStack();
        for (int i = 0; i < packedPositions.size(); i++) {
            var globalPos = packedPositions.get(i);
            if (globalPos.dimension() != level.dimension()) continue;
            var blockPos = globalPos.pos();
            if (!level.isLoaded(blockPos)) continue;
            var order = i + 1;
            int rgb = Color.HSBtoRGB(lerpHue(order / (float) (packedPositions.size() * 2)), 1.0f, 1.0f);

            RenderHelper.queueHighlightBlock(
                    event.getCamera(),
                    poseStack,
                    (rgb >> 16 & 255) / 255f,
                    (rgb >> 8 & 255) / 255f,
                    (rgb & 255) / 255f,
                    3,
                    blockPos,
                    blockPos);
        }
    }

    private static boolean renderBlockLabels(RenderLevelStageEvent event, List<GlobalPos> packedPositions, MultiBufferSource bufferSource) {
        var level = getClientLevel();
        var poseStack = event.getPoseStack();
        boolean rendered = false;
        for (int i = 0; i < packedPositions.size(); i++) {
            var globalPos = packedPositions.get(i);
            if (globalPos.dimension() != level.dimension()) continue;
            var blockPos = globalPos.pos();
            if (!level.isLoaded(blockPos)) continue;
            var order = i + 1;
            int rgb = Color.HSBtoRGB(lerpHue(order / (float) (packedPositions.size() * 2)), 1.0f, 1.0f);

            RenderHelper.renderSeeThroughText(
                    event.getCamera(),
                    poseStack,
                    blockPos,
                    rgb,
                    String.valueOf(order),
                    bufferSource);
            rendered = true;
        }
        return rendered;
    }

    public static void onInteractionKeyPressed(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isPickBlock() &&
                TesseractTargetMarker.isTesseractTargetMarker(Minecraft.getInstance().player.getMainHandItem())) {
            event.setCanceled(true);
            TesseractTargetMarker.sendCopyConfigPacket(getClientLevel(), Minecraft.getInstance().player);
        }
    }
}

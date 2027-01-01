package com.gtocore.eio_travel.client;

import com.gtocore.eio_travel.api.ITravelTarget;

import net.minecraft.client.renderer.LevelRenderer;

import com.mojang.blaze3d.vertex.PoseStack;

public interface TravelRenderer<T extends ITravelTarget> {

    void render(T travelData, LevelRenderer levelRenderer, PoseStack poseStack, double distanceSquared, boolean active);

    /** 在所有方块和边框提交后绘制，返回是否写入了顶点。 */
    default boolean renderLabel(T travelData, PoseStack poseStack, double distanceSquared, boolean active) {
        return false;
    }
}

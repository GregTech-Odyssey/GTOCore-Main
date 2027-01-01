package com.gtocore.eio_travel.client.travel;

import com.gtocore.eio_travel.api.ITravelTarget;
import com.gtocore.eio_travel.client.TravelRenderer;

import com.gtolib.api.client.BlockHighlightMarker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.mojang.blaze3d.vertex.PoseStack;

public interface TravelAnchorRenderer<T extends ITravelTarget> extends TravelRenderer<T> {

    @Override
    default void render(T travelData, LevelRenderer levelRenderer, PoseStack poseStack, double distanceSquared, boolean active) {
        BlockHighlightMarker.renderFrame(Minecraft.getInstance(), poseStack, travelData.getPos(), distanceSquared, active);
    }

    @Override
    default boolean renderLabel(T travelData, PoseStack poseStack, double distanceSquared, boolean active) {
        var info = getRenderInfo(travelData);
        var name = info.name().trim();
        if (name.isEmpty() && info.icon() == Items.AIR) return false;
        var minecraft = Minecraft.getInstance();
        var icon = info.icon() == Items.AIR ? ItemStack.EMPTY : new ItemStack(info.icon());
        BlockHighlightMarker.renderLabel(minecraft, minecraft.gameRenderer.getMainCamera(), poseStack, travelData.getPos(), distanceSquared, active, name, icon, null);
        return true;
    }

    record RenderInfo(String name, Item icon) {}

    RenderInfo getRenderInfo(T travelData);
}

package com.gtocore.api.ae2.gui;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;

import appeng.client.gui.Icon;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.ITooltip;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.Tesselator;
import lombok.Setter;

import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class TinyTextButton extends Button implements ITooltip {

    private final ScreenStyle style;
    @Setter
    private List<Component> tooltips;

    public TinyTextButton(ScreenStyle style, Component pMessage, OnPress pOnPress, Component... tooltips) {
        super(0, 0, 8, 8, pMessage, pOnPress, DEFAULT_NARRATION);
        this.style = style;
        this.tooltips = List.of(tooltips);
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partial) {
        var pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(getX(), getY(), 0.0F);
        pose.scale(0.5f, 0.5f, 1.f);
        Icon bgIcon = isHovered() ? Icon.TOOLBAR_BUTTON_BACKGROUND_HOVER : isFocused() ? Icon.TOOLBAR_BUTTON_BACKGROUND_FOCUS : Icon.TOOLBAR_BUTTON_BACKGROUND;
        bgIcon.getBlitter().dest(0, 0, 16, 16).blit(guiGraphics);
        pose.popPose();

        var stack = guiGraphics.pose();
        stack.pushPose();

        var font = Minecraft.getInstance().font;

        stack.scale(0.5f, 0.5f, 0.5f);
        var matrix = stack.last().pose();

        RenderSystem.disableBlend();
        float X = (getX() + 4.0f) * 2 - font.width(getMessage().getVisualOrderText()) / 2.0f;
        float Y = (getY() + 2.0f) * 2;
        MultiBufferSource.BufferSource buffer = MultiBufferSource.immediate(Tesselator.getInstance().getBuilder());
        int color = isHoveredOrFocused() ? style.getColorOrDefault(PaletteColor.BUTTON_TEXT_HOVER, 0xFF517497) :
                style.getColorOrDefault(PaletteColor.BUTTON_TEXT, 0xFFF2F2F2);
        font.drawInBatch(getMessage(), X, Y, color, !isHoveredOrFocused(), matrix, buffer, Font.DisplayMode.NORMAL, 0, 15728880);
        buffer.endBatch();
        RenderSystem.enableBlend();

        stack.popPose();
    }

    public void setVisibility(boolean visible) {
        this.visible = visible;
    }

    @Override
    public List<Component> getTooltipMessage() {
        return tooltips;
    }

    @Override
    public Rect2i getTooltipArea() {
        return new Rect2i(getX(), getY(), 8, 8);
    }

    @Override
    public boolean isTooltipAreaVisible() {
        return this.visible;
    }
}

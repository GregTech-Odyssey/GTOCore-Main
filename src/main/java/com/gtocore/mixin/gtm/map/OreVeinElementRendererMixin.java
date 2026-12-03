package com.gtocore.mixin.gtm.map;

import com.gtocore.api.gui.GTOGuiTextures;
import com.gtocore.config.GTOConfig;

import com.gregtechceu.gtceu.api.data.worldgen.ores.GeneratedVeinMetadata;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.integration.map.layer.builtin.OreRenderLayer;
import com.gregtechceu.gtceu.integration.map.xaeros.worldmap.ore.OreVeinElement;
import com.gregtechceu.gtceu.integration.map.xaeros.worldmap.ore.OreVeinElementRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;

@Mixin(OreVeinElementRenderer.class)
public class OreVeinElementRendererMixin {

    @Unique
    private static final int gtocore$NAME_BG_COLOR = 0x90000000;
    @Unique
    private static final int gtocore$NAME_GAP = 3;
    @Unique
    private static final int gtocore$NAME_PAD_X = 2;
    @Unique
    private static final int gtocore$NAME_PAD_Y = 1;
    @Unique
    private static final int gtocore$NAME_Z = 300;
    @Unique
    private static final int gtocore$DEPLETED_Z = 400;

    @Inject(method = "renderElement(ILcom/gregtechceu/gtceu/integration/map/xaeros/worldmap/ore/OreVeinElement;ZLnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/GuiGraphics;DDDDFDDLnet/minecraft/client/renderer/texture/TextureManager;Lnet/minecraft/client/gui/Font;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lxaero/map/graphics/renderer/multitexture/MultiTextureRenderTypeRendererProvider;IDFDDZF)Z", at = @At("TAIL"), remap = false)
    private void gtocore$renderElement(int location, OreVeinElement element, boolean hovered, Minecraft mc, GuiGraphics graphics, double cameraX, double cameraZ, double mouseX, double mouseZ, float brightness, double scale, double screenSizeBasedScale, TextureManager textureManager, Font fontRenderer, MultiBufferSource.BufferSource renderTypeBuffers, MultiTextureRenderTypeRendererProvider rendererProvider, int elementIndex, double optionalDepth, float optionalScale, double partialX, double partialY, boolean cave, float partialTicks, CallbackInfoReturnable<Boolean> cir) {
        GeneratedVeinMetadata vein = element.getVein();
        int iconSize = ConfigHolder.INSTANCE.compat.minimap.oreIconSize;
        var pose = graphics.pose();
        var minimap = GTOConfig.INSTANCE.client.minimap;
        if (minimap.showOreVeinName) {
            Component name = OreRenderLayer.getName(vein);
            float textScale = minimap.oreVeinNameScale / 100F;
            pose.pushPose();
            // (0, 0) 为图标中心，将名称背景条底边锚定在图标顶边上方。
            pose.translate(0, -iconSize / 2F - gtocore$NAME_GAP, gtocore$NAME_Z);
            pose.scale(textScale, textScale, 1);
            int width = fontRenderer.width(name);
            int halfWidth = width / 2;
            int lineHeight = fontRenderer.lineHeight;
            graphics.fill(-halfWidth - gtocore$NAME_PAD_X, -lineHeight - gtocore$NAME_PAD_Y,
                    -halfWidth + width + gtocore$NAME_PAD_X, gtocore$NAME_PAD_Y, gtocore$NAME_BG_COLOR);
            graphics.drawString(fontRenderer, name, -halfWidth, -lineHeight, 0xFFFFFFFF, true);
            pose.popPose();
        }
        if (vein.depleted()) {
            // 枯竭叉号置于最顶层，覆盖图标与名称。
            pose.pushPose();
            pose.translate(0, 0, gtocore$DEPLETED_Z);
            GTOGuiTextures.DELETE.draw(graphics, 0, 0, (float) -iconSize / 2, (float) -iconSize / 2, iconSize, iconSize);
            pose.popPose();
        }
    }
}

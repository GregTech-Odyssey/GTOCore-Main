package com.gtocore.mixin.gtm.map;

import com.gtocore.api.gui.GTOGuiTextures;
import com.gtocore.config.GTOConfig;

import com.gregtechceu.gtceu.api.data.worldgen.GTOreDefinition;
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

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;

@Mixin(OreVeinElementRenderer.class)
public class OreVeinElementRendererMixin {

    @Unique
    private static final int gtocore$NAME_BG_COLOR = 0x90000000;
    @Unique
    private static final int gtocore$NAME_GAP = 2;
    @Unique
    private static final int gtocore$NAME_PAD_X = 2;
    @Unique
    private static final int gtocore$NAME_PAD_Y = 1;
    @Unique
    private static final float gtocore$NAME_Z = 0.02F;
    @Unique
    private static final float gtocore$DEPLETED_Z = 0.04F;
    @Unique
    private static final Reference2ObjectOpenHashMap<GTOreDefinition, String> gtocore$NAME_CACHE = new Reference2ObjectOpenHashMap<>();
    @Unique
    private static final Reference2IntOpenHashMap<GTOreDefinition> gtocore$WIDTH_CACHE = new Reference2IntOpenHashMap<>();
    @Unique
    private static String gtocore$cachedLanguage = "";

    @Inject(method = "beforeRender", at = @At("HEAD"), remap = false)
    private void gtocore$syncLanguage(int location, Minecraft mc, GuiGraphics guiGraphics, double cameraX, double cameraZ, double mouseX, double mouseZ, float brightness, double scale, double screenSizeBasedScale, TextureManager textureManager, Font fontRenderer, MultiBufferSource.BufferSource renderTypeBuffers, MultiTextureRenderTypeRendererProvider rendererProvider, boolean pre, CallbackInfo ci) {
        String language = mc.getLanguageManager().getSelected();
        if (!language.equals(gtocore$cachedLanguage)) {
            gtocore$cachedLanguage = language;
            gtocore$NAME_CACHE.clear();
            gtocore$WIDTH_CACHE.clear();
        }
    }

    @Inject(method = "renderElement(ILcom/gregtechceu/gtceu/integration/map/xaeros/worldmap/ore/OreVeinElement;ZLnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/GuiGraphics;DDDDFDDLnet/minecraft/client/renderer/texture/TextureManager;Lnet/minecraft/client/gui/Font;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lxaero/map/graphics/renderer/multitexture/MultiTextureRenderTypeRendererProvider;IDFDDZF)Z", at = @At("TAIL"), remap = false)
    private void gtocore$renderElement(int location, OreVeinElement element, boolean hovered, Minecraft mc, GuiGraphics graphics, double cameraX, double cameraZ, double mouseX, double mouseZ, float brightness, double scale, double screenSizeBasedScale, TextureManager textureManager, Font fontRenderer, MultiBufferSource.BufferSource renderTypeBuffers, MultiTextureRenderTypeRendererProvider rendererProvider, int elementIndex, double optionalDepth, float optionalScale, double partialX, double partialY, boolean cave, float partialTicks, CallbackInfoReturnable<Boolean> cir) {
        GeneratedVeinMetadata vein = element.getVein();
        int iconSize = ConfigHolder.INSTANCE.compat.minimap.oreIconSize;
        var pose = graphics.pose();
        var minimap = GTOConfig.INSTANCE.client.minimap;
        if (minimap.showOreVeinName) {
            GTOreDefinition def = vein.definition();
            String name = gtocore$NAME_CACHE.get(def);
            int width;
            if (name == null) {
                name = OreRenderLayer.getName(vein).getString();
                width = fontRenderer.width(name);
                gtocore$NAME_CACHE.put(def, name);
                gtocore$WIDTH_CACHE.put(def, width);
            } else {
                width = gtocore$WIDTH_CACHE.getInt(def);
            }
            float textScale = minimap.oreVeinNameScale / 100F;
            pose.pushPose();
            // (0, 0) 为图标中心，将名称背景条底边锚定在图标顶边上方。
            pose.translate(0, -iconSize / 2F - gtocore$NAME_GAP, gtocore$NAME_Z);
            pose.scale(textScale, textScale, 1);
            int halfWidth = width / 2;
            int lineHeight = fontRenderer.lineHeight;
            int bgHeight = lineHeight + gtocore$NAME_PAD_Y * 2;
            graphics.fill(-halfWidth - gtocore$NAME_PAD_X, -bgHeight,
                    -halfWidth + width + gtocore$NAME_PAD_X, 0, gtocore$NAME_BG_COLOR);
            graphics.drawString(fontRenderer, name, -halfWidth, -lineHeight - gtocore$NAME_PAD_Y, 0xFFFFFFFF, true);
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

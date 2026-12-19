package com.gtocore.client.renderer.blockentity;

import com.gtocore.common.blockentity.AlfheimPortalBlockEntity;
import com.gtocore.common.data.GTOBlockEntityIndexes;

import com.gtolib.utils.ClientUtil;
import com.gtolib.utils.RLUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.event.TickEvent;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.suried.gtoutils.spatial.BlockRange;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import vazkii.botania.client.core.handler.ClientTickHandler;
import vazkii.botania.client.fx.WispParticleData;
import vazkii.botania.common.alfheim.AlfheimPortalHandler;

import java.util.Objects;

/** 精灵门核心机器的门面渲染：沿用原精灵门 BER 的旋涡与脉动。 */
public class AlfheimPortalRenderer implements BlockEntityRenderer<AlfheimPortalBlockEntity> {

    public static final ResourceLocation ACTIVE_MODEL = RLUtils.bot("block/alfheim_portal_activated");
    private static final BlockRange EFFECT_RANGE = BlockRange.sphere(32);
    private static final ObjectArrayList<AlfheimPortalBlockEntity> NEARBY = new ObjectArrayList<>();
    private final TextureAtlasSprite portalSprite;

    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            AlfheimPortalHandler.clientInPortalTime = 0;
            return;
        }
        if (mc.isPaused()) return;
        boolean inside = false;
        GTOBlockEntityIndexes.CLIENT_ALFHEIM_PORTALS.query(mc.level, mc.player.blockPosition(), EFFECT_RANGE, null, NEARBY);
        for (int i = 0; i < NEARBY.size(); i++) {
            var portal = NEARBY.get(i);
            if (!portal.isPortalActive() || portal.getPortalOrientation() == 0) continue;
            inside |= portal.getPortalArea().intersects(mc.player.getBoundingBox());
            spawnWisp(mc.level, portal);
        }
        NEARBY.clear();
        AlfheimPortalHandler.clientTick(inside && mc.player.isAlive() && !mc.player.isOnPortalCooldown());
    }

    private static void spawnWisp(ClientLevel level, AlfheimPortalBlockEntity portal) {
        var random = level.random;
        var area = portal.getPortalArea();
        var data = WispParticleData.wisp(0.1F + random.nextFloat() * 0.15F, random.nextFloat() * 0.25F,
                0.5F + random.nextFloat() * 0.5F, random.nextFloat() * 0.25F);
        level.addParticle(data, area.minX + random.nextDouble() * area.getXsize(), area.minY + random.nextDouble() * 3,
                area.minZ + random.nextDouble() * area.getZsize(), (random.nextDouble() - 0.5) * 0.2,
                (random.nextDouble() - 0.5) * 0.2, (random.nextDouble() - 0.5) * 0.2);
    }

    public AlfheimPortalRenderer(BlockEntityRendererProvider.Context context) {
        this.portalSprite = Objects.requireNonNull(
                Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                        .apply(RLUtils.bot("block/alfheim_portal_swirl")));
    }

    @Override
    public void render(@NotNull AlfheimPortalBlockEntity portal, float partialTicks, @NotNull PoseStack ms,
                       @NotNull MultiBufferSource buffers, int light, int overlay) {
        if (!portal.isPortalActive() || portal.getPortalOrientation() == 0) {
            return;
        }
        // 激活模型略微外扩，避免与机器的静态外壳共面闪烁。
        ms.pushPose();
        ms.translate(-0.001, -0.001, -0.001);
        ms.scale(1.002F, 1.002F, 1.002F);
        ClientUtil.modelRenderer().renderModel(ms.last(), buffers.getBuffer(RenderType.solid()), null,
                ClientUtil.getBakedModel(ACTIVE_MODEL), 1F, 1F, 1F, LightTexture.FULL_BRIGHT, overlay, ModelData.EMPTY, RenderType.solid());
        ms.popPose();

        boolean onX = portal.getPortalOrientation() == 1;
        float time = ClientTickHandler.ticksInGame + partialTicks;
        float alpha = (float) Math.min(1F, (Math.sin(time / 8D) + 1D) / 7D + 0.6D) * (Math.min(60, portal.getPortalTicksOpen()) / 60F) * 0.5F;

        ms.pushPose();
        if (onX) {
            ms.translate(0.3125, 1, 2);
            ms.mulPose(Axis.YP.rotationDegrees(90));
        } else {
            ms.translate(-1, 1, 0.3125);
        }
        renderIcon(ms, buffers, portalSprite, 0, 0, 3, 3, alpha, overlay);
        ms.popPose();

        ms.pushPose();
        if (onX) {
            ms.translate(0.6875, 1, -1);
            ms.mulPose(Axis.YP.rotationDegrees(90));
        } else {
            ms.translate(2, 1, 0.6875);
        }
        ms.mulPose(Axis.YP.rotationDegrees(180));
        renderIcon(ms, buffers, portalSprite, 0, 0, 3, 3, alpha, overlay);
        ms.popPose();
    }

    private void renderIcon(PoseStack ms, MultiBufferSource buffers, TextureAtlasSprite icon, int x, int y, int width,
                            int height, float alpha, int overlay) {
        VertexConsumer buffer = buffers.getBuffer(Sheets.translucentItemSheet());
        Matrix4f model = ms.last().pose();
        Matrix3f normal = ms.last().normal();
        buffer.vertex(model, x, y + height, 0).color(1, 1, 1, alpha).uv(icon.getU0(), icon.getV1()).overlayCoords(overlay)
                .uv2(0xF000F0).normal(normal, 1, 0, 0).endVertex();
        buffer.vertex(model, x + width, y + height, 0).color(1, 1, 1, alpha).uv(icon.getU1(), icon.getV1())
                .overlayCoords(overlay).uv2(0xF000F0).normal(normal, 1, 0, 0).endVertex();
        buffer.vertex(model, x + width, y, 0).color(1, 1, 1, alpha).uv(icon.getU1(), icon.getV0()).overlayCoords(overlay)
                .uv2(0xF000F0).normal(normal, 1, 0, 0).endVertex();
        buffer.vertex(model, x, y, 0).color(1, 1, 1, alpha).uv(icon.getU0(), icon.getV0()).overlayCoords(overlay)
                .uv2(0xF000F0).normal(normal, 1, 0, 0).endVertex();
    }
}

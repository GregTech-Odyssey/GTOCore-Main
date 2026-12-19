package com.gtocore.client.renderer.block;

import com.gregtechceu.gtceu.client.renderer.block.CTMModelRenderer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.lowdragmc.lowdraglib.client.renderer.IItemRendererProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import org.jetbrains.annotations.NotNull;

/**
 * 方块用原方块模型，物品用原物品模型。
 *
 * <p>
 * 物品模型由原版模型管理器烘焙；LDLib 的模型烘焙器不能处理带 item overrides 的物品模型，
 * 直接在渲染器里调用会触发 {@code IForgeModelBaker#bake} 的 AbstractMethodError。
 * </p>
 */
public class BotaniaMachineRenderer extends CTMModelRenderer {

    private final ModelResourceLocation itemModelLocation;
    private BakedModel cachedItemModel;

    public BotaniaMachineRenderer(ResourceLocation blockModel, ResourceLocation itemModel) {
        super(blockModel);
        String path = itemModel.getPath();
        if (path.startsWith("item/")) {
            path = path.substring("item/".length());
        }
        this.itemModelLocation = new ModelResourceLocation(new ResourceLocation(itemModel.getNamespace(), path), "inventory");
    }

    private BakedModel getItemModel() {
        if (cachedItemModel == null) {
            cachedItemModel = Minecraft.getInstance().getModelManager().getModel(itemModelLocation);
        }
        return cachedItemModel;
    }

    @Override
    public void renderItem(ItemStack stack, ItemDisplayContext transformType, boolean leftHand, PoseStack poseStack,
                           MultiBufferSource buffer, int combinedLight, int combinedOverlay, BakedModel model) {
        IItemRendererProvider.disabled.set(true);
        Minecraft.getInstance().getItemRenderer().render(stack, transformType, leftHand, poseStack, buffer,
                combinedLight, combinedOverlay, getItemModel());
        IItemRendererProvider.disabled.set(false);
    }

    @Override
    public boolean useBlockLight(ItemStack stack) {
        return getItemModel().usesBlockLight();
    }

    @Override
    public boolean isGui3d() {
        return getItemModel().isGui3d();
    }

    @Override
    public @NotNull TextureAtlasSprite getParticleTexture() {
        return getItemModel().getParticleIcon();
    }

    @Override
    public void onPrepareTextureAtlas(ResourceLocation atlasName, java.util.function.Consumer<ResourceLocation> register) {
        super.onPrepareTextureAtlas(atlasName, register);
        cachedItemModel = null;
    }
}

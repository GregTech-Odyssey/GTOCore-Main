package com.gtocore.client.renderer.machine;

import com.gtolib.GTOCore;
import com.gtolib.api.machine.impl.WorldAcceleratorMachine;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.client.model.WorkableOverlayModel;
import com.gregtechceu.gtceu.client.renderer.machine.TieredHullMachineRenderer;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

public final class WorldAcceleratorRenderer extends TieredHullMachineRenderer {

    private final WorkableOverlayModel randomTickOverlay = new WorkableOverlayModel(GTOCore.id("block/machines/world_accelerator"));
    private final WorkableOverlayModel blockEntityOverlay = new WorkableOverlayModel(GTOCore.id("block/machines/world_accelerator_te"));

    public WorldAcceleratorRenderer(int tier) {
        super(tier, GTCEu.id("block/machine/hull_machine"));
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void renderMachine(List<BakedQuad> quads, MachineDefinition definition, @Nullable MetaMachine machine,
                              Direction frontFacing, @Nullable Direction side, RandomSource rand, Direction modelFacing,
                              ModelState modelState) {
        super.renderMachine(quads, definition, machine, frontFacing, side, rand, modelFacing, modelState);
        if (machine instanceof WorldAcceleratorMachine accelerator) {
            var overlay = accelerator.isRandomTickMode() ? randomTickOverlay : blockEntityOverlay;
            quads.addAll(overlay.bakeQuads(side, modelState, accelerator.isActive(), accelerator.isWorkingEnabled()));
        } else {
            quads.addAll(randomTickOverlay.bakeQuads(side, modelState, false, false));
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void onPrepareTextureAtlas(ResourceLocation atlasName, Consumer<ResourceLocation> register) {
        super.onPrepareTextureAtlas(atlasName, register);
        if (atlasName.equals(TextureAtlas.LOCATION_BLOCKS)) {
            randomTickOverlay.registerTextureAtlas(register);
            blockEntityOverlay.registerTextureAtlas(register);
        }
    }
}

package com.gtocore.mixin.buildinggadgets2;

import com.gtolib.api.dimension.save.DimensionChunkEdits;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import com.direwolf20.buildinggadgets2.common.blockentities.RenderBlockBE;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderBlockBE.class, remap = false)
public abstract class RenderBlockBEMixin extends BlockEntity {

    protected RenderBlockBEMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "setRealBlock", at = @At("HEAD"))
    private void gto$includeEditedChunk(BlockState state, CallbackInfo ci) {
        if (level instanceof ServerLevel serverLevel) {
            DimensionChunkEdits.includeEditedChunk(serverLevel, worldPosition);
        }
    }
}

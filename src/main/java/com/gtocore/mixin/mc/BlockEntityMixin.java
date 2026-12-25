package com.gtocore.mixin.mc;

import com.gtocore.integration.ae.TieredInterfaces;

import com.gtolib.api.data.storage.MEHatchMigration;
import com.gtolib.api.migration.botania.BotaniaDev36Migration;
import com.gtolib.api.migration.botania.Dev36PendingHolder;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntity.class)
public abstract class BlockEntityMixin implements Dev36PendingHolder {

    @Unique
    @Nullable
    private Object gtocore$dev36Pending;

    @Override
    @Nullable
    public Object gtolib$getDev36Pending() {
        return gtocore$dev36Pending;
    }

    @Override
    public void gtolib$setDev36Pending(@Nullable Object pending) {
        gtocore$dev36Pending = pending;
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    @Inject(method = "loadStatic", at = @At("HEAD"))
    private static void gtocore$migrateLegacyEntity(BlockPos pos, BlockState state, CompoundTag tag, CallbackInfoReturnable<BlockEntity> cir) {
        MEHatchMigration.migrateBlockEntityTag(tag);
        TieredInterfaces.migrateBlockEntityTag(tag);
        BotaniaDev36Migration.onLoadStaticHead(pos, state, tag);
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    @Inject(method = "loadStatic", at = @At("RETURN"))
    private static void gtocore$attachLegacyPending(BlockPos pos, BlockState state, CompoundTag tag, CallbackInfoReturnable<BlockEntity> cir) {
        BotaniaDev36Migration.onLoadStaticReturn(cir.getReturnValue());
    }

    @Deprecated(since = "0.6.0", forRemoval = true)
    @ApiStatus.ScheduledForRemoval(inVersion = "0.7.0")
    @Inject(method = "setLevel", at = @At("TAIL"))
    private void gtocore$dispatchLegacyPending(Level level, CallbackInfo ci) {
        if (gtocore$dev36Pending != null) {
            Object pending = gtocore$dev36Pending;
            gtocore$dev36Pending = null;
            BotaniaDev36Migration.onAttachLevel((BlockEntity) (Object) this, level, pending);
        }
    }
}

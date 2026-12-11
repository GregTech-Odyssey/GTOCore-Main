package com.gtocore.mixin.ldlib;

import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.Level;

import com.llamalad7.mixinextras.sugar.Local;
import com.lowdragmc.lowdraglib.utils.DummyWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.Supplier;

@Mixin(value = DummyWorld.class, remap = false)
public abstract class DummyWorldMixin {

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;<init>(Lnet/minecraft/world/level/storage/WritableLevelData;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/core/Holder;Ljava/util/function/Supplier;ZZJI)V"), index = 4)
    private static Supplier<ProfilerFiller> gtocore$avoidCapturingLevel(Supplier<ProfilerFiller> profiler, @Local(argsOnly = true) Level level) {
        return level.getProfilerSupplier();
    }
}

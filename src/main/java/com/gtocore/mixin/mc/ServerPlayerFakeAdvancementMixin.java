package com.gtocore.mixin.mc;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;

import com.mojang.authlib.GameProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public class ServerPlayerFakeAdvancementMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void gtocore$stopFakePlayerAdvancements(MinecraftServer server, ServerLevel level, GameProfile gameProfile, CallbackInfo ci) {
        if ((Object) this instanceof FakePlayer fakePlayer) {
            fakePlayer.getAdvancements().stopListening();
        }
    }
}

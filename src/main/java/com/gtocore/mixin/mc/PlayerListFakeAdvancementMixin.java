package com.gtocore.mixin.mc;

import com.gtocore.common.forge.MemoryLeakFixes;

import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraftforge.common.util.FakePlayer;

import com.llamalad7.mixinextras.injector.ModifyReceiver;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.UUID;

@Mixin(PlayerList.class)
public class PlayerListFakeAdvancementMixin {

    @ModifyReceiver(method = "getPlayerAdvancements", at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Map<UUID, PlayerAdvancements> gtocore$isolateFakeAdvancementsPut(Map<UUID, PlayerAdvancements> instance, Object key, Object value, @Local(argsOnly = true) ServerPlayer player) {
        return player instanceof FakePlayer ? MemoryLeakFixes.FAKE_ADVANCEMENTS : instance;
    }

    @ModifyReceiver(method = "getPlayerAdvancements", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Map<UUID, PlayerAdvancements> gtocore$isolateFakeAdvancementsGet(Map<UUID, PlayerAdvancements> instance, Object key, @Local(argsOnly = true) ServerPlayer player) {
        return player instanceof FakePlayer ? MemoryLeakFixes.FAKE_ADVANCEMENTS : instance;
    }
}

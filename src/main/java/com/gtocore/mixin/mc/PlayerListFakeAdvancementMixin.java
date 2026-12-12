package com.gtocore.mixin.mc;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.util.FakePlayer;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;

@Mixin(PlayerList.class)
public class PlayerListFakeAdvancementMixin {

    @Shadow
    @Final
    private MinecraftServer server;

    /**
     * 按 FakePlayer 实例隔离 PlayerAdvancements，不写入全局 advancements 缓存表：
     * 避免不同维度同 UUID 的假人共用进度对象导致先卸载的维度被另一维度的假人强引用，
     * 并在创建后立即 stopListening() 取消进度触发器注册。
     */
    @Inject(method = "getPlayerAdvancements", at = @At("HEAD"), cancellable = true)
    private void gtocore$isolateFakePlayerAdvancements(ServerPlayer player, CallbackInfoReturnable<PlayerAdvancements> cir) {
        if (!(player instanceof FakePlayer)) return;
        PlayerAdvancements existing = player.getAdvancements();
        if (existing != null) {
            cir.setReturnValue(existing);
            return;
        }
        Path path = server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR).resolve(player.getUUID() + ".json");
        PlayerAdvancements advancements = new PlayerAdvancements(
                server.getFixerUpper(), (PlayerList) (Object) this, server.getAdvancements(), path, player);
        advancements.stopListening();
        cir.setReturnValue(advancements);
    }
}

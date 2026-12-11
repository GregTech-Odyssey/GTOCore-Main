package com.gtocore.mixin.corpse;

import com.gtocore.client.forge.ClientMemoryLeakFixes;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

@Pseudo
@Mixin(targets = "de.maxhenkel.corpse.entities.CorpseRenderer", remap = false)
public class CorpseRendererMixin implements ClientMemoryLeakFixes.LevelCleaner {

    @Unique
    private static volatile Method gtocore$clearMethod;

    @Shadow
    @Final
    private Object players;

    @Shadow
    @Final
    private Object skeletons;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void gtocore$registerCleaner(CallbackInfo ci) {
        ClientMemoryLeakFixes.registerLevelCleaner(this);
    }

    @Override
    public void gtocore$clearOnLevelUnload() {
        Method clear = gtocore$clearMethod;
        if (clear == null && players != null) {
            try {
                clear = players.getClass().getMethod("clear");
                gtocore$clearMethod = clear;
            } catch (NoSuchMethodException ignored) {
                // 上游内部实现变动时安全跳过
                return;
            }
        }
        if (clear == null) return;
        try {
            if (players != null) clear.invoke(players);
            if (skeletons != null) clear.invoke(skeletons);
        } catch (ReflectiveOperationException ignored) {
            // 清理失败时不阻塞世界卸载流程
        }
    }
}

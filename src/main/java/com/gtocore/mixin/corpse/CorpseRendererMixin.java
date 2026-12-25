package com.gtocore.mixin.corpse;

import com.gtocore.client.forge.ClientMemoryLeakFixes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@Pseudo
@Mixin(targets = "de.maxhenkel.corpse.entities.CorpseRenderer", remap = false)
public class CorpseRendererMixin implements ClientMemoryLeakFixes.LevelCleaner {

    @Unique
    private static volatile boolean gtocore$resolved;
    @Unique
    private static Field gtocore$playersField;
    @Unique
    private static Field gtocore$skeletonsField;
    @Unique
    private static Method gtocore$clearMethod;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void gtocore$registerCleaner(CallbackInfo ci) {
        ClientMemoryLeakFixes.registerLevelCleaner(this);
    }

    @Override
    public void gtocore$clearOnLevelUnload() {
        if (!gtocore$resolved) {
            gtocore$resolveFields(this.getClass());
        }
        Method clear = gtocore$clearMethod;
        if (clear == null) return;
        try {
            Object players = gtocore$playersField.get(this);
            if (players != null) clear.invoke(players);
            Object skeletons = gtocore$skeletonsField.get(this);
            if (skeletons != null) clear.invoke(skeletons);
        } catch (ReflectiveOperationException ignored) {
            // 清理失败时不阻塞世界卸载流程
        }
    }

    @Unique
    private static void gtocore$resolveFields(Class<?> rendererClass) {
        try {
            Field players = rendererClass.getDeclaredField("players");
            players.setAccessible(true);
            Field skeletons = rendererClass.getDeclaredField("skeletons");
            skeletons.setAccessible(true);
            Method clear = players.getType().getMethod("clear");
            gtocore$playersField = players;
            gtocore$skeletonsField = skeletons;
            gtocore$clearMethod = clear;
        } catch (ReflectiveOperationException ignored) {
            // 上游字段或方法变动时安全跳过
        }
        gtocore$resolved = true;
    }
}

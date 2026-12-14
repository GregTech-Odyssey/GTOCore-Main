package com.gtocore.mixin.xaero.minimap;

import com.gtocore.integration.xaero.XaeroMinimapHud;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.hud.minimap.config.util.MinimapConfigClientUtils;

@Mixin(value = MinimapConfigClientUtils.class, remap = false)
public abstract class MinimapConfigClientUtilsMixin {

    @Inject(method = "getAutoMinimapSize", at = @At("HEAD"))
    private static void gtocore$beginSizeQuery(CallbackInfoReturnable<Integer> cir) {
        XaeroMinimapHud.beginSizeQuery();
    }

    @Inject(method = "getAutoMinimapSize", at = @At("RETURN"))
    private static void gtocore$endSizeQuery(CallbackInfoReturnable<Integer> cir) {
        XaeroMinimapHud.endSizeQuery();
    }
}

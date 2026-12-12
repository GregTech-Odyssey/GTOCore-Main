package com.gtocore.mixin.geckolib;

import com.gtocore.client.forge.ClientMemoryLeakFixes;

import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

@Mixin(value = GeoArmorRenderer.class, remap = false)
public abstract class GeoArmorRendererMixin implements ClientMemoryLeakFixes.LevelCleaner {

    @Shadow
    protected Entity currentEntity;

    @Inject(method = "<init>(Lsoftware/bernie/geckolib/model/GeoModel;)V", at = @At("RETURN"))
    private void gtocore$registerCleaner(CallbackInfo ci) {
        ClientMemoryLeakFixes.registerLevelCleaner(this);
    }

    @Override
    public void gtocore$clearOnLevelUnload() {
        this.currentEntity = null;
    }
}

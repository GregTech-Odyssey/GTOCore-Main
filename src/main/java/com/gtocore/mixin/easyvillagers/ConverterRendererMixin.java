package com.gtocore.mixin.easyvillagers;

import com.gtocore.client.forge.ClientMemoryLeakFixes;

import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.ZombieVillagerRenderer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;

import de.maxhenkel.easyvillagers.blocks.tileentity.render.ConverterRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ConverterRenderer.class, remap = false)
public class ConverterRendererMixin implements ClientMemoryLeakFixes.LevelCleaner {

    @Shadow
    private ZombieRenderer zombieRenderer;

    @Shadow
    private Zombie zombie;

    @Shadow
    private ZombieVillager zombieVillager;

    @Shadow
    private ZombieVillagerRenderer zombieVillagerRenderer;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void gtocore$registerCleaner(BlockEntityRendererProvider.Context renderer, CallbackInfo ci) {
        ClientMemoryLeakFixes.registerLevelCleaner(this);
    }

    @Override
    public void gtocore$clearOnLevelUnload() {
        this.zombieRenderer = null;
        this.zombie = null;
        this.zombieVillager = null;
        this.zombieVillagerRenderer = null;
    }
}

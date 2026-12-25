package com.gtocore.mixin.ae2.search;

import com.gtocore.integration.ae.hooks.IAEKeyExtension;

import com.gregtechceu.gtceu.api.data.chemical.material.Material;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import appeng.api.stacks.AEKey;

import com.ref.moremorelang.lang.ComponentTranslator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(value = AEKey.class, remap = false)
public abstract class AEKeyMixin implements IAEKeyExtension {

    @Shadow
    public abstract Component getDisplayName();

    @Unique
    private Map<String, String> gtocore$translationCache;

    @Override
    @Unique
    public String gtocore$getTranslatedLower(String langCode) {
        var cache = gtocore$translationCache;
        if (cache == null) {
            cache = new ConcurrentHashMap<>(2);
            gtocore$translationCache = cache;
        }
        return cache.computeIfAbsent(langCode, (code) -> {
            Component base = this.getDisplayName();
            return ChatFormatting.stripFormatting(ComponentTranslator.translateComponent(base, code).getString()).toLowerCase();
        });
    }

    @Override
    public Material getGtocore$material() {
        return null;
    }
}

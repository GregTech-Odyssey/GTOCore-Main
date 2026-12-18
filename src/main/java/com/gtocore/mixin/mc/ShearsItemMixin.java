package com.gtocore.mixin.mc;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ShearsItem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ShearsItem.class)
public abstract class ShearsItemMixin {

    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
    private static Item.Properties gtocore$ensureDurability(Item.Properties properties) {
        return properties.defaultDurability(238);
    }
}

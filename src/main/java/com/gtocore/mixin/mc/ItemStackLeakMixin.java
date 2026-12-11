package com.gtocore.mixin.mc;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemStack.class)
public abstract class ItemStackLeakMixin {

    @WrapMethod(method = "setEntityRepresentation")
    private void gtocore$preventEmptyEntityRep(Entity entity, Operation<Void> original) {
        if (!((ItemStack) (Object) this).isEmpty()) {
            original.call(entity);
        }
    }
}

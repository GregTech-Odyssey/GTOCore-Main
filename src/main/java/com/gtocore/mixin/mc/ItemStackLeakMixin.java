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
        // 仅拦截 ItemStack.EMPTY 单例；数量归零的普通可变栈仍需允许 setEntityRepresentation(null) 清除旧实体引用
        if ((Object) this != ItemStack.EMPTY) {
            original.call(entity);
        }
    }
}

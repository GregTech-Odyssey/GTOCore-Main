package com.gtocore.mixin.mc;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Cancellable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RandomizableContainerBlockEntity.class)
public class RandomizableContainerBlockEntityMixin {

    @ModifyExpressionValue(method = "isEmpty", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/RandomizableContainerBlockEntity;getItems()Lnet/minecraft/core/NonNullList;"))
    private NonNullList<ItemStack> gtocore$avoidStreamIsEmpty(NonNullList<ItemStack> original, @Cancellable CallbackInfoReturnable<Boolean> cir) {
        for (int i = 0, size = original.size(); i < size; i++) {
            if (!original.get(i).isEmpty()) {
                cir.setReturnValue(false);
                return original;
            }
        }
        cir.setReturnValue(true);
        return original;
    }
}

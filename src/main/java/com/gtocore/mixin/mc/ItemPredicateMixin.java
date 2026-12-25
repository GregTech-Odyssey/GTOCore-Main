package com.gtocore.mixin.mc;

import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.ToolActions;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Set;

@Mixin(ItemPredicate.class)
public abstract class ItemPredicateMixin {

    @Redirect(method = "matches", at = @At(value = "INVOKE", target = "Ljava/util/Set;contains(Ljava/lang/Object;)Z", remap = false))
    private boolean gtocore$matchShearsTool(Set<Item> items, Object target, ItemStack stack) {
        if (items.contains(target)) {
            return true;
        }
        return items.contains(Items.SHEARS) &&
                (stack.getItem() instanceof ShearsItem || stack.is(Tags.Items.SHEARS) || stack.canPerformAction(ToolActions.SHEARS_DIG));
    }
}

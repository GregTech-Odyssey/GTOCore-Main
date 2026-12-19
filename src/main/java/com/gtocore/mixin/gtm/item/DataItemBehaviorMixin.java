package com.gtocore.mixin.gtm.item;

import com.gtocore.api.research.STCDataItemHelper;

import com.gregtechceu.gtceu.api.item.component.ICustomDescriptionId;
import com.gregtechceu.gtceu.common.item.DataItemBehavior;
import com.gregtechceu.gtceu.utils.ResearchManager;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import com.lowdragmc.lowdraglib.utils.LocalizationUtils;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(DataItemBehavior.class)
public abstract class DataItemBehaviorMixin implements ICustomDescriptionId {

    @Override
    public @Nullable Component getItemName(ItemStack stack) {
        return STCDataItemHelper.getStcDisplayName(stack);
    }

    @Inject(method = "appendTooltips", at = @At("HEAD"), remap = false)
    private void gtocore$appendStcTooltips(ItemStack stack, @Nullable Level level, List<Component> tooltipComponents,
                                           TooltipFlag isAdvanced, CallbackInfo ci) {
        STCDataItemHelper.appendStcTooltips(stack, tooltipComponents);
    }

    @Redirect(method = "appendTooltips", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;", ordinal = 0))
    private MutableComponent replaceTitleComponent(String key, ItemStack stack) {
        ResearchManager.ResearchItem researchData = ResearchManager.readResearchId(stack);
        if (researchData != null) {
            return Component.translatable("item.gtocore.data_item.type.title", LocalizationUtils.format(researchData.recipeType().toString().replace(":", ".")));
        }
        return Component.translatable(key);
    }
}

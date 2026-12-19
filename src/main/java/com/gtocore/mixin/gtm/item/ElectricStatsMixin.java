package com.gtocore.mixin.gtm.item;

import com.gtolib.api.player.IEnhancedPlayer;

import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.capability.item.IElectricItem;
import com.gregtechceu.gtceu.api.item.component.ElectricStats;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ElectricStats.class, remap = false)
public abstract class ElectricStatsMixin {

    @Shadow(remap = false)
    private static boolean isInDischargeMode(ItemStack itemStack) {
        return false;
    }

    @Shadow(remap = false)
    private static long chargeItemStack(long maxDischargeAmount, IElectricItem source, ItemStack target) {
        return 0L;
    }

    @Inject(method = "inventoryTick", at = @At("TAIL"), remap = false)
    private void gto$chargeOrgans(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected, CallbackInfo ci) {
        if (level.isClientSide || !(entity instanceof Player player)) return;
        var electricItem = GTCapabilityHelper.getElectricItem(stack);
        if (electricItem == null || !electricItem.canProvideChargeExternally() || !isInDischargeMode(stack)) return;
        long charge = electricItem.getCharge();
        if (charge <= 0L) return;
        long transferLimit = Math.min(electricItem.getTransferLimit(), charge);
        var organs = IEnhancedPlayer.of(player).getPlayerData().organs;
        for (int slot = 0, slots = organs.getSlots(); slot < slots; slot++) {
            var itemInSlot = organs.getStackInSlot(slot);
            if (itemInSlot.isEmpty()) continue;
            long chargedAmount = chargeItemStack(transferLimit, electricItem, itemInSlot);
            if (chargedAmount > 0L) {
                organs.markStackUpdated(slot);
                transferLimit -= chargedAmount;
                if (transferLimit <= 0L) break;
            }
        }
    }
}

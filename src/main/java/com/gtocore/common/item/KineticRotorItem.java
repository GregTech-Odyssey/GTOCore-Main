package com.gtocore.common.item;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.api.tooltip.Tips;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import lombok.Getter;

import java.util.List;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;

@Getter
@ParametersAreNonnullByDefault
public final class KineticRotorItem extends Item {

    private final int minWind;
    private final int maxWind;
    private final int material;
    private final int outputTier;
    private final int efficiencyPercent;

    public KineticRotorItem(Properties properties, int durability, int min, int max, int material) {
        this(properties, durability, min, max, material, GTValues.ULV, 100);
    }

    public KineticRotorItem(Properties properties, int durability, int min, int max, int material, int outputTier, int efficiencyPercent) {
        super(properties.durability(durability));
        minWind = min;
        maxWind = max;
        this.material = material;
        this.outputTier = outputTier;
        this.efficiencyPercent = efficiencyPercent;
    }

    @Override
    public void appendHoverText(ItemStack itemstack, @Nullable Level world, List<Component> list, TooltipFlag flag) {
        super.appendHoverText(itemstack, world, list, flag);
        list.add(Tips.stat(Component.translatable("gtocore.tooltip.item.kinetic_rotor.min", minWind)));
        list.add(Tips.stat(Component.translatable("gtocore.tooltip.item.kinetic_rotor.max", maxWind)));
        list.add(Tips.stat(Component.translatable("gtocore.tooltip.item.kinetic_rotor.output", ElectricText.tier(outputTier))));
        list.add(Tips.stat(Component.translatable("gtocore.tooltip.item.kinetic_rotor.efficiency", efficiencyPercent)));
    }
}

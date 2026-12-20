package com.gtocore.common.item;

import com.gregtechceu.gtceu.api.item.ComponentItem;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import lombok.Getter;

import java.util.function.Supplier;

/**
 * 奖励袋：右键按战利品表开出奖励。物品本身只负责装配 {@link RewardBagBehavior}。
 */
public class RewardBagItem extends ComponentItem {

    @Getter
    private final RewardBagBehavior behavior;

    public RewardBagItem(Item.Properties properties, ResourceLocation defaultLootTable) {
        this(properties, defaultLootTable, 16, () -> SoundEvents.CHEST_OPEN);
    }

    public RewardBagItem(Item.Properties properties, ResourceLocation defaultLootTable, int stackSize,
                         Supplier<SoundEvent> openSound) {
        super(properties
                .stacksTo(stackSize)
                .rarity(Rarity.UNCOMMON));
        this.behavior = new RewardBagBehavior(defaultLootTable, openSound);
        attachComponents(behavior);
    }

    public ResourceLocation getDefaultLootTable() {
        return behavior.getLootTable();
    }
}

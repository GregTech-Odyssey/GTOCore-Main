package com.gtocore.common.item;

import com.gtolib.GTOCore;

import com.gregtechceu.gtceu.api.item.component.IAddInformation;
import com.gregtechceu.gtceu.api.item.component.IEnchantableItem;
import com.gregtechceu.gtceu.api.item.component.IInteractionItem;
import com.gregtechceu.gtceu.api.tooltip.Tips;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * 奖励袋行为：右键按战利品表开出奖励，潜行时消耗整堆。
 *
 * <p>
 * 行为本身不持有物品状态，战利品表与音效在装配时给出，因此可以作为组件挂到任意
 * {@code ComponentItem} 上，由 {@link RewardBagItem} 与植物魔法的潘多拉魔盒共用。
 * </p>
 */
public class RewardBagBehavior implements IInteractionItem, IAddInformation, IEnchantableItem {

    private final ResourceLocation lootTable;
    private final Supplier<SoundEvent> openSound;

    public RewardBagBehavior(ResourceLocation lootTable) {
        this(lootTable, () -> SoundEvents.CHEST_OPEN);
    }

    public RewardBagBehavior(ResourceLocation lootTable, Supplier<SoundEvent> openSound) {
        this.lootTable = lootTable;
        this.openSound = openSound;
    }

    public ResourceLocation getLootTable() {
        return lootTable;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(Item item, Level level, Player player,
                                                           @NotNull InteractionHand usedHand) {
        ItemStack bagStack = player.getItemInHand(usedHand);
        if (level instanceof ServerLevel serverLevel) {
            LootTable table = serverLevel.getServer().getLootData().getLootTable(lootTable);
            if (table == LootTable.EMPTY) {
                GTOCore.LOGGER.error("Loot table not registered: {}", lootTable);
                return InteractionResultHolder.fail(bagStack);
            }
            int consumeCount = player.isShiftKeyDown() ? bagStack.getCount() : 1;
            if (!player.isCreative()) bagStack.shrink(consumeCount);
            LootParams params = new LootParams.Builder(serverLevel)
                    .withParameter(LootContextParams.TOOL, bagStack)
                    .withParameter(LootContextParams.ORIGIN, player.position())
                    .withParameter(LootContextParams.THIS_ENTITY, player)
                    .create(LootContextParamSets.FISHING);
            for (int i = 0; i < consumeCount; i++) {
                table.getRandomItems(params, serverLevel.getRandom().nextLong(), stack -> {
                    if (stack.isEmpty()) return;
                    ItemEntity itemEntity = player.spawnAtLocation(stack);
                    if (itemEntity != null) itemEntity.setNoPickUpDelay();
                });
            }
            level.playSound(null, player.blockPosition(), openSound.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
            return InteractionResultHolder.success(bagStack);
        }
        return InteractionResultHolder.consume(bagStack);
    }

    @Override
    public void appendTooltips(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Tips.feature(Component.translatable("tooltip.item.reward_bag.increases")));
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        return enchantment == Enchantments.BLOCK_FORTUNE || enchantment == Enchantments.BLOCK_EFFICIENCY;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return 0;
    }
}

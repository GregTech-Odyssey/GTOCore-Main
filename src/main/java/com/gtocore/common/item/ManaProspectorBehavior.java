package com.gtocore.common.item;

import com.gregtechceu.gtceu.api.gui.misc.ProspectorMode;
import com.gregtechceu.gtceu.api.item.IDataComponentItem;
import com.gregtechceu.gtceu.api.item.ItemDataComponentKey;
import com.gregtechceu.gtceu.api.item.component.IDurabilityBar;
import com.gregtechceu.gtceu.api.item.component.IItemLifeCycle;
import com.gregtechceu.gtceu.api.item.component.forge.IComponentCapability;
import com.gregtechceu.gtceu.api.tooltip.Tips;
import com.gregtechceu.gtceu.common.item.ProspectorScannerBehavior;
import com.gregtechceu.gtceu.uiwidgets.prospector.ProspectorMapView;

import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;

import com.lowdragmc.lowdraglib.gui.modular.ModularUIContainer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import vazkii.botania.api.BotaniaForgeCapabilities;
import vazkii.botania.api.mana.ManaItem;
import vazkii.botania.common.block.mana.ManaPools;
import vazkii.botania.common.handler.BotaniaSounds;

import java.util.List;

public final class ManaProspectorBehavior extends ProspectorScannerBehavior implements IComponentCapability, IItemLifeCycle, IDurabilityBar {

    private static final String MANA_KEY = "mana";
    public static final ItemDataComponentKey<Long, NumericTag> MANA = ItemDataComponentKey.create(MANA_KEY, LongTag::valueOf, NumericTag::getAsLong);
    private static final int CONSUMPTION_PER_TICK = 10;
    private static final int CONSUMPTION_PER_CHUNK = 500;

    private final int radius;
    private long maxMana;
    private double costMultiplier;

    private ManaProspectorBehavior(int radius, ProspectorMode<?>... modes) {
        super(radius, 0, modes);
        this.radius = radius;
    }

    public static ManaProspectorBehavior create(Tier tier) {
        ManaProspectorBehavior behavior = new ManaProspectorBehavior(tier.radius, tier.modes);
        behavior.maxMana = tier.maxMana;
        behavior.costMultiplier = tier.manaCostMultiplier;
        return behavior;
    }

    private static long getMana(ItemStack stack) {
        return IDataComponentItem.getLong(stack, MANA);
    }

    private static void addMana(ItemStack stack, long mana) {
        IDataComponentItem.set(stack, MANA, Math.max(0, getMana(stack) + mana));
    }

    private static boolean checkAndConsumeMana(ItemStack stack, long consumption) {
        if (getMana(stack) < consumption) {
            return false;
        }
        addMana(stack, -consumption);
        return true;
    }

    @SuppressWarnings("resource")
    private static void preCancelScan(Player player, ItemStack stack) {
        player.playSound(BotaniaSounds.gaiaTeleport.get(), 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
        player.sendSystemMessage(Component.translatable("behavior.prospector.not_enough_energy"));
        player.closeContainer();
    }

    @Override
    public boolean drainEnergy(@NotNull ItemStack stack, boolean simulate) {
        long consumption = (long) (CONSUMPTION_PER_CHUNK * costMultiplier);
        if (getMana(stack) < consumption) {
            return false; // Not enough mana
        }
        if (!simulate) {
            addMana(stack, -consumption);
        }
        return true; // Successfully drained energy
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Item item, Level level, Player player, InteractionHand usedHand) {
        ItemStack stack = player.getItemInHand(usedHand);
        if (level.isClientSide()) {
            return InteractionResultHolder.pass(stack); // No action on client side
        }
        if (getMana(stack) < CONSUMPTION_PER_CHUNK * costMultiplier * radius * radius) {
            preCancelScan(player, stack);
            return InteractionResultHolder.fail(stack); // Not enough mana to start scanning
        }
        return super.use(item, level, player, usedHand);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.getGameTime() % 10 != 0 || level.isClientSide()) {
            return; // apply check every 10 ticks and only on server side
        }
        if (entity instanceof Player player && !player.isCreative()) {
            // check if the player is opening the prospector menu
            if (isSelected && player.containerMenu instanceof ModularUIContainer ui && ProspectorMapView.isOpen(ui.getModularUI())) {
                if (!checkAndConsumeMana(stack, (long) (CONSUMPTION_PER_TICK * 10 * costMultiplier))) {
                    preCancelScan(player, stack);
                    player.closeContainer();
                }
            }
        }
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(ItemStack itemStack, @NotNull Capability<T> cap) {
        if (cap == BotaniaForgeCapabilities.MANA_ITEM) {
            return BotaniaForgeCapabilities.MANA_ITEM.orEmpty(cap, LazyOptional.of(
                    () -> new ManaItem() {

                        @Override
                        public long getMana() {
                            return ManaProspectorBehavior.getMana(itemStack);
                        }

                        @Override
                        public long getMaxMana() {
                            return maxMana;
                        }

                        @Override
                        public long addMana(long amount, boolean simulate) {
                            long change = Math.min(amount, getMaxMana() - getMana());
                            if (change <= 0) return 0;
                            if (!simulate) ManaProspectorBehavior.addMana(itemStack, change);
                            return change;
                        }

                        @Override
                        public long removeMana(long amount, boolean simulate) {
                            long change = Math.min(amount, getMana());
                            if (change <= 0) return 0;
                            if (!simulate) ManaProspectorBehavior.addMana(itemStack, -change);
                            return change;
                        }

                        @Override
                        public boolean isNoExport() {
                            return true;
                        }
                    }));
        }
        return LazyOptional.empty();
    }

    @Override
    public void appendTooltips(ItemStack stack, @Nullable Level level, List<Component> tooltipComponents, TooltipFlag isAdvanced) {
        super.appendTooltips(stack, level, tooltipComponents, isAdvanced);
        long mana = getMana(stack);
        String formattedManaPool = String.format("%.2f", mana / (double) ManaPools.Pool.MAX_MANA);
        String formattedMaxMana = String.format("%.2f", maxMana / (double) ManaPools.Pool.MAX_MANA);
        tooltipComponents.add(Tips.mana(mana, maxMana));
        tooltipComponents.add(Tips.detail(Component.translatable("gtocore.tooltip.item.prospector.mana.2", formattedManaPool, formattedMaxMana)));
    }

    @Override
    public float getDurabilityForDisplay(ItemStack stack) {
        return Mth.clamp(getMana(stack) / (float) maxMana, 0.0F, 1.0F);
    }

    @Override
    public int getMaxDurability(ItemStack stack) {
        return (int) Math.min(Integer.MAX_VALUE, maxMana);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x98edff;
    }

    public record Tier(int radius, ProspectorMode<?>[] modes, long maxMana, double manaCostMultiplier) {}

    public static final Tier ULV = new Tier(1, new ProspectorMode<?>[] { ProspectorMode.ORE }, 500000, 1); // half pool
    public static final Tier LV = new Tier(4, new ProspectorMode<?>[] { ProspectorMode.ORE, ProspectorMode.FLUID }, 2000000, 0.8); // 2
    // pools
    public static final Tier HV = new Tier(5, new ProspectorMode<?>[] { ProspectorMode.ORE, ProspectorMode.FLUID, ProspectorMode.BEDROCK_ORE }, 8000000, 0.6); // 8
    // pools
}

package com.gtocore.common.item;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.entity.TaskEntity;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.IGTOMachineDefinition;
import com.gtolib.api.machine.mana.feature.IManaContainerMachine;
import com.gtolib.api.recipe.extension.MANATRecipeExtension;
import com.gtolib.api.wireless.WirelessManaContainer;
import com.gtolib.api.wireless.energy.endpoint.EndpointKind;
import com.gtolib.api.wireless.energy.endpoint.EnergyEndpoint;
import com.gtolib.api.wireless.energy.integration.time.TimeTwisterEnergy;
import com.gtolib.api.wireless.energy.quantity.U126;
import com.gtolib.utils.RLUtils;
import com.gtolib.utils.RegistriesUtils;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.item.component.IInteractionItem;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IOverclockMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;

import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

import javax.annotation.Nullable;

@DataGeneratorScanned
public final class TimeTwisterBehavior implements IInteractionItem {

    @RegisterLanguage(cn = "消耗了 %s，使方块实体额外执行了 %s Tick", en = "Consumed %s, making the block entity execute an additional %s ticks")
    private static final String CONSUMED_EU = "gtocore.item.time_twister.consumed_eu";
    @RegisterLanguage(cn = "消耗了 %s Mana，使方块实体额外执行了 %s Tick", en = "Consumed %s Mana, making the block entity execute an additional %s ticks")
    private static final String CONSUMED_MANA = "gtocore.item.time_twister.consumed_mana";
    @RegisterLanguage(cn = "预计消耗 %s（当前无线能源的 %s%%）", en = "Expected to consume %s (%s%% of current energy storage)")
    private static final String EXPECTED_EU = "gtocore.item.time_twister.expected_eu";
    @RegisterLanguage(cn = "预计消耗 %s Mana（当前无线魔力的 %s%%）", en = "Expected to consume %s Mana (%s%% of current mana storage)")
    private static final String EXPECTED_MANA = "gtocore.item.time_twister.expected_mana";
    @RegisterLanguage(cn = "该机器无法被时间扭曲者加速", en = "This machine cannot be accelerated by the Time Twister")
    private static final String CANNOT_TWIST = "gtocore.item.time_twister.cannot_twist";

    public static final TimeTwisterBehavior INSTANCE = new TimeTwisterBehavior();
    public static final int TASK_DURATION = 100;
    private static final long CONTINUOUS_COST = 819200;
    private static final long SINGLE_COST = 8192;
    private static final String HUD_COST_HI_KEY = "time_twister_cost_hi";
    private static final String HUD_COST_LO_KEY = "time_twister_cost_lo";
    private static final String HUD_IS_MANA_KEY = "time_twister_is_mana";
    private static final String HUD_CONSUMPTION_KEY = "time_twister_consumption";
    private static final String HUD_CAN_TWIST_KEY = "time_twister_can_twist";

    /**
     * 被加速后会刷物品的方块。时间扭曲者对它们完全不生效：不消耗能量，也不做任何提示。
     */
    private static final Set<ResourceLocation> BLACKLIST = Set.of(
            RLUtils.ars("spell_turret"),
            RLUtils.ars("basic_spell_turret"),
            RLUtils.ars("timer_spell_turret"),
            RLUtils.ars("rotating_spell_turret"));

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (context.getLevel().isClientSide()) return InteractionResult.PASS;
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (isBlackListed(context.getLevel().getBlockState(context.getClickedPos()).getBlock())) return InteractionResult.PASS;
        var port = EnergyEndpoint.forPlayer(EndpointKind.TIME_TWISTER, player);
        WirelessManaContainer manaContainer = WirelessManaContainer.getOrCreateContainer(player.getUUID());
        int remainingPercent = TimeTwisterEnergy.remainingPercent(player);
        if (player.isShiftKeyDown() && payEnergy(port, TimeTwisterEnergy.cost(CONTINUOUS_COST, 1, remainingPercent))) {
            if (isBlockEntity(context)) {
                context.getLevel().addFreshEntity(new TaskEntity(context.getLevel(), context.getClickedPos(), e -> tick(port, manaContainer, e, context, false)));
            } else {
                context.getLevel().addFreshEntity(new TaskEntity(context.getLevel(), context.getClickedPos(), e -> tick(port, manaContainer, e, context, true)));
            }
        } else {
            long singleCost = TimeTwisterEnergy.cost(SINGLE_COST, 1, remainingPercent);
            if (!payEnergy(port, singleCost)) return InteractionResult.PASS;
            if (isBlockEntity(context)) {
                tickBlock(context.getLevel(), context.getClickedPos(), 0);
                player.displayClientMessage(Component.translatable(CONSUMED_EU, ElectricText.energyExact(singleCost), 200), true);
                return InteractionResult.CONSUME;
            } else if (tickGT(port, manaContainer, context, false) != null) {
                return InteractionResult.CONSUME;
            }
        }
        return InteractionResult.PASS;
    }

    public static void appendWailaData(CompoundTag data, BlockAccessor blockAccessor) {
        var player = blockAccessor.getPlayer();
        var item = player.getMainHandItem();
        if (item.getItem() != GTOItems.TIME_TWISTER.asItem()) return;
        if (isBlackListed(blockAccessor.getBlock())) return;
        var port = EnergyEndpoint.forPlayer(EndpointKind.TIME_TWISTER, player);
        WirelessManaContainer manaContainer = WirelessManaContainer.getOrCreateContainer(player.getUUID());

        var blockEntity = blockAccessor.getBlockEntity();
        var machine = blockEntity instanceof MetaMachineBlockEntity ? ((MetaMachineBlockEntity) blockEntity).metaMachine : null;
        if (machine != null && machine.getDefinition() instanceof IGTOMachineDefinition gtoDef && !gtoDef.isCanTwist()) {
            data.putBoolean(HUD_CAN_TWIST_KEY, false);
            return;
        }
        RecipeLogic recipeLogic = GTCapabilityHelper.getRecipeLogic(blockEntity);
        GTRecipe recipe = recipeLogic == null ? null : recipeLogic.getLastRecipe();
        Cost cost = tickGT(port, manaContainer, new UseOnContext(
                player, InteractionHand.MAIN_HAND, blockAccessor.getHitResult()), true);
        boolean isMana = machine instanceof IManaContainerMachine && !(machine instanceof IOverclockMachine);
        int remainingPercent = isMana ? TimeTwisterEnergy.FULL_PRICE : TimeTwisterEnergy.remainingPercent(player);
        var manaStorage = isMana ? manaContainer.getStorage() : null;
        long storageHi = manaStorage == null ? 0 : U126.hi(manaStorage);
        long storageLo = manaStorage == null ? storageOf(port) : U126.lo(manaStorage);
        boolean hasStorage = (storageHi | storageLo) != 0;
        if (cost == null && machine == null && (hasStorage || remainingPercent == 0)) {
            long baseCost = player.isShiftKeyDown() ? CONTINUOUS_COST : SINGLE_COST;
            cost = new Cost(0, TimeTwisterEnergy.cost(baseCost, 1, remainingPercent));
        }
        if (player.isShiftKeyDown() && cost != null && machine != null && recipeLogic != null && recipe != null) {
            var totalCost = estimateContinuousCostFast(recipeLogic, recipe, isMana, storageHi, storageLo, remainingPercent);
            if (totalCost != null) {
                cost = totalCost;
            }
        }

        if (cost != null) {
            data.putLong(HUD_COST_HI_KEY, cost.hi);
            data.putLong(HUD_COST_LO_KEY, cost.lo);
            data.putBoolean(HUD_IS_MANA_KEY, isMana);
            float consumption = 0F;
            if (hasStorage) {
                var storage = manaStorage == null ? BigDecimal.valueOf(storageLo) : new BigDecimal(manaStorage);
                consumption = new BigDecimal(U126.toBig(cost.hi, cost.lo)).divide(storage, 2, RoundingMode.HALF_UP).floatValue();
            }
            data.putFloat(HUD_CONSUMPTION_KEY, consumption);
        }
    }

    private static @Nullable Cost estimateContinuousCostFast(RecipeLogic recipeLogic, GTRecipe recipe, boolean isMana,
                                                             long storageHi, long storageLo, int remainingPercent) {
        long input = isMana ? MANATRecipeExtension.getInputMANAt(recipe) : recipe.getInputEUt();
        if (input <= 0) return null;
        int multiplier = TimeTwisterEnergy.recipeCostMultiplier();

        int duration = recipeLogic.getDuration();
        if (duration <= 0 || TimeTwisterBehavior.TASK_DURATION <= 0) return null;

        int firstRemaining = Math.max(duration - recipeLogic.getProgress(), 0);
        if (firstRemaining == 0) firstRemaining = duration;

        long maxEnergyTicks = (long) TASK_DURATION * Math.max(10, Math.max(duration, firstRemaining));
        long energyTicksLeft = affordableTicks(storageHi, storageLo, input, multiplier, maxEnergyTicks, remainingPercent);
        int twisterTicksLeft = TimeTwisterBehavior.TASK_DURATION;
        int remaining = firstRemaining;
        long estimatedEnergyTicks = 0;

        // Approximate by recipe cycles instead of per-tick simulation: O(number of completed recipes).
        while (twisterTicksLeft > 0 && energyTicksLeft > 0) {
            var finish = estimateFinish(remaining);
            if (finish.ticks <= 0 || finish.energyTicks <= 0) break;

            if (twisterTicksLeft >= finish.ticks && energyTicksLeft >= finish.energyTicks) {
                estimatedEnergyTicks += finish.energyTicks;
                twisterTicksLeft -= finish.ticks;
                energyTicksLeft -= finish.energyTicks;
                remaining = duration;
                continue;
            }

            int partialTicks = Math.min(twisterTicksLeft, finish.ticks);
            // Use average energy/tick of this cycle for a fast partial estimate.
            long avgEnergyPerTwisterTick = Math.max(1, (finish.energyTicks + finish.ticks - 1) / finish.ticks);
            long partialEnergyTicks = Math.min(energyTicksLeft, partialTicks * avgEnergyPerTwisterTick);
            estimatedEnergyTicks += partialEnergyTicks;
            break;
        }

        return estimatedEnergyTicks > 0 ? Cost.forTicks(input, multiplier * estimatedEnergyTicks, isMana, remainingPercent) : null;
    }

    private static long affordableTicks(long storageHi, long storageLo, long input, int multiplier, long maxTicks, int remainingPercent) {
        if (remainingPercent == 0) return maxTicks;
        if (remainingPercent != TimeTwisterEnergy.FULL_PRICE) {
            // EU balances fit in one limb here. Scale both sides to compare before rounding up the cost.
            storageHi = U126.mulHi(storageLo, TimeTwisterEnergy.FULL_PRICE);
            storageLo = U126.mulLo(storageLo, TimeTwisterEnergy.FULL_PRICE);
            multiplier *= remainingPercent;
        }
        if (storageHi == 0) return Math.min(maxTicks, storageLo / input / multiplier);

        long scaledTicks = maxTicks * multiplier;
        if (U126.compare(U126.mulHi(input, scaledTicks), U126.mulLo(input, scaledTicks), storageHi, storageLo) <= 0) return maxTicks;

        // Compare exact costs so balances above 63 bits do not lose ticks to rounding.
        long low = 0;
        long high = maxTicks;
        while (high - low > 1) {
            long middle = low + (high - low) / 2;
            scaledTicks = middle * multiplier;
            if (U126.compare(U126.mulHi(input, scaledTicks), U126.mulLo(input, scaledTicks), storageHi, storageLo) <= 0) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return low;
    }

    private record Cost(long hi, long lo) {

        private static Cost forTicks(long input, long scaledTicks, boolean isMana, int remainingPercent) {
            if (isMana) return new Cost(U126.mulHi(input, scaledTicks), U126.mulLo(input, scaledTicks));
            return new Cost(0, TimeTwisterEnergy.cost(input, scaledTicks, remainingPercent));
        }
    }

    private static FinishEstimate estimateFinish(int remaining) {
        if (remaining <= 0) return FinishEstimate.ZERO;

        int r = remaining;
        int ticks = 0;
        long energyTicks = 0;

        while (r > 20) {
            int reduced = r / 2;
            r -= reduced;
            ticks++;
            energyTicks += reduced;
        }

        int tailTicks = r <= 10 ? 1 : 2;
        ticks += tailTicks;
        energyTicks += tailTicks * 10;
        return new FinishEstimate(ticks, energyTicks);
    }

    private record FinishEstimate(int ticks, long energyTicks) {

        private static final FinishEstimate ZERO = new FinishEstimate(0, 0);
    }

    public static void appendWailaTooltip(CompoundTag data, ITooltip iTooltip, BlockAccessor blockAccessor, IPluginConfig iPluginConfig) {
        if (data.contains(HUD_CAN_TWIST_KEY, Tag.TAG_BYTE) && !data.getBoolean(HUD_CAN_TWIST_KEY)) {
            iTooltip.add(Component.translatable(CANNOT_TWIST).withStyle(ChatFormatting.RED));
            return;
        }
        if (!data.contains(HUD_COST_LO_KEY, Tag.TAG_LONG)) return;
        var cost = U126.toBig(data.getLong(HUD_COST_HI_KEY), data.getLong(HUD_COST_LO_KEY));
        var isMana = data.getBoolean(HUD_IS_MANA_KEY);
        var consumption = data.getFloat(HUD_CONSUMPTION_KEY);
        var formattedPercent = FormattingUtil.formatNumber2Places(consumption * 100);
        if (isMana) {
            iTooltip.add(Component.translatable(EXPECTED_MANA, FormattingUtil.formatNumbers(cost), formattedPercent));
        } else {
            iTooltip.add(Component.translatable(EXPECTED_EU, ElectricText.energyExact(cost), formattedPercent));
        }
    }

    private static long storageOf(EnergyEndpoint port) {
        return (long) Math.min(Long.MAX_VALUE, port.reachableStorage(0));
    }

    private static boolean payEnergy(EnergyEndpoint port, long cost) {
        return cost == 0 || port.settle(0, cost, 0, 0).ok();
    }

    private static @Nullable Cost tickGT(EnergyEndpoint port, WirelessManaContainer manaContainer, UseOnContext context, boolean simulate) {
        RecipeLogic recipeLogic = GTCapabilityHelper.getRecipeLogic(context.getLevel().getBlockEntity(context.getClickedPos()));
        if (recipeLogic == null || !recipeLogic.isWorking()) {
            return null;
        }
        MetaMachine machine = recipeLogic.getMachine();
        if (machine.getDefinition() instanceof IGTOMachineDefinition gtoDef && !gtoDef.isCanTwist()) {
            return null;
        }
        GTRecipe recipe = recipeLogic.getLastRecipe();
        if (recipe == null) {
            return null;
        }

        boolean isElectric = machine instanceof IOverclockMachine;
        if (!isElectric && !(machine instanceof IManaContainerMachine)) return null;
        long input = isElectric ? recipe.getInputEUt() : MANATRecipeExtension.getInputMANAt(recipe);
        if (input <= 0) return null;
        var player = context.getPlayer();
        if (player == null) return null;

        int maxReducedDuration = Math.max((recipeLogic.getDuration() - recipeLogic.getProgress()) / 2, 10);
        int multiplier = TimeTwisterEnergy.recipeCostMultiplier();
        int remainingPercent = isElectric ? TimeTwisterEnergy.remainingPercent(player) : TimeTwisterEnergy.FULL_PRICE;
        var manaStorage = isElectric ? null : manaContainer.getStorage();
        long storageHi = manaStorage == null ? 0 : U126.hi(manaStorage);
        long storageLo = manaStorage == null ? storageOf(port) : U126.lo(manaStorage);
        int ticks = (int) affordableTicks(storageHi, storageLo, input, multiplier, maxReducedDuration, remainingPercent);
        if (ticks == 0) return null;

        var cost = Cost.forTicks(input, (long) multiplier * ticks, !isElectric, remainingPercent);
        if (simulate) return cost;
        var usedMana = manaStorage == null ? null : U126.toBig(cost.hi, cost.lo);
        if (usedMana == null) {
            if (!payEnergy(port, cost.lo)) return null;
        } else {
            manaContainer.setStorage(manaStorage.subtract(usedMana));
        }
        recipeLogic.setProgress(recipeLogic.getProgress() + ticks);
        var message = usedMana == null ? Component.translatable(CONSUMED_EU, ElectricText.energyExact(cost.lo), ticks) :
                Component.translatable(CONSUMED_MANA, FormattingUtil.formatNumbers(usedMana), ticks);
        player.displayClientMessage(message, true);
        return cost;
    }

    private static boolean isBlackListed(Block block) {
        return BLACKLIST.contains(RegistriesUtils.getIdLocation(block));
    }

    private static boolean isBlockEntity(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState blockState = level.getBlockState(pos);
        Block block = blockState.getBlock();
        if (block instanceof MetaMachineBlock) return false;
        return block instanceof EntityBlock && level.getBlockEntity(pos) != null;
    }

    private static void tick(EnergyEndpoint port, WirelessManaContainer manaContainer, TaskEntity entity, UseOnContext context, boolean gt) {
        if (entity.tickCount > TASK_DURATION) {
            entity.discard();
            if (!gt) {
                BlockEntity blockEntity = context.getLevel().getBlockEntity(context.getClickedPos());
                if (blockEntity != null) blockEntity.getPersistentData().remove("accelerate_tick");
            }
            return;
        }
        if (gt) tickGT(port, manaContainer, context, false);
        else tickBlock(context.getLevel(), context.getClickedPos(), entity.tickCount);
    }

    private static void tickBlock(Level level, BlockPos pos, int tick) {
        BlockState blockState = level.getBlockState(pos);
        Block block = blockState.getBlock();
        if (level instanceof ServerLevel && block.isRandomlyTicking(blockState))
            blockState.randomTick((ServerLevel) level, pos, level.getRandom());
        if (block instanceof EntityBlock entityBlock) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity == null) return;
            // noinspection unchecked
            BlockEntityTicker<BlockEntity> ticker = (BlockEntityTicker<BlockEntity>) entityBlock.getTicker(level, blockState, blockEntity.getType());
            if (ticker == null) return;
            for (int i = 0; i < 200; i++) {
                if (blockEntity.isRemoved()) break;
                ticker.tick(level, pos, blockState, blockEntity);
            }
            if (tick > 0) blockEntity.getPersistentData().putInt("accelerate_tick", tick);
        }
    }
}

package com.gtocore.common.machine.mana;

import com.gtolib.api.machine.mana.feature.IManaMachine;
import com.gtolib.gtm.RecipeLogicExt;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import com.suried.gtoutils.schedule.Task;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import vazkii.botania.common.BotaniaBlocks;
import vazkii.botania.common.alfheim.Alfheim;
import vazkii.botania.common.alfheim.AlfheimAccess;
import vazkii.botania.common.alfheim.AlfheimPortalHandler;
import vazkii.botania.common.alfheim.AlfheimTeleporter;
import vazkii.botania.common.block.mana.ManaPools;

/**
 * 精灵门核心机器：沿用原精灵门方块实体的结构校验、耗魔、传送与门面状态。
 *
 * <p>
 * 5×5×5 结构成型且周围有至少两个自然水晶时门进入激活状态，此时暂停配方逻辑；
 * 结构不完整时按普通魔法站点运行精灵门配方。
 * </p>
 */
public class AlfheimPortalMachine extends SimpleManaStationMachine {

    private static final int PYLON_RANGE = 6;
    private static final int MIN_PYLONS = 2;
    private static final long MANA_COST_OPENING = 200_000L;
    private static final long MANA_COST_PER_TICK = 500L;

    @SaveToDisk
    @SyncToClient(scheduleUpdate = true)
    private boolean portalActive;
    @SaveToDisk
    @SyncToClient(scheduleUpdate = true)
    private int ticksOpen;
    @SyncToClient(scheduleUpdate = true)
    private int portalOrientation;

    @SyncToClient(scheduleUpdate = true)
    private boolean structureFormed;
    private boolean wasStructureFormed;
    private Task tickSubscription;

    public AlfheimPortalMachine(MetaMachineBlockEntity holder, int tier, Int2IntFunction tankScalingFunction, Object... args) {
        super(holder, tier, tankScalingFunction, args);
    }

    @Override
    public RecipeLogic createRecipeLogic(Object... args) {
        return new RecipeLogicExt(this) {

            @Override
            public boolean isWorkingEnabled() {
                return !structureFormed && super.isWorkingEnabled();
            }
        };
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) {
            tickSubscription = subscribeServerTick(tickSubscription, this::serverTick);
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        if (tickSubscription != null) {
            tickSubscription.cancel();
            tickSubscription = null;
        }
    }

    private void serverTick() {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        structureFormed = checkMultiblock();
        if (structureFormed && !wasStructureFormed) {
            getRecipeLogic().interruptRecipe();
        }
        wasStructureFormed = structureFormed;
        boolean active = !Alfheim.isAlfheim(level) && structureFormed && countPylons() >= MIN_PYLONS;
        if (portalActive != active) {
            portalActive = active;
            portalOrientation = active ? 1 : 0;
        }
        if (!active) {
            ticksOpen = 0;
            return;
        }
        if (ticksOpen == 0 && !consumeMana(MANA_COST_OPENING)) {
            return;
        }
        if (ticksOpen > 0 && !consumeMana(MANA_COST_PER_TICK)) {
            ticksOpen = 0;
            return;
        }
        ticksOpen++;
        teleportPlayers(level);
    }

    public boolean isPortalActive() {
        return portalActive;
    }

    public int getPortalTicksOpen() {
        return ticksOpen;
    }

    public int getPortalOrientation() {
        return portalOrientation;
    }

    private boolean isLog(BlockPos pos) {
        Level level = getLevel();
        if (level == null) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.is(BotaniaBlocks.LIVINGWOOD_LOG.get()) || state.is(BotaniaBlocks.GLIMMERING_LIVINGWOOD_LOG.get());
    }

    private boolean isGlass(BlockPos pos) {
        Level level = getLevel();
        return level != null && level.getBlockState(pos).is(BotaniaBlocks.ELF_GLASS.get());
    }

    /** 从周围魔力池按需扣除魔力，返回是否足够。 */
    private boolean consumeMana(long amount) {
        Level level = getLevel();
        if (level == null) {
            return false;
        }
        long remaining = amount;
        BlockPos origin = getPos();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-PYLON_RANGE, -1, -PYLON_RANGE),
                origin.offset(PYLON_RANGE, 2, PYLON_RANGE))) {
            if (remaining <= 0) {
                break;
            }
            var blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof ManaPools.Pool pool && pool.getCurrentManaLong() > 0) {
                remaining -= pool.removeMana(remaining, false);
            } else if (blockEntity instanceof MetaMachineBlockEntity be && be != getHolder() &&
                    be.getMetaMachine() instanceof IManaMachine machine && machine.getManaContainer().getCurrentMana() > 0) {
                        remaining -= machine.getManaContainer().removeManaUnrestricted(remaining, false);
                    }
        }
        return remaining <= 0;
    }

    private void teleportPlayers(Level level) {
        BlockPos origin = getPos();
        AABB area = new AABB(origin.getX() - 1, origin.getY(), origin.getZ() - 1,
                origin.getX() + 2, origin.getY() + 3, origin.getZ() + 2);
        for (Player player : level.getEntitiesOfClass(Player.class, area)) {
            if (!(player instanceof ServerPlayer serverPlayer) || !AlfheimPortalHandler.setInPortal(level, player)) {
                continue;
            }
            if (level.dimension() != Level.OVERWORLD) {
                serverPlayer.sendSystemMessage(Component.translatable("message.mythicbotany.alfheim_overworld_only"));
                continue;
            }
            if (!AlfheimAccess.canEnter(serverPlayer)) {
                serverPlayer.sendSystemMessage(Component.translatable("gtocore.entry_alfheim.unmet"));
                continue;
            }
            if (!AlfheimTeleporter.teleportToAlfheim(serverPlayer, origin)) {
                serverPlayer.sendSystemMessage(Component.translatable("message.mythicbotany.alfheim_not_loaded"));
            }
        }
    }

    /** 按原模组的多方块形状校验：底部横梁、顶部横梁与中心玻璃、四角柱与角玻璃。 */
    public boolean checkMultiblock() {
        Level level = getLevel();
        if (level == null) {
            return false;
        }
        BlockPos base = getPos();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (!isLog(base.relative(dir))) {
                return false;
            }
            if (!isLog(base.relative(dir).above(4))) {
                return false;
            }
        }
        if (!isGlass(base.above(4))) {
            return false;
        }
        for (int dx = -2; dx <= 2; dx += 4) {
            for (int dz = -2; dz <= 2; dz += 4) {
                for (int y = 1; y <= 3; y++) {
                    if (!isLog(base.offset(dx, y, dz))) {
                        return false;
                    }
                }
                if (!isGlass(base.offset(dx, 2, dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    public int countPylons() {
        Level level = getLevel();
        if (level == null) {
            return 0;
        }
        int count = 0;
        BlockPos origin = getPos();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-PYLON_RANGE, -1, -PYLON_RANGE),
                origin.offset(PYLON_RANGE, 2, PYLON_RANGE))) {
            if (level.getBlockState(pos).is(BotaniaBlocks.NATURA_PYLON.get())) {
                count++;
            }
        }
        return count;
    }
}

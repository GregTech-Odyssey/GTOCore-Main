package com.gtocore.common.machine.mana;

import com.gtocore.common.blockentity.AlfheimPortalBlockEntity;
import com.gtocore.common.data.GTOBlockEntityIndexes;
import com.gtocore.common.data.machines.ManaMachine;

import com.gtolib.api.machine.mana.feature.IManaMachine;
import com.gtolib.api.scope.MachineScopeTrait;
import com.gtolib.gtm.RecipeLogicExt;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import com.suried.gtoutils.schedule.Cadence;
import com.suried.gtoutils.schedule.Scope;
import com.suried.gtoutils.spatial.BlockRange;
import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.Nullable;
import vazkii.botania.api.mana.ManaContainer;
import vazkii.botania.common.BotaniaBlocks;
import vazkii.botania.common.BotaniaTags;
import vazkii.botania.common.alfheim.Alfheim;
import vazkii.botania.common.alfheim.AlfheimAccess;
import vazkii.botania.common.alfheim.AlfheimPortalHandler;
import vazkii.botania.common.alfheim.AlfheimTeleporter;
import vazkii.botania.common.block.block_entity.PylonBlockEntity;
import vazkii.botania.common.block.mana.ManaPools;

/**
 * 精灵门核心机器：沿用原精灵门方块实体的结构校验、耗魔、传送与门面状态。
 *
 * <p>
 * 竖直的 5×5 门框和附近两组魔力池、自然水晶成型后暂停配方逻辑；
 * 结构不完整时按普通魔法站点运行精灵门配方。
 * </p>
 */
public class AlfheimPortalMachine extends SimpleManaStationMachine {

    private static final BlockRange PYLON_RANGE = BlockRange.box(6, 2, 6);
    private static final int INTERVAL = 100;
    private static final long OPENING_PER_POOL = 100_000L;
    private static final long UPKEEP_PER_POOL = 25L * INTERVAL;

    @SaveToDisk
    @SyncToClient(scheduleUpdate = true)
    private boolean portalActive;
    @SaveToDisk
    @SyncToClient(scheduleUpdate = true)
    private long openedAt;
    @SaveToDisk
    private long nextPayment;
    @SyncToClient(scheduleUpdate = true)
    private int portalOrientation;

    @SyncToClient(scheduleUpdate = true)
    private boolean structureFormed;
    private final ObjectArrayList<PylonBlockEntity> pylons = new ObjectArrayList<>();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private BlockPos firstPylon;
    private BlockPos secondPylon;
    private Scope.Trigger frameUpdate;
    private Scope.Trigger maintenance;

    public AlfheimPortalMachine(MetaMachineBlockEntity holder, int tier, Int2IntFunction tankScalingFunction, Object... args) {
        super(holder, tier, tankScalingFunction, args);
        new MachineScopeTrait<>(this, (scope, self) -> {
            frameUpdate = scope.trigger(0, this::checkNeighborUpdate);
            // GTOUtils 的延迟 0 表示下一轮，延迟 99 恰好间隔 100 tick。
            maintenance = scope.trigger(INTERVAL - 1, () -> maintainPortal(scope, false));
            scope.onDispose(() -> {
                frameUpdate = null;
                maintenance = null;
            });
            maintainPortal(scope, true);
            scope.when(() -> self.get(AlfheimPortalMachine::isPortalActive),
                    active -> active.repeat(Cadence.EVERY_TICK, this::teleportPlayers));
        });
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
    public void onNeighborChanged(Block block, BlockPos fromPos, boolean isMoving) {
        super.onNeighborChanged(block, fromPos, isMoving);
        if (frameUpdate != null && fromPos.getY() >= getPos().getY()) frameUpdate.fire();
    }

    // 补齐底梁或清空门洞时立即尝试成型。已开启的门只校验门框，不提前扣费。
    private void checkNeighborUpdate() {
        if (!structureFormed) {
            refreshPortal(OPENING_PER_POOL);
            return;
        }
        int orientation = frameOrientation(getLevel());
        if (orientation == 0 || (portalActive && orientation != portalOrientation)) closePortal();
    }

    private void maintainPortal(Scope scope, boolean onLoad) {
        // 邻块更新可能在原定复检前开门，首次维持费从实际开启时刻算起。
        long remaining = nextPayment - getLevel().getGameTime();
        if (portalActive && remaining > 0 && remaining <= INTERVAL) {
            if (onLoad) refreshPortal(0);
            scope.schedule((int) remaining - 1, () -> maintainPortal(scope, false));
            return;
        }
        refreshPortal(portalActive ? UPKEEP_PER_POOL : OPENING_PER_POOL);
        maintenance.fire();
    }

    private void refreshPortal(long cost) {
        Level level = getLevel();
        int orientation = frameOrientation(level);
        if (orientation == 0) {
            closePortal();
            return;
        }
        boolean allowed = !Alfheim.isAlfheim(level);
        boolean supplied = supplyPortal(level, allowed ? cost : 0);
        boolean formed = secondPylon != null;
        if (formed && !structureFormed) getRecipeLogic().interruptRecipe();
        structureFormed = formed;
        boolean active = supplied && allowed;
        if (active && cost > 0) nextPayment = level.getGameTime() + INTERVAL;
        setPortalOrientation(active ? orientation : 0);
    }

    private void closePortal() {
        firstPylon = secondPylon = null;
        structureFormed = false;
        setPortalOrientation(0);
    }

    private void setPortalOrientation(int orientation) {
        portalOrientation = orientation;
        boolean active = orientation != 0;
        if (portalActive == active) return;
        portalActive = active;
        openedAt = portalActive ? getLevel().getGameTime() : 0;
        if (!portalActive) nextPayment = 0;
        MachineScopeTrait.changed(this);
    }

    @Nullable
    private ManaContainer poolBelow(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(BotaniaBlocks.NATURA_PYLON.get())) return null;
        cursor.set(pos).move(Direction.DOWN);
        var entity = level.getBlockEntity(cursor);
        // 普通魔力池已注册为 GT 单方块机器，其他魔法站点不能代替它。
        if (entity instanceof MetaMachineBlockEntity holder && holder.getType() == ManaMachine.BOTANIA_MANA_POOL.getBlockEntityType() && holder.getMetaMachine() instanceof IManaMachine machine) return machine;
        return entity instanceof ManaPools.Pool pool && !pool.getBlockState().is(BotaniaBlocks.DILUTED_POOL.get()) ? pool : null;
    }

    private boolean supplyPortal(Level level, long cost) {
        var first = firstPylon == null ? null : poolBelow(level, firstPylon);
        var second = secondPylon == null ? null : poolBelow(level, secondPylon);
        if (first != null && second != null) {
            if (cost == 0) return true;
            if (first.removeMana(cost, true) == cost && second.removeMana(cost, true) == cost && consumeMana(first, second, cost)) return true;
        }

        // 仅初次绑定、原组合失效或供魔不足时搜索。保留有效但缺魔的组合用于判定结构。
        BlockPos base = getPos();
        GTOBlockEntityIndexes.NATURA_PYLONS.query(level, base, PYLON_RANGE, null, pylons);
        if (first != null && second != null && pylons.size() == 2) {
            pylons.clear();
            return false;
        }
        firstPylon = secondPylon = null;
        ManaContainer candidate = null;
        BlockPos candidatePylon = null;
        boolean supplied = false;
        for (int i = 0; i < pylons.size(); i++) {
            BlockPos pos = pylons.get(i).getBlockPos();
            if (pos.getY() < base.getY() - 1) continue;
            var pool = poolBelow(level, pos);
            if (pool == null) continue;
            if (firstPylon == null) firstPylon = pos;
            else if (secondPylon == null) secondPylon = pos;
            if (cost != 0 && pool.removeMana(cost, true) != cost) continue;
            if (candidate == null) {
                candidate = pool;
                candidatePylon = pos;
            } else if (cost == 0 || consumeMana(candidate, pool, cost)) {
                firstPylon = candidatePylon;
                secondPylon = pos;
                supplied = true;
                break;
            }
        }
        pylons.clear();
        return supplied;
    }

    public boolean isPortalActive() {
        return portalActive;
    }

    public int getPortalTicksOpen() {
        return portalActive ? (int) Math.max(1, getLevel().getGameTime() - openedAt + 1) : 0;
    }

    public int getPortalOrientation() {
        return portalOrientation;
    }

    private static boolean consumeMana(ManaContainer first, ManaContainer second, long cost) {
        // 第二座池实际扣除不足时，退还两笔已扣魔力。
        long paid = first.removeMana(cost, false);
        if (paid == cost && second.removeMana(cost, true) == cost) {
            long other = second.removeMana(cost, false);
            if (other == cost) return true;
            second.addMana(other, false);
        }
        first.addMana(paid, false);
        return false;
    }

    private void teleportPlayers() {
        if (!portalActive || !(getHolder() instanceof AlfheimPortalBlockEntity portal)) return;
        Level level = getLevel();
        BlockPos origin = getPos();
        for (Player player : level.getEntitiesOfClass(Player.class, portal.getPortalArea())) {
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

    /** 朝向与门面渲染一致，1 的法线沿 X，2 的法线沿 Z。 */
    private int frameOrientation(Level level) {
        BlockPos base = getPos();
        if (!level.getBlockState(cursor.set(base).move(Direction.UP, 4)).is(BotaniaTags.Blocks.LIVINGWOOD_LOGS_GLIMMERING)) {
            return 0;
        }
        if (matchesFrame(level, base, Direction.SOUTH)) return 1;
        return matchesFrame(level, base, Direction.EAST) ? 2 : 0;
    }

    private boolean matchesFrame(Level level, BlockPos base, Direction side) {
        for (int sign = -1; sign <= 1; sign += 2) {
            cursor.set(base).move(side, sign);
            if (!level.getBlockState(cursor).is(BotaniaTags.Blocks.LIVINGWOOD_LOGS) || !level.getBlockState(cursor.move(Direction.UP, 4)).is(BotaniaTags.Blocks.LIVINGWOOD_LOGS)) return false;
            cursor.set(base).move(side, 2 * sign);
            if (!level.getBlockState(cursor.move(Direction.UP)).is(BotaniaTags.Blocks.LIVINGWOOD_LOGS) || !level.getBlockState(cursor.move(Direction.UP)).is(BotaniaTags.Blocks.LIVINGWOOD_LOGS_GLIMMERING) || !level.getBlockState(cursor.move(Direction.UP)).is(BotaniaTags.Blocks.LIVINGWOOD_LOGS)) return false;
        }
        for (int offset = -1; offset <= 1; offset++) {
            cursor.set(base).move(side, offset);
            for (int y = 1; y <= 3; y++) {
                if (!level.isEmptyBlock(cursor.move(Direction.UP))) return false;
            }
        }
        return true;
    }
}

package com.gtocore.eio_travel.logic;

import com.gtocore.common.data.GTOItems;
import com.gtocore.common.data.GTOMachines;
import com.gtocore.config.GTOConfig;
import com.gtocore.eio_travel.api.ITravelTarget;
import com.gtocore.eio_travel.api.TravelTargetType;
import com.gtocore.eio_travel.network.TravelNetworks;

import com.gtolib.GTOCore;
import com.gtolib.api.dimension.DimensionManager;
import com.gtolib.api.dimension.lifecycle.DimensionLifecycle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityTeleportEvent;

import com.hepdd.gtmthings.utils.TeamUtil;
import com.suried.gtoutils.spatial.BlockRange;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionException;

/**
 * Thanks to the developers of
 * <a href="https://github.com/castcrafter/travel_anchors">https://github.com/castcrafter/travel_anchors</a> for
 * allowing Ender IO to use their code under Ender IO's license.
 * For their agreements see the Ender IO repository:
 * https://github.com/Team-EnderIO/EnderIO/blob/1.20.1/doc/license/castcrafter/travel-anchors/license.md
 */

public class TravelHandler {

    public static final int MIN_TELEPORTATION_DISTANCE_SQUARED = 25;
    private static final double MAX_AIM_ANGLE = Math.toRadians(15);

    public static int maxTargetRange() {
        return Math.max(GTOConfig.INSTANCE.travelConfig.itemRange, GTOConfig.INSTANCE.travelConfig.blockRange);
    }

    public static boolean canTeleport(Player player) {
        return canItemTeleport(player) || canBlockTeleport(player);
    }

    public static boolean canItemTeleport(Player player) {
        return !getHeldStaff(player).isEmpty();
    }

    public static ItemStack getHeldStaff(Player player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.is(GTOItems.TRAVEL_STAFF.asItem())) return stack;
        stack = player.getOffhandItem();
        return stack.is(GTOItems.TRAVEL_STAFF.asItem()) ? stack : ItemStack.EMPTY;
    }

    public static boolean canBlockTeleport(Player player) {
        return (player.level().getBlockState(player.blockPosition().immutable().below()).getBlock() == GTOMachines.TRAVEL_ANCHOR.get());
    }

    public static boolean shortTeleport(Level level, Player player) {
        Optional<Vec3> pos = teleportPosition(level, player);
        if (pos.isPresent()) {
            if (player instanceof ServerPlayer serverPlayer) {
                Optional<Vec3> eventPos = teleportEvent(player, pos.get());
                if (eventPos.isPresent()) {
                    player.teleportTo(eventPos.get().x(), eventPos.get().y(), eventPos.get().z());
                    serverPlayer.connection.resetPosition();
                    player.fallDistance = 0;
                    player.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1F, 1F);
                } else {
                    player.playNotifySound(SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 1F, 1F);
                }
            }
            return true;
        } else {
            return false;
        }
    }

    public static boolean blockTeleport(Level level, Player player, boolean sendToServer) {
        return getTeleportAnchorTarget(player)
                .filter(iTravelTarget -> blockTeleportAround(level, player, iTravelTarget.getPos(), sendToServer)).isPresent();
    }

    public static boolean staffTeleport(Level level, Player player) {
        Optional<ITravelTarget> anchor = getTeleportAnchorTarget(player);
        Player teammate = getTeleportTeammateTarget(player, anchor.orElse(null));
        if (teammate != null) {
            BlockPos ground = teammate.blockPosition().below();
            Direction side = Direction.getNearest(player.getX() - teammate.getX(), 0, player.getZ() - teammate.getZ());
            return blockTeleportTo(level, player, ground.relative(side), false) || blockTeleportAround(level, player, ground, false);
        }
        return anchor.filter(target -> blockTeleportAround(level, player, target.getPos(), false)).isPresent();
    }

    /**
     * 传送到维度权杖收藏的旅行锚。收藏的锚不受权杖瞄准角度与物品传送距离限制，允许跨维度，
     * 但仍要求该锚在旅行网络中可见（与旅行手杖默认行为一致）。
     */
    public static boolean bookmarkTeleport(Player player, ResourceKey<Level> dimension, BlockPos pos) {
        if (!(player instanceof ServerPlayer serverPlayer)) return false;
        var manager = DimensionManager.get(serverPlayer.server);
        ServerLevel targetLevel;
        try {
            if (!manager.mayTransfer(serverPlayer, dimension)) return false;
            targetLevel = manager.load(dimension).getNow(null);
        } catch (CompletionException | IllegalStateException failure) {
            GTOCore.LOGGER.error("Cannot load bookmarked dimension {}", dimension.location(), failure);
            return false;
        }
        if (targetLevel == null) return false;
        try (var lease = manager.keepAlive(dimension, DimensionLifecycle.KeepAlive.TRANSFER)) {
            // 收藏可能早于锚点被隐藏，加载后按当前状态再校验一次。
            var target = TravelSavedData.getTravelData(targetLevel).getTravelTarget(pos).orElse(null);
            return target != null && target.getTargetType() == TravelTargetType.ANCHOR && target.canTeleportTo() &&
                    teleportAround(serverPlayer, targetLevel, pos);
        }
    }

    public static boolean teleportAround(ServerPlayer player, ServerLevel targetLevel, BlockPos pos) {
        if (targetLevel == player.level()) {
            return blockTeleportAround(targetLevel, player, pos, false);
        }
        Vec3 destination = findTeleportPositionAround(targetLevel, pos);
        if (destination == null) {
            return false;
        }
        Vec3 eventPosition = teleportEvent(player, destination).orElse(null);
        if (eventPosition == null) {
            return false;
        }
        player.teleportTo(targetLevel, eventPosition.x(), eventPosition.y(), eventPosition.z(),
                player.getYRot(), player.getXRot());
        if (player.level() != targetLevel) {
            // 传送可能被其它模组的 EntityTravelToDimensionEvent 取消；此时不提示成功、不扣电、不设冷却。
            return false;
        }
        // Stop "moved too quickly" warnings
        player.connection.resetPosition();
        player.resetFallDistance();
        targetLevel.playSound(null, BlockPos.containing(eventPosition), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1F);
        return true;
    }

    @Nullable
    private static Vec3 findTeleportPosition(Level level, BlockPos pos) {
        Optional<Double> height = isTeleportPositionClear(level, pos);
        return height.map(value -> new Vec3(pos.getX() + 0.5f, pos.getY() + value + 1, pos.getZ() + 0.5f)).orElse(null);
    }

    @Nullable
    private static Vec3 findTeleportPositionAround(Level level, BlockPos pos) {
        Vec3 result = findTeleportPosition(level, pos);
        if (result != null) return result;
        result = findTeleportPosition(level, pos.relative(Direction.NORTH));
        if (result != null) return result;
        result = findTeleportPosition(level, pos.relative(Direction.SOUTH));
        if (result != null) return result;
        result = findTeleportPosition(level, pos.relative(Direction.EAST));
        if (result != null) return result;
        return findTeleportPosition(level, pos.relative(Direction.WEST));
    }

    public static boolean isAimingAtTeammate(Player player) {
        return getTeleportTeammateTarget(player, getTeleportAnchorTarget(player).orElse(null)) != null;
    }

    public static boolean isTeammateTarget(Player player, UUID team, Player other) {
        if (other == player || other.isSpectator() || !other.isAlive()) {
            return false;
        }
        double distanceSquared = other.distanceToSqr(player);
        double range = GTOConfig.INSTANCE.travelConfig.itemRange;
        if (distanceSquared <= MIN_TELEPORTATION_DISTANCE_SQUARED || distanceSquared > range * range) {
            return false;
        }
        return team.equals(TeamUtil.getTeamUUID(other.getUUID()));
    }

    public static double teammateHeadSize(double distance) {
        return Math.max(0.6, distance * 0.05);
    }

    public static double teammateHeadCenterY(double teammateHeight, double headSize) {
        return teammateHeight + 0.3 + headSize / 2;
    }

    @Nullable
    public static Player getTeleportTeammateTarget(Player player, @Nullable ITravelTarget anchor) {
        ItemStack staff = getHeldStaff(player);
        if (staff.isEmpty() || !TravelTargetType.TEAMMATE.isEnabled(staff)) {
            return null;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        double bestAngle = anchor == null ? MAX_AIM_ANGLE : Math.abs(getAngleRadians(eye, anchor.getPos(), player.getYRot(), player.getXRot()));
        UUID team = TeamUtil.getTeamUUID(player.getUUID());
        Player best = null;
        for (Player other : player.level().players()) {
            if (!isTeammateTarget(player, team, other)) {
                continue;
            }
            double distance = Math.sqrt(other.distanceToSqr(player));
            double dx = other.getX() - eye.x;
            double dy = other.getY() + teammateHeadCenterY(other.getBbHeight(), teammateHeadSize(distance)) - eye.y;
            double dz = other.getZ() - eye.z;
            double angle = Math.acos(Math.min(1, (look.x * dx + look.y * dy + look.z * dz) / Math.sqrt(dx * dx + dy * dy + dz * dz)));
            if (angle < bestAngle) {
                bestAngle = angle;
                best = other;
            }
        }
        return best;
    }

    public static boolean blockElevatorTeleport(Level level, Player player, Direction direction, boolean sendToServer) {
        if (direction.getStepY() != 0) {
            return getElevatorAnchorTarget(player, direction)
                    .filter(iTravelTarget -> blockTeleportAround(level, player, iTravelTarget.getPos(), sendToServer)).isPresent();
        }
        return false;
    }

    public static boolean blockTeleportAround(Level level, Player player, BlockPos pos, boolean sendToServer) {
        return blockTeleportTo(level, player, pos, sendToServer) ||
                blockTeleportTo(level, player, pos.relative(Direction.NORTH), sendToServer) ||
                blockTeleportTo(level, player, pos.relative(Direction.SOUTH), sendToServer) ||
                blockTeleportTo(level, player, pos.relative(Direction.EAST), sendToServer) ||
                blockTeleportTo(level, player, pos.relative(Direction.WEST), sendToServer);
    }

    private static boolean blockTeleportTo(Level level, Player player, BlockPos pos, boolean sendToServer) {
        Optional<Double> height = player.level().isClientSide() ? Optional.of(2d) : isTeleportPositionClear(level, pos);
        if (height.isEmpty()) {
            return false;
        }
        Vec3 teleportPosition = new Vec3(pos.getX() + 0.5f, pos.getY() + height.get() + 1, pos.getZ() + 0.5f);
        teleportPosition = teleportEvent(player, teleportPosition).orElse(null);
        if (teleportPosition != null) {
            if (player instanceof ServerPlayer serverPlayer) {
                player.teleportTo(teleportPosition.x(), teleportPosition.y(), teleportPosition.z());
                // Stop "moved too quickly" warnings
                serverPlayer.connection.resetPosition();
                level.playSound(null, BlockPos.containing(teleportPosition), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1F);
            } else if (sendToServer) {
                TravelNetworks.requestTravel(pos);
            }

            player.resetFallDistance();
            return true;
        }
        return false;
    }

    public static Optional<Vec3> teleportPosition(Level level, Player player) {
        @Nullable
        BlockPos target = null;
        double floorHeight = 0;

        // inspired by Entity#pick
        Vec3 playerPos = player.getEyePosition();
        Vec3 lookVec = player.getLookAngle().normalize();
        int range = GTOConfig.INSTANCE.travelConfig.blinkRange;
        Vec3 toPos = playerPos.add(lookVec.scale(range));

        ClipContext clipCtx = new ClipContext(playerPos, toPos, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, null);
        BlockHitResult bhr = level.clip(clipCtx);

        // process the result
        if (bhr.getType() == HitResult.Type.MISS) {
            target = bhr.getBlockPos();
        } else if (bhr.getType() == HitResult.Type.BLOCK) {
            Direction dir = bhr.getDirection();
            if (dir == Direction.UP) {
                // teleport the player *inside* the target block, then later push them up by the block's height
                // warning: relies on the fact that isTeleportClear works with heights >= 1
                target = bhr.getBlockPos();
            } else if (dir == Direction.DOWN) {
                target = bhr.getBlockPos().below((int) Math.ceil(player.getBbHeight()));
            } else {
                target = bhr.getBlockPos().offset(dir.getStepX(), 0, dir.getStepZ());
                if (level.getBlockState(target).getCollisionShape(level, target).isEmpty()) {
                    target = target.below();
                }
            }
        }

        // if target block is close, also try to teleport through
        // eventually this distance should become configurable client-side
        if (playerPos.distanceToSqr(bhr.getLocation()) < 9) {
            // add small amount to make sure it starts at the correct block
            Vec3 traverseFrom = bhr.getLocation().add(lookVec.scale(0.01));

            // since we can't return null from the fail condition, instead use an invalid position
            BlockPos failPosition = new BlockPos(0, Integer.MAX_VALUE, 0);

            boolean aimingUp = lookVec.y > 0.5;

            // can reuse same toPos and clipCtx because this traversal should be along the same line
            BlockPos newTarget = BlockGetter.traverseBlocks(traverseFrom, toPos, clipCtx, (traverseCtx, traversePos) -> {
                if (!aimingUp) {
                    // check underneath first, since that's more likely to be where the player wants to teleport
                    BlockPos checkBelow = traversalCheck(level, traversePos.below());
                    if (checkBelow != null) {
                        return checkBelow;
                    }
                }

                return traversalCheck(level, traversePos);
            }, (failCtx) -> failPosition);
            if (newTarget != failPosition) {
                target = newTarget.immutable();
            }
        }

        if (target != null) {
            Optional<Double> ground = isTeleportPositionClear(level, target.below());
            if (ground.isPresent()) { // to use the same check as the anchors use the position below
                floorHeight = ground.get();
            } else {
                target = null;
            }
        }

        if (target == null || player.blockPosition().distManhattan(target) < 2) {
            return Optional.empty();
        }
        return Optional.of(Vec3.atBottomCenterOf(target).add(0, floorHeight, 0));
    }

    @Nullable
    private static BlockPos traversalCheck(Level level, BlockPos traversePos) {
        BlockState blockState = level.getBlockState(traversePos);
        var collision = blockState.getCollisionShape(level, traversePos);
        if (collision.isEmpty() && isTeleportPositionClear(level, traversePos.below()).isPresent()) {
            return traversePos;
        }
        return null;
    }

    public static Optional<ITravelTarget> getTeleportAnchorTarget(Player player) {
        Vec3 positionVec = player.position().add(0, player.getEyeHeight(), 0);

        return TravelUtils.filterTargets(player, TravelSavedData
                .getTravelData(player.level())
                .getTravelTargetsInItemRange(player.blockPosition()))

                .filter(target -> target.getPos().distToCenterSqr(player.position()) > MIN_TELEPORTATION_DISTANCE_SQUARED)
                .filter(target -> Math.abs(getAngleRadians(positionVec, target.getPos(), player.getYRot(), player.getXRot())) <= Math.toRadians(15))
                .filter(target -> TravelUtils.gto$isTeleportPositionAndSurroundingClear(player.level(), target.getPos()).isPresent())
                .min(Comparator.comparingDouble(target -> Math.abs(getAngleRadians(positionVec, target.getPos(), player.getYRot(), player.getXRot()))));
    }

    public static Optional<ITravelTarget> getElevatorAnchorTarget(Player player, Direction direction) {
        int anchorRange = GTOConfig.INSTANCE.travelConfig.blockRange;
        BlockPos anchorPos = player.blockPosition().below();

        int anchorX = anchorPos.getX();
        int anchorY = anchorPos.getY();
        int anchorZ = anchorPos.getZ();

        int upperY;
        int lowerY;
        if (direction == Direction.UP) {
            upperY = anchorY + anchorRange + 1;
            lowerY = anchorY + 1;
        } else {
            upperY = anchorY - 1;
            lowerY = anchorY - anchorRange - 1;
        }

        return TravelSavedData
                .getTravelData(player.level())
                .getTravelTargetsWithin(anchorPos, BlockRange.box(0, anchorRange + 1, 0))
                .stream()
                .filter(target -> target.getPos().getX() == anchorX && target.getPos().getZ() == anchorZ)
                .filter(target -> target.getPos().getY() > lowerY && target.getPos().getY() < upperY)
                .filter(ITravelTarget::canJumpTo)
                .filter(target -> TravelUtils.gto$isTeleportPositionAndSurroundingClear(player.level(), target.getPos()).isPresent())
                .min(Comparator.comparingDouble(target -> Math.abs(target.getPos().getY() - anchorY)));
    }

    private static double getAngleRadians(Vec3 positionVec, BlockPos anchor, float yRot, float xRot) {
        Vec3 blockVec = new Vec3(anchor.getX() + 0.5 - positionVec.x, anchor.getY() + 1.0 - positionVec.y, anchor.getZ() + 0.5 - positionVec.z).normalize();
        Vec3 lookVec = Vec3.directionFromRotation(xRot, yRot).normalize();
        return Math.acos(lookVec.dot(blockVec));
    }

    /**
     *
     * @param level
     * @param target
     * @return Optional.empty if it can't teleport and the height where to place the player. This is so you can tp on
     *         top of carpets up to a whole block
     */
    public static Optional<Double> isTeleportPositionClear(BlockGetter level, BlockPos target) {
        if (level.isOutsideBuildHeight(target)) {
            return Optional.empty();
        }

        BlockPos above = target.above();
        double height = level.getBlockState(above).getCollisionShape(level, above).max(Direction.Axis.Y);
        if (height <= 0.2d) {
            return Optional.of(Math.max(height, 0));
        }

        above = above.above();
        boolean noCollisionAbove = level.getBlockState(above).getCollisionShape(level, above).isEmpty();
        if (noCollisionAbove) {
            return Optional.of(Math.max(height, 0));
        }

        return Optional.empty();
    }

    private static Optional<Vec3> teleportEvent(Player player, Vec3 target) {
        EntityTeleportEvent event = new EntityTeleportEvent(player, target.x(), target.y(), target.z());
        if (MinecraftForge.EVENT_BUS.post(event)) {
            return Optional.empty();
        }

        return Optional.of(new Vec3(event.getTargetX(), event.getTargetY(), event.getTargetZ()));
    }
}

package com.gtocore.mixin.buildinggadgets2;

import com.gtolib.api.dimension.save.DimensionChunkEdits;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

import com.direwolf20.buildinggadgets2.common.events.ServerBuildList;
import com.direwolf20.buildinggadgets2.common.events.ServerTickHandler;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ServerTickHandler.class, remap = false)
public abstract class ServerTickHandlerMixin {

    @WrapMethod(method = "build")
    private static void gto$trackBuild(ServerBuildList buildList, Player player, Operation<Void> original) {
        if (buildList != null && buildList.level instanceof ServerLevel serverLevel) {
            DimensionChunkEdits.runEdit(serverLevel, () -> original.call(buildList, player));
        } else {
            original.call(buildList, player);
        }
    }

    @WrapMethod(method = "exchange")
    private static void gto$trackExchange(ServerBuildList buildList, Player player, Operation<Void> original) {
        if (buildList != null && buildList.level instanceof ServerLevel serverLevel) {
            DimensionChunkEdits.runEdit(serverLevel, () -> original.call(buildList, player));
        } else {
            original.call(buildList, player);
        }
    }

    @WrapMethod(method = "remove")
    private static void gto$trackRemove(ServerBuildList buildList, Player player, Operation<Void> original) {
        if (buildList != null && buildList.level instanceof ServerLevel serverLevel) {
            DimensionChunkEdits.runEdit(serverLevel, () -> original.call(buildList, player));
        } else {
            original.call(buildList, player);
        }
    }

    @WrapMethod(method = "undoDestroy")
    private static void gto$trackUndoDestroy(ServerBuildList buildList, Player player, Operation<Void> original) {
        if (buildList != null && buildList.level instanceof ServerLevel serverLevel) {
            DimensionChunkEdits.runEdit(serverLevel, () -> original.call(buildList, player));
        } else {
            original.call(buildList, player);
        }
    }

    @WrapMethod(method = "cut")
    private static void gto$trackCut(ServerBuildList buildList, Player player, Operation<Void> original) {
        if (buildList != null && buildList.level instanceof ServerLevel serverLevel) {
            DimensionChunkEdits.runEdit(serverLevel, () -> original.call(buildList, player));
        } else {
            original.call(buildList, player);
        }
    }
}

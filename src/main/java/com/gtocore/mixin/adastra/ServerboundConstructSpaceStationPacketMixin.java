package com.gtocore.mixin.adastra;

import com.gtolib.api.dimension.save.DimensionChunkEdits;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "earth.terrarium.adastra.common.network.messages.ServerboundConstructSpaceStationPacket$Type", remap = false)
public abstract class ServerboundConstructSpaceStationPacketMixin {

    @WrapOperation(method = "lambda$handle$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;placeInWorld(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Lnet/minecraft/util/RandomSource;I)Z", remap = true))
    private static boolean gto$trackStation(StructureTemplate template, ServerLevelAccessor target, BlockPos origin, BlockPos pivot,
                                            StructurePlaceSettings settings, RandomSource random, int flags, Operation<Boolean> original) {
        // 模板放置时玩家还未传送，修改属于目标轨道维度。
        var level = target.getLevel();
        var edits = DimensionChunkEdits.get(level);
        edits.begin();
        try {
            return original.call(template, target, origin, pivot, settings, random, flags);
        } finally {
            edits.finish(level);
        }
    }
}

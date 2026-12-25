package com.gtocore.mixin.gtm.machine;

import com.gtolib.api.dimension.save.DimensionChunkEdits;

import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.api.machine.multiblockpro.assembly.StructureLayout;
import com.gregtechceu.gtceu.api.machine.multiblockpro.construction.StructureBuilder;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

import java.util.Set;

@Mixin(value = StructureBuilder.class, remap = false)
public abstract class StructureBuilderMixin {

    // 建造、替换和拆解共用此重载，直接放置方块时不会触发常规的玩家放置事件。
    @WrapMethod(method = "build(Lnet/minecraft/server/level/ServerPlayer;Lcom/gregtechceu/gtceu/api/machine/feature/multiblock/IMultiController;Lcom/gregtechceu/gtceu/api/machine/multiblockpro/assembly/StructureLayout;[Lnet/minecraft/world/item/Item;I[ZLjava/util/Set;)V")
    private static void gto$trackBuild(ServerPlayer player, IMultiController controller, StructureLayout layout, Item[] choices, int flags,
                                       @Nullable boolean[] demolishNodes, Set<StructureBuilder.Swap> kept, Operation<Void> original) {
        DimensionChunkEdits.runEdit(player.serverLevel(), () -> original.call(player, controller, layout, choices, flags, demolishNodes, kept));
    }
}

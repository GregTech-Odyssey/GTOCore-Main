package com.gtocore.mixin.gtm.item;

import com.gtocore.common.block.ColorBlockMap;
import com.gtocore.common.data.GTOBlocks;

import com.gregtechceu.gtceu.api.blockentity.IPaintable;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.common.item.ColorSprayBehaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.util.TriPredicate;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * GTM 将 tryPaintSpecialBlock 改为 static 并增加 {@code DyeColor color} 参数后，
 * mixin 必须同为 static 才能注入。
 */
@Mixin(ColorSprayBehaviour.class)
public class ColorSprayBehaviourMixin {

    @Shadow(remap = false)
    private static boolean recolorBlockNoState(Map<DyeColor, Block> map, DyeColor color, Level level, BlockPos pos,
                                               Block defaultBlock) {
        return false;
    }

    @Inject(method = "tryPaintSpecialBlock", at = @At("HEAD"), remap = false, cancellable = true)
    private static void gto$tryPaintSpecialBlock(Level world, BlockPos pos, Block block, @Nullable DyeColor color,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (color == null) {
            return;
        }
        if (ColorBlockMap.ABS_MAP.containsValue(block)) {
            if (recolorBlockNoState(ColorBlockMap.ABS_MAP, color, world, pos, GTOBlocks.ABS_WHITE_CASING.get())) {
                cir.setReturnValue(true);
            }
        }
    }

    @ModifyArg(
               method = "handleSpecialBlockEntities",
               at = @At(
                        value = "INVOKE",
                        target = "Lcom/gregtechceu/gtceu/utils/BreadthFirstBlockSearch;conditionalSearch(Ljava/lang/Class;Ljava/lang/Object;Lnet/minecraft/world/level/Level;Ljava/util/function/Function;Lnet/minecraftforge/common/util/TriPredicate;II)Ljava/util/Set;",
                        ordinal = 1),
               index = 4,
               remap = false)
    private static TriPredicate<IPaintable, IPaintable, Direction> gto$isolateMetaMachineSpray(TriPredicate<IPaintable, IPaintable, Direction> predicate) {
        return (parent, child, dir) -> {
            if (!predicate.test(parent, child, dir)) {
                return false;
            }
            if (parent instanceof MetaMachineBlockEntity p && child instanceof MetaMachineBlockEntity c) {
                return p.definition != null && p.definition == c.definition;
            }
            return true;
        };
    }
}

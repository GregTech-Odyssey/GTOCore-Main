package com.gtocore.mixin.ae2.eae;

import com.gtocore.integration.ae.hooks.IExtendedPatternContainer;

import com.gtolib.api.ae2.BlockingType;
import com.gtolib.api.ae2.IPatternProviderLogic;
import com.gtolib.api.ae2.PushBatch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;

import com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixFunction;
import com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixPattern;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(TileAssemblerMatrixPattern.class)
public abstract class TileAssemblerMatrixPatternMixin extends TileAssemblerMatrixFunction implements IExtendedPatternContainer, IPatternProviderLogic {

    @Shadow(remap = false)
    @Final
    private List<IPatternDetails> patterns;

    protected TileAssemblerMatrixPatternMixin(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    @Override
    public boolean gto$isCraftingContainer() {
        return true;
    }

    @Override
    public BlockingType gtolib$getBlocking() {
        return BlockingType.NONE;
    }

    @Override
    public GlobalPos gto$getPos() {
        return GlobalPos.of(level != null ? level.dimension() : Level.OVERWORLD, worldPosition);
    }

    @Override
    public PushResult gtolib$pushPattern(PushBatch batch) {
        if (!isFormed() || !getMainNode().isActive() || cluster == null) return PushResult.GRID_NODE_MISSING;
        var details = batch.details();
        if (!this.patterns.contains(details)) return PushResult.PATTERN_DOES_NOT_EXIST;
        boolean pushed = false;
        KeyCounter[] inputs;
        while ((inputs = batch.inputs()) != null && !cluster.isBusy() && cluster.pushCraftingJob(details, inputs)) {
            pushed = true;
            if (!batch.next()) break;
        }
        return pushed ? PushResult.SUCCESS : PushResult.NOWHERE_TO_PUSH;
    }
}

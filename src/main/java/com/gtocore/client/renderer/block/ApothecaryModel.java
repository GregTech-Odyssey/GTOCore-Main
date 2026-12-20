package com.gtocore.client.renderer.block;

import com.gtocore.common.data.machines.ManaMachine;

import com.gtolib.utils.RLUtils;

import com.gregtechceu.gtceu.api.machine.MachineDefinition;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/// GT 机器会合并内胆和外壳的面。只在区块烘焙时将无剔除面的水面分到半透明层。
public final class ApothecaryModel extends BakedModelWrapper<BakedModel> {

    private static final ResourceLocation WATER = RLUtils.bot("block/mana_water");
    private static final ChunkRenderTypeSet LAYERS = ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent());

    private ApothecaryModel(BakedModel model) {
        super(model);
    }

    public static void onBake(ModelEvent.ModifyBakingResult event) {
        wrap(event, ManaMachine.BOTANIA_PETAL_APOTHECARY);
        wrap(event, ManaMachine.PETAL_APOTHECARY_STATION);
    }

    private static void wrap(ModelEvent.ModifyBakingResult event, MachineDefinition machine) {
        for (var state : machine.get().getStateDefinition().getPossibleStates()) {
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (id, model) -> new ApothecaryModel(model));
        }
    }

    @Override
    public @NotNull ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource random, @NotNull ModelData data) {
        return LAYERS;
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource random,
                                             @NotNull ModelData data, @Nullable RenderType layer) {
        boolean water = layer == RenderType.translucent();
        if (water && side != null) return List.of();
        var quads = originalModel.getQuads(state, side, random, data, layer);
        if (layer == null || side != null || quads.isEmpty()) return quads;
        var result = new ObjectArrayList<BakedQuad>(water ? 1 : quads.size());
        for (var quad : quads) {
            if (water == WATER.equals(quad.getSprite().contents().name())) result.add(quad);
        }
        return result;
    }
}

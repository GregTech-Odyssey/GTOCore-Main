package com.gtocore.api.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;

import com.gto.fastcollection.fastutil.OpenCacheHashSet;

import com.google.common.collect.Multimap;

import java.util.Set;

public interface IMultiFluidRendererMachine {

    Multimap<Fluid, BlockPos> getFluidBlockOffsets();

    /// origin 为本机控制器的固定位置。返回的分组和相对坐标供渲染器只读，可跨帧复用。
    default FluidGroup[] getFluidRenderGroups(BlockPos origin) {
        var entries = getFluidBlockOffsets().asMap().entrySet();
        var groups = new FluidGroup[entries.size()];
        int i = 0;
        for (var entry : entries) {
            var positions = entry.getValue();
            var offsets = new OpenCacheHashSet<BlockPos>(positions.size());
            for (var pos : positions) {
                if (pos != null) offsets.add(pos.subtract(origin));
            }
            groups[i++] = new FluidGroup(entry.getKey(), offsets);
        }
        return groups;
    }

    record FluidGroup(Fluid fluid, Set<BlockPos> offsets) {}
}

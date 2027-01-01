package com.gtocore.api.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;

import com.google.common.collect.Multimap;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public interface IMultiFluidRendererMachine {

    Multimap<Fluid, BlockPos> getFluidBlockOffsets();

    /// origin 为本机控制器的固定位置。返回的分组和相对坐标供渲染器只读，可跨帧复用。
    default FluidGroup[] getFluidRenderGroups(BlockPos origin) {
        var entries = getFluidBlockOffsets().asMap().entrySet();
        var groups = new FluidGroup[entries.size()];
        int i = 0;
        for (var entry : entries) {
            // 构建快照时沿用原收集方式，保持透明流体的绘制顺序。
            var offsets = entry.getValue().stream().filter(Objects::nonNull).map(pos -> pos.subtract(origin)).collect(Collectors.toSet());
            groups[i++] = new FluidGroup(entry.getKey(), offsets);
        }
        return groups;
    }

    record FluidGroup(Fluid fluid, Set<BlockPos> offsets) {}
}

package com.gtocore.common.data.machines;

import com.gregtechceu.gtceu.api.machine.multiblockpro.composition.StructureParameterKey;
import com.gregtechceu.gtceu.api.machine.multiblockpro.composition.StructureSlot;
import com.gregtechceu.gtceu.api.machine.multiblockpro.shape.StructurePortKey;
import com.gregtechceu.gtceu.api.machine.multiblockpro.shape.StructureShape;

final class Towers {

    private Towers() {}

    static StructureSlot.PieceSlot layers(StructureShape layer, StructureShape top, StructureParameterKey count, int min, int max) {
        return StructureSlot.chain(layer, StructurePortKey.IN, StructurePortKey.OUT, StructurePortKey.IN).count(count, min, max)
                .atPort(StructurePortKey.OUT, StructureSlot.one(top, StructurePortKey.IN));
    }
}

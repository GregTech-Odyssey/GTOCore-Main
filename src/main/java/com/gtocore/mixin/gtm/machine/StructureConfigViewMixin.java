package com.gtocore.mixin.gtm.machine;

import com.gtocore.common.data.machines.MultiBlockD;

import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.uiwidgets.structure.StructureConfigView;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = StructureConfigView.class, remap = false)
public abstract class StructureConfigViewMixin {

    // GTM 默认只为多节点结构绘制配置图。三种堆的单个主体也需要原生的清单和拆除开关。
    @ModifyConstant(method = "<init>(Lcom/gregtechceu/gtceu/api/machine/MultiblockMachineDefinition;Lcom/gregtechceu/gtceu/api/machine/multiblockpro/StructureDefinition;[I[ZLjava/lang/Runnable;Ljava/util/function/Consumer;IIILcom/gregtechceu/gtceu/uiwidgets/structure/TerminalModes;)V",
                    constant = @Constant(intValue = 1),
                    require = 1,
                    allow = 1,
                    slice = @Slice(from = @At(value = "INVOKE", target = "Lcom/gregtechceu/gtceu/api/machine/multiblockpro/composition/StructureComposition;nodes()[Lcom/gregtechceu/gtceu/api/machine/multiblockpro/composition/StructureComposition$Node;"),
                                   to = @At(value = "INVOKE", target = "Lcom/gregtechceu/gtceu/api/machine/multiblockpro/composition/StructureComposition;sizes()[I")))
    private int gto$showReactorRoot(int threshold, MultiblockMachineDefinition definition) {
        if (definition == MultiBlockD.AQUEOUS_CONTROLLER || definition == MultiBlockD.PRESSURE_CONTROLLER || definition == MultiBlockD.LIGHT_WATER_CONTROLLER) return 0;
        return threshold;
    }
}

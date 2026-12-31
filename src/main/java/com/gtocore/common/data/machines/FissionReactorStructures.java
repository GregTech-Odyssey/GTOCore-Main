package com.gtocore.common.data.machines;

import com.gtocore.api.pattern.GTOPredicates;
import com.gtocore.common.block.BlockMap;
import com.gtocore.common.data.GTOBlocks;
import com.gtocore.common.data.GTOMachines;
import com.gtocore.common.data.GTORecipeDataKeys;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.PartAbility;
import com.gregtechceu.gtceu.api.machine.multiblockpro.StructureDefinition;
import com.gregtechceu.gtceu.api.machine.multiblockpro.constraint.StructureCellPredicate;
import com.gregtechceu.gtceu.api.machine.multiblockpro.constraint.StructureConstraints;
import com.gregtechceu.gtceu.api.machine.multiblockpro.shape.StructureShape;
import com.gregtechceu.gtceu.api.pattern.util.RelativeDirection;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTMachines;

import net.minecraft.world.level.block.Block;

import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;

import java.util.function.Supplier;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.pattern.Predicates.*;
import static com.gregtechceu.gtceu.api.pattern.util.RelativeDirection.*;

final class FissionReactorStructures {

    private FissionReactorStructures() {}

    static StructureDefinition aqueous(MultiblockMachineDefinition definition) {
        var casing = GTOBlocks.LEAD_LINED_PANEL.get();
        var inputs = hatch(FRONT, MV, GTMachines.FLUID_IMPORT_HATCH).setMinGlobalLimited(2);
        // 乏液仓必需，预览另带一个蒸汽仓。无蒸汽去处时只禁用水冷。
        var outputs = hatch(BACK, HV, GTMachines.FLUID_EXPORT_HATCH).setMinGlobalLimited(1, 2);
        var cells = common(definition, casing, MV)
                .where('R', blocks(GTOBlocks.SOLUTION_CHAMBER.get()))
                .where('T', blocks(GTBlocks.CASING_STEEL_PIPE.get()))
                .where('F', port(FRONT, inputs))
                .where('H', port(BACK, outputs).or(inputs).or(blocks(casing)))
                .where('D', roof(casing, HV, 9, 6));
        var body = StructureShape.start(LEFT, BACK, UP)
                .aisle(".K.K.", "KKKKK", ".KKK.", "KKKKK", ".HHH.")
                .aisle(".MCF.", "KKTKK", "GTRTG", "KKTKK", ".HHH.")
                .aisle(".GKG.", "K___K", "G_R_G", "KKKKK", ".HHH.")
                .aisle(".KKK.", "KDDDK", "KDDDK", "KDDDK", "..K..")
                .build();
        return StructureDefinition.root(body).constraints(cells).build();
    }

    static StructureDefinition sodiumFast(MultiblockMachineDefinition definition) {
        var casing = GTOBlocks.PRESSURE_PANEL.get();
        var inputs = hatch(BACK, HV, GTMachines.FLUID_IMPORT_HATCH).setMinGlobalLimited(2);
        var outputs = hatch(BACK, HV, GTMachines.FLUID_EXPORT_HATCH).setMinGlobalLimited(2);
        var cells = common(definition, casing, HV);
        var itemInput = hatch(FRONT, MV, GTMachines.ITEM_IMPORT_BUS).setMinGlobalLimited(1);
        var itemOutput = hatch(FRONT, MV, GTMachines.ITEM_EXPORT_BUS).setMinGlobalLimited(1);
        // 背面三层共用 15 个仓位。每层 5 格均可放动力仓，预览每层放 1 个。
        var rear = port(BACK, inputs).or(outputs).or(cells.get('M').setExactLimit(1))
                .or(itemInput).or(itemOutput)
                .or(dynamos(EV).setMaxGlobalLimited(9).setMaxLayerLimited(5, 1))
                .or(blocks(casing));
        cells.where('R', blocks(GTOBlocks.ROD_SEAT.get()))
                .where('B', blocks(GTOBlocks.BREEDING_ASSEMBLY.get()))
                .where('X', blocks(GTOBlocks.SODIUM_HEAT_EXCHANGER.get()))
                .where('T', blocks(GTBlocks.CASING_TITANIUM_PIPE.get()))
                .where('P', blocks(GTOBlocks.LOOP_PUMP.get()))
                .where('I', port(FRONT, itemInput))
                .where('O', port(FRONT, itemOutput))
                .where('H', rear);
        var body = StructureShape.start(LEFT, BACK, UP)
                .aisle(".KKKKK.", "KKKKKKK", "KKKKKKK", "KKKKKKK", ".HHHHH.")
                .aisle(".KICOK.", "KKBBBKK", "KKBRBKK", "KKBBBKK", ".HHHHH.")
                .aisle(".KGGGK.", ".GBBBG.", "TKBRBKT", ".GBBBG.", ".HHHHH.")
                .aisle("..KKK..", ".KKTKK.", "PTTTTTP", ".KKTKK.", "..KKK..")
                .aisle("...K...", "..KXK..", ".KXKXK.", "..KXK..", "...K...")
                .build();
        return StructureDefinition.root(body).constraints(cells).build();
    }

    static StructureDefinition lightWater(MultiblockMachineDefinition definition) {
        var casing = GTOBlocks.TUNGSTENSTEEL_PRESSURE_CASING.get();
        var cells = common(definition, casing);
        // 两塔各保留一进一出，第三个流体输入仓可放在正面或背面。
        var inputs = hatch(BACK, EV, GTMachines.FLUID_IMPORT_HATCH).setMinGlobalLimited(3);
        var outputs = fluidOutputHatches().setMinGlobalLimited(2);
        var ports = blocks(casing).or(outputs).or(cells.get('M').setExactLimit(1))
                .or(hatch(FRONT, MV, GTMachines.ITEM_IMPORT_BUS).setMinGlobalLimited(1))
                .or(hatch(FRONT, MV, GTMachines.ITEM_EXPORT_BUS).setMinGlobalLimited(1))
                .or(dynamos(IV).setMaxGlobalLimited(9));
        cells.where('G', blocks(GTBlocks.CASING_LAMINATED_GLASS.get()))
                .where('W', blocks(GTBlocks.CASING_TUNGSTENSTEEL_ROBUST.get()).or(outputs))
                .where('B', blocks(GTOBlocks.BUNDLE_SEAT.get()))
                .where('T', blocks(GTOBlocks.HIGH_PRESSURE_PIPE_CASING.get()))
                .where('U', blocks(GTBlocks.CASING_TUNGSTENSTEEL_PIPE.get()))
                .where('P', blocks(GTOBlocks.IV_LOOP_PUMP.get()))
                .where('R', blocks(GTOBlocks.LOOP_REGULATOR.get()))
                .where('F', port(FRONT, inputs).or(ports))
                .where('H', port(BACK, inputs).or(ports))
                // 每行沿控制器的 LEFT 方向展开，行首塔朝 RIGHT，行尾塔朝 LEFT。
                .where('A', port(RIGHT, inputs))
                .where('a', port(LEFT, inputs))
                .where('S', port(RIGHT, outputs))
                .where('s', port(LEFT, outputs));
        var body = StructureShape.start(LEFT, BACK, UP)
                .aisle(".....FFF.....", "KKK.KKKKK.KKK", "KKK.KKKKK.KKK", "KKK.KKKKK.KKK", ".....HHH.....")
                .aisle(".....FCF.....", ".K..KKKKK..K.", "KKK.KKKKK.KKK", ".K..KKKKK..K.", ".....HHH.....")
                .aisle(".....KKK.....", ".G..KBBBK..G.", "AUTPTBBBTPTUa", ".K..KBBBK..K.", ".....HHH.....")
                .aisle(".....KKK.....", ".G..KBBBK..G.", "KUK.KBBBK.KUK", ".K..KBBBK..K.", ".....KKK.....")
                .aisle(".....KKK.....", ".G..KBBBK..G.", "KUTTTBBBTTTUK", ".K..KBBBK..K.", ".....KKK.....")
                .aisle("......K......", "WWW..KKK..WWW", "SWWRKKKKK.WWs", "WWW..KKK..WWW", "......K......")
                .aisle(".............", ".K.........K.", "KKK.......KKK", ".K.........K.", ".............")
                .build();
        return StructureDefinition.root(body).constraints(cells).build();
    }

    private static StructureConstraints common(MultiblockMachineDefinition definition, Block casing, int minGlassTier) {
        var glass = new Int2ObjectOpenHashMap<Supplier<?>>(BlockMap.GLASSMAP.size());
        for (var it = Int2ObjectMaps.fastIterator(BlockMap.GLASSMAP); it.hasNext();) {
            var entry = it.next();
            if (entry.getIntKey() >= minGlassTier) glass.put(entry.getIntKey(), entry.getValue());
        }
        return common(definition, casing)
                .where('G', GTOPredicates.tierBlock(glass, GTORecipeDataKeys.GLASS_TIER));
    }

    private static StructureConstraints common(MultiblockMachineDefinition definition, Block casing) {
        return StructureConstraints.create()
                .where('C', controller(definition))
                .where('.', any())
                .where('_', air())
                .where('K', blocks(casing))
                .where('M', hatch(FRONT, 0, new MachineDefinition[] {
                        GTMachines.MAINTENANCE_HATCH, GTMachines.CONFIGURABLE_MAINTENANCE_HATCH, GTMachines.AUTO_MAINTENANCE_HATCH
                }));
    }

    private static StructureCellPredicate hatch(RelativeDirection face, int previewTier, MachineDefinition[]... families) {
        int size = 0;
        for (var family : families) size += family.length;
        var allowed = new ReferenceLinkedOpenHashSet<Block>(size);
        var preview = families[0][previewTier].get();
        allowed.add(preview);
        for (var family : families) {
            for (var machine : family) {
                if (machine != null) allowed.add(machine.get());
            }
        }
        return hatch(face, preview, allowed);
    }

    private static StructureCellPredicate fluidOutputHatches() {
        var blocks = PartAbility.EXPORT_FLUIDS.getAllBlocks();
        var allowed = new ReferenceLinkedOpenHashSet<Block>(blocks.size());
        var preview = GTMachines.FLUID_EXPORT_HATCH[EV].get();
        allowed.add(preview);
        allowed.addAll(blocks);
        return hatch(RIGHT, preview, allowed);
    }

    private static StructureCellPredicate hatch(RelativeDirection face, Block preview, ReferenceLinkedOpenHashSet<Block> allowed) {
        var candidates = allowed.toArray(Block[]::new);
        // 保留 GTM 的方向谓词，供预览和自动建造识别。各级同类仓共用一个计数条件。
        var hatch = blockDirection(preview, face);
        var part = hatch.common.getFirst();
        part.candidates = () -> candidates;
        part.predicate = state -> {
            var block = state.getBlockState();
            if (!(block.getBlock() instanceof MetaMachineBlock machine) || !allowed.contains(machine)) return false;
            if (state.controller == null) return true;
            // 钨钢环含完全被包围的格子，只有标明朝向的仓位才限制仓口方向。
            var direction = state.predicate.direction.apply(state);
            return direction == null || machine.getFrontFacing(block) == direction;
        };
        return hatch;
    }

    // 建造器按计数谓词的实例合并需求。各仓位只提供朝向，不能在超出数量限制时单独匹配。
    private static StructureCellPredicate port(RelativeDirection face, StructureCellPredicate hatches) {
        var hint = blockDirection(hatches.limited.getFirst().candidates.get()[0], face);
        var direction = hint.common.getFirst();
        direction.candidates = null;
        direction.predicate = state -> false;
        return hint.or(hatches);
    }

    private static StructureCellPredicate dynamos(int tier) {
        var first = tier == HV ? GTOMachines.ENERGY_OUTPUT_HATCH_4A : GTMachines.ENERGY_OUTPUT_HATCH_4A;
        var other = tier == HV ? GTMachines.ENERGY_OUTPUT_HATCH_4A : GTOMachines.ENERGY_OUTPUT_HATCH_4A;
        return hatch(UP, tier, first, other, GTMachines.ENERGY_OUTPUT_HATCH, GTMachines.ENERGY_OUTPUT_HATCH_16A, GTOMachines.ENERGY_OUTPUT_HATCH_16A);
    }

    private static StructureCellPredicate roof(Block casing, int tier, int maxDynamos, int previewCount) {
        return port(UP, dynamos(tier).setMaxLayerLimited(maxDynamos, previewCount)).or(blocks(casing));
    }
}

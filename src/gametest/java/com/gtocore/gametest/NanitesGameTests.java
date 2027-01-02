package com.gtocore.gametest;

import com.gtocore.api.data.tag.GTOTagPrefix;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.common.data.GTORecipeDataKeys;
import com.gtocore.common.data.machines.MultiBlockC;
import com.gtocore.common.machine.multiblock.electric.nano.NanitesIntegratedMachine;
import com.gtocore.common.machine.multiblock.electric.nano.NanitesModuleMachine;

import com.gtolib.api.machine.feature.multiblock.ICrossRecipeMachine;
import com.gtolib.api.machine.multiblock.ElectricMultiblockMachine;
import com.gtolib.api.machine.trait.CrossRecipeTrait;
import com.gtolib.api.machine.trait.MultiblockTrait;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.IParallelHatch;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.misc.EnergyContainerList;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.content.ContentList;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.recipe.handler.IRecipeHandler;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.api.transfer.key.KeyInventory;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyType;

import java.util.List;

import static com.gtocore.common.data.GTORecipeTypes.NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES;

@GameTestHolder("gtocore")
@PrefixGameTestTemplate(false)
public final class NanitesGameTests {

    @GameTest(template = "empty")
    public static void nanitesRecipeSlots(GameTestHelper helper) throws ReflectiveOperationException {
        var catalyst = NanitesIntegratedMachine.class.getDeclaredMethod("useNanitesCatalyst", GTRecipe.class);
        catalyst.setAccessible(true);
        int checked = 0;
        for (var definition : GTRecipeDefinition.RECIPES.values()) {
            if (definition.recipeType != NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES) continue;
            var inputs = definition.itemInputs;
            var outputs = definition.itemOutputs;
            var clean = ChemicalHelper.getMaterialEntry(((AEItemKey) inputs.ingredient(0).key()).getItem());
            var dirty = ChemicalHelper.getMaterialEntry(((AEItemKey) outputs.outputKey(0)).getItem());
            helper.assertTrue(clean.tagPrefix() == GTOTagPrefix.NANITES && dirty.tagPrefix() == GTOTagPrefix.CONTAMINABLE_NANITES &&
                    clean.material() == dirty.material() && inputs.amount(0) == 1 && outputs.amount(0) == 1, definition.id.toString());
            var runtime = definition.toRuntime();
            catalyst.invoke(null, runtime);
            helper.assertTrue(runtime.itemOutputs.size() == outputs.size() - 1 && runtime.itemInputs.effective(0, 64) == 1, definition.id.toString());
            for (int i = 1; i < outputs.size(); i++) {
                var remaining = runtime.itemOutputs;
                helper.assertTrue(remaining.outputKey(i - 1).equals(outputs.outputKey(i)) && remaining.amount(i - 1) == outputs.amount(i) &&
                        remaining.chance(i - 1) == outputs.chance(i) && remaining.boost(i - 1) == outputs.boost(i), definition.id.toString());
            }
            checked++;
        }
        LogUtils.getLogger().info("Checked {} nanites recipes", checked);
        helper.assertTrue(checked > 0, "Missing nanites recipes");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nanitesRounding(GameTestHelper helper) throws ReflectiveOperationException {
        var amount = NanitesIntegratedMachine.class.getDeclaredMethod("pollutedAmount", long.class, int.class, int.class);
        amount.setAccessible(true);
        int roundedUp = 0;
        for (int roll = 0; roll < 100; roll++) {
            long polluted = (long) amount.invoke(null, 64L, 96, roll);
            helper.assertTrue(polluted == 2 || polluted == 3, "Unexpected pollution " + polluted);
            if (polluted == 3) roundedUp++;
        }
        helper.assertTrue(roundedUp == 56, "Expected 56% of batches to produce 3 dirty nanites");
        helper.assertTrue((long) amount.invoke(null, Long.MAX_VALUE, 50, 0) == Long.MAX_VALUE / 2 + 1, "Overflow rounding up");
        helper.assertTrue((long) amount.invoke(null, Long.MAX_VALUE, 50, 99) == Long.MAX_VALUE / 2, "Overflow rounding down");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nanitesParallelAndPollution(GameTestHelper helper) throws ReflectiveOperationException {
        var controller = (NanitesIntegratedMachine) machine(helper, MultiBlockC.NANITES_INTEGRATED_PROCESSING_CENTER);
        var module = (NanitesModuleMachine) machine(helper, MultiBlockC.POLYMER_TWISTING_MODULE);
        set(WorkableElectricMultiblockMachine.class, controller, "tier", GTValues.OpV);
        module.setController(controller);
        var definition = NANITES_INTEGRATED_PROCESSING_CENTER_RECIPES.recipeBuilder("nanites_test")
                .inputItems(GTOTagPrefix.NANITES, GTMaterials.Carbon)
                .inputItems(Items.COAL, 2)
                .inputFluids(Fluids.WATER, 3)
                .outputItems(GTOTagPrefix.CONTAMINABLE_NANITES, GTMaterials.Carbon)
                .outputItems(Items.DIAMOND)
                .outputFluids(Fluids.LAVA, 4)
                .addData(GTORecipeDataKeys.MODULE, 3)
                .duration(1).EUt(1).build();
        for (var machine : List.of(controller, module)) {
            check(helper, controller, machine, definition, 100, 0, 64, 0);
            check(helper, controller, machine, definition, 100, 1, 0, 64);
            check(helper, controller, machine, definition, 100, 64, 1, 64);
            check(helper, controller, machine, definition, 96, 64, 64, 64);
            check(helper, controller, machine, definition, 50, 8, 64, 8);
            check(helper, controller, machine, definition, 0, 64, 7, 7);
            check(helper, controller, machine, definition, 0, 64, 64, 64);
        }
        set(WorkableMultiblockMachine.class, module, "parallelHatch", (IParallelHatch) () -> 1);
        check(helper, controller, module, definition, 96, 0, 64, 0);
        check(helper, controller, module, definition, 96, 1, 0, 0);
        check(helper, controller, module, definition, 96, 1, 64, 1);
        check(helper, controller, module, definition, 100, 0, 64, 0);

        var trait = controller.getCrossRecipeTrait();
        trait.isSingleThread = false;
        trait.maxParallel = 32;
        trait.availableParallel = 64;
        trait.availableThread = 2;
        for (boolean separate : new boolean[] { false, true }) {
            trait.isSeparateThread = separate;
            check(helper, controller, controller, definition, 96, 64, 64, 64);
            check(helper, controller, controller, definition, 100, 1, 0, 64);
            checkQueuedOutput(helper, controller, definition);
        }
        trait.isSingleThread = true;
        controller.setBatchEnabled(true);
        set(WorkableMultiblockMachine.class, controller, "parallelHatch", (IParallelHatch) () -> 16);
        check(helper, controller, controller, definition, 96, 64, 64, 64);
        helper.succeed();
    }

    private static void checkQueuedOutput(GameTestHelper helper, NanitesIntegratedMachine controller,
                                          GTRecipeDefinition definition) throws ReflectiveOperationException {
        controller.getMachineStorage().storage.setStackInSlot(0, ChemicalHelper.get(GTOTagPrefix.NANITES, GTMaterials.Iron, 50));
        controller.onMachineChanged();
        var in = new Storage();
        var out = new Storage();
        var clean = (AEItemKey) definition.itemInputs.ingredient(0).key();
        var dirty = (AEItemKey) definition.itemOutputs.outputKey(0);
        in.items.set(0, clean, 3);
        in.items.set(1, AEItemKey.of(Items.COAL), 6);
        in.fluids.set(0, AEFluidKey.of(Fluids.WATER), 9);
        out.items.set(0, dirty, 125);
        out.items.setLocked(1, AEItemKey.of(Items.DIAMOND));
        var unit = RecipeHandlerUnit.of(IO.IN, in);
        controller.setOutputUnits(List.of(RecipeHandlerUnit.of(IO.OUT, out)));
        var trait = controller.getCrossRecipeTrait();
        var match = CrossRecipeTrait.class.getDeclaredMethod("matchCombinedOutput", GTRecipe.class);
        match.setAccessible(true);
        // 输出仓剩 3 个位置，3 并行的 50% 污染需要保证能放下 2 个，不能只让向下取整的批次开工。
        var field = CrossRecipeTrait.class.getDeclaredField("items");
        field.setAccessible(true);
        var items = (ContentList.Builder) field.get(trait);
        for (int queued : new int[] { 2, 1 }) {
            var pending = definition.toRuntime();
            pending.itemOutputs = pending.itemOutputs.withAmount(0, queued);
            var recipe = controller.fullModifyRecipe(unit, definition);
            helper.assertTrue(recipe != null && recipe.parallels == 3, "Expected 3 parallels");
            if (trait.isSeparateThread) {
                var constructor = ICrossRecipeMachine.Thread.class.getDeclaredConstructor(GTRecipe.class, int.class);
                constructor.setAccessible(true);
                controller.getThreads().add(constructor.newInstance(pending, 1));
            } else {
                items.addAll(pending.itemOutputs);
            }
            helper.assertTrue((boolean) match.invoke(trait, recipe) == (queued == 1), "Queued=" + queued + " separate=" + trait.isSeparateThread);
            controller.getThreads().clear();
            items.clear();
        }
    }

    private static void check(GameTestHelper helper, NanitesIntegratedMachine controller, ElectricMultiblockMachine machine,
                              GTRecipeDefinition definition, int immunity, int stock, int space, int expected) {
        controller.getMachineStorage().storage.setStackInSlot(0, switch (immunity) {
            case 100 -> ChemicalHelper.get(GTOTagPrefix.NANITES, GTOMaterials.Eternity, 63);
            case 96 -> ChemicalHelper.get(GTOTagPrefix.NANITES, GTOMaterials.CosmicNeutronium, 64);
            case 50 -> ChemicalHelper.get(GTOTagPrefix.NANITES, GTMaterials.Iron, 50);
            default -> ItemStack.EMPTY;
        });
        controller.onMachineChanged();
        var in = new Storage();
        var out = new Storage();
        var clean = (AEItemKey) definition.itemInputs.ingredient(0).key();
        var dirty = (AEItemKey) definition.itemOutputs.outputKey(0);
        in.items.set(0, clean, stock);
        in.items.set(1, AEItemKey.of(Items.COAL), 128);
        in.fluids.set(0, AEFluidKey.of(Fluids.WATER), 192);
        out.items.set(0, dirty, 128 - space);
        out.items.setLocked(0, dirty);
        out.items.setLocked(1, AEItemKey.of(Items.DIAMOND));
        var unit = RecipeHandlerUnit.of(IO.IN, in);
        machine.setOutputUnits(List.of(RecipeHandlerUnit.of(IO.OUT, out)));
        var recipe = machine.fullModifyRecipe(unit, definition);
        String scenario = machine.getClass().getSimpleName() + " immunity=" + immunity + " stock=" + stock + " space=" + space;
        if (expected == 0) {
            helper.assertTrue(recipe == null || !machine.matchRecipe(unit, recipe), scenario);
            return;
        }
        helper.assertTrue(recipe != null && recipe.parallels == expected, scenario);
        if (immunity == 100) {
            helper.assertTrue(!recipe.itemInputs.isConsumable(0) && recipe.itemInputs.effective(0, recipe.scale) == 1, scenario);
            helper.assertTrue(recipe.itemOutputs.size() == 1, scenario);
        } else {
            helper.assertTrue(recipe.itemInputs.effective(0, recipe.scale) == expected, scenario + " incomplete stock check");
            helper.assertTrue(recipe.itemOutputs.effective(0, recipe.scale) == Math.ceilDiv(expected * (100 - immunity), 100), scenario + " output reservation");
        }
        helper.assertTrue(machine.matchRecipe(unit, recipe), scenario);
        helper.assertTrue(machine.handleRecipeInput(unit, recipe) && machine.handleRecipeOutput(recipe), scenario);
        long consumed = stock - in.items.count(clean);
        int numerator = expected * (100 - immunity);
        helper.assertTrue(consumed >= numerator / 100 && consumed <= Math.ceilDiv(numerator, 100), scenario);
        helper.assertTrue(out.items.count(dirty) - (128 - space) == consumed, scenario);
        helper.assertTrue(in.items.amountAt(1) == 128 - expected * 2 && out.items.amountAt(1) == expected, scenario);
        helper.assertTrue(in.fluids.amountAt(0) == 192 - expected * 3 && out.fluids.amountAt(0) == expected * 4, scenario);
        helper.assertTrue(definition.itemInputs.isConsumable(0) && definition.itemOutputs.amount(0) == 1, scenario);
    }

    private static final class Storage implements IRecipeHandler {

        final KeyInventory<AEItemKey> items = KeyInventory.items(2, 128, false);
        final KeyInventory<AEFluidKey> fluids = KeyInventory.fluids(1, 256);

        @Override
        public KeyInventory<?> storage(AEKeyType type) {
            return type == items.keyType() ? items : type == fluids.keyType() ? fluids : null;
        }
    }

    // 只替代结构成型时接入的仓和供电，保留两种机器各自的配方修改及实际扣料、产出路径。
    private static ElectricMultiblockMachine machine(GameTestHelper helper, MachineDefinition definition) throws ReflectiveOperationException {
        var holder = MetaMachineBlockEntity.createBlockEntity(definition.getBlockEntityType(), BlockPos.ZERO, definition.defaultBlockState());
        holder.setLevel(helper.getLevel());
        var machine = (ElectricMultiblockMachine) holder.getMetaMachine();
        set(MultiblockControllerMachine.class, machine, "isFormed", true);
        set(ElectricMultiblockMachine.class, machine, "mtraits", machine.getMultiblockTraits().toArray(MultiblockTrait[]::new));
        set(WorkableMultiblockMachine.class, machine, "parallelHatch", (IParallelHatch) () -> 64);
        set(WorkableElectricMultiblockMachine.class, machine, "energyContainer", new EnergyContainerList() {

            @Override
            public long getOverclockVoltage() {
                return 64;
            }
        });
        machine.setOverclockCountLimit(0);
        return machine;
    }

    private static void set(Class<?> owner, Object target, String name, Object value) throws ReflectiveOperationException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}

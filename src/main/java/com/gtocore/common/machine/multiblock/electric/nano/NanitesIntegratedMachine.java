package com.gtocore.common.machine.multiblock.electric.nano;

import com.gtocore.api.data.tag.GTOTagPrefix;
import com.gtocore.common.data.GTOMaterials;
import com.gtocore.common.data.GTORecipeDataKeys;
import com.gtocore.common.data.machines.MultiBlockC;
import com.gtocore.data.IdleReason;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.feature.multiblock.IStorageMultiblock;
import com.gtolib.api.machine.multiblock.CoilCrossRecipeMultiblockMachine;
import com.gtolib.utils.MachineUtils;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.api.machine.MachineDefinition;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableStackInventory;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.uiwidgets.multiblock.ControlPanel;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;

import net.minecraft.network.chat.Component;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

@DataGeneratorScanned
public final class NanitesIntegratedMachine extends CoilCrossRecipeMultiblockMachine implements IStorageMultiblock {

    @RegisterLanguage(cn = "损失概率", en = "Consumption Chance")
    static final Component CONSUME_CHANCE = Component.translatable("gtocore.machine.nanites_integrated_processing_center.consume_chance");

    private static final Int2ObjectOpenHashMap<MachineDefinition> MODULE_MAP = new Int2ObjectOpenHashMap<>();

    static {
        MODULE_MAP.put(1, MultiBlockC.ORE_EXTRACTION_MODULE);
        MODULE_MAP.put(2, MultiBlockC.BIOENGINEERING_MODULE);
        MODULE_MAP.put(3, MultiBlockC.POLYMER_TWISTING_MODULE);
        MODULE_MAP.put(4, MultiBlockC.MAGICA_MODULE);
    }

    private static final Map<Material, Float> MATERIAL_MAP = Map.of(
            GTMaterials.Iron, 1.0F,
            GTMaterials.Iridium, 1.1F,
            GTOMaterials.Orichalcum, 1.2F,
            GTOMaterials.Infuscolium, 1.3F,
            GTOMaterials.Draconium, 1.4F,
            GTOMaterials.CosmicNeutronium, 1.5F,
            GTOMaterials.Eternity, 1.6F);

    private static final Map<Material, Integer> MATERIAL_TIER_MAP = Map.of(
            GTMaterials.Iron, GTValues.ZPM,
            GTMaterials.Iridium, GTValues.UV,
            GTOMaterials.Orichalcum, GTValues.UHV,
            GTOMaterials.Infuscolium, GTValues.UEV,
            GTOMaterials.Draconium, GTValues.UIV,
            GTOMaterials.CosmicNeutronium, GTValues.UXV,
            GTOMaterials.Eternity, GTValues.OpV);

    int chance;

    final IntOpenHashSet module = new IntOpenHashSet();

    @SyncToClient
    @SaveToDisk
    private final NotifiableStackInventory machineStorage;

    public NanitesIntegratedMachine(MetaMachineBlockEntity holder) {
        super(holder, false, true, false, true, MachineUtils::getHatchParallel);
        machineStorage = createMachineStorage(i -> {
            MaterialEntry entry = ChemicalHelper.getMaterialEntry(i.getItem());
            return entry != null && entry.tagPrefix() == GTOTagPrefix.NANITES && MATERIAL_MAP.containsKey(entry.material());
        });
    }

    @Override
    public void onMachineChanged() {
        chance = 0;
        if (isEmpty()) {
            return;
        }
        var entry = ChemicalHelper.getMaterialEntry(getStorageStack().getItem());
        if (entry == null) return;
        Material material = entry.material();
        if (!MATERIAL_TIER_MAP.containsKey(material) || MATERIAL_TIER_MAP.get(material) > getTier()) return;
        chance = Math.min(100, (int) (getStorageStack().getCount() * MATERIAL_MAP.get(material)));
    }

    // 纳米配方的首个物品输入、输出分别是同材质的干净蜂群和污染蜂群。
    static void useNanitesCatalyst(GTRecipe recipe) {
        var inputs = recipe.itemInputs;
        recipe.itemInputs = inputs.toBuilder().set(0, inputs.ingredient(0), 1, 0, 0).build();
        recipe.itemOutputs = recipe.itemOutputs.range(1, recipe.itemOutputs.size());
    }

    private static long pollutedAmount(long amount, int immunity, int roll) {
        // 先拆成整百和余数，避免大并行下直接乘百分比溢出。
        int rate = 100 - immunity;
        long tail = amount % 100 * rate;
        return amount / 100 * rate + tail / 100 + (roll < tail % 100 ? 1 : 0);
    }

    static GTRecipe reservePollution(GTRecipe recipe, int immunity) {
        if (recipe == null || recipe.itemOutputs.isEmpty()) return null;
        if (immunity == 0) return recipe;

        // 保留全量输入做库存校验。合并线程检查输出时按上限预留，避免仓满时只有低污染的批次能开工。
        long amount = recipe.itemInputs.effective(0, recipe.scale);
        long maximum = pollutedAmount(amount, immunity, 0);
        if (maximum < amount) {
            recipe.bake();
            recipe.itemOutputs = recipe.itemOutputs.withAmount(0, maximum);
        }
        return recipe;
    }

    static void applyPollution(GTRecipe recipe, int immunity) {
        if (immunity == 0 || immunity == 100) return;
        long amount = recipe.itemInputs.effective(0, recipe.scale);
        long polluted = pollutedAmount(amount, immunity, GTValues.RNG.nextInt(100));
        if (polluted == 0) {
            recipe.itemInputs = recipe.itemInputs.range(1, recipe.itemInputs.size());
            recipe.itemOutputs = recipe.itemOutputs.range(1, recipe.itemOutputs.size());
        } else if (polluted < amount) {
            recipe.bake();
            recipe.itemInputs = recipe.itemInputs.withAmount(0, polluted);
            if (polluted != recipe.itemOutputs.amount(0)) {
                recipe.itemOutputs = recipe.itemOutputs.withAmount(0, polluted);
            }
        }
    }

    @Override
    public GTRecipe getRealRecipe(@NotNull RecipeHandlerUnit unit, @NotNull GTRecipe recipe) {
        if (chance == 100) {
            useNanitesCatalyst(recipe);
            return super.getRealRecipe(unit, recipe);
        }
        return reservePollution(super.getRealRecipe(unit, recipe), chance);
    }

    @Override
    public boolean handleRecipeInput(RecipeHandlerUnit unit, GTRecipe recipe) {
        applyPollution(recipe, chance);
        return super.handleRecipeInput(unit, recipe);
    }

    @Override
    public GTRecipe fullModifyRecipe(@NotNull RecipeHandlerUnit unit, @NotNull GTRecipeDefinition definition) {
        int type = definition.data.getInt(GTORecipeDataKeys.MODULE);
        if (module.contains(type)) return super.fullModifyRecipe(unit, definition);
        var moduleDefinition = MODULE_MAP.get(type);
        IdleReason.NANITES_MODULE_MISSING.setReason(this, moduleDefinition == null ? Component.literal("—") : Component.translatable(moduleDefinition.getDescriptionId()));
        return null;
    }

    @Override
    public void onStructureFormed() {
        module.clear();
        super.onStructureFormed();
        onMachineChanged();
    }

    @Override
    public void customText(@NotNull List<Component> textList) {
        super.customText(textList);
        if (!MultiblockPage.isScreenText()) textList.add(Component.translatable("tooltip.emi.chance.consume", Math.max(100 - chance, 0)));
        if (module.isEmpty()) {
            textList.add(Component.translatable("gtocore.machine.nanites_integrated_processing_center.not_connected"));
        } else {
            textList.add(Component.translatable("gui.ae2.AttachedTo", ""));
            module.forEach(i -> textList.add(Component.translatable(MODULE_MAP.get(i).getDescriptionId())));
        }
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addLine(CONSUME_CHANCE, MultiblockPage.percentText(() -> Math.max(100 - chance, 0)));
    }

    @Override
    public NotifiableStackInventory getMachineStorage() {
        return this.machineStorage;
    }

    @Override
    public void addControls(ControlPanel controls) {
        addStorageSlot(controls);
        super.addControls(controls);
    }

    @Override
    public Component getStorageSlotLabel() {
        return IStorageMultiblock.SLOT_NANITES;
    }
}

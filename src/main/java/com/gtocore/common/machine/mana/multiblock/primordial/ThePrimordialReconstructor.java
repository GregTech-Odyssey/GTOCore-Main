package com.gtocore.common.machine.mana.multiblock.primordial;

import com.gtocore.common.machine.mana.multiblock.ManaMultiblockMachine;
import com.gtocore.config.GTORules;
import com.gtocore.data.IdleReason;

import com.gtolib.api.rule.RuleManager;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.handler.ICustomRecipeLogicHolder;
import com.gregtechceu.gtceu.api.recipe.handler.RecipeHandlerUnit;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyLongMap;

import org.jetbrains.annotations.NotNull;

import java.util.*;

public class ThePrimordialReconstructor extends ManaMultiblockMachine implements ICustomRecipeLogicHolder {

    private static final int MAX_ESSENCE_ENCHANTMENT_LEVEL = 30;

    public ThePrimordialReconstructor(MetaMachineBlockEntity holder) {
        super(holder);
    }

    private int circuit = 0;
    private ReconstructorDisassembly disassembly;
    private ReconstructorGems.SynthesisCache synthesis;
    private AEKeyLongMap<AEItemKey> batchInputs;

    @Override
    public void customText(@NotNull List<Component> textList) {
        super.customText(textList);
        if (!MultiblockPage.isScreenText()) textList.add(Component.translatable("gtocore.machine.model", circuit));
        textList.add(Component.translatable("gtocore.machine.the_primordial_reconstructor.mode." + circuit));
    }

    @Override
    public void addScreenReadouts(MultiblockPage page) {
        super.addScreenReadouts(page);
        page.addReading("gtocore.machine.model", MultiblockPage.numberText(() -> circuit, ""));
    }

    public static int getEnchantmentLevelLimit() {
        var rule = GTORules.PRIMORDIAL_RECONSTRUCTOR_ENCHANTMENT_LIMIT;
        int limit = RuleManager.current().get(rule);
        return limit == -1 ? -1 : Math.max(1, limit);
    }

    static int getEnchantmentLevelCap() {
        int limit = getEnchantmentLevelLimit();
        return limit == -1 ? GTORules.PRIMORDIAL_RECONSTRUCTOR_ENCHANTMENT_LIMIT.max : limit;
    }

    public static int getEssenceLevelCap() {
        return Math.min(getEnchantmentLevelCap(), MAX_ESSENCE_ENCHANTMENT_LEVEL);
    }

    public static int getEnchantmentTypeLimit() {
        var rule = GTORules.PRIMORDIAL_RECONSTRUCTOR_ENCHANTMENT_TYPE_LIMIT;
        return RuleManager.current().get(rule);
    }

    public static int getSocketLimit() {
        var rule = GTORules.PRIMORDIAL_RECONSTRUCTOR_SOCKET_LIMIT;
        int limit = RuleManager.current().get(rule);
        return limit == -1 ? rule.max : limit;
    }

    static long getEnchantmentEssenceCount(int level) {
        return 1L << (level - 1);
    }

    public static ItemStack getGem(int rarity, String gem) {
        return ReconstructorGems.getGem(rarity, gem);
    }

    // 每批都要根据当前电路、装备和材料余量重新构造配方。
    @Override
    public boolean alwaysSearchRecipe() {
        return true;
    }

    @Override
    public GTRecipeDefinition createCustomRecipe(RecipeHandlerUnit unit) {
        circuit = unit.getCircuit(false);
        return switch (circuit) {
            case 1, 2, 3, 4 -> {
                if (disassembly == null) disassembly = new ReconstructorDisassembly();
                yield disassembly.disassemble(unit, circuit);
            }
            case 5 -> ReconstructorEnchantments.makeBook(unit);
            case 6, 9 -> {
                if (batchInputs == null) batchInputs = new AEKeyLongMap<>(4);
                try {
                    yield circuit == 6 ? ReconstructorEnchantments.mergeBooks(unit, batchInputs) : ReconstructorGems.crush(unit, batchInputs);
                } finally {
                    batchInputs.clear();
                }
            }
            case 7 -> ReconstructorAffixes.makeCanvas(unit);
            case 8 -> {
                if (synthesis == null) synthesis = new ReconstructorGems.SynthesisCache();
                yield synthesis.synthesize(unit);
            }
            case 10 -> ReconstructorEnchantments.apply(unit);
            case 11 -> ReconstructorAffixes.apply(unit);
            case 12 -> ReconstructorAffixes.upgradeRarity(unit);
            case 13 -> ReconstructorGems.addSocket(unit);
            case 14 -> ReconstructorGems.insert(unit);
            default -> {
                IdleReason.SET_CIRCUIT.setReason(this);
                yield null;
            }
        };
    }
}

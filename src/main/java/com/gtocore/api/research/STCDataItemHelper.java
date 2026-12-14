package com.gtocore.api.research;

import com.gtocore.api.research.techtree.TechNode;
import com.gtocore.data.techtree.BaseNodes;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;

import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.tooltip.Tips;
import com.gregtechceu.gtceu.utils.ResearchManager;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * STC（标准制作模板）载体统一命名、提示与物品构建工具。
 */
@DataGeneratorScanned
public final class STCDataItemHelper {

    @RegisterLanguage(cn = "%s（%s STC）", en = "%s (%s STC)")
    public static final String STC_ITEM_NAME = "gtocore.stc.item_name";
    @RegisterLanguage(cn = "STC 载体（标准制作模板载体）", en = "STC Carrier (Standard Template Construct Carrier)")
    public static final String STC_CARRIER_HEADER = "gtocore.stc.carrier.header";
    @RegisterLanguage(cn = "STC（标准制作模板）", en = "STC (Standard Template Construct)")
    public static final String STC_IMPRINTED_HEADER = "gtocore.stc.imprinted.header";
    @RegisterLanguage(cn = "载体数据等级：%s", en = "Carrier Data Tier: %s")
    public static final String STC_CARRIER_TIER = "gtocore.stc.carrier.tier";
    @RegisterLanguage(cn = "在配方刻录机或科研数据中心写入已解锁配方，装入数据访问仓供装配线读取", en = "Imprint unlocked recipes via the Recipe Exporter or Research Data Center, then insert into a Data Access Hatch for Assembly Lines")
    public static final String STC_CARRIER_USAGE = "gtocore.stc.carrier.usage";
    @RegisterLanguage(cn = "所属科技：%s", en = "Tech Node: %s")
    public static final String STC_TECH_NODE = "gtocore.stc.tech_node";

    private STCDataItemHelper() {}

    public static int getCarrierTier(Item item) {
        var tiers = BaseNodes.TierItems;
        for (int i = 0; i < tiers.size(); i++) {
            if (tiers.get(i).asItem() == item) return i;
        }
        return -1;
    }

    @Nullable
    public static Component getStcDisplayName(ItemStack stack) {
        var recipe = ExResearchManager.getRecipeInDataItem(stack);
        if (recipe == null) return null;
        var outputName = ExResearchManager.getMainOutputDisplayName(recipe);
        if (outputName.getString().isEmpty()) return null;
        return Component.translatable(STC_ITEM_NAME, Component.translatable(stack.getItem().getDescriptionId()), outputName);
    }

    public static void appendStcTooltips(ItemStack stack, List<Component> tooltips) {
        var recipe = ExResearchManager.getRecipeInDataItem(stack);
        int tier = getCarrierTier(stack.getItem());
        if (recipe != null) {
            tooltips.add(Tips.feature(Component.translatable(STC_IMPRINTED_HEADER).withStyle(ChatFormatting.AQUA)));
            if (tier >= 0) {
                tooltips.add(Tips.stat(Component.translatable(STC_CARRIER_TIER, tier)));
            }
            var node = TechNode.getRECIPE_NODE().get(recipe);
            if (node != null) {
                tooltips.add(Tips.stat(Component.translatable(STC_TECH_NODE, node.getDisplayName().withStyle(ChatFormatting.GOLD))));
            }
        } else {
            tooltips.add(Tips.feature(Component.translatable(STC_CARRIER_HEADER).withStyle(ChatFormatting.AQUA)));
            if (tier >= 0) {
                tooltips.add(Tips.stat(Component.translatable(STC_CARRIER_TIER, tier)));
            }
            tooltips.add(Tips.detail(Component.translatable(STC_CARRIER_USAGE)));
        }
    }

    public static ItemStack createStcStack(TechNode node, GTRecipeDefinition recipe) {
        var stack = node.getTierItem().copy();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ResearchManager.writeResearchToNBT(stack.getOrCreateTag(), recipe.id.toString(), recipe.recipeType);
        return stack;
    }
}

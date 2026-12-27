package com.gtocore.api.research.techtree;

import com.gtocore.api.research.ResearchRequirements;
import com.gtocore.api.research.TeamResearchContext;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;

import com.gregtechceu.gtceu.api.recipe.GTRecipeDefinition;
import com.gregtechceu.gtceu.api.recipe.content.ContentList;
import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;
import com.gregtechceu.gtceu.api.recipe.handler.ActionResult;
import com.gregtechceu.gtceu.api.transfer.key.Keys;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import appeng.api.identity.IdentityKey;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyObjectMap;

import it.unimi.dsi.fastutil.objects.Reference2ReferenceMap;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.gtocore.data.techtree.BaseNodes.TierItems;

@DataGeneratorScanned
public final class TechNode extends IdentityKey {

    @RegisterLanguage(cn = "前置：%s 未解锁", en = "Prerequisites: %s not unlocked")
    private static final String UNLOCKED = "gtocore.tech_node.unlocked";
    @RegisterLanguage(cn = "[配方奖励]", en = "[Recipe Reward]")
    public static final Component RECIPE_REWARD_LABEL = Component.translatable("gtocore.research.side_tab.recipe_reward");
    @RegisterLanguage(cn = "[其他奖励]", en = "[Other Reward]")
    public static final Component OTHER_REWARD_LABEL = Component.translatable("gtocore.research.side_tab.other_reward");
    @RegisterLanguage(cn = "可解锁：", en = "Unlockable:")
    public static final Component UNLOCKABLE_LABEL = Component.translatable("gtocore.research.side_tab.unlockable");

    @Getter
    final TechTreeManager manager;
    public final String name;
    @Nullable
    public final AEKey icon;
    public final List<TechNode> prerequisites;
    @Getter
    private final ResearchRequirements requirements;
    @Getter
    private final int tier;
    @Getter
    private final Set<GTRecipeDefinition> recipes = new ReferenceOpenHashSet<>();
    private final AEKeyObjectMap<AEKey, ResourceLocation> rewardRecipes = new AEKeyObjectMap<>();
    @Getter
    private final List<Component> rewardLines = new ArrayList<>();
    @Getter
    @NotNull
    private final List<Component> additionalLines = new ArrayList<>();
    @Getter
    private static final Reference2ReferenceMap<GTRecipeDefinition, TechNode> RECIPE_NODE = new Reference2ReferenceOpenHashMap<>();

    TechNode(TechTreeManager manager, String name, @Nullable AEKey icon, ResearchRequirements requirements, List<TechNode> prerequisites, int tier) {
        this.manager = manager;
        this.name = name;
        this.icon = icon;
        this.requirements = requirements;
        this.prerequisites = prerequisites.isEmpty() ? Collections.emptyList() : prerequisites;
        this.tier = tier;
    }

    ActionResult tryUnlock(TeamResearchContext context, UUID team, boolean simulate) {
        for (var prereq : prerequisites) {
            if (!TechTreeSavedData.isUnlocked(team, prereq)) {
                return ActionResult.fail(Component.translatable(UNLOCKED, TechTreeManager.getNodeName(prereq)));
            }
        }
        return requirements.test(this, context, team, simulate);
    }

    public MutableComponent desc() {
        return TechTreeManager.getNodeDesc(this);
    }

    public MutableComponent getDisplayName() {
        return TechTreeManager.getNodeName(this);
    }

    public void addRecipeToNode(GTRecipeDefinition recipe) {
        recipes.add(recipe);
        RECIPE_NODE.put(recipe, this);
        var mainOutput = getMainOutput(recipe);
        if (mainOutput != null) {
            rewardRecipes.putIfAbsent(mainOutput, recipe.id);
        }
        rewardLines.add(
                RECIPE_REWARD_LABEL.copy().withStyle(net.minecraft.ChatFormatting.DARK_PURPLE)
                        .append(getMainOutputText(recipe).withStyle(net.minecraft.ChatFormatting.GRAY)));
    }

    public Set<AEKey> getRecipePrimaryOutputs() {
        return rewardRecipes.keySet();
    }

    @Nullable
    public ResourceLocation getRewardRecipeId(AEKey output) {
        return rewardRecipes.get(output);
    }

    @Nullable
    private static AEKey getMainOutput(GTRecipeDefinition recipe) {
        var outputs0 = recipe.itemOutputs;
        if (!outputs0.isEmpty()) {
            return outputs0.ingredient(0).displayKey() instanceof AEItemKey key ? key : null;
        }
        var outputs1 = recipe.fluidOutputs;
        if (!outputs1.isEmpty()) {
            return outputs1.ingredient(0).displayKey() instanceof AEFluidKey key ? key : null;
        }
        return null;
    }

    public ItemStack getTierItem() {
        if (tier < 0 || tier >= TierItems.size()) {
            return ItemStack.EMPTY;
        }
        return TierItems.get(tier).asStack();
    }

    private static MutableComponent getMainOutputText(GTRecipeDefinition recipe) {
        var outputs0 = recipe.itemOutputs;
        if (!outputs0.isEmpty()) {
            return contentName(outputs0);
        }
        var outputs1 = recipe.fluidOutputs;
        if (!outputs1.isEmpty()) {
            return contentName(outputs1);
        }
        return Component.empty();
    }

    private static MutableComponent contentName(ContentList list) {
        var ingredient = list.ingredient(0);
        byte kind = ingredient.kind();
        Component name = (kind == KeyIngredient.BASE || kind == KeyIngredient.EXACT) && ingredient.key() instanceof AEItemKey key ? Keys.displayStack(key).getDisplayName() : ingredient.getName();
        return Component.literal(list.amount(0) + "× ").append(name);
    }

    public ArrayList<Component> getRewardLinesWithHeader() {
        if (rewardLines.isEmpty() && additionalLines.isEmpty()) {
            return new ArrayList<>();
        }
        var firstLine = UNLOCKABLE_LABEL.copy().withStyle(net.minecraft.ChatFormatting.GRAY);
        ArrayList<Component> lines = new ArrayList<>();
        lines.add(firstLine);
        lines.addAll(rewardLines);
        lines.addAll(additionalLines);
        return lines;
    }

    @Override
    public String toString() {
        return getDisplayName().getString();
    }
}

package com.gtocore.common.item;

import com.gtolib.api.player.IEnhancedPlayer;
import com.gtolib.api.player.OrganEffects;

import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.HazardProperty;
import com.gregtechceu.gtceu.api.tooltip.Tips;
import com.gregtechceu.gtceu.common.data.GTMedicalConditions;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;

import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

/** 钠冷堆燃料棒和燃料芯是独立物品，不能借用粉末的材料前缀参与统一。 */
@ParametersAreNonnullByDefault
public final class SodiumReactorFuelItem extends Item {

    private static final HazardProperty HAZARD = new HazardProperty(HazardProperty.HazardTrigger.SKIN_CONTACT,
            GTMedicalConditions.CARCINOGEN, 1, false);
    private static final String CONDITION = "gtceu.medical_condition." + HAZARD.condition.name;
    private static final String TRIGGER = "gtceu.hazard_trigger." + HAZARD.hazardTrigger.name();

    public SodiumReactorFuelItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!(entity instanceof ServerPlayer player) || !ConfigHolder.INSTANCE.gameplay.hazardsEnabled ||
                player.isCreative() || player.isSpectator() || OrganEffects.HAZARD_IMMUNITY.isActive(IEnhancedPlayer.of(player).getPlayerData().organs))
            return;
        var tracker = GTCapabilityHelper.getMedicalConditionTracker(player);
        if (tracker == null) return;
        var protection = HAZARD.hazardTrigger.protectionType();
        if (protection.isProtected(player)) {
            protection.damageEquipment(player, 1);
        } else {
            tracker.progressCondition(HAZARD.condition, HAZARD.progressionMultiplier);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        if (!ConfigHolder.INSTANCE.gameplay.hazardsEnabled) return;
        if (!GTUtil.isShiftDown()) {
            lines.add(Tips.warning(Component.translatable("gtceu.medical_condition.description")));
            return;
        }
        lines.add(Tips.warning(Component.translatable("gtceu.medical_condition.description_shift")));
        lines.add(Tips.warning(Component.translatable(CONDITION)));
        lines.add(Tips.feature(Component.translatable("gtceu.hazard_trigger.description")));
        lines.add(Tips.feature(Component.translatable(TRIGGER)));
        lines.add(Tips.detail(Component.translatable("gtceu.tip.detail.hazard")));
    }
}

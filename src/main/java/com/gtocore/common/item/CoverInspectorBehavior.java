package com.gtocore.common.item;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.data.GTODimensions;

import com.gregtechceu.gtceu.api.cover.CoverBehavior;
import com.gregtechceu.gtceu.api.item.component.IAddInformation;
import com.gregtechceu.gtceu.api.item.component.IInteractionItem;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.tooltip.Tips;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

import com.hepdd.gtmthings.common.cover.IWirelessTransferCover;
import com.hepdd.gtmthings.common.cover.WirelessCoverIndex;
import com.hepdd.gtmthings.common.item.Behaviour.WirelessTransferCoverPlaceBehavior;
import com.suried.gtoutils.level.LoadedChunks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@DataGeneratorScanned
public final class CoverInspectorBehavior implements IInteractionItem, IAddInformation {

    @RegisterLanguage(cn = "覆盖板检查结果：%s", en = "Cover inspection: %s")
    private static final String HEADER = "gtocore.cover_inspector.header";
    @RegisterLanguage(cn = "%s 面：%s", en = "%s side: %s")
    private static final String COVER = "gtocore.cover_inspector.cover";
    @RegisterLanguage(cn = "绑定目标：%s（%s）", en = "Bound target: %s (%s)")
    private static final String TARGET = "gtocore.cover_inspector.target";
    @RegisterLanguage(cn = "未知目标方块", en = "Unknown target block")
    private static final String UNKNOWN_TARGET = "gtocore.cover_inspector.unknown_target";
    @RegisterLanguage(cn = "目标面：%s", en = "Target side: %s")
    private static final String TARGET_SIDE = "gtocore.cover_inspector.target_side";
    @RegisterLanguage(cn = "绑定来源：%s（%s）", en = "Bound from: %s (%s)")
    private static final String SOURCE = "gtocore.cover_inspector.source";
    @RegisterLanguage(cn = "%s 面覆盖板：%s", en = "%s-side cover: %s")
    private static final String SOURCE_COVER = "gtocore.cover_inspector.source_cover";
    @RegisterLanguage(cn = "未安装覆盖板", en = "No covers installed")
    private static final String EMPTY = "gtocore.cover_inspector.empty";
    @RegisterLanguage(cn = "潜行右击机器或绑定目标检查覆盖板", en = "Sneak-right click a machine or bound target to inspect covers")
    private static final String HINT = "gtocore.cover_inspector.hint";
    @RegisterLanguage(cn = "下方", en = "Down")
    private static final String DOWN = "gtocore.direction.down";
    @RegisterLanguage(cn = "上方", en = "Up")
    private static final String UP = "gtocore.direction.up";
    @RegisterLanguage(cn = "北方", en = "North")
    private static final String NORTH = "gtocore.direction.north";
    @RegisterLanguage(cn = "南方", en = "South")
    private static final String SOUTH = "gtocore.direction.south";
    @RegisterLanguage(cn = "西方", en = "West")
    private static final String WEST = "gtocore.direction.west";
    @RegisterLanguage(cn = "东方", en = "East")
    private static final String EAST = "gtocore.direction.east";

    private static final Component[] DIRECTION_NAMES = {
            Component.translatable(DOWN),
            Component.translatable(UP),
            Component.translatable(NORTH),
            Component.translatable(SOUTH),
            Component.translatable(WEST),
            Component.translatable(EAST)
    };

    private static Component directionName(Direction side) {
        return DIRECTION_NAMES[side.ordinal()];
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack itemStack, UseOnContext context) {
        if (!context.isSecondaryUseActive()) return InteractionResult.PASS;
        var level = context.getLevel();
        if (context.getPlayer() instanceof ServerPlayer player) {
            var pos = context.getClickedPos();
            var machine = MetaMachine.getMachine(level, pos);
            boolean headerSent = false;
            boolean hasCover = false;
            if (machine != null) {
                player.sendSystemMessage(Component.translatable(HEADER, Component.translatable(machine.getDefinition().getDescriptionId())));
                headerSent = true;
                for (var side : GTUtil.DIRECTIONS) {
                    CoverBehavior cover = machine.getCoverContainer().getCoverAtSide(side);
                    if (cover == null) continue;
                    hasCover = true;
                    player.sendSystemMessage(Component.translatable(COVER, directionName(side), cover.getPickItem().getHoverName()));
                    if (!(cover instanceof IWirelessTransferCover wirelessCover)) continue;
                    var target = wirelessCover.getBoundTarget();
                    if (target == null) continue;
                    var targetLevel = player.server.getLevel(target.dimension());
                    LevelChunk targetChunk = targetLevel == null ? null : LoadedChunks.chunk(targetLevel, target.pos());
                    var targetBe = targetChunk == null ? null : targetChunk.getBlockEntities().get(target.pos());
                    var targetMachine = targetBe == null || targetBe.isRemoved() ? null : MetaMachine.getMachine(targetBe);
                    Component targetName;
                    if (targetMachine != null) {
                        targetName = Component.translatable(targetMachine.getDefinition().getDescriptionId());
                    } else if (targetChunk != null && !targetLevel.isOutsideBuildHeight(target.pos().getY())) {
                        targetName = targetChunk.getBlockState(target.pos()).getBlock().getName();
                    } else {
                        var tag = cover.getPickItem().getTag();
                        var blockId = tag == null ? "" : tag.getString(WirelessTransferCoverPlaceBehavior.TAG_BLOCK_ID);
                        targetName = blockId.isEmpty() ? Component.translatable(UNKNOWN_TARGET) : Component.translatable(blockId);
                    }
                    var targetSide = wirelessCover.getBoundSide();
                    player.sendSystemMessage(Component.translatable(TARGET, targetName, target.pos().toShortString())
                            .append(" · ").append(Component.translatable(GTODimensions.getTranslationKey(target.dimension()))));
                    if (targetSide != null) player.sendSystemMessage(Component.translatable(TARGET_SIDE, directionName(targetSide)));
                }
            }
            var clickedPos = GlobalPos.of(level.dimension(), pos);
            for (var sourceLevel : player.server.getAllLevels()) {
                var sources = WirelessCoverIndex.sources(sourceLevel, clickedPos);
                if (sources == null) continue;
                for (var source : sources) {
                    var blockEntity = LoadedChunks.blockEntity(sourceLevel, source.pos());
                    var sourceMachine = MetaMachine.getMachine(blockEntity);
                    if (sourceMachine == null) continue;
                    CoverBehavior cover = sourceMachine.getCoverContainer().getCoverAtSide(source.side());
                    if (!(cover instanceof IWirelessTransferCover wirelessCover)) continue;
                    if (!headerSent) {
                        player.sendSystemMessage(Component.translatable(HEADER, level.getBlockState(pos).getBlock().getName()));
                        headerSent = true;
                    }
                    hasCover = true;
                    player.sendSystemMessage(Component.translatable(SOURCE, Component.translatable(sourceMachine.getDefinition().getDescriptionId()), source.pos().toShortString())
                            .append(" · ").append(Component.translatable(GTODimensions.getTranslationKey(sourceLevel.dimension()))));
                    player.sendSystemMessage(Component.translatable(SOURCE_COVER, directionName(source.side()), cover.getPickItem().getHoverName()));
                    var targetSide = wirelessCover.getBoundSide();
                    if (targetSide != null) player.sendSystemMessage(Component.translatable(TARGET_SIDE, directionName(targetSide)));
                }
            }
            if (machine != null && !hasCover) {
                player.sendSystemMessage(Component.translatable(EMPTY));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendTooltips(ItemStack stack, @Nullable Level level, List<Component> tooltips, TooltipFlag isAdvanced) {
        tooltips.add(Tips.rightClick(Component.translatable(HINT)));
    }
}

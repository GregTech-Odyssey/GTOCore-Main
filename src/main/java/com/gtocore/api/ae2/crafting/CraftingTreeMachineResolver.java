package com.gtocore.api.ae2.crafting;

import com.gtolib.api.ae2.IPatternProviderLogic;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiPart;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.content.ContentList;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Nameable;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionHost;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.helpers.InterfaceLogicHost;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.parts.storagebus.StorageBusPart;

import com.gto.ae.crafting.tree.CraftingTreeSnapshot;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/**
 * 将成功接收样板的 {@link ICraftingProvider} 解析为树卡片展示用的机器或提供器定位与实时运行状态。
 * 优先解析 ME 样板总成所属唯一多方块控制器、定向推送的相邻机器及独立单跳子网，无法唯一确认时明确标注为提供器。
 */
final class CraftingTreeMachineResolver {

    private static final int MAX_CHIPS_PER_NODE = 4;
    private static final Comparator<CraftingTreeSnapshot.MachineChip> BY_SUBMISSIONS_DESC = (a, b) -> Long.compare(b.submittedExecutions(), a.submittedExecutions());

    private CraftingTreeMachineResolver() {}

    static ObjectArrayList<CraftingTreeSnapshot.MachineChip> resolveForPattern(
                                                                               ExecutingCraftingJob job, IPatternDetails pattern, @Nullable Level fallbackLevel) {
        var submittedMap = job.submitted;
        if (submittedMap == null || submittedMap.isEmpty()) {
            return CraftingTreeSnapshot.EMPTY_MACHINES;
        }

        ObjectArrayList<CraftingTreeSnapshot.MachineChip> result = null;
        for (var it = submittedMap.reference2ObjectEntrySet().fastIterator(); it.hasNext();) {
            var entry = it.next();
            long count = entry.getValue().getLong(pattern);
            if (count <= 0) continue;
            var chip = resolveProvider(entry.getKey(), pattern, count, fallbackLevel);
            if (chip == null) continue;
            if (result == null) result = new ObjectArrayList<>(2);
            mergeOrAdd(result, chip);
        }
        if (result == null || result.isEmpty()) {
            return CraftingTreeSnapshot.EMPTY_MACHINES;
        }
        if (result.size() > 1) {
            result.sort(BY_SUBMISSIONS_DESC);
        }
        if (result.size() > MAX_CHIPS_PER_NODE) {
            result.size(MAX_CHIPS_PER_NODE);
        }
        return result;
    }

    private static void mergeOrAdd(ObjectArrayList<CraftingTreeSnapshot.MachineChip> list, CraftingTreeSnapshot.MachineChip chip) {
        for (int i = 0, n = list.size(); i < n; i++) {
            var existing = list.get(i);
            if (existing.pos().equals(chip.pos()) && existing.targetKind() == chip.targetKind()) {
                list.set(i, new CraftingTreeSnapshot.MachineChip(
                        existing.pos(),
                        existing.icon() != null ? existing.icon() : chip.icon(),
                        existing.displayName(),
                        existing.targetKind(),
                        existing.submittedExecutions() + chip.submittedExecutions(),
                        existing.progress() >= 0f ? existing.progress() : chip.progress(),
                        existing.machineStatus() != CraftingTreeSnapshot.STATUS_UNKNOWN ? existing.machineStatus() : chip.machineStatus(),
                        existing.statusText() != null ? existing.statusText() : chip.statusText()));
                return;
            }
        }
        list.add(chip);
    }

    @Nullable
    private static CraftingTreeSnapshot.MachineChip resolveProvider(
                                                                    ICraftingProvider provider, IPatternDetails pattern, long submitted, @Nullable Level fallbackLevel) {
        if (provider instanceof MetaMachine machine) {
            return resolveMetaMachine(machine, pattern, submitted);
        }
        if (provider instanceof PatternProviderLogic ppl && provider instanceof IPatternProviderLogic ext) {
            var host = ppl.getHost();
            GlobalPos providerPos = ext.gto$getPos();
            Level level = resolveLevel(fallbackLevel, providerPos);
            if (level != null && level.isLoaded(providerPos.pos())) {
                EnumSet<Direction> targets = host.getTargets();
                var target = resolveAdjacentTarget(level, providerPos.pos(), targets, ppl.getGrid(), pattern, submitted);
                if (target != null) return target;
            }
            AEItemKey icon = host.getTerminalIcon();
            Component name = icon != null ? icon.getDisplayName() : Component.translatable("block.ae2.pattern_provider");
            var hostBe = host.getBlockEntity();
            if (hostBe instanceof Nameable nameable && nameable.hasCustomName()) {
                name = nameable.getDisplayName();
            }
            return new CraftingTreeSnapshot.MachineChip(
                    providerPos, icon, name, CraftingTreeSnapshot.KIND_PROVIDER, submitted,
                    -1f, CraftingTreeSnapshot.STATUS_UNKNOWN, null);
        }
        if (provider instanceof BlockEntity be && be.getLevel() != null) {
            return chipFromBlockEntity(be, CraftingTreeSnapshot.KIND_PROVIDER, submitted);
        }
        if (provider instanceof IPatternProviderLogic ext) {
            return new CraftingTreeSnapshot.MachineChip(
                    ext.gto$getPos(), null, Component.translatable("block.ae2.pattern_provider"),
                    CraftingTreeSnapshot.KIND_PROVIDER, submitted,
                    -1f, CraftingTreeSnapshot.STATUS_UNKNOWN, null);
        }
        return null;
    }

    @Nullable
    private static CraftingTreeSnapshot.MachineChip resolveMetaMachine(MetaMachine machine, IPatternDetails pattern, long submitted) {
        if (machine instanceof IMultiPart part && part.isFormed()) {
            var controllers = part.getControllers();
            if (controllers.size() == 1) {
                var ctrl = controllers.iterator().next().self();
                Level level = ctrl.getLevel();
                if (level != null) {
                    return chipFromMetaMachine(ctrl, level, pattern, CraftingTreeSnapshot.KIND_MACHINE, submitted);
                }
            }
        }
        Level level = machine.getLevel();
        if (level == null) return null;
        byte kind = machine instanceof IMultiPart ? CraftingTreeSnapshot.KIND_PROVIDER : CraftingTreeSnapshot.KIND_MACHINE;
        return chipFromMetaMachine(machine, level, pattern, kind, submitted);
    }

    @Nullable
    private static CraftingTreeSnapshot.MachineChip resolveAdjacentTarget(
                                                                          Level level, BlockPos providerPos, EnumSet<Direction> activeSides, @Nullable IGrid providerGrid, IPatternDetails pattern, long submitted) {
        CraftingTreeSnapshot.MachineChip found = null;
        for (var dir : activeSides) {
            BlockPos adjPos = providerPos.relative(dir);
            if (!level.isLoaded(adjPos)) continue;
            BlockEntity adjBe = level.getBlockEntity(adjPos);
            if (adjBe == null) continue;
            CraftingTreeSnapshot.MachineChip candidate = resolveTargetBlockEntity(adjBe, dir.getOpposite(), providerGrid, pattern, submitted, true);
            if (candidate == null) continue;
            if (found == null) {
                found = candidate;
            } else if (!found.pos().equals(candidate.pos())) {
                // 多个不同目标机器时无法唯一确认，回退为提供器本身
                return null;
            }
        }
        return found;
    }

    @Nullable
    private static CraftingTreeSnapshot.MachineChip resolveTargetBlockEntity(
                                                                             BlockEntity be, Direction approachedSide, @Nullable IGrid providerGrid, IPatternDetails pattern, long submitted, boolean allowSubnet) {
        if (be instanceof MetaMachineBlockEntity mmbe) {
            return resolveMetaMachine(mmbe.metaMachine, pattern, submitted);
        }
        if (be instanceof ICraftingMachine || be instanceof AbstractFurnaceBlockEntity) {
            return chipFromBlockEntity(be, CraftingTreeSnapshot.KIND_MACHINE, submitted);
        }
        if (allowSubnet) {
            InterfaceLogicHost ifaceHost = null;
            if (be instanceof InterfaceLogicHost host) {
                ifaceHost = host;
            } else if (be instanceof IPartHost partHost && partHost.getPart(approachedSide) instanceof InterfaceLogicHost part) {
                ifaceHost = part;
            }
            if (ifaceHost != null) {
                return resolveSingleHopSubnet(ifaceHost, providerGrid, pattern, submitted);
            }
        }
        return null;
    }

    @Nullable
    private static CraftingTreeSnapshot.MachineChip resolveSingleHopSubnet(
                                                                           InterfaceLogicHost ifaceHost, @Nullable IGrid providerGrid, IPatternDetails pattern, long submitted) {
        if (!(ifaceHost instanceof IActionHost actionHost)) return null;
        var node = actionHost.getActionableNode();
        var grid = node != null ? node.getGrid() : null;
        // 仅追踪独立子网，避免把紧贴的主网 ME 接口误当子网扫描全网存储总线
        if (grid == null || grid == providerGrid) return null;
        CraftingTreeSnapshot.MachineChip found = null;
        for (var bus : grid.getMachines(StorageBusPart.class)) {
            var hostBe = bus.getHost().getBlockEntity();
            if (hostBe == null) continue;
            Level level = hostBe.getLevel();
            if (level == null) continue;
            Direction busSide = bus.getSide();
            BlockPos targetPos = hostBe.getBlockPos().relative(busSide);
            if (!level.isLoaded(targetPos)) continue;
            BlockEntity targetBe = level.getBlockEntity(targetPos);
            if (targetBe == null) continue;
            var candidate = resolveTargetBlockEntity(targetBe, busSide.getOpposite(), grid, pattern, submitted, false);
            if (candidate == null) continue;
            if (found == null) {
                found = candidate;
            } else if (!found.pos().equals(candidate.pos())) {
                return null;
            }
        }
        return found;
    }

    private static CraftingTreeSnapshot.MachineChip chipFromMetaMachine(
                                                                        MetaMachine machine, Level level, IPatternDetails pattern, byte kind, long submitted) {
        var def = machine.getDefinition();
        AEKey icon = AEItemKey.of(def.asItem());
        Component name = Component.translatable(def.getDescriptionId());

        float progress = -1f;
        byte status = CraftingTreeSnapshot.STATUS_UNKNOWN;
        Component statusText = null;

        if (kind == CraftingTreeSnapshot.KIND_MACHINE && machine instanceof IRecipeLogicMachine rlm) {
            var logic = rlm.getRecipeLogic();
            if (!logic.isWorkingEnabled()) {
                status = CraftingTreeSnapshot.STATUS_PROBLEM;
                statusText = Component.translatable("gtceu.top.working_disabled");
            } else if (logic.isWaiting() || logic.isSuspend()) {
                status = CraftingTreeSnapshot.STATUS_PROBLEM;
                if (recipeMatchesPattern(logic.getLastRecipe(), pattern)) {
                    progress = quantizeProgress(logic.getProgressPercent());
                }
                var tips = logic.getFancyTooltip();
                if (tips != null && !tips.isEmpty()) {
                    statusText = tips.get(0);
                }
            } else if (logic.isWorking()) {
                if (recipeMatchesPattern(logic.getLastRecipe(), pattern)) {
                    status = CraftingTreeSnapshot.STATUS_WORKING;
                    progress = quantizeProgress(logic.getProgressPercent());
                } else {
                    status = CraftingTreeSnapshot.STATUS_IDLE;
                }
            } else {
                status = CraftingTreeSnapshot.STATUS_IDLE;
            }
        }

        return new CraftingTreeSnapshot.MachineChip(
                GlobalPos.of(level.dimension(), machine.getPos()),
                icon,
                name,
                kind,
                submitted,
                progress,
                status,
                statusText);
    }

    private static boolean recipeMatchesPattern(@Nullable GTRecipe recipe, IPatternDetails pattern) {
        if (recipe == null) return false;
        var outputs = pattern.getOutputs();
        return matchesOutputs(recipe.itemOutputs, outputs) || matchesOutputs(recipe.fluidOutputs, outputs);
    }

    private static boolean matchesOutputs(ContentList list, GenericStack[] outputs) {
        for (int i = 0, n = list.size(); i < n; i++) {
            var key = list.outputKey(i);
            if (key == null) continue;
            for (var out : outputs) {
                if (key.equals(out.what())) return true;
            }
        }
        return false;
    }

    private static CraftingTreeSnapshot.MachineChip chipFromBlockEntity(BlockEntity be, byte kind, long submitted) {
        Level level = be.getLevel();
        var block = be.getBlockState().getBlock();
        var item = block.asItem();
        AEKey icon = item != Items.AIR ? AEItemKey.of(item) : null;
        Component name = be instanceof Nameable nameable && nameable.hasCustomName() ? nameable.getDisplayName() : block.getName();

        float progress = -1f;
        byte status = CraftingTreeSnapshot.STATUS_UNKNOWN;
        Component statusText = null;

        if (kind == CraftingTreeSnapshot.KIND_MACHINE) {
            if (be instanceof MolecularAssemblerBlockEntity assembler) {
                if (!assembler.isPowered()) {
                    status = CraftingTreeSnapshot.STATUS_PROBLEM;
                    statusText = Component.translatable("waila.ae2.DeviceOffline");
                } else {
                    int p = assembler.getCraftingProgress();
                    if (p > 0) {
                        status = CraftingTreeSnapshot.STATUS_WORKING;
                        progress = Math.min(1f, p / 100f);
                    } else {
                        status = CraftingTreeSnapshot.STATUS_IDLE;
                    }
                }
            } else if (be instanceof AbstractFurnaceBlockEntity furnace) {
                var state = furnace.getBlockState();
                if (state.hasProperty(AbstractFurnaceBlock.LIT) && state.getValue(AbstractFurnaceBlock.LIT)) {
                    status = CraftingTreeSnapshot.STATUS_WORKING;
                } else if (!furnace.getItem(0).isEmpty()) {
                    status = CraftingTreeSnapshot.STATUS_PROBLEM;
                } else {
                    status = CraftingTreeSnapshot.STATUS_IDLE;
                }
            }
        }

        return new CraftingTreeSnapshot.MachineChip(
                GlobalPos.of(level.dimension(), be.getBlockPos()),
                icon,
                name,
                kind,
                submitted,
                progress,
                status,
                statusText);
    }

    private static float quantizeProgress(double raw) {
        double clamped = Math.max(0.0, Math.min(1.0, raw));
        return Math.round(clamped * 100.0) / 100.0f;
    }

    @Nullable
    private static Level resolveLevel(@Nullable Level fallbackLevel, GlobalPos pos) {
        if (fallbackLevel == null) return null;
        if (fallbackLevel.dimension().equals(pos.dimension())) return fallbackLevel;
        var server = fallbackLevel.getServer();
        return server != null ? server.getLevel(pos.dimension()) : null;
    }
}

package com.gtocore.integration.jade.provider;

import com.gtocore.config.GTOConfig;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.feature.ICustomElectricMachine;
import com.gtolib.api.machine.feature.multiblock.ICrossRecipeMachine;
import com.gtolib.api.machine.mana.feature.IManaEnergyMachine;
import com.gtolib.api.recipe.extension.MANATRecipeExtension;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.machine.SimpleGeneratorMachine;
import com.gregtechceu.gtceu.api.machine.SimpleTieredMachine;
import com.gregtechceu.gtceu.api.machine.feature.IDummyEnergyMachine;
import com.gregtechceu.gtceu.api.machine.feature.IOverclockMachine;
import com.gregtechceu.gtceu.api.machine.feature.IRecipeLogicMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IWorkableMultiController;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableElectricMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.steam.SimpleSteamMachine;
import com.gregtechceu.gtceu.api.machine.trait.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.client.util.TooltipHelper;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.SteamParallelMultiblockMachine;
import com.gregtechceu.gtceu.common.machine.trait.CleanroomLogic;
import com.gregtechceu.gtceu.integration.jade.IdleReasonJade;
import com.gregtechceu.gtceu.utils.FormattingUtil;
import com.gregtechceu.gtceu.utils.GTUtil;
import com.gregtechceu.gtceu.utils.PosUtils;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import org.jetbrains.annotations.NotNull;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.List;

@DataGeneratorScanned
public final class RecipeLogicProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {

    @RegisterLanguage(cn = "该机器所在区块未强制加载", en = "The chunk the machine is in is not forced loaded")
    private static final String LOADED = "gtocore.machine.forced_loaded";
    @RegisterLanguage(cn = "耗能 %s §f(%s§f)", en = "Energy Consumption %s §f(%s§f)")
    private static final String ENERGY_CONSUMPTION = "gtocore.machine.energy_consumption";
    @RegisterLanguage(cn = "产能 %s §f(%s§f)", en = "Energy Production %s §f(%s§f)")
    private static final String ENERGY_PRODUCTION = "gtocore.machine.energy_production";
    @RegisterLanguage(cn = "超频次数：%s / %s", en = "Overclock count: %s / %s")
    private static final String OVERCLOCK_COUNT = "gtocore.machine.overclock_count";
    @RegisterLanguage(cn = "超频次数限制：%s", en = "Overclock count limit: %s")
    private static final String OVERCLOCK_COUNT_LIMIT = "gtocore.machine.overclock_count.limit";

    private static final String OVERCLOCK_COUNT_LIMIT_KEY = "overclock_count_limit";
    private static final String OVERCLOCK_COUNT_USED_KEY = "overclock_count_used";

    private static final ResourceLocation UID = GTCEu.id("recipe_logic_provider");
    private static final String UID_KEY = UID.toString();
    private static final String CONTROLLABLE_KEY = GTCEu.id("controllable_provider").toString();

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor blockAccessor, IPluginConfig iPluginConfig) {
        var capData = blockAccessor.getServerData();
        if (capData.getBoolean("notLoaded")) {
            tooltip.add(Component.translatable(LOADED).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        var reason = capData.getCompound(UID_KEY).getCompound("null");
        if (!reason.isEmpty() && !hidesReason(capData, reason)) IdleReasonJade.append(tooltip, reason, blockAccessor.showDetails());
        if (capData.getBoolean("Working")) {
            var recipeInfo = capData.getCompound("Recipe");
            if (!recipeInfo.isEmpty()) {
                double totalEu = recipeInfo.getDouble("totalEu");
                if (totalEu > 0) {
                    if (GTOConfig.INSTANCE.client.gtmStyleVoltageDisplay) {
                        long voltage = recipeInfo.contains("voltage") ? recipeInfo.getLong("voltage") : totalEu > Long.MAX_VALUE ? Long.MAX_VALUE : (long) totalEu;
                        tooltip.add(formatEnergyLine(recipeInfo.getBoolean("isGenerator"), totalEu, voltage));
                    } else {
                        tooltip.add(wailaLineLegacy(recipeInfo, totalEu));
                    }
                } else {
                    var EUt = recipeInfo.getLong("EUt");
                    var Manat = recipeInfo.getLong("Manat");
                    List<Component> list = new java.util.ArrayList<>();
                    getEUtTooltip(list, EUt, recipeInfo.getBoolean("isSteam"), recipeInfo.contains("voltage") ? recipeInfo.getLong("voltage") : -1);
                    tooltip.addAll(list);

                    if (Manat != 0) {
                        boolean isInput = Manat > 0;
                        MutableComponent text = Component.literal(FormattingUtil.formatNumbers(Math.abs(Manat))).withStyle(ChatFormatting.AQUA)
                                .append(Component.literal(" Mana/t").withStyle(ChatFormatting.RESET));

                        if (isInput) {
                            tooltip.add(Component.translatable("gtocore.recipe.mana_consumption").append(" ").append(text));
                        } else {
                            tooltip.add(Component.translatable("gtocore.recipe.mana_production").append(" ").append(text));
                        }
                    }
                    if (recipeInfo.contains("Origin")) {
                        long parallel = capData.getLong("parallel");
                        parallel = Math.max(1, parallel);
                        long batchParallel = capData.getLong("batch_parallel");
                        batchParallel = Math.max(1, batchParallel);
                        var origin = recipeInfo.getCompound("Origin");
                        if (!origin.isEmpty()) {
                            var originEUt = origin.getLong("EUt");
                            var originManat = origin.getLong("Manat");
                            double energyEfficiency = 0;
                            if (originEUt != 0 && EUt != 0) {
                                energyEfficiency = (double) EUt * batchParallel / (parallel * originEUt) * 100;
                            }
                            double manaEfficiency = 0;
                            if (originManat != 0 && Manat != 0) {
                                manaEfficiency = (double) Manat * batchParallel / (parallel * originManat) * 100;
                            }
                            if (energyEfficiency != 0) {
                                String key = EUt > 0 ? "gtocore.recipe.efficiency" : "gtocore.recipe.efficiency.o";
                                tooltip.add(Component.translatable(key, Component.literal(
                                        String.format("%s%%", FormattingUtil.formatNumber2Places(Math.abs(energyEfficiency)))).withStyle(ChatFormatting.GOLD)));
                            }
                            if (manaEfficiency != 0) {
                                String key = Manat > 0 ? "gtocore.recipe.mana_efficiency" : "gtocore.recipe.mana_efficiency.o";
                                tooltip.add(Component.translatable(key, Component.literal(
                                        String.format("%s%%", FormattingUtil.formatNumber2Places(Math.abs(manaEfficiency)))).withStyle(ChatFormatting.GOLD)));
                            }
                            if (origin.contains("MaxProgress")) {
                                var originMaxProgress = origin.getInt("MaxProgress");
                                var currentProgress = getCurrentMaxProgress(capData);
                                if (originMaxProgress > 0 && currentProgress > 0) {
                                    double timeCost = currentProgress / (double) batchParallel / (double) originMaxProgress * 100;
                                    tooltip.add(Component.translatable("gtocore.recipe.time_cost_multiplier", Component.literal(
                                            String.format("%s%%", FormattingUtil.formatNumber2Places(timeCost))).withStyle(ChatFormatting.GOLD)));
                                }
                            }
                        }
                    }
                }

            }
        }
        if (capData.contains(OVERCLOCK_COUNT_LIMIT_KEY)) {
            Component limit = Component.literal(String.valueOf(capData.getInt(OVERCLOCK_COUNT_LIMIT_KEY))).withStyle(ChatFormatting.DARK_AQUA);
            if (capData.contains(OVERCLOCK_COUNT_USED_KEY)) {
                Component used = Component.literal(String.valueOf(capData.getInt(OVERCLOCK_COUNT_USED_KEY))).withStyle(ChatFormatting.AQUA);
                tooltip.add(Component.translatable(OVERCLOCK_COUNT, used, limit));
            } else {
                tooltip.add(Component.translatable(OVERCLOCK_COUNT_LIMIT, limit));
            }
        }
    }

    private static boolean hidesReason(CompoundTag data, CompoundTag reason) {
        if (data.getBoolean("hasError")) return true;
        if (reason.getInt(IdleReasonJade.STATUS_KEY) != RecipeLogic.SUSPEND) return false;
        var controllable = data.getCompound(CONTROLLABLE_KEY).getCompound("null");
        return controllable.contains("WorkingEnabled") && !controllable.getBoolean("WorkingEnabled");
    }

    private static int getCurrentMaxProgress(CompoundTag capData) {
        if (capData.contains(GTCEu.id("workable_provider").toString())) {
            var workable = capData.getCompound(GTCEu.id("workable_provider").toString());
            if (workable.contains("null")) {
                var progress = workable.getCompound("null");
                return progress.getInt("MaxProgress");
            }
        }
        return 0;
    }

    @Override
    public void appendServerData(CompoundTag compoundTag, BlockAccessor blockAccessor) {
        if (blockAccessor.getBlockEntity() instanceof MetaMachineBlockEntity machineBlock) {
            if (machineBlock.getLevel() instanceof ServerLevel serverLevel && !serverLevel.getChunkSource().chunkMap.getDistanceManager().shouldForceTicks(PosUtils.getChunkLong(machineBlock.getBlockPos()))) {
                compoundTag.putBoolean("notLoaded", true);
            }
            if (machineBlock.metaMachine instanceof IRecipeLogicMachine recipeLogicMachine) {
                var capability = recipeLogicMachine.getRecipeLogic();
                var reason = new CompoundTag();
                IdleReasonJade.write(reason, capability);
                if (!reason.isEmpty()) {
                    var data = new CompoundTag();
                    data.put("null", reason);
                    compoundTag.put(UID_KEY, data);
                }
                if (capability.isIdle() && capability.getIdleReason() != null) {
                    compoundTag.putString("reason", Component.Serializer.toJson(capability.getIdleReason()));
                } else if (capability.isWaiting()) {
                    if (!capability.getFancyTooltip().isEmpty()) {
                        compoundTag.putString("reason", Component.Serializer.toJson(capability.getFancyTooltip().getFirst()));
                    } else if (capability.getIdleReason() != null) {
                        compoundTag.putString("reason", Component.Serializer.toJson(capability.getIdleReason()));
                    }
                } else {
                    compoundTag.putBoolean("Working", capability.isWorking());
                    var recipeInfo = getRecipeInfo(capability);
                    compoundTag.put("Recipe", recipeInfo);
                }
                if (machineBlock.metaMachine instanceof IOverclockMachine overclockMachine && machineBlock.metaMachine instanceof IWorkableMultiController) {
                    compoundTag.putInt(OVERCLOCK_COUNT_LIMIT_KEY, overclockMachine.getOverclockCountLimit());
                    int ocLevel = -1;
                    if (capability.isWorking()) {
                        if (capability.getLastRecipe() != null) {
                            ocLevel = capability.getLastRecipe().ocLevel;
                        } else if (capability instanceof ICrossRecipeMachine.Logic crossLogic && crossLogic.hasActiveThreads()) {
                            ocLevel = crossLogic.getMaxThreadOcLevel();
                        }
                    }
                    if (ocLevel >= 0) {
                        compoundTag.putInt(OVERCLOCK_COUNT_USED_KEY, ocLevel);
                    }
                }
            }
        }
    }

    private static @NotNull CompoundTag getRecipeInfo(RecipeLogic capability) {
        var recipeInfo = new CompoundTag();
        if (capability instanceof CleanroomLogic cleanroomLogic) {
            if (cleanroomLogic.isWorking()) {
                recipeInfo.putLong("EUt", cleanroomLogic.getEnergyPerTick());
                recipeInfo.putLong("voltage", getVoltage(capability));
            }
            return recipeInfo;
        }
        var machine = capability.getMachine();
        var recipe = capability.getLastRecipe();
        if (recipe != null) {
            long EUt = recipe.eut;
            var Manat = MANATRecipeExtension.getMANAt(recipe);
            boolean isSteam = false;
            if (machine instanceof IDummyEnergyMachine energyMachine && !energyMachine.jade()) {
                EUt = 0;
            } else if (machine instanceof SimpleSteamMachine ssm) {
                EUt = (long) (EUt * ssm.getConversionRate());
                isSteam = true;
            } else if (machine instanceof SteamParallelMultiblockMachine smb) {
                EUt = (long) (EUt * smb.getConversionRate());
                isSteam = true;
            } else if (EUt > 0 && machine instanceof IManaEnergyMachine) {
                Manat += EUt;
                EUt = 0;
            }
            if (isSteam) recipeInfo.putBoolean("isSteam", true);
            if (EUt != 0) recipeInfo.putLong("EUt", EUt);
            if (Manat != 0) recipeInfo.putLong("Manat", Manat);
            recipeInfo.putLong("voltage", getVoltage(capability));

            if (machine instanceof ICustomElectricMachine electricMachine && electricMachine.isActivated()) {
                recipeInfo.putDouble("totalEu", electricMachine.getTotalEu());
                if (electricMachine.isGenerator()) {
                    recipeInfo.putBoolean("isGenerator", true);
                }
            }
            var originRecipe = capability.getLastOriginRecipe();
            if (originRecipe == null && machine instanceof ICrossRecipeMachine c) {
                originRecipe = c.getLastRecipes().stream().findFirst().orElse(null);
            }
            if (originRecipe != null) {
                var originEUt = originRecipe.eut;
                var origin = new CompoundTag();
                if (originEUt != EUt || MANATRecipeExtension.getMANAt(recipe) != MANATRecipeExtension.getMANAt(originRecipe)) {
                    origin.putLong("EUt", originEUt);
                    origin.putLong("Manat", MANATRecipeExtension.getMANAt(originRecipe));
                }
                var maxProgress = originRecipe.duration;
                if (maxProgress > 0) {
                    origin.putInt("MaxProgress", maxProgress);
                }
                recipeInfo.put("Origin", origin);
            }

        } else if (capability instanceof ICrossRecipeMachine.Logic crossLogic && crossLogic.hasActiveThreads()) {
            long voltage = getVoltage(capability);
            if (machine instanceof ICustomElectricMachine electricMachine && electricMachine.isActivated()) {
                double totalEu = electricMachine.getTotalEu();
                if (totalEu > 0) {
                    recipeInfo.putDouble("totalEu", totalEu);
                    if (electricMachine.isGenerator()) {
                        recipeInfo.putBoolean("isGenerator", true);
                    }
                    recipeInfo.putLong("voltage", voltage);
                    return recipeInfo;
                }
            }
            double totalEu = crossLogic.getTotalThreadEUt();
            long totalMana = crossLogic.getTotalThreadMana();
            if (machine instanceof IDummyEnergyMachine energyMachine && !energyMachine.jade()) {
                totalEu = 0;
            } else if (totalEu > 0 && machine instanceof IManaEnergyMachine) {
                totalMana += (long) totalEu;
                totalEu = 0;
            }
            if (totalEu > 0) {
                recipeInfo.putDouble("totalEu", totalEu);
            } else if (totalEu < 0) {
                recipeInfo.putLong("EUt", totalEu < Long.MIN_VALUE ? Long.MIN_VALUE : (long) totalEu);
            }
            if (totalMana != 0) recipeInfo.putLong("Manat", totalMana);
            if (totalEu != 0 || totalMana != 0) recipeInfo.putLong("voltage", voltage);
        }
        return recipeInfo;
    }

    public static void getEUtTooltip(List<Component> tooltip, long EUt, boolean isSteam, long voltage) {
        if (EUt != 0) {
            if (GTOConfig.INSTANCE.client.gtmStyleVoltageDisplay) {
                MutableComponent text;
                boolean isInput = EUt > 0;
                EUt = Math.abs(EUt);
                if (isSteam) {
                    text = Component.literal(FormattingUtil.formatNumbers(EUt)).withStyle(ChatFormatting.GREEN)
                            .append(Component.literal(" mB/t").withStyle(ChatFormatting.RESET));
                    tooltip.add(Component.translatable(isInput ? "gtceu.top.energy_consumption" : "gtceu.top.energy_production")
                            .append(" ")
                            .append(text));
                } else {
                    text = formatEnergyLine(!isInput, EUt, voltage);
                    tooltip.add(text);
                }
            } else {
                getEUtTooltipLegacy(tooltip, EUt, isSteam);
            }
        }
    }

    private static MutableComponent formatEnergyLine(boolean isGenerator, double EUt, long voltage) {
        if (voltage <= 0) {
            voltage = (long) EUt;
        }
        byte tier = GTUtil.getOCTierByVoltage(voltage);
        if (EUt / GTValues.VEX[tier] < 0.125) {
            tier = GTUtil.getOCTierByVoltage((long) EUt);
        }
        return Component.translatable(isGenerator ? ENERGY_PRODUCTION : ENERGY_CONSUMPTION,
                ElectricText.flow(EUt / GTValues.VEX[tier], getTierText(tier)).withStyle(ChatFormatting.RED),
                ElectricText.power(EUt).withStyle(ChatFormatting.WHITE));
    }

    public static MutableComponent energyRate(double eut) {
        byte tier = GTUtil.getOCTierByVoltage(eut > Long.MAX_VALUE ? Long.MAX_VALUE : (long) eut);
        return ElectricText.power(eut).withStyle(ChatFormatting.RED)
                .append(Component.literal(" (").withStyle(ChatFormatting.GREEN))
                .append(ElectricText.flow(eut / GTValues.VEX[tier], getTierText(tier)))
                .append(Component.literal(")").withStyle(ChatFormatting.GREEN));
    }

    public static MutableComponent getTierText(byte tier) {
        if (tier < GTValues.TIER_COUNT) {
            return Component.literal(GTValues.VNF[tier])
                    .withStyle(style -> style.withColor(GTValues.VC[tier]));
        }
        int speed = tier - 14;
        return Component.literal("MAX")
                .withStyle(style -> style.withColor(TooltipHelper.rainbowColor(speed)))
                .append(Component.literal("+")
                        .withStyle(style -> style.withColor(GTValues.VC[Math.min(14, speed)]))
                        .append(Component.literal(FormattingUtil.formatNumbers(tier - 14)))
                        .withStyle(style -> style.withColor(GTValues.VC[Math.min(14, speed)])));
    }

    public static long getVoltage(RecipeLogic capability) {
        long voltage = -1;
        if (capability.machine instanceof SimpleTieredMachine machine) {
            voltage = GTValues.VEX[machine.getTier()];
        } else if (capability.machine instanceof SimpleGeneratorMachine machine) {
            voltage = GTValues.VEX[machine.getTier()];
        } else if (capability.machine instanceof WorkableElectricMultiblockMachine machine) {
            var handlers = machine.getCapabilitiesFlat(IO.IN, IEnergyContainer.class);
            if (handlers.length == 0) {
                handlers = machine.getCapabilitiesFlat(IO.OUT, IEnergyContainer.class);
            }
            for (var handler : handlers) {
                voltage = Math.max(voltage, Math.max(handler.getInputVoltage(), handler.getOutputVoltage()));
            }
        }
        return voltage;
    }

    private static Component wailaLineLegacy(CompoundTag recipeInfo, double totalEu) {
        return Component.translatable(recipeInfo.getBoolean("isGenerator") ? "gtceu.top.energy_production" : "gtceu.top.energy_consumption").append(" ").append(energyRate(totalEu));
    }

    private static void getEUtTooltipLegacy(List<Component> tooltip, long EUt, boolean isSteam) {
        MutableComponent text;
        boolean isInput = EUt > 0;
        EUt = Math.abs(EUt);
        if (isSteam) {
            text = Component.literal(FormattingUtil.formatNumbers(EUt)).withStyle(ChatFormatting.GREEN)
                    .append(Component.literal(" mB/t").withStyle(ChatFormatting.RESET));
        } else {
            text = energyRate(EUt);
        }

        if (isInput) {
            tooltip.add(Component.translatable("gtceu.top.energy_consumption").append(" ").append(text));
        } else {
            tooltip.add(Component.translatable("gtceu.top.energy_production").append(" ").append(text));
        }
    }
}

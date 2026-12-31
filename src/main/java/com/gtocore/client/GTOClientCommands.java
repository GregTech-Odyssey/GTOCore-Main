package com.gtocore.client;

import com.gtocore.client.website.BugReportClient;
import com.gtocore.client.website.WebsiteConsent;
import com.gtocore.common.forge.MemoryLeakMonitor;
import com.gtocore.common.quest.hot.QuestHotConfig;

import com.gtolib.GTOCore;
import com.gtolib.api.rule.RuleManager;
import com.gtolib.api.rule.client.RulesScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.mojang.brigadier.CommandDispatcher;
import org.embeddedt.modernfix.spark.SparkLaunchProfiler;

@OnlyIn(Dist.CLIENT)
public final class GTOClientCommands {

    public static void init(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bug").executes(ctx -> {
            Minecraft.getInstance().tell(BugReportClient::run);
            return 1;
        }));
        dispatcher.register(Commands.literal(GTOCore.MOD_ID + "c")
                .then(Commands.literal("leak")
                        .executes(ctx -> {
                            var snap = MemoryLeakMonitor.snapshot();
                            MemoryLeakMonitor.logDetailedReport("manual /gtocorec leak", snap);
                            for (var line : MemoryLeakMonitor.buildReport(snap, "/gtocorec", true, true)) {
                                ctx.getSource().sendSystemMessage(line);
                            }
                            return 1;
                        })
                        .then(Commands.literal("gc").executes(ctx -> {
                            MemoryLeakMonitor.runGcAndReportAsync(ctx.getSource(), "/gtocorec", true, Minecraft.getInstance()::execute);
                            return 1;
                        }))
                        .then(Commands.literal("dump").executes(ctx -> {
                            MemoryLeakMonitor.dumpHeapAsync(ctx.getSource(), Minecraft.getInstance()::execute);
                            return 1;
                        })))
                .then(Commands.literal("spark").then(Commands.literal("start").executes(ctx -> {
                    SparkLaunchProfiler.start("all");
                    return 1;
                })).then(Commands.literal("stop").executes(ctx -> {
                    SparkLaunchProfiler.stop("all");
                    return 1;
                })))
                .then(Commands.literal("multiblock").then(
                        Commands.literal("on").executes((ctx) -> {
                            ClientCache.machineNotFormedHighlight = true;
                            return 1;
                        })).then(
                                Commands.literal("off").executes((ctx) -> {
                                    ClientCache.machineNotFormedHighlight = false;
                                    return 1;
                                })))
                .then(Commands.literal("guides").executes((ctx) -> {
                    WebsiteConsent.open(null);
                    return 1;
                }))
                .then(Commands.literal("website").executes((ctx) -> {
                    WebsiteConsent.open(null);
                    return 1;
                }))
                .then(Commands.literal("rules").executes((ctx) -> {
                    Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(RulesScreen.view(null, RuleManager.current())));
                    return 1;
                }))
                .then(Commands.literal("questreload").requires(source -> QuestHotConfig.enabled() && QuestHotReload.isEnabled()).executes((ctx) -> {
                    QuestHotReload.reloadAll();
                    return 1;
                })));
    }
}

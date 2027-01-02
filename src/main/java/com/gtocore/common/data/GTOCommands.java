package com.gtocore.common.data;

import com.gtocore.api.research.ResarchTagCommands;
import com.gtocore.api.research.techtree.TechTreeCommands;
import com.gtocore.common.forge.ForgeCommonEvent;
import com.gtocore.common.forge.MemoryLeakMonitor;
import com.gtocore.common.forge.ServerLangHook;
import com.gtocore.common.machine.noenergy.game.GameLeaderboardBrowser;
import com.gtocore.common.saved.DysonSphereSavaedData;
import com.gtocore.common.saved.VoidWorldTimeSavedData;

import com.gtolib.GTOCore;
import com.gtolib.api.data.Dimension;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.dimension.DimensionCommands;
import com.gtolib.api.misc.PlanetManagement;
import com.gtolib.api.rule.RuleManager;
import com.gtolib.api.scope.GTOScopes;
import com.gtolib.api.weather.WeatherCommands;
import com.gtolib.quest.QuestCommands;
import com.gtolib.utils.GTOUtils;
import com.gtolib.utils.RLUtils;
import com.gtolib.utils.RegistriesUtils;
import com.gtolib.utils.StringConverter;

import com.gregtechceu.gtceu.api.recipe.content.KeyIngredient;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fml.loading.FMLEnvironment;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;

import com.glodblock.github.extendedae.common.EPPItemAndBlock;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import org.embeddedt.modernfix.spark.SparkLaunchProfiler;

public final class GTOCommands {

    public static void init(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = Commands.literal(GTOCore.MOD_ID)
                .then(DimensionCommands.create())
                .then(WeatherCommands.create())
                .then(Commands.literal("gc").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal("Start garbage cleanup"), false);
                    GTOUtils.gc();
                    return 1;
                }))
                .then(Commands.literal("leak")
                        .executes(ctx -> {
                            boolean privileged = MemoryLeakMonitor.canDumpOnServer(ctx.getSource());
                            var snap = MemoryLeakMonitor.snapshot();
                            if (privileged) {
                                MemoryLeakMonitor.logDetailedReport("manual /gtocore leak", snap);
                            }
                            for (var line : MemoryLeakMonitor.buildReport(snap, "/gtocore", privileged, privileged)) {
                                ctx.getSource().sendSystemMessage(line);
                            }
                            return 1;
                        })
                        .then(Commands.literal("gc")
                                .requires(MemoryLeakMonitor::canDumpOnServer)
                                .executes(ctx -> {
                                    MemoryLeakMonitor.runGcAndReportAsync(ctx.getSource(), "/gtocore", true, ctx.getSource().getServer()::execute);
                                    return 1;
                                }))
                        .then(Commands.literal("dump")
                                .requires(MemoryLeakMonitor::canDumpOnServer)
                                .executes(ctx -> {
                                    MemoryLeakMonitor.dumpHeapAsync(ctx.getSource(), ctx.getSource().getServer()::execute);
                                    return 1;
                                })))
                .then(Commands.literal("spark").then(Commands.literal("start").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal("Started profiling"), false);
                    SparkLaunchProfiler.start("all");
                    return 1;
                })).then(Commands.literal("stop").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal("Stopped profiling"), false);
                    SparkLaunchProfiler.stop("all");
                    return 1;
                })))
                .then(Commands.literal("space")
                        .then(StarMapCommand.create())
                        .then(Commands.literal("planet").then(Commands.literal("unlock").requires(source -> source.hasPermission(2)).then(Commands.argument("player", EntityArgument.player()).then(Commands.argument("id", StringArgumentType.greedyString()).suggests((context, builder) -> SharedSuggestionProvider.suggest(Dimension.all().stream().filter(Dimension::isWithinGalaxy).map(Dimension::getLocation).map(ResourceLocation::toString), builder)).executes(ctx -> {
                            ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
                            var id = GTODimensions.getDimensionKey(RLUtils.parse(StringArgumentType.getString(ctx, "id")));
                            PlanetManagement.unlock(player.getUUID(), id);
                            ctx.getSource().sendSuccess(() -> Component.translatable(PlanetManagement.isUnlocked(player, id) ? "gtocore.unlocked" : "gtocore.ununlocked"), false);
                            return 1;
                        })))))
                        .then(Commands.literal("dyson").then(Commands.literal("info").executes(ctx -> {
                            DysonSphereSavaedData.INSTANCE.getDysonLaunchData().forEach((g, p) -> ctx.getSource().sendSuccess(() -> Component.literal("\nGalaxy: ")
                                    .append(g.getName())
                                    .append("\nCount: " + p)
                                    .append("\nDamage: " + DysonSphereSavaedData.INSTANCE.getDysonDamageData().getOrDefault(g, 0))
                                    .append("\nIn use: " + DysonSphereSavaedData.INSTANCE.getDysonUse().getOrDefault(g, false)), false));
                            return 1;
                        })).then(Commands.literal("clean").requires(source -> source.hasPermission(2)).executes(ctx -> {
                            DysonSphereSavaedData.INSTANCE.getDysonLaunchData().clear();
                            DysonSphereSavaedData.INSTANCE.getDysonDamageData().clear();
                            DysonSphereSavaedData.INSTANCE.getDysonUse().clear();
                            DysonSphereSavaedData.INSTANCE.setDirty();
                            return 1;
                        })).then(Commands.literal("add").requires(source -> source.hasPermission(2)).then(Commands.argument("count", IntegerArgumentType.integer(1)).executes(ctx -> {
                            var galaxy = GTODimensions.getGalaxy(ctx.getSource().getLevel().dimension());
                            DysonSphereSavaedData.INSTANCE.getDysonLaunchData().addTo(galaxy, IntegerArgumentType.getInteger(ctx, "count"));
                            DysonSphereSavaedData.INSTANCE.setDirty();
                            return 1;
                        })))))
                .then(Commands.literal("void")
                        .executes(GTOCommands::toggleVoidWorldTime)
                        .then(Commands.literal("time")
                                .requires(source -> source.getEntity() instanceof ServerPlayer)
                                .executes(GTOCommands::toggleVoidWorldTime)
                                .then(Commands.literal("toggle").executes(GTOCommands::toggleVoidWorldTime))))
                .then(Commands.literal("hand").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayer();
                    if (player != null) {
                        hand(player);
                    }
                    return 1;
                }))
                .then(Commands.literal("givecell").requires(ctx -> ctx.hasPermission(2))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayer();
                            if (player != null) {
                                giveCell(player);
                            }
                            return 1;
                        }))
                .then(Commands.literal("serverLang").requires(ctx -> ctx.hasPermission(2))
                        .then(Commands.argument("lang_code", StringArgumentType.word()).executes(ctx -> {
                            String lang = StringArgumentType.getString(ctx, "lang_code");
                            ctx.getSource().sendSuccess(() -> Component.literal("Reloaded server language: " + lang), false);
                            ServerLangHook.set(ctx.getSource().getServer(), lang);
                            return 1;
                        })))
                .then(Commands.literal("rules").executes(ctx -> {
                    var lines = RuleManager.summary(RuleManager.current());
                    for (var line : lines) ctx.getSource().sendSuccess(() -> line, false);
                    return lines.size();
                }))
                .then(GTOScopes.command())
                .then(TechTreeCommands.register())
                .then(GameLeaderboardBrowser.register())
                .then(ResarchTagCommands.register())
                .then(ResarchTagCommands.registerScan());
        if (!FMLEnvironment.production) root.then(GridDemoCommand.create());
        dispatcher.register(root);
        QuestCommands.register(dispatcher);
    }

    private static int toggleVoidWorldTime(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx) {
        // 只允许身处虚空世界的玩家切换当前虚空世界的时间锁定状态。
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player) || !GTODimensions.isVoid(player.serverLevel().dimension())) {
            ctx.getSource().sendFailure(Component.translatable("gtocore.lang.void_world_time_only_in_void"));
            return 0;
        }
        boolean fixed = VoidWorldTimeSavedData.INSTANCE.toggleFixedTime();
        ForgeCommonEvent.syncVoidWorldTime(ctx.getSource().getServer());
        if (fixed) {
            ctx.getSource().sendSuccess(() -> Component.translatable("gtocore.lang.void_world_time_locked"), false);
        } else {
            ctx.getSource().sendSuccess(() -> Component.translatable("gtocore.lang.void_world_time_unlocked"), false);
        }
        return 1;
    }

    private static void giveCell(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            return;
        }
        GenericStack contained = ContainerItemStrategies.getContainedStack(stack);
        AEKey key = contained == null ? AEItemKey.of(stack) : contained.what();
        ItemStack cell = EPPItemAndBlock.INFINITY_CELL.getRecordCell(key);
        if (!player.getInventory().add(cell)) {
            player.drop(cell, false);
        }
        player.sendSystemMessage(Component.literal("Given an Infinity Cell containing: ").append(Component.literal(key.getId().toString()).withStyle(ChatFormatting.GREEN)));
    }

    private static Component copy(Component c) {
        return Component.literal("- ")
                .withStyle(ChatFormatting.GRAY)
                .withStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, c.getString())))
                .withStyle(Style.EMPTY.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Click to copy"))))
                .append(c);
    }

    private static void hand(ServerPlayer player) {
        player.sendSystemMessage(Component.literal("Item in hand:"));
        ItemStack stack = player.getMainHandItem();
        String s = stack.isEmpty() ? null : StringConverter.fromItem(KeyIngredient.of(stack), stack.getCount(), 1);
        if (s != null) {
            player.sendSystemMessage(copy(Component.literal(s).withStyle(ChatFormatting.DARK_BLUE)));
        }
        player.sendSystemMessage(copy(Component.literal(RegistriesUtils.getId(stack)).withStyle(ChatFormatting.GREEN)));
        if (stack.hasTag())
            player.sendSystemMessage(copy(Component.literal(stack.getTag().toString()).withStyle(ChatFormatting.AQUA)));
        for (TagKey<Item> tag : stack.getItemHolder().tags().toList()) {
            player.sendSystemMessage(copy(Component.literal(tag.location().toString()).withStyle((ChatFormatting.YELLOW))));
        }
        if (stack.getItem() instanceof BucketItem bucketItem) {
            player.sendSystemMessage(Component.literal("Held fluid:"));
            Fluid fluid = bucketItem.getFluid();
            String f = fluid == Fluids.EMPTY ? null : StringConverter.fromFluid(KeyIngredient.fluid(fluid), 1000, false);
            if (f != null) {
                player.sendSystemMessage(copy(Component.literal(f).withStyle(ChatFormatting.AQUA)));
            }
            player.sendSystemMessage(copy(Component.literal(fluid.builtInRegistryHolder().key().location().toString()).withStyle(ChatFormatting.GREEN)));
        }
    }
}

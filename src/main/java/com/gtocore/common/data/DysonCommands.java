package com.gtocore.common.data;

import com.gtocore.common.saved.DysonSphereSavaedData;
import com.gtocore.common.saved.DysonSphereSavaedData.Sphere;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.data.Galaxy;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;

@DataGeneratorScanned
final class DysonCommands {

    @RegisterLanguage(cn = "%s 所在队伍的戴森球", en = "Dyson spheres for %s's team")
    private static final String TEAM = "gtocore.command.dyson.team";
    @RegisterLanguage(cn = "%s（%s）  模块 %s  损伤 %s%%  %s", en = "%s (%s)  Modules %s  Damage %s%%  %s")
    private static final String STATUS = "gtocore.command.dyson.status";
    @RegisterLanguage(cn = "已收起", en = "Folded")
    private static final String FOLDED = "gtocore.command.dyson.folded";
    @RegisterLanguage(cn = "已展开", en = "Deployed")
    private static final String DEPLOYED = "gtocore.command.dyson.deployed";
    @RegisterLanguage(cn = "未启用", en = "Inactive")
    private static final String INACTIVE = "gtocore.command.dyson.inactive";
    @RegisterLanguage(cn = "未建设", en = "Not built")
    private static final String EMPTY = "gtocore.command.dyson.empty";
    @RegisterLanguage(cn = "未认领的旧存档进度。用 /gtocore space dyson assign <星系> 为本队认领", en = "Unclaimed progress. Use /gtocore space dyson assign <system> to claim it for your team")
    private static final String LEGACY = "gtocore.command.dyson.legacy";
    @RegisterLanguage(cn = "已解散队伍 %s（点击填写恢复命令）", en = "Disbanded team %s (click to prepare the restore command)")
    private static final String ARCHIVED = "gtocore.command.dyson.archived";
    @RegisterLanguage(cn = "请指定有效星系", en = "Specify a valid star system")
    private static final String INVALID_GALAXY = "gtocore.command.dyson.invalid_galaxy";
    @RegisterLanguage(cn = "本队在该星系还没有戴森球模块", en = "Your team has no Dyson sphere modules in this system")
    private static final String NO_MODULES = "gtocore.command.dyson.no_modules";
    @RegisterLanguage(cn = "模块数量不足，当前只有 %s 个", en = "Only %s modules are available")
    private static final String INSUFFICIENT = "gtocore.command.dyson.insufficient";
    @RegisterLanguage(cn = "该星系最多还能添加 %s 个模块", en = "You can add at most %s more modules in this system")
    private static final String CAPACITY = "gtocore.command.dyson.capacity";
    @RegisterLanguage(cn = "该星系没有可认领的旧进度，或目标队伍已有进度", en = "No unclaimed progress in this system or the target team already has progress")
    private static final String ASSIGN_FAILED = "gtocore.command.dyson.assign_failed";
    @RegisterLanguage(cn = "该星系没有可恢复的队伍归档，或目标队伍已有进度", en = "No matching team archive in this system or the target team already has progress")
    private static final String RESTORE_FAILED = "gtocore.command.dyson.restore_failed";

    private DysonCommands() {}

    static LiteralArgumentBuilder<CommandSourceStack> create() {
        return Commands.literal("dyson")
                .then(Commands.literal("info")
                        .executes(ctx -> info(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.literal("player").requires(source -> source.hasPermission(2))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> info(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("legacy").requires(DysonCommands::canAssign)
                                .executes(ctx -> legacy(ctx.getSource()))))
                .then(Commands.literal("fold").then(galaxy().executes(ctx -> fold(ctx, null, true))))
                .then(Commands.literal("unfold").then(galaxy().executes(ctx -> fold(ctx, null, false))))
                .then(Commands.literal("personal")
                        .then(personal(Commands.literal("info"), (ctx, owner) -> info(ctx.getSource(), owner.getId(), Component.translatable("gtceu.dyson_sphere").append(" · ").append(owner.getName()))))
                        .then(Commands.literal("fold").then(personal(galaxy(), (ctx, owner) -> fold(ctx, owner.getId(), true))))
                        .then(Commands.literal("unfold").then(personal(galaxy(), (ctx, owner) -> fold(ctx, owner.getId(), false)))))
                .then(Commands.literal("add").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, StarMapDysonSync.COMPLETE))
                                .executes(ctx -> {
                                    var source = ctx.getSource();
                                    var dimension = source.getLevel().dimension();
                                    var galaxy = GTODimensions.isOverworld(dimension) ? Galaxy.SOLAR : GTODimensions.getGalaxy(dimension);
                                    if (galaxy == null) return fail(source, INVALID_GALAXY);
                                    return adjust(source, source.getPlayerOrException(), galaxy, IntegerArgumentType.getInteger(ctx, "count"));
                                }))
                        .then(adjustment(1)))
                .then(Commands.literal("remove").requires(source -> source.hasPermission(2)).then(adjustment(-1)))
                .then(Commands.literal("assign").requires(DysonCommands::canAssign)
                        .then(galaxy().executes(ctx -> transfer(ctx.getSource(), galaxy(ctx), ctx.getSource().getPlayerOrException(), null))
                                .then(Commands.argument("player", EntityArgument.player()).requires(source -> source.hasPermission(2))
                                        .executes(ctx -> transfer(ctx.getSource(), galaxy(ctx), EntityArgument.getPlayer(ctx, "player"), null)))))
                .then(Commands.literal("restore").requires(DysonCommands::canAssign)
                        .then(galaxy().then(Commands.argument("archive", UuidArgument.uuid())
                                .executes(ctx -> transfer(ctx.getSource(), galaxy(ctx), ctx.getSource().getPlayerOrException(), UuidArgument.getUuid(ctx, "archive")))
                                .then(Commands.argument("player", EntityArgument.player()).requires(source -> source.hasPermission(2))
                                        .executes(ctx -> transfer(ctx.getSource(), galaxy(ctx), EntityArgument.getPlayer(ctx, "player"), UuidArgument.getUuid(ctx, "archive")))))));
    }

    @FunctionalInterface
    private interface PersonalCommand {

        int run(CommandContext<CommandSourceStack> ctx, GameProfile owner) throws CommandSyntaxException;
    }

    // 个人进度始终按玩家 UUID 保存，入队前开工的发射也会在此结算。管理员可按名字管理离线玩家。
    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T personal(T node, PersonalCommand command) {
        return node.executes(ctx -> command.run(ctx, ctx.getSource().getPlayerOrException().getGameProfile()))
                .then(Commands.argument("player", GameProfileArgument.gameProfile()).requires(source -> source.hasPermission(2))
                        .executes(ctx -> {
                            var players = GameProfileArgument.getGameProfiles(ctx, "player");
                            if (players.size() != 1) throw EntityArgument.ERROR_NOT_SINGLE_PLAYER.create();
                            return command.run(ctx, players.iterator().next());
                        }));
    }

    private static boolean canAssign(CommandSourceStack source) {
        var player = source.getPlayer();
        return source.hasPermission(2) || player != null && source.getServer().isSingleplayerOwner(player.getGameProfile());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> galaxy() {
        return Commands.argument("galaxy", StringArgumentType.word()).suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Galaxy.all().stream().filter(g -> g != Galaxy.NONE).map(Galaxy::getName), builder));
    }

    private static Galaxy galaxy(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        var galaxy = Galaxy.get(StringArgumentType.getString(ctx, "galaxy").toUpperCase(Locale.ROOT));
        if (galaxy == null || galaxy == Galaxy.NONE) throw new SimpleCommandExceptionType(Component.translatable(INVALID_GALAXY)).create();
        return galaxy;
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> adjustment(int sign) {
        return galaxy().then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("count", IntegerArgumentType.integer(1, StarMapDysonSync.COMPLETE))
                        .executes(ctx -> adjust(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), galaxy(ctx), sign * IntegerArgumentType.getInteger(ctx, "count")))));
    }

    private static int info(CommandSourceStack source, ServerPlayer player) {
        return info(source, DysonSphereSavaedData.team(player.getUUID()), Component.translatable(TEAM, player.getDisplayName()));
    }

    private static int info(CommandSourceStack source, UUID team, Component title) {
        source.sendSuccess(() -> title, false);
        for (var galaxy : Galaxy.all()) {
            if (galaxy != Galaxy.NONE) report(source, galaxy, DysonSphereSavaedData.find(team, galaxy));
        }
        return 1;
    }

    private static int legacy(CommandSourceStack source) {
        source.sendSuccess(() -> Component.translatable(LEGACY), false);
        for (var galaxy : Galaxy.all()) {
            if (galaxy == Galaxy.NONE) continue;
            report(source, galaxy, DysonSphereSavaedData.legacy(galaxy));
            DysonSphereSavaedData.forEachArchived(galaxy, (id, sphere) -> {
                source.sendSuccess(() -> Component.translatable(ARCHIVED, id.toString())
                        .withStyle(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,
                                "/gtocore space dyson restore " + galaxy.getName() + " " + id))),
                        false);
                report(source, galaxy, sphere);
            });
        }
        return 1;
    }

    private static int fold(CommandContext<CommandSourceStack> ctx, @Nullable UUID personalOwner, boolean folded) throws CommandSyntaxException {
        var source = ctx.getSource();
        var galaxy = galaxy(ctx);
        var owner = personalOwner == null ? DysonSphereSavaedData.team(source.getPlayerOrException().getUUID()) : personalOwner;
        var sphere = DysonSphereSavaedData.find(owner, galaxy);
        if (sphere == null || sphere.count() == 0) return fail(source, personalOwner == null ? NO_MODULES : EMPTY);
        if (sphere.inUse()) return fail(source, "gtocore.issue.dyson_sphere_in_use");
        sphere.setFolded(folded);
        report(source, galaxy, sphere);
        return 1;
    }

    private static int adjust(CommandSourceStack source, ServerPlayer player, Galaxy galaxy, int delta) {
        UUID team = DysonSphereSavaedData.team(player.getUUID());
        var sphere = DysonSphereSavaedData.find(team, galaxy);
        if (sphere != null && sphere.inUse()) return fail(source, "gtocore.issue.dyson_sphere_in_use");
        int count = sphere == null ? 0 : sphere.count();
        if (delta < -count) return fail(source, INSUFFICIENT, count);
        int capacity = Math.max(0, StarMapDysonSync.COMPLETE - count);
        if (delta > capacity) return fail(source, CAPACITY, capacity);
        if (sphere == null) sphere = DysonSphereSavaedData.getOrCreate(team, galaxy);
        int remaining = count + delta;
        sphere.setData(remaining, remaining == 0 ? 0 : sphere.damage());
        if (remaining == 0) sphere.setFolded(false);
        source.sendSuccess(() -> Component.translatable(TEAM, player.getDisplayName()), false);
        report(source, galaxy, sphere);
        return 1;
    }

    private static int transfer(CommandSourceStack source, Galaxy galaxy, ServerPlayer player, @Nullable UUID archive) {
        UUID team = DysonSphereSavaedData.team(player.getUUID());
        if (archive == null) {
            if (!DysonSphereSavaedData.assign(galaxy, team)) return fail(source, ASSIGN_FAILED);
        } else if (!DysonSphereSavaedData.restore(galaxy, archive, team)) {
            return fail(source, RESTORE_FAILED);
        }
        source.sendSuccess(() -> Component.translatable(TEAM, player.getDisplayName()), false);
        report(source, galaxy, DysonSphereSavaedData.find(team, galaxy));
        return 1;
    }

    private static void report(CommandSourceStack source, Galaxy galaxy, @Nullable Sphere sphere) {
        int count = sphere == null ? 0 : sphere.count();
        String state;
        if (sphere == null || count == 0) state = EMPTY;
        else if (sphere.inUse()) state = "gtocore.issue.dyson_sphere_in_use";
        else if (sphere.folded()) state = FOLDED;
        else state = sphere.archived() ? INACTIVE : DEPLOYED;
        source.sendSuccess(() -> Component.translatable(STATUS, Component.translatable(galaxy.getTranslationKey()), galaxy.getName(),
                count, sphere == null ? 0 : sphere.damage(), Component.translatable(state)), false);
    }

    private static int fail(CommandSourceStack source, String key, Object... args) {
        source.sendFailure(Component.translatable(key, args));
        return 0;
    }
}

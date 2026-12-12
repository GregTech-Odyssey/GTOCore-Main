package com.gtocore.common.forge;

import com.gtolib.GTOCore;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.loading.FMLPaths;

import com.sun.management.HotSpotDiagnosticMXBean;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * 内存泄漏监控与开发者诊断工具（替代 AllTheLeaks 的 MemoryMonitor）。
 * 仅通过 ReferenceQueue 排空判定对象是否被回收，绝不调用 WeakReference#get()，
 * 避免 ZGC 读屏障导致被追踪对象被意外保活，也不产生死弱引用堆积。
 */
public final class MemoryLeakMonitor {

    public enum Category {
        SERVER,
        LEVEL,
        PLAYER,
        CHUNK
    }

    private static final class TrackedRef extends WeakReference<Object> {

        final Category category;
        final String label;
        final long trackedAtMs;
        final long gcCountAtTrack;

        TrackedRef(Object referent, ReferenceQueue<Object> queue, Category category, String label, long nowMs, long gcCount) {
            super(referent, queue);
            this.category = category;
            this.label = label;
            this.trackedAtMs = nowMs;
            this.gcCountAtTrack = gcCount;
        }
    }

    public static final class LeakedGroup {

        public final Category category;
        public final String label;
        public int count;
        public long maxAgeSec;
        public long maxSurvivedGc;

        LeakedGroup(Category category, String label) {
            this.category = category;
            this.label = label;
        }
    }

    public record Snapshot(long minPostGcMb, long postGcUsedMb, long maxMb, int percent, int pendingCount,
                           int leakedServers, int leakedLevels, int leakedPlayers, int leakedChunks,
                           List<LeakedGroup> groups) {

        public boolean hasConfirmedLeak() {
            return leakedServers > 0 || leakedLevels > 0 || leakedPlayers > 0 || leakedChunks >= CHUNK_LEAK_THRESHOLD;
        }

        public boolean isHighMemory() {
            return postGcUsedMb > 0 && percent >= HIGH_MEMORY_PERCENT;
        }
    }

    private static final int SAMPLE_INTERVAL_TICKS = 20;
    private static final int CHECK_INTERVAL_SAMPLES = 5; // 每 5 秒检查一次告警条件
    private static final long GRACE_PERIOD_MS = 60_000L;
    private static final long MIN_GC_CYCLES = 2L;
    private static final int CHUNK_LEAK_THRESHOLD = 64;
    private static final int HIGH_MEMORY_PERCENT = 85;
    private static final long WARN_COOLDOWN_MS = 300_000L; // 5 分钟冷却，避免刷屏
    private static final int CHAT_GROUP_LIMIT = 6;
    private static final DateTimeFormatter DUMP_TIME_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private static final ReferenceQueue<Object> QUEUE = new ReferenceQueue<>();
    private static final ReferenceOpenHashSet<TrackedRef> TRACKED = new ReferenceOpenHashSet<>();
    private static final List<GarbageCollectorMXBean> GC_BEANS = ManagementFactory.getGarbageCollectorMXBeans();
    private static final String GC_NAMES = buildGcNames();
    private static final long MAX_MEMORY_BYTES = Runtime.getRuntime().maxMemory();

    private static final AtomicInteger LEVEL_UNLOADS = new AtomicInteger();
    private static final AtomicInteger PLAYER_CLONES = new AtomicInteger();
    private static final AtomicInteger PLAYER_LOGOUTS = new AtomicInteger();
    private static final AtomicInteger SERVER_STOPS = new AtomicInteger();
    private static final AtomicBoolean DUMPING = new AtomicBoolean();

    private static long prevUsedBytes;
    private static long minPostGcUsedBytes;
    private static long lastPostGcUsedBytes;
    private static int serverTickCounter;
    private static int serverSampleCounter;
    private static int clientTickCounter;
    private static int clientSampleCounter;
    private static long lastWarnAtMs;

    private MemoryLeakMonitor() {}

    public static void init() {
        IEventBus forgeBus = MinecraftForge.EVENT_BUS;
        forgeBus.addListener(MemoryLeakMonitor::onServerStopping);
        forgeBus.addListener(MemoryLeakMonitor::onLevelUnload);
        forgeBus.addListener(MemoryLeakMonitor::onChunkUnload);
        forgeBus.addListener(MemoryLeakMonitor::onPlayerClone);
        forgeBus.addListener(MemoryLeakMonitor::onPlayerLogout);
        forgeBus.addListener(MemoryLeakMonitor::onServerTick);
    }

    public static void track(Category category, Object target, String label) {
        if (target == null) return;
        long now = System.currentTimeMillis();
        long gc = totalGcCount();
        synchronized (TRACKED) {
            drainQueueLocked();
            TRACKED.add(new TrackedRef(target, QUEUE, category, label, now, gc));
        }
    }

    public static void trackClientPlayerClone(Player oldPlayer) {
        PLAYER_CLONES.incrementAndGet();
        track(Category.PLAYER, oldPlayer, playerLabel(oldPlayer));
    }

    public static void trackClientPlayerLogout(Player player) {
        PLAYER_LOGOUTS.incrementAndGet();
        track(Category.PLAYER, player, playerLabel(player));
    }

    public static void trackRemotePlayerLeave(Player player) {
        track(Category.PLAYER, player, playerLabel(player));
    }

    public static Snapshot snapshot() {
        long now = System.currentTimeMillis();
        long gc = totalGcCount();
        int servers = 0;
        int levels = 0;
        int players = 0;
        int chunks = 0;
        int pending;
        Object2ObjectOpenHashMap<String, LeakedGroup> map = new Object2ObjectOpenHashMap<>();
        synchronized (TRACKED) {
            drainQueueLocked();
            pending = TRACKED.size();
            for (TrackedRef ref : TRACKED) {
                long ageMs = now - ref.trackedAtMs;
                long survivedGc = gc - ref.gcCountAtTrack;
                if (ageMs < GRACE_PERIOD_MS || survivedGc < MIN_GC_CYCLES) continue;
                switch (ref.category) {
                    case SERVER -> servers++;
                    case LEVEL -> levels++;
                    case PLAYER -> players++;
                    case CHUNK -> chunks++;
                }
                LeakedGroup group = map.get(ref.label);
                if (group == null) {
                    group = new LeakedGroup(ref.category, ref.label);
                    map.put(ref.label, group);
                }
                group.count++;
                long ageSec = ageMs / 1000L;
                if (ageSec > group.maxAgeSec) group.maxAgeSec = ageSec;
                if (survivedGc > group.maxSurvivedGc) group.maxSurvivedGc = survivedGc;
            }
        }
        List<LeakedGroup> groups = new ArrayList<>(map.values());
        groups.sort(Comparator.comparingInt((LeakedGroup g) -> g.category.ordinal())
                .thenComparingInt((LeakedGroup g) -> -g.count));
        long minMb = minPostGcUsedBytes >> 20;
        long postGcMb = lastPostGcUsedBytes >> 20;
        long maxMb = MAX_MEMORY_BYTES >> 20;
        int percent = maxMb > 0 ? (int) ((postGcMb * 100L) / maxMb) : 0;
        return new Snapshot(minMb, postGcMb, maxMb, percent, pending, servers, levels, players, chunks, groups);
    }

    public static List<Component> buildReport(Snapshot snap, String cmdPrefix, boolean allowDump) {
        List<Component> lines = new ArrayList<>(10);
        if (snap.postGcUsedMb() > 0) {
            long delta = snap.postGcUsedMb() - snap.minPostGcMb();
            String deltaStr = delta >= 0 ? "+" + delta : String.valueOf(delta);
            lines.add(Component.literal("[GTOCore] GC 后内存：" + snap.postGcUsedMb() + " / " + snap.maxMb() + " MB（" +
                    snap.percent() + "%，基线 " + snap.minPostGcMb() + " MB，变化 " + deltaStr + " MB）")
                    .withStyle(snap.isHighMemory() ? ChatFormatting.RED : ChatFormatting.GREEN));
        } else {
            long curMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20;
            lines.add(Component.literal("[GTOCore] 当前内存：" + curMb + " / " + snap.maxMb() + " MB（等待首次 GC 采样）")
                    .withStyle(ChatFormatting.YELLOW));
        }
        lines.add(Component.literal("[GTOCore] GC：" + GC_NAMES + " | 待回收追踪：" + snap.pendingCount() +
                " | 事件：卸载维度 " + LEVEL_UNLOADS.get() + " / 克隆 " + PLAYER_CLONES.get() +
                " / 登出 " + PLAYER_LOGOUTS.get() + " / 停服 " + SERVER_STOPS.get())
                .withStyle(ChatFormatting.GRAY));

        if (snap.hasConfirmedLeak()) {
            lines.add(Component.literal("[GTOCore] 检测到疑似内存泄漏（存活 >=60s 且经历 >=2 次 GC）：").withStyle(ChatFormatting.RED));
            int shown = Math.min(CHAT_GROUP_LIMIT, snap.groups().size());
            for (int i = 0; i < shown; i++) {
                LeakedGroup g = snap.groups().get(i);
                lines.add(Component.literal("  - " + g.label + " ×" + g.count + "（最长 " + formatDuration(g.maxAgeSec) + "，经历 " + g.maxSurvivedGc + " 次 GC）")
                        .withStyle(ChatFormatting.GOLD));
            }
            if (snap.groups().size() > shown) {
                lines.add(Component.literal("  ...其余 " + (snap.groups().size() - shown) + " 项已写入 latest.log")
                        .withStyle(ChatFormatting.GRAY));
            }
        } else {
            lines.add(Component.literal("[GTOCore] 未检测到确认的滞留对象。").withStyle(ChatFormatting.GREEN));
        }
        lines.add(buildActionBar(cmdPrefix, allowDump));
        return lines;
    }

    public static void logDetailedReport(String reason, Snapshot snap) {
        StringBuilder sb = new StringBuilder(256);
        sb.append("[LeakMonitor] ").append(reason)
                .append(" | GC=").append(GC_NAMES)
                .append(" | postGC=").append(snap.postGcUsedMb()).append('/').append(snap.maxMb()).append("MB (")
                .append(snap.percent()).append("%, baseline=").append(snap.minPostGcMb()).append("MB)")
                .append(" | pending=").append(snap.pendingCount())
                .append(" | events[levelUnload=").append(LEVEL_UNLOADS.get())
                .append(", playerClone=").append(PLAYER_CLONES.get())
                .append(", playerLogout=").append(PLAYER_LOGOUTS.get())
                .append(", serverStop=").append(SERVER_STOPS.get()).append(']');
        if (!snap.groups().isEmpty()) {
            sb.append("\n  Confirmed retained objects (>=60s & >=2 GC):");
            for (LeakedGroup g : snap.groups()) {
                sb.append("\n  - ").append(g.label)
                        .append(" x").append(g.count)
                        .append(" (maxAge=").append(formatDuration(g.maxAgeSec))
                        .append(", maxSurvivedGC=").append(g.maxSurvivedGc).append(')');
            }
        }
        GTOCore.LOGGER.warn(sb.toString());
    }

    public static boolean canDumpOnServer(CommandSourceStack source) {
        return !source.getServer().isDedicatedServer() || source.hasPermission(2);
    }

    public static void runGcAndReport(CommandSourceStack source, String cmdPrefix, boolean allowDump) {
        source.sendSystemMessage(Component.literal("[GTOCore] 正在触发 GC 并复检滞留对象...").withStyle(ChatFormatting.YELLOW));
        System.gc();
        sampleHeap();
        Snapshot snap = snapshot();
        logDetailedReport("manual " + cmdPrefix + " leak gc", snap);
        for (Component line : buildReport(snap, cmdPrefix, allowDump)) {
            source.sendSystemMessage(line);
        }
    }

    public static void dumpHeapAsync(CommandSourceStack source) {
        if (!DUMPING.compareAndSet(false, true)) {
            source.sendSystemMessage(Component.literal("[GTOCore] 已有堆转储任务正在执行，请稍候。").withStyle(ChatFormatting.YELLOW));
            return;
        }
        Snapshot snap = snapshot();
        logDetailedReport("manual /gtocore leak dump", snap);
        source.sendSystemMessage(Component.literal("[GTOCore] 正在后台导出堆转储（仅存活对象），期间可能短暂卡顿...").withStyle(ChatFormatting.YELLOW));
        Thread t = new Thread(() -> {
            try {
                Path dir = FMLPaths.getOrCreateGameRelativePath(Path.of("heap_dump")).normalize().toAbsolutePath();
                Path file = dir.resolve("gto_leak_" + DUMP_TIME_FMT.format(LocalDateTime.now()) + ".hprof");
                var server = ManagementFactory.getPlatformMBeanServer();
                HotSpotDiagnosticMXBean mxBean = ManagementFactory.newPlatformMXBeanProxy(
                        server, "com.sun.management:type=HotSpotDiagnostic", HotSpotDiagnosticMXBean.class);
                mxBean.dumpHeap(file.toString(), true);
                GTOCore.LOGGER.warn("[LeakMonitor] Heap dump saved to {}", file);
                Component done = Component.literal("[GTOCore] 堆转储已导出：")
                        .withStyle(ChatFormatting.GREEN)
                        .append(Component.literal(file.toString())
                                .withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA)
                                        .withUnderlined(true)
                                        .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, file.toString()))
                                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("点击复制路径")))));
                source.sendSystemMessage(done);
                source.sendSystemMessage(Component.literal("[GTOCore] 请将此文件提供给开发人员。").withStyle(ChatFormatting.YELLOW));
            } catch (Throwable e) {
                GTOCore.LOGGER.error("[LeakMonitor] Failed to dump heap", e);
                source.sendSystemMessage(Component.literal("[GTOCore] 导出堆转储失败：" + e.getMessage()).withStyle(ChatFormatting.RED));
            } finally {
                DUMPING.set(false);
            }
        }, "GTOCore-HeapDump");
        t.setDaemon(true);
        t.start();
    }

    public static void onClientTick(Player player) {
        if (++clientTickCounter < SAMPLE_INTERVAL_TICKS) return;
        clientTickCounter = 0;
        sampleHeap();
        if (++clientSampleCounter < CHECK_INTERVAL_SAMPLES) return;
        clientSampleCounter = 0;
        checkAndWarn(msg -> player.displayClientMessage(msg, false), "/gtocorec", true);
    }

    private static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        // 单人模式由客户端 tick 统一采样与提示，避免重复提醒
        if (!server.isDedicatedServer()) return;
        if (++serverTickCounter < SAMPLE_INTERVAL_TICKS) return;
        serverTickCounter = 0;
        sampleHeap();
        if (++serverSampleCounter < CHECK_INTERVAL_SAMPLES) return;
        serverSampleCounter = 0;
        checkAndWarn(msg -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.hasPermissions(2)) {
                    player.sendSystemMessage(msg);
                }
            }
        }, "/gtocore", true);
    }

    private static void checkAndWarn(Consumer<Component> sender, String cmdPrefix, boolean allowDump) {
        long now = System.currentTimeMillis();
        if (now - lastWarnAtMs < WARN_COOLDOWN_MS) return;
        Snapshot snap = snapshot();
        boolean highMem = snap.isHighMemory();
        boolean leaked = snap.hasConfirmedLeak();
        if (!highMem && !leaked) return;
        lastWarnAtMs = now;

        logDetailedReport(leaked ? "confirmed leak" : "high post-GC memory", snap);

        if (leaked) {
            sender.accept(Component.literal("[GTOCore] 检测到疑似内存泄漏：" + formatCompactSummary(snap) + "。请用指令导出堆转储并提交至开发人员。")
                    .withStyle(ChatFormatting.RED));
        } else {
            sender.accept(Component.literal("[GTOCore] 检测到内存占用过高：" + snap.postGcUsedMb() + " / " + snap.maxMb() + " MB（" + snap.percent() + "%），请用指令导出堆转储并提交至开发人员。")
                    .withStyle(ChatFormatting.RED));
        }
        sender.accept(buildActionBar(cmdPrefix, allowDump));
    }

    private static Component buildActionBar(String cmdPrefix, boolean allowDump) {
        MutableComponent bar = Component.literal("[GTOCore] 排查工具：").withStyle(ChatFormatting.GRAY)
                .append(clickableButton("[查看详情]", cmdPrefix + " leak", "显示滞留对象、内存基线与事件统计", ChatFormatting.AQUA))
                .append(Component.literal(" "))
                .append(clickableButton("[GC 复检]", cmdPrefix + " leak gc", "手动触发 GC 后复检是否仍滞留", ChatFormatting.YELLOW));
        if (allowDump) {
            bar.append(Component.literal(" "))
                    .append(clickableButton("[导出堆转储]", cmdPrefix + " leak dump", "后台导出 .hprof 到 heap_dump/ 供开发排查", ChatFormatting.GOLD));
        }
        return bar;
    }

    private static Component clickableButton(String text, String command, String hover, ChatFormatting color) {
        return Component.literal(text).withStyle(Style.EMPTY
                .withColor(color)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hover))));
    }

    private static String formatCompactSummary(Snapshot snap) {
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(3, snap.groups().size());
        for (int i = 0; i < limit; i++) {
            LeakedGroup g = snap.groups().get(i);
            if (i > 0) sb.append(", ");
            sb.append(g.label).append('×').append(g.count);
        }
        if (snap.groups().size() > limit) {
            sb.append(" 等 ").append(snap.groups().size()).append(" 项");
        }
        return sb.toString();
    }

    private static String formatDuration(long sec) {
        if (sec < 60) return sec + "s";
        long min = sec / 60;
        long rem = sec % 60;
        return rem == 0 ? min + "m" : min + "m" + rem + "s";
    }

    private static String buildGcNames() {
        if (GC_BEANS.isEmpty()) return "unknown";
        StringBuilder sb = new StringBuilder();
        for (int i = 0, n = GC_BEANS.size(); i < n; i++) {
            if (i > 0) sb.append(" / ");
            sb.append(GC_BEANS.get(i).getName());
        }
        return sb.toString();
    }

    private static String levelLabel(Object level) {
        String cls = level.getClass().getSimpleName();
        if (level instanceof Level l) {
            return cls + "[" + l.dimension().location() + "]";
        }
        return cls;
    }

    private static String playerLabel(Player player) {
        if (player == null) return "Player";
        return player.getClass().getSimpleName() + "[" + player.getScoreboardName() + "]";
    }

    private static String chunkLabel(ChunkEvent.Unload event) {
        String cls = event.getChunk().getClass().getSimpleName();
        if (event.getLevel() instanceof Level l) {
            return cls + "[" + l.dimension().location() + "]";
        }
        return cls;
    }

    private static void sampleHeap() {
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        if (prevUsedBytes > used) {
            lastPostGcUsedBytes = used;
            if (minPostGcUsedBytes == 0 || used < minPostGcUsedBytes) {
                minPostGcUsedBytes = used;
            }
        }
        prevUsedBytes = used;
    }

    private static long totalGcCount() {
        long sum = 0;
        for (int i = 0, n = GC_BEANS.size(); i < n; i++) {
            long c = GC_BEANS.get(i).getCollectionCount();
            if (c > 0) sum += c;
        }
        return sum;
    }

    private static void drainQueueLocked() {
        Reference<?> ref;
        while ((ref = QUEUE.poll()) != null) {
            TRACKED.remove(ref);
        }
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        SERVER_STOPS.incrementAndGet();
        track(Category.SERVER, event.getServer(), event.getServer().getClass().getSimpleName());
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        LEVEL_UNLOADS.incrementAndGet();
        track(Category.LEVEL, event.getLevel(), levelLabel(event.getLevel()));
    }

    private static void onChunkUnload(ChunkEvent.Unload event) {
        track(Category.CHUNK, event.getChunk(), chunkLabel(event));
    }

    private static void onPlayerClone(PlayerEvent.Clone event) {
        PLAYER_CLONES.incrementAndGet();
        track(Category.PLAYER, event.getOriginal(), playerLabel(event.getOriginal()));
    }

    private static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PLAYER_LOGOUTS.incrementAndGet();
        track(Category.PLAYER, event.getEntity(), playerLabel(event.getEntity()));
    }
}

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

import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.GarbageCollectorMXBean;
import com.sun.management.HotSpotDiagnosticMXBean;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.lang.management.RuntimeMXBean;
import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import javax.management.NotificationEmitter;
import javax.management.openmbean.CompositeData;

/**
 * 内存泄漏监控与开发者诊断工具（替代 AllTheLeaks 的 MemoryMonitor）。
 * 用 ReferenceQueue 清理记录，用 refersTo(null) 检查已清除但尚未入队的引用。
 * 不读取引用对象，避免 ZGC 读屏障导致被追踪对象被意外保活。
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
        boolean reported;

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

    private record HeapSample(long minUsed, long used, long highSinceMs, long sampledAtMs) {

        long sustainedHighSinceMs() {
            return highSinceMs >= 0 && sampledAtMs - highSinceMs >= HIGH_MEMORY_GRACE_MS ? highSinceMs : -1;
        }
    }

    public record Snapshot(long minPostGcMb, long postGcUsedMb, long maxMb, int percent, long sustainedHighSinceMs, int pendingCount,
                           int leakedServers, int leakedLevels, int leakedPlayers, int leakedChunks,
                           List<LeakedGroup> groups) {

        public boolean hasSuspectedLeak() {
            return leakedServers > 0 || leakedLevels > 0 || leakedPlayers > 0 || leakedChunks >= CHUNK_LEAK_THRESHOLD;
        }

        public boolean isHighMemory() {
            return postGcUsedMb > 0 && percent >= HIGH_MEMORY_PERCENT;
        }
    }

    private static final int CHECK_INTERVAL_TICKS = 100; // 每 5 秒检查一次告警条件
    private static final long GRACE_PERIOD_MS = 60_000L;
    private static final long MIN_GC_CYCLES = 2L;
    private static final int CHUNK_LEAK_THRESHOLD = 64;
    private static final int HIGH_MEMORY_PERCENT = 85;
    private static final long HIGH_MEMORY_GRACE_MS = 60_000L;
    private static final long WARN_COOLDOWN_MS = 300_000L; // 5 分钟冷却，避免刷屏
    private static final int CHAT_GROUP_LIMIT = 6;
    private static final DateTimeFormatter DUMP_TIME_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private static final ReferenceQueue<Object> QUEUE = new ReferenceQueue<>();
    private static final ReferenceOpenHashSet<TrackedRef> TRACKED = new ReferenceOpenHashSet<>();
    private static final RuntimeMXBean JVM = ManagementFactory.getRuntimeMXBean();
    private static final GarbageCollectorMXBean MAJOR_GC_BEAN = findMajorGcBean();
    private static final Set<String> HEAP_POOL_NAMES = collectHeapPoolNames();
    private static final String GC_NAMES = buildGcNames();
    private static final long MAX_MEMORY_BYTES = Runtime.getRuntime().maxMemory();

    private static final AtomicInteger LEVEL_UNLOADS = new AtomicInteger();
    private static final AtomicInteger PLAYER_CLONES = new AtomicInteger();
    private static final AtomicInteger PLAYER_LOGOUTS = new AtomicInteger();
    private static final AtomicInteger SERVER_STOPS = new AtomicInteger();
    private static final AtomicBoolean DUMPING = new AtomicBoolean();
    private static final AtomicBoolean GC_RUNNING = new AtomicBoolean();

    private static volatile HeapSample heapSample = new HeapSample(0, 0, -1, 0);
    private static int serverTickCounter;
    private static int clientTickCounter;
    private static long lastWarnAtMs = -WARN_COOLDOWN_MS;
    private static long warnedHighMemorySinceMs = -1;

    private MemoryLeakMonitor() {}

    public static void init() {
        registerGcNotifications();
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
        long now = JVM.getUptime();
        long gc = majorGcCount();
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
        return snapshot(false, MIN_GC_CYCLES);
    }

    private static Snapshot snapshot(boolean forWarning, long minGcCycles) {
        long now = JVM.getUptime();
        long gc = majorGcCount();
        int servers = 0;
        int levels = 0;
        int players = 0;
        int chunks = 0;
        int pending;
        Object2ObjectOpenHashMap<String, LeakedGroup> map = new Object2ObjectOpenHashMap<>();
        ObjectArrayList<TrackedRef> unreported = forWarning ? new ObjectArrayList<>() : null;
        synchronized (TRACKED) {
            drainQueueLocked();
            pending = TRACKED.size();
            for (TrackedRef ref : TRACKED) {
                if (forWarning && ref.reported) continue;
                long ageMs = now - ref.trackedAtMs;
                long survivedGc = gc - ref.gcCountAtTrack;
                if (ageMs < GRACE_PERIOD_MS || survivedGc < minGcCycles || ref.refersTo(null)) continue;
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
                if (unreported != null) unreported.add(ref);
            }
            if (unreported != null && (servers > 0 || levels > 0 || players > 0 || chunks >= CHUNK_LEAK_THRESHOLD)) {
                for (TrackedRef ref : unreported) {
                    if (ref.category != Category.CHUNK || chunks >= CHUNK_LEAK_THRESHOLD) ref.reported = true;
                }
            }
        }
        List<LeakedGroup> groups = new ArrayList<>(map.values());
        if (forWarning && chunks < CHUNK_LEAK_THRESHOLD) groups.removeIf(g -> g.category == Category.CHUNK);
        groups.sort(Comparator.comparingInt((LeakedGroup g) -> g.category.ordinal())
                .thenComparingInt((LeakedGroup g) -> -g.count));
        HeapSample sample = heapSample;
        long minMb = sample.minUsed() >> 20;
        long postGcMb = sample.used() >> 20;
        long maxMb = MAX_MEMORY_BYTES >> 20;
        return new Snapshot(minMb, postGcMb, maxMb, heapPercent(sample.used()), sample.sustainedHighSinceMs(),
                pending, servers, levels, players, chunks, groups);
    }

    public static List<Component> buildReport(Snapshot snap, String cmdPrefix, boolean allowGc, boolean allowDump) {
        List<Component> lines = new ArrayList<>(10);
        if (snap.postGcUsedMb() > 0) {
            long delta = snap.postGcUsedMb() - snap.minPostGcMb();
            String deltaStr = delta >= 0 ? "+" + delta : String.valueOf(delta);
            lines.add(Component.literal("[GTOCore] 老年代 GC 后内存：" + snap.postGcUsedMb() + " / " + snap.maxMb() + " MB（" +
                    snap.percent() + "%，基线 " + snap.minPostGcMb() + " MB，变化 " + deltaStr + " MB）")
                    .withStyle(snap.isHighMemory() ? ChatFormatting.RED : ChatFormatting.GREEN));
        } else {
            long curMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20;
            lines.add(Component.literal("[GTOCore] 当前内存：" + curMb + " / " + snap.maxMb() + " MB（等待老年代 GC 采样）")
                    .withStyle(ChatFormatting.YELLOW));
        }
        lines.add(Component.literal("[GTOCore] GC：" + GC_NAMES + " | 待回收追踪：" + snap.pendingCount() +
                " | 事件：卸载维度 " + LEVEL_UNLOADS.get() + " / 克隆 " + PLAYER_CLONES.get() +
                " / 登出 " + PLAYER_LOGOUTS.get() + " / 停服 " + SERVER_STOPS.get())
                .withStyle(ChatFormatting.GRAY));

        if (snap.hasSuspectedLeak()) {
            lines.add(Component.literal("[GTOCore] 疑似内存泄漏。以下对象在老年代 GC 后仍然存活。").withStyle(ChatFormatting.YELLOW));
            int shown = Math.min(CHAT_GROUP_LIMIT, snap.groups().size());
            for (int i = 0; i < shown; i++) {
                LeakedGroup g = snap.groups().get(i);
                lines.add(Component.literal("  - " + g.label + " ×" + g.count + "（最长 " + formatDuration(g.maxAgeSec) + "，经历 " + g.maxSurvivedGc + " 次老年代 GC）")
                        .withStyle(ChatFormatting.GOLD));
            }
            if (snap.groups().size() > shown) {
                lines.add(Component.literal("  ...其余 " + (snap.groups().size() - shown) + " 项已写入 latest.log")
                        .withStyle(ChatFormatting.GRAY));
            }
        } else {
            lines.add(Component.literal("[GTOCore] 暂无疑似滞留对象。").withStyle(ChatFormatting.GREEN));
        }
        lines.add(buildActionBar(cmdPrefix, allowGc, allowDump));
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
            sb.append("\n  Suspected retained objects:");
            for (LeakedGroup g : snap.groups()) {
                sb.append("\n  - ").append(g.label)
                        .append(" x").append(g.count)
                        .append(" (maxAge=").append(formatDuration(g.maxAgeSec))
                        .append(", maxSurvivedMajorGC=").append(g.maxSurvivedGc).append(')');
            }
        }
        GTOCore.LOGGER.warn(sb.toString());
    }

    public static boolean canDumpOnServer(CommandSourceStack source) {
        if (source.hasPermission(2)) return true;
        ServerPlayer player = source.getPlayer();
        return player != null && source.getServer().isSingleplayerOwner(player.getGameProfile());
    }

    public static void runGcAndReportAsync(CommandSourceStack source, String cmdPrefix, boolean allowDump, Executor mainThread) {
        if (!GC_RUNNING.compareAndSet(false, true)) {
            source.sendSystemMessage(Component.literal("[GTOCore] 已有 GC 复检任务正在执行，请稍候。").withStyle(ChatFormatting.YELLOW));
            return;
        }
        source.sendSystemMessage(Component.literal("[GTOCore] 正在后台触发 GC 并复检滞留对象...").withStyle(ChatFormatting.YELLOW));
        Thread t = new Thread(() -> {
            try {
                long gcCountBefore = majorGcCount();
                System.gc();
                boolean rechecked = majorGcCount() > gcCountBefore;
                Snapshot snap = snapshot(false, rechecked ? 1 : MIN_GC_CYCLES);
                logDetailedReport("manual " + cmdPrefix + " leak gc", snap);
                List<Component> lines = buildReport(snap, cmdPrefix, true, allowDump);
                mainThread.execute(() -> {
                    if (!rechecked) {
                        source.sendSystemMessage(Component.literal("[GTOCore] 本次复检未观测到老年代 GC。").withStyle(ChatFormatting.YELLOW));
                    }
                    for (Component line : lines) {
                        source.sendSystemMessage(line);
                    }
                });
            } finally {
                GC_RUNNING.set(false);
            }
        }, "GTOCore-LeakGc");
        t.setDaemon(true);
        t.start();
    }

    public static void dumpHeapAsync(CommandSourceStack source, Executor mainThread) {
        if (!DUMPING.compareAndSet(false, true)) {
            source.sendSystemMessage(Component.literal("[GTOCore] 已有堆转储任务正在执行，请稍候。").withStyle(ChatFormatting.YELLOW));
            return;
        }
        Snapshot snap = snapshot();
        logDetailedReport("manual leak dump", snap);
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
                Component hint = Component.literal("[GTOCore] 注意：堆转储可能包含登录凭据，请勿公开发布，仅通过私有渠道提供给开发人员。")
                        .withStyle(ChatFormatting.YELLOW);
                mainThread.execute(() -> {
                    source.sendSystemMessage(done);
                    source.sendSystemMessage(hint);
                });
            } catch (Throwable e) {
                GTOCore.LOGGER.error("[LeakMonitor] Failed to dump heap", e);
                Component err = Component.literal("[GTOCore] 导出堆转储失败：" + e.getMessage()).withStyle(ChatFormatting.RED);
                mainThread.execute(() -> source.sendSystemMessage(err));
            } finally {
                DUMPING.set(false);
            }
        }, "GTOCore-HeapDump");
        t.setDaemon(true);
        t.start();
    }

    public static void onClientTick(Player player) {
        if (++clientTickCounter < CHECK_INTERVAL_TICKS) return;
        clientTickCounter = 0;
        checkAndWarn(msg -> player.displayClientMessage(msg, false), "/gtocorec", true, true);
    }

    private static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        // 单人模式由客户端 tick 统一采样与提示，避免重复提醒
        if (!server.isDedicatedServer()) return;
        if (++serverTickCounter < CHECK_INTERVAL_TICKS) return;
        serverTickCounter = 0;
        checkAndWarn(msg -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.hasPermissions(2)) {
                    player.sendSystemMessage(msg);
                }
            }
        }, "/gtocore", true, true);
    }

    private static void checkAndWarn(Consumer<Component> sender, String cmdPrefix, boolean allowGc, boolean allowDump) {
        long now = JVM.getUptime();
        if (now - lastWarnAtMs < WARN_COOLDOWN_MS) return;
        Snapshot snap = snapshot(true, MIN_GC_CYCLES);
        boolean highMem = snap.sustainedHighSinceMs() >= 0 && snap.sustainedHighSinceMs() != warnedHighMemorySinceMs;
        boolean leaked = snap.hasSuspectedLeak();
        if (!highMem && !leaked) return;
        lastWarnAtMs = now;

        logDetailedReport(leaked ? "suspected retention" : "sustained high post-GC memory", snap);

        if (leaked) {
            sender.accept(Component.literal("[GTOCore] 疑似内存泄漏：" + formatCompactSummary(snap)).withStyle(ChatFormatting.YELLOW));
        }
        if (highMem) {
            warnedHighMemorySinceMs = snap.sustainedHighSinceMs();
            sender.accept(Component.literal("[GTOCore] GC 后内存占用持续偏高：" + snap.postGcUsedMb() + " / " + snap.maxMb() + " MB（" + snap.percent() + "%）")
                    .withStyle(ChatFormatting.YELLOW));
        }
        sender.accept(buildActionBar(cmdPrefix, allowGc, allowDump));
    }

    private static Component buildActionBar(String cmdPrefix, boolean allowGc, boolean allowDump) {
        ClickEvent.Action action = "/gtocorec".equals(cmdPrefix) ? ClickEvent.Action.SUGGEST_COMMAND : ClickEvent.Action.RUN_COMMAND;
        String clickHint = action == ClickEvent.Action.SUGGEST_COMMAND ? "（点击填入命令后按回车执行）" : "";
        MutableComponent bar = Component.literal("[GTOCore] 排查工具：").withStyle(ChatFormatting.GRAY)
                .append(clickableButton("[查看详情]", action, cmdPrefix + " leak", "显示滞留对象、内存基线与事件统计" + clickHint, ChatFormatting.AQUA));
        if (allowGc) {
            bar.append(Component.literal(" "))
                    .append(clickableButton("[GC 复检]", action, cmdPrefix + " leak gc", "后台触发 GC 后复检是否仍滞留" + clickHint, ChatFormatting.YELLOW));
        }
        if (allowDump) {
            bar.append(Component.literal(" "))
                    .append(clickableButton("[导出堆转储]", action, cmdPrefix + " leak dump", "后台导出 .hprof 到 heap_dump/（含敏感信息，请仅私发给开发）" + clickHint, ChatFormatting.GOLD));
        }
        return bar;
    }

    private static Component clickableButton(String text, ClickEvent.Action action, String command, String hover, ChatFormatting color) {
        return Component.literal(text).withStyle(Style.EMPTY
                .withColor(color)
                .withClickEvent(new ClickEvent(action, command))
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

    private static GarbageCollectorMXBean findMajorGcBean() {
        for (var bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            // G1 Concurrent GC 统计的是并发周期中的停顿，同一个周期可能产生多条通知。
            switch (bean.getName()) {
                case "G1 Old Generation", "ZGC Cycles", "ZGC Major Cycles", "Shenandoah Cycles", "PS MarkSweep", "MarkSweepCompact" -> {
                    if (bean instanceof GarbageCollectorMXBean major) return major;
                }
            }
        }
        return null;
    }

    private static Set<String> collectHeapPoolNames() {
        Set<String> names = new ObjectOpenHashSet<>();
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            if (pool.getType() == MemoryType.HEAP) {
                names.add(pool.getName());
            }
        }
        return names;
    }

    private static void registerGcNotifications() {
        if (!(MAJOR_GC_BEAN instanceof NotificationEmitter emitter)) return;
        emitter.addNotificationListener((notification, handback) -> {
            if (!GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(notification.getType())) return;
            GarbageCollectionNotificationInfo info = GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData());
            Map<String, MemoryUsage> after = info.getGcInfo().getMemoryUsageAfterGc();
            long used = 0;
            for (Map.Entry<String, MemoryUsage> entry : after.entrySet()) {
                if (HEAP_POOL_NAMES.contains(entry.getKey())) {
                    used += entry.getValue().getUsed();
                }
            }
            recordPostGcUsage(used, info.getGcInfo().getEndTime());
        }, null, null);
    }

    private static synchronized void recordPostGcUsage(long used, long sampledAtMs) {
        HeapSample previous = heapSample;
        long minUsed = previous.minUsed() == 0 ? used : Math.min(previous.minUsed(), used);
        long highSinceMs = -1;
        if (heapPercent(used) >= HIGH_MEMORY_PERCENT) {
            highSinceMs = previous.highSinceMs() >= 0 ? previous.highSinceMs() : sampledAtMs;
        }
        heapSample = new HeapSample(minUsed, used, highSinceMs, sampledAtMs);
    }

    private static int heapPercent(long bytes) {
        return (int) (bytes * 100L / MAX_MEMORY_BYTES);
    }

    private static String buildGcNames() {
        StringBuilder sb = new StringBuilder();
        for (var bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            String name = bean.getName();
            if (name.endsWith("Pauses")) continue;
            if (!sb.isEmpty()) sb.append(" / ");
            sb.append(name);
        }
        return sb.isEmpty() ? "unknown" : sb.toString();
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

    private static long majorGcCount() {
        return MAJOR_GC_BEAN == null ? 0 : Math.max(0, MAJOR_GC_BEAN.getCollectionCount());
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

package com.gtocore.common.forge;

import com.gtolib.GTOCore;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.IEventBus;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * 内存泄漏监控与玩家提醒（替代 AllTheLeaks 的 MemoryMonitor）。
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
        final String typeName;
        final long trackedAtMs;
        final long gcCountAtTrack;

        TrackedRef(Object referent, ReferenceQueue<Object> queue, Category category, long nowMs, long gcCount) {
            super(referent, queue);
            this.category = category;
            this.typeName = referent.getClass().getSimpleName();
            this.trackedAtMs = nowMs;
            this.gcCountAtTrack = gcCount;
        }
    }

    public record Snapshot(long postGcUsedMb, long maxMb, int percent, int leakedServers, int leakedLevels,
                           int leakedPlayers, int leakedChunks, Object2IntOpenHashMap<String> leakedByType) {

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

    private static final ReferenceQueue<Object> QUEUE = new ReferenceQueue<>();
    private static final ReferenceOpenHashSet<TrackedRef> TRACKED = new ReferenceOpenHashSet<>();
    private static final List<GarbageCollectorMXBean> GC_BEANS = ManagementFactory.getGarbageCollectorMXBeans();
    private static final long MAX_MEMORY_BYTES = Runtime.getRuntime().maxMemory();

    private static long prevUsedBytes;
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

    public static void track(Category category, Object target) {
        if (target == null) return;
        long now = System.currentTimeMillis();
        long gc = totalGcCount();
        synchronized (TRACKED) {
            drainQueueLocked();
            TRACKED.add(new TrackedRef(target, QUEUE, category, now, gc));
        }
    }

    public static Snapshot snapshot() {
        long now = System.currentTimeMillis();
        long gc = totalGcCount();
        int servers = 0;
        int levels = 0;
        int players = 0;
        int chunks = 0;
        Object2IntOpenHashMap<String> byType = new Object2IntOpenHashMap<>();
        synchronized (TRACKED) {
            drainQueueLocked();
            for (TrackedRef ref : TRACKED) {
                if (now - ref.trackedAtMs < GRACE_PERIOD_MS) continue;
                if (gc - ref.gcCountAtTrack < MIN_GC_CYCLES) continue;
                switch (ref.category) {
                    case SERVER -> servers++;
                    case LEVEL -> levels++;
                    case PLAYER -> players++;
                    case CHUNK -> chunks++;
                }
                byType.addTo(ref.typeName, 1);
            }
        }
        long postGcMb = lastPostGcUsedBytes >> 20;
        long maxMb = MAX_MEMORY_BYTES >> 20;
        int percent = maxMb > 0 ? (int) ((postGcMb * 100L) / maxMb) : 0;
        return new Snapshot(postGcMb, maxMb, percent, servers, levels, players, chunks, byType);
    }

    public static List<Component> buildReport(Snapshot snap) {
        List<Component> lines = new ArrayList<>(4);
        if (snap.postGcUsedMb() > 0) {
            lines.add(Component.literal("[GTOCore] GC 后内存：" + snap.postGcUsedMb() + " / " + snap.maxMb() + " MB（" + snap.percent() + "%）")
                    .withStyle(snap.isHighMemory() ? ChatFormatting.RED : ChatFormatting.GREEN));
        } else {
            long curMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20;
            lines.add(Component.literal("[GTOCore] 当前内存：" + curMb + " / " + snap.maxMb() + " MB（等待首次 GC 采样）")
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (snap.hasConfirmedLeak()) {
            lines.add(Component.literal("[GTOCore] 检测到疑似内存泄漏：" + formatLeakedSummary(snap) + "。建议保存并重启游戏。")
                    .withStyle(ChatFormatting.RED));
        } else {
            lines.add(Component.literal("[GTOCore] 未检测到滞留对象。").withStyle(ChatFormatting.GREEN));
        }
        return lines;
    }

    public static void onClientTick(Player player) {
        if (++clientTickCounter < SAMPLE_INTERVAL_TICKS) return;
        clientTickCounter = 0;
        sampleHeap();
        if (++clientSampleCounter < CHECK_INTERVAL_SAMPLES) return;
        clientSampleCounter = 0;
        checkAndWarn(msg -> player.displayClientMessage(msg, false));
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
        });
    }

    private static void checkAndWarn(java.util.function.Consumer<Component> sender) {
        long now = System.currentTimeMillis();
        if (now - lastWarnAtMs < WARN_COOLDOWN_MS) return;
        Snapshot snap = snapshot();
        boolean highMem = snap.isHighMemory();
        boolean leaked = snap.hasConfirmedLeak();
        if (!highMem && !leaked) return;
        lastWarnAtMs = now;

        if (leaked) {
            String summary = formatLeakedSummary(snap);
            GTOCore.LOGGER.warn("Memory leak detected: {} (post-GC {}/{} MB, {}%)", summary, snap.postGcUsedMb(), snap.maxMb(), snap.percent());
            sender.accept(Component.literal("[GTOCore] 检测到疑似内存泄漏：" + summary + "。建议保存并重启游戏。")
                    .withStyle(ChatFormatting.RED));
        } else {
            GTOCore.LOGGER.warn("High post-GC memory usage: {}/{} MB ({}%)", snap.postGcUsedMb(), snap.maxMb(), snap.percent());
            sender.accept(Component.literal("[GTOCore] 检测到内存占用过高：" + snap.postGcUsedMb() + " / " + snap.maxMb() + " MB（" + snap.percent() + "%），建议保存并重启游戏。")
                    .withStyle(ChatFormatting.RED));
        }
    }

    private static String formatLeakedSummary(Snapshot snap) {
        StringBuilder sb = new StringBuilder();
        var it = snap.leakedByType().object2IntEntrySet().fastIterator();
        boolean first = true;
        while (it.hasNext()) {
            var entry = it.next();
            if (!first) sb.append(", ");
            first = false;
            sb.append(entry.getKey()).append('×').append(entry.getIntValue());
        }
        return sb.toString();
    }

    private static void sampleHeap() {
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        if (prevUsedBytes > used) {
            lastPostGcUsedBytes = used;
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
        track(Category.SERVER, event.getServer());
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        track(Category.LEVEL, event.getLevel());
    }

    private static void onChunkUnload(ChunkEvent.Unload event) {
        track(Category.CHUNK, event.getChunk());
    }

    private static void onPlayerClone(PlayerEvent.Clone event) {
        track(Category.PLAYER, event.getOriginal());
    }

    private static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        track(Category.PLAYER, event.getEntity());
    }
}

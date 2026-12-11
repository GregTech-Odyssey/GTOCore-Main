package com.gtocore.common.forge;

import com.gtocore.integration.Mods;
import com.gtocore.mixin.mc.ConnectionAccessor;
import com.gtocore.mixin.mc.PlayerAdvancementsAccessor;

import com.gtolib.GTOCore;

import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import com.google.common.collect.Multimap;
import cpw.mods.cl.JarModuleFinder;
import cpw.mods.cl.ModuleClassLoader;
import cpw.mods.jarhandling.SecureJar;
import cpw.mods.jarhandling.impl.Jar;
import cpw.mods.modlauncher.Launcher;
import cpw.mods.modlauncher.ModuleLayerHandler;
import cpw.mods.modlauncher.api.IModuleLayerManager;
import cpw.mods.niofs.union.UnionFileSystem;
import cpw.mods.niofs.union.UnionFileSystemProvider;
import dev.architectury.networking.forge.NetworkManagerImpl;
import org.apache.commons.lang3.StringUtils;
import org.lwjgl.system.MemoryUtil;
import sun.misc.Unsafe;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.nio.file.ClosedFileSystemException;
import java.nio.file.FileSystem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 从 AllTheLeaks 抽离的通用侧内存泄漏清理与事件监听（不依赖 UpdateableLevel 全局弱引用表）。
 */
public final class MemoryLeakFixes {

    // 供 PlayerListFakeAdvancementMixin 隔离 FakePlayer 的进度表，避免假人进度常驻在 PlayerList 中
    public static final Map<UUID, PlayerAdvancements> FAKE_ADVANCEMENTS = new HashMap<>();

    private static Connection fakePlayerDummyConnection;
    private static VarHandle archClientReceivables;

    private MemoryLeakFixes() {}

    public static void init(IEventBus modEventBus) {
        initFakePlayerDummyConnection();
        IEventBus forgeBus = MinecraftForge.EVENT_BUS;
        forgeBus.addListener(MemoryLeakFixes::onLevelUnload);
        forgeBus.addListener(MemoryLeakFixes::onServerStopped);
        forgeBus.addListener(MemoryLeakFixes::onLivingTick);
        if (Mods.ARCHITECTURY.isLoaded()) {
            initArchitectury();
            if (archClientReceivables != null) {
                forgeBus.addListener(MemoryLeakFixes::onPlayerCloneArchitectury);
            }
        }
        modEventBus.addListener(MemoryLeakFixes::onLoadComplete);
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) return;
        var it = FAKE_ADVANCEMENTS.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue() instanceof PlayerAdvancementsAccessor accessor) {
                var player = accessor.gtocore$getPlayer();
                if (player.level() == event.getLevel()) {
                    if (player.connection != null && player.connection.player instanceof FakePlayer) {
                        player.connection.player = null;
                    }
                    it.remove();
                }
            }
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        FAKE_ADVANCEMENTS.clear();
        if (fakePlayerDummyConnection instanceof ConnectionAccessor accessor) {
            accessor.gtocore$setPacketListener(null);
        }
    }

    private static void initFakePlayerDummyConnection() {
        try {
            Class<?> cls = Class.forName("net.minecraftforge.common.util.FakePlayer$FakePlayerNetHandler");
            Field f = cls.getDeclaredField("DUMMY_CONNECTION");
            f.setAccessible(true);
            fakePlayerDummyConnection = (Connection) f.get(null);
        } catch (Throwable e) {
            GTOCore.LOGGER.warn("Failed to resolve FakePlayerNetHandler.DUMMY_CONNECTION", e);
        }
    }

    private static void onLivingTick(LivingEvent.LivingTickEvent event) {
        var entity = event.getEntity();
        if (entity.tickCount % 41 == 0) {
            // 触发原版过期判定，释放已移除的攻击者实体引用
            entity.getLastDamageSource();
        }
    }

    private static void initArchitectury() {
        try {
            var lookup = MethodHandles.privateLookupIn(NetworkManagerImpl.class, MethodHandles.lookup());
            archClientReceivables = lookup.findStaticVarHandle(NetworkManagerImpl.class, "clientReceivables", Multimap.class);
        } catch (Throwable e) {
            GTOCore.LOGGER.warn("Failed to resolve Architectury NetworkManagerImpl.clientReceivables", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void onPlayerCloneArchitectury(PlayerEvent.Clone event) {
        var multiMap = (Multimap<Player, ResourceLocation>) archClientReceivables.get();
        int originalId = event.getOriginal().getId();
        int newId = event.getEntity().getId();
        // 临时对齐实体 ID 使 Multimap 哈希/判等与原玩家一致
        event.getEntity().setId(originalId);
        multiMap.putAll(event.getEntity(), multiMap.removeAll(event.getOriginal()));
        event.getEntity().setId(newId);
    }

    @SuppressWarnings({ "removal", "unchecked" })
    private static void onLoadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> {
            Map<String, UnionFileSystem> copyFileSystems = new HashMap<>();
            Set<FileSystem> validFS = new HashSet<>();
            try {
                Unsafe unsafe = FMLEnvironment.dist.isClient() ? ObfuscationReflectionHelper.getPrivateValue(MemoryUtil.class, null, "UNSAFE") : ObfuscationReflectionHelper.getPrivateValue(Unsafe.class, null, "theUnsafe");
                if (unsafe == null) return;
                Field fieldImplLookup = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
                MethodHandles.Lookup lookup = (MethodHandles.Lookup) unsafe.getObject(
                        unsafe.staticFieldBase(fieldImplLookup), unsafe.staticFieldOffset(fieldImplLookup));

                VarHandle fsVH = lookup.findVarHandle(Jar.class, "filesystem", UnionFileSystem.class);
                VarHandle layersVH = lookup.findVarHandle(ModuleLayerHandler.class, "completedLayers", EnumMap.class);
                Class<?> layerInfo = Arrays.stream(ModuleLayerHandler.class.getNestMembers())
                        .filter(c -> c.getName().contains("LayerInfo")).findFirst().orElseThrow();
                VarHandle clVH = lookup.findVarHandle(layerInfo, "cl", ModuleClassLoader.class);
                VarHandle rootsVH = lookup.findVarHandle(ModuleClassLoader.class, "resolvedRoots", Map.class);
                Class<?> jmr = Arrays.stream(JarModuleFinder.class.getNestMembers())
                        .filter(c -> c.getName().contains("JarModuleReference")).findFirst().orElseThrow();
                VarHandle jarVH = lookup.findVarHandle(jmr, "jar", SecureJar.ModuleDataProvider.class);
                Class<?> jmdp = Arrays.stream(Jar.class.getNestMembers())
                        .filter(c -> c.getName().contains("JarModuleDataProvider")).findFirst().orElseThrow();
                VarHandle jar2VH = lookup.findVarHandle(jmdp, "jar", Jar.class);
                VarHandle ufspVH = lookup.findStaticVarHandle(Jar.class, "UFSP", UnionFileSystemProvider.class);

                UnionFileSystemProvider ufsp = (UnionFileSystemProvider) ufspVH.get();
                Map<String, UnionFileSystem> fileSystems = (Map<String, UnionFileSystem>) lookup
                        .findVarHandle(UnionFileSystemProvider.class, "fileSystems", Map.class).get(ufsp);
                copyFileSystems.putAll(fileSystems);

                for (var modFile : ModList.get().getModFiles()) {
                    validFS.add((UnionFileSystem) fsVH.get(modFile.getFile().getSecureJar()));
                }

                IModuleLayerManager layerManager = Launcher.INSTANCE.environment().findModuleLayerManager().orElseThrow();
                EnumMap<IModuleLayerManager.Layer, ?> map = (EnumMap<IModuleLayerManager.Layer, ?>) layersVH.get(layerManager);
                for (var layer : IModuleLayerManager.Layer.values()) {
                    Optional.ofNullable(map.get(layer)).ifPresent(info -> {
                        ModuleClassLoader cl = (ModuleClassLoader) clVH.get(info);
                        Map<String, ?> roots = (Map<String, ?>) rootsVH.get(cl);
                        for (Object reference : roots.values()) {
                            SecureJar.ModuleDataProvider provider = (SecureJar.ModuleDataProvider) jarVH.get(reference);
                            if (jmdp.isAssignableFrom(provider.getClass())) {
                                Jar jar = (Jar) jar2VH.get(provider);
                                validFS.add((UnionFileSystem) fsVH.get(jar));
                            } else {
                                try {
                                    var field = provider.getClass().getDeclaredField("provider");
                                    field.setAccessible(true);
                                    Jar jar = (Jar) jar2VH.get(field.get(provider));
                                    validFS.add((UnionFileSystem) fsVH.get(jar));
                                } catch (NoSuchFieldException | IllegalAccessException ignored) {
                                    // 非标准包装 provider 时跳过，保守保留其文件系统
                                }
                            }
                        }
                    });
                }
            } catch (Throwable e) {
                GTOCore.LOGGER.warn("Failed to scan dangling UnionFileSystems", e);
                return;
            }

            record IndexedFs(int index, UnionFileSystem fs) {}
            Pattern pattern = Pattern.compile("(.*)#(\\d+)");
            Map<String, List<IndexedFs>> grouped = new HashMap<>();
            for (var entry : copyFileSystems.entrySet()) {
                String key = entry.getKey();
                if (StringUtils.countMatches(key, '#') > 1) continue;
                var match = pattern.matcher(key);
                if (!match.find()) continue;
                String base = match.group(1);
                int idx = Integer.parseInt(match.group(2));
                grouped.computeIfAbsent(base, k -> new ArrayList<>(2)).add(new IndexedFs(idx, entry.getValue()));
            }
            for (var list : grouped.values()) {
                if (list.size() <= 1) continue;
                boolean hasValid = false;
                IndexedFs newest = list.get(0);
                for (var item : list) {
                    if (validFS.contains(item.fs())) hasValid = true;
                    if (item.index() > newest.index()) newest = item;
                }
                for (var item : list) {
                    if (validFS.contains(item.fs())) continue;
                    if (!hasValid && item == newest) continue;
                    try {
                        item.fs().close();
                    } catch (ClosedFileSystemException ignored) {
                        // 已被其他路径关闭时忽略
                    }
                }
            }
        });
    }
}

package com.gtocore.client.forge;

import com.gtocore.common.forge.MemoryLeakMonitor;
import com.gtocore.integration.Mods;
import com.gtocore.mixin.easyvillagers.VillagerItemAccessor;
import com.gtocore.mixin.ftblibrary.BaseScreenAccessor;

import com.gtolib.GTOCore;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;

import de.maxhenkel.easyvillagers.ItemTileEntityCache;
import de.maxhenkel.easyvillagers.corelib.CachedMap;
import de.maxhenkel.easyvillagers.items.ModItems;
import dev.ftb.mods.ftblibrary.ui.GuiHelper;
import xaero.common.XaeroMinimapSession;
import yalter.mousetweaks.IGuiScreenHandler;
import yalter.mousetweaks.Main;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 从 AllTheLeaks 抽离的客户端侧内存泄漏清理。
 * 使用 WeakHashMap 支撑的弱集合（通过内部 ReferenceQueue 自动清理已回收对象），
 * 且仅追踪渲染器与 ModularUI，绝不追踪 ItemStack，从根源避免 WeakReference 累积泄漏。
 */
@OnlyIn(Dist.CLIENT)
public final class ClientMemoryLeakFixes {

    public interface LevelCleaner {

        void gtocore$clearOnLevelUnload();
    }

    public interface PlayerUpdater {

        void gtocore$updateClientPlayer(LocalPlayer player);
    }

    private static final Set<LevelCleaner> LEVEL_CLEANERS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<PlayerUpdater> PLAYER_UPDATERS = Collections.newSetFromMap(new WeakHashMap<>());

    private static VarHandle mouseTweaksOpenScreen;
    private static VarHandle mouseTweaksHandler;
    private static VarHandle mouseTweaksOldSelectedSlot;
    private static VarHandle xaeroMinimapSession;
    private static VarHandle easyVillagersCache;
    private static VarHandle findMeLastStack;
    private static VarHandle findMeLastTooltipTime;

    private ClientMemoryLeakFixes() {}

    public static void registerLevelCleaner(LevelCleaner cleaner) {
        synchronized (LEVEL_CLEANERS) {
            LEVEL_CLEANERS.add(cleaner);
        }
    }

    public static void registerPlayerUpdater(PlayerUpdater updater) {
        synchronized (PLAYER_UPDATERS) {
            PLAYER_UPDATERS.add(updater);
        }
    }

    public static void init() {
        IEventBus forgeBus = MinecraftForge.EVENT_BUS;
        forgeBus.addListener(ClientMemoryLeakFixes::onClientLevelUnload);
        forgeBus.addListener(ClientMemoryLeakFixes::onClientPlayerClone);
        forgeBus.addListener(ClientMemoryLeakFixes::onClientPlayerLogout);
        forgeBus.addListener(ClientMemoryLeakFixes::onClientTick);
        forgeBus.addListener(ClientMemoryLeakFixes::onEntityLeaveLevel);

        if (Mods.MOUSETWEAKS.isLoaded()) initMouseTweaks();
        if (Mods.XAERO_MINIMAP.isLoaded()) initXaeroMinimap();
        if (Mods.EASY_VILLAGERS.isLoaded()) initEasyVillagers();
        if (Mods.FINDME.isLoaded()) initFindMe();
    }

    private static void onClientLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        clearClientLevelState();
    }

    private static void onClientPlayerClone(ClientPlayerNetworkEvent.Clone event) {
        MemoryLeakMonitor.track(MemoryLeakMonitor.Category.PLAYER, event.getOldPlayer());
        clearClientLevelState();
        clearClientPlayerState();
        LocalPlayer newPlayer = event.getNewPlayer();
        synchronized (PLAYER_UPDATERS) {
            for (var updater : PLAYER_UPDATERS) {
                updater.gtocore$updateClientPlayer(newPlayer);
            }
        }
    }

    private static void onClientPlayerLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        MemoryLeakMonitor.track(MemoryLeakMonitor.Category.PLAYER, event.getPlayer());
        clearClientLevelState();
        clearClientPlayerState();
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !mc.isPaused()) {
            MemoryLeakMonitor.onClientTick(mc.player);
        }
    }

    private static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof RemotePlayer player) {
            MemoryLeakMonitor.track(MemoryLeakMonitor.Category.PLAYER, player);
        }
    }

    private static void clearClientLevelState() {
        Minecraft mc = Minecraft.getInstance();
        mc.crosshairPickEntity = null;
        mc.hitResult = null;
        synchronized (LEVEL_CLEANERS) {
            for (var cleaner : LEVEL_CLEANERS) {
                cleaner.gtocore$clearOnLevelUnload();
            }
        }
        if (easyVillagersCache != null) {
            ((CachedMap<?, ?>) easyVillagersCache.get()).clear();
            if (ModItems.VILLAGER.get() instanceof VillagerItemAccessor accessor) {
                accessor.gtocore$getCachedVillagers().clear();
            }
        }
        if (findMeLastStack != null) {
            findMeLastStack.set(ItemStack.EMPTY);
            findMeLastTooltipTime.set(0L);
        }
    }

    private static void clearClientPlayerState() {
        if (Mods.FTBLIBRARY.isLoaded() && GuiHelper.BLANK_GUI instanceof BaseScreenAccessor accessor) {
            accessor.gtocore$setPrevScreen(null);
        }
        if (mouseTweaksOpenScreen != null) {
            mouseTweaksOpenScreen.set((Object) null);
            mouseTweaksHandler.set((Object) null);
            mouseTweaksOldSelectedSlot.set((Object) null);
        }
        if (xaeroMinimapSession != null) {
            ClientPacketListener listener = Minecraft.getInstance().getConnection();
            if (listener != null) {
                XaeroMinimapSession session = (XaeroMinimapSession) xaeroMinimapSession.get(listener);
                if (session != null) {
                    session.getWaypointsManager().getRadarSession().getStateUpdater().setLastRenderViewEntity(null);
                }
            }
        }
    }

    private static void initMouseTweaks() {
        try {
            var lookup = MethodHandles.privateLookupIn(Main.class, MethodHandles.lookup());
            mouseTweaksOpenScreen = lookup.findStaticVarHandle(Main.class, "openScreen", Screen.class);
            mouseTweaksHandler = lookup.findStaticVarHandle(Main.class, "handler", IGuiScreenHandler.class);
            mouseTweaksOldSelectedSlot = lookup.findStaticVarHandle(Main.class, "oldSelectedSlot", Slot.class);
        } catch (Throwable e) {
            GTOCore.LOGGER.warn("Failed to resolve MouseTweaks fields", e);
        }
    }

    private static void initXaeroMinimap() {
        try {
            var lookup = MethodHandles.privateLookupIn(ClientPacketListener.class, MethodHandles.lookup());
            xaeroMinimapSession = lookup.findVarHandle(ClientPacketListener.class, "xaero_minimapSession", XaeroMinimapSession.class);
        } catch (Throwable e) {
            GTOCore.LOGGER.warn("Failed to resolve XaeroMinimapSession field", e);
        }
    }

    private static void initEasyVillagers() {
        try {
            var lookup = MethodHandles.privateLookupIn(ItemTileEntityCache.class, MethodHandles.lookup());
            easyVillagersCache = lookup.findStaticVarHandle(ItemTileEntityCache.class, "CACHE", CachedMap.class);
        } catch (Throwable e) {
            GTOCore.LOGGER.warn("Failed to resolve EasyVillagers ItemTileEntityCache.CACHE", e);
        }
    }

    private static void initFindMe() {
        try {
            Class<?> cls = Class.forName("com.buuz135.findme.FindMeModClient");
            var lookup = MethodHandles.privateLookupIn(cls, MethodHandles.lookup());
            findMeLastStack = lookup.findStaticVarHandle(cls, "lastRenderedStack", ItemStack.class);
            findMeLastTooltipTime = lookup.findStaticVarHandle(cls, "lastTooltipTime", long.class);
        } catch (Throwable e) {
            GTOCore.LOGGER.warn("Failed to resolve FindMeModClient fields", e);
        }
    }
}

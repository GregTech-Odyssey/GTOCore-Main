package com.gtocore.client.forge;

import com.gtocore.api.research.TeamResearchSavedData;
import com.gtocore.api.research.scanning.DataScanningManager;
import com.gtocore.api.research.techtree.TechTreeSavedData;
import com.gtocore.client.ClientCache;
import com.gtocore.client.ClientWorldLeakFixes;
import com.gtocore.client.GTOClientCommands;
import com.gtocore.client.GTOKeyBind;
import com.gtocore.client.MaterialTypeTooltips;
import com.gtocore.client.Message;
import com.gtocore.client.QuestBookEntries;
import com.gtocore.client.SpaceResourceTooltips;
import com.gtocore.client.TechTreeKeyBind;
import com.gtocore.client.Tooltips;
import com.gtocore.client.model.ProjectedItemMaskProvider;
import com.gtocore.client.overlay.ReceiverTransmitterClientHandler;
import com.gtocore.client.overlay.WirelessAEClientHandler;
import com.gtocore.client.renderer.RenderHelper;
import com.gtocore.client.renderer.entity.FrostCoatLayer;
import com.gtocore.client.renderer.fx.FXManager;
import com.gtocore.client.screen.GTOTitleScreen;
import com.gtocore.client.screen.starmap.rocket.RocketMapScreen;
import com.gtocore.common.data.translation.GTOItemTooltips;
import com.gtocore.common.item.ICoordinateHolder;
import com.gtocore.common.item.StructureWriteBehavior;
import com.gtocore.common.machine.multiblock.electric.miner.SingleDigitalMiner;
import com.gtocore.common.machine.tesseract.AdvancedTesseractMachine;
import com.gtocore.eio_travel.logic.TravelSavedData;
import com.gtocore.integration.ae.wireless.WirelessClientCache;
import com.gtocore.integration.emi.HiddenItems;

import com.gtolib.GTOCore;
import com.gtolib.api.item.IItem;
import com.gtolib.api.player.IEnhancedPlayer;
import com.gtolib.api.player.PlayerData;
import com.gtolib.api.rule.RuleManager;
import com.gtolib.api.wireless.PartProxyConnections;
import com.gtolib.api.wireless.ReceiverTransmitterHandler;
import com.gtolib.emi.CraftingStationEmiHooks;
import com.gtolib.monitor.MonitorHud;
import com.gtolib.monitor.client.MonitorHudScreen;
import com.gtolib.quest.client.ClientQuestData;
import com.gtolib.quest.client.book.QuestBookScreen;
import com.gtolib.quest.client.book.QuestBookSession;
import com.gtolib.utils.RegistriesUtils;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.item.ITagPrefixItem;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.tooltip.Tips;
import com.gregtechceu.gtceu.uipro.styletemplate.UIStyleManager;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.loading.FMLEnvironment;

import appeng.api.stacks.AEItemKey;

import com.gto.fastcollection.fastutil.O2IOpenCacheHashMap;
import com.gto.fastcollection.fastutil.OpenCacheHashSet;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.suried.gtoutils.level.LevelStore;
import com.suried.gtoutils.level.LoadedChunks;
import earth.terrarium.adastra.client.screens.PlanetsScreen;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import snownee.jade.util.Color;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class ForgeClientEvent {

    private static int blockHighlightSeconds;
    @Nullable
    private static BlockPos blockHighlightPos;

    public static void highlightBlock(BlockPos pos, int seconds) {
        blockHighlightPos = pos;
        blockHighlightSeconds = seconds;
    }

    public static int highlightingTime = 0;
    public static int highlightingRadius;
    public static BlockPos highlightingPos;
    private static boolean lastShiftState = false;
    public static final O2IOpenCacheHashMap<HighlightNeed> CUstomHighlightNeeds = new O2IOpenCacheHashMap<>();
    private static final LevelStore<OpenCacheHashSet<BlockPos>> MINER_RANGES = LevelStore.create(OpenCacheHashSet::new);

    private static final String ITEM_PREFIX = "item." + GTOCore.MOD_ID;
    private static final String BLOCK_PREFIX = "block." + GTOCore.MOD_ID;

    public static void init() {
        ClientWorldLeakFixes.init();
        MinecraftForge.EVENT_BUS.addListener(ForgeClientEvent::onClientTickEvent);
        MinecraftForge.EVENT_BUS.addListener(ForgeClientEvent::onTooltipEvent);
        MinecraftForge.EVENT_BUS.addListener(ForgeClientEvent::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(ForgeClientEvent::onRenderWorldLast);
        MinecraftForge.EVENT_BUS.addListener(ForgeClientEvent::autoConfirmExperimentalWarning);
        MinecraftForge.EVENT_BUS.addListener(ForgeClientEvent::replacePlanetsScreen);
        MinecraftForge.EVENT_BUS.addListener(ForgeClientEvent::replaceTitleScreen);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ForgeClientEvent::styleStarMapTooltip);
        MinecraftForge.EVENT_BUS.addListener(ForgeClientEvent::registerCommands);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ForgeClientEvent::onClientLoggedIn);
        MinecraftForge.EVENT_BUS.addListener(ForgeClientEvent::onClientDisconnect);
    }

    public static void onClientTickEvent(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            if (highlightingTime > 0) {
                highlightingTime--;
            }
            CUstomHighlightNeeds.clone().object2IntEntrySet().fastForEach(
                    entry -> {
                        int time = entry.getIntValue();
                        if (time > 0) {
                            CUstomHighlightNeeds.put(entry.getKey(), --time);
                        } else {
                            CUstomHighlightNeeds.removeInt(entry.getKey());
                        }
                    });
        }
    }

    public static void onTooltipEvent(ItemTooltipEvent event) {
        Player player = event.getEntity();
        if (player == null) return;
        ItemStack stack = event.getItemStack();
        String translationKey = stack.getDescriptionId();
        if (translationKey.startsWith(ITEM_PREFIX) || translationKey.startsWith(BLOCK_PREFIX)) {
            String tooltipKey = translationKey + ".tooltip";
            if (I18n.exists(tooltipKey)) {
                event.getToolTip().add(1, Tips.summary(Component.translatable(tooltipKey)));
            }
        }
        Item item = stack.getItem();
        // 材料基础类型只标注材料形态物品：工具与管道等方块物品不代表材料本身。
        if (item instanceof ITagPrefixItem materialItem && materialItem.getMaterial() != null) {
            event.getToolTip().add(MaterialTypeTooltips.of(materialItem.getMaterial()));
        }
        var tips = ((IItem) item).gtolib$getTips();
        if (tips != null) event.getToolTip().addAll(1, tips.get());
        var lang = Tooltips.TOOL_TIPS_MAP.get(item);
        if (lang != null) {
            for (int i = 0; i < lang.length(); i++) {
                event.getToolTip().add(Tips.feature(Component.translatable("gtocore.tooltip.item." + RegistriesUtils.getIdLocation(item).getPath() + "." + i)));
            }
        } else {
            List<Component> tooltips = Tooltips.TOOL_TIPS_KEY_MAP.get(item);
            if (tooltips != null) event.getToolTip().addAll(tooltips);
        }
        var key = AEItemKey.of(stack);
        if (key != null && !DataScanningManager.hasScanned(key, player.getUUID()) && DataScanningManager.canScanUnscanned(key)) {
            event.getToolTip().add(Component.translatable("gtocore.research.scanning_selection_tab.unscanned").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (HiddenItems.isItemDeprecated(item)) {
            event.getToolTip().addAll(GTOItemTooltips.DeprecatedItemTooltips.get());
        }
        SpaceResourceTooltips.append(item, event.getToolTip());
        var tag = stack.getTag();
        if (tag != null && tag.getInt("craft_step") > 0) {
            int step = tag.getInt("current_craft_step"), max = tag.getInt("craft_step");
            event.getToolTip().add(Tips.progress(Component.translatable("gtocore.tooltip.item.craft_step", step + "/" + max), (float) step / max));
        }
    }

    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        FXManager.tickFXs();
        Minecraft mc = Minecraft.getInstance();
        updateHudScreen(mc);
        QuestBookEntries.tick(mc);
        TechTreeKeyBind.tick(mc);
        if (mc.player instanceof IEnhancedPlayer) {
            boolean isShiftDown = Screen.hasShiftDown();
            if (isShiftDown != lastShiftState) {
                PlayerData.SHIFT_KEY.send(buf -> buf.writeBoolean(isShiftDown));
                lastShiftState = isShiftDown;
            }
        }
    }

    public static void onRenderWorldLast(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        FXManager.dispatchFXs(event);
        ReceiverTransmitterClientHandler.render(event);
        if (stage == RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS) {
            Minecraft mc = Minecraft.getInstance();
            ClientLevel level = mc.level;
            LocalPlayer player = mc.player;
            if (level == null || player == null) return;
            PoseStack poseStack = event.getPoseStack();
            Camera camera = event.getCamera();
            BlockPos[] poses;
            if (highlightingTime > 0) {
                RenderHelper.highlightSphere(camera, poseStack, highlightingPos, highlightingRadius);
            }
            if (blockHighlightSeconds > 0 && blockHighlightPos != null) {
                if (GTValues.CLIENT_TIME % 20L == 0L) --blockHighlightSeconds;
                RenderHelper.highlightBlock(camera, poseStack, 0, 0, 1, blockHighlightPos, blockHighlightPos);
            }
            ItemStack itemStack = player.getMainHandItem();
            Item item = itemStack.getItem();
            if (WirelessAEClientHandler.shouldHighlight()) {
                WirelessAEClientHandler.highlightMachines(camera, poseStack, event.getLevelRenderer().renderBuffers.bufferSource());
            }
            if (item != Items.AIR && itemStack.hasTag()) {
                if (GTCEu.isDev() && StructureWriteBehavior.isItem(itemStack)) {
                    poses = StructureWriteBehavior.getPos(itemStack);
                    if (poses != null) {
                        RenderHelper.highlightBlock(camera, poseStack, 0, 0, 1, poses[0], poses[1]);
                    }
                } else {
                    GlobalPos targetPos = ICoordinateHolder.getGlobalPos(itemStack);
                    if (targetPos != null && targetPos.dimension() == level.dimension()) {
                        BlockPos blockPos = targetPos.pos();
                        RenderHelper.highlightBlock(camera, poseStack, 0, 0, 1, blockPos, blockPos);
                    }
                }
            }
            CUstomHighlightNeeds.object2IntEntrySet().fastForEach(
                    entry -> {
                        Color color = Color.rgb(entry.getKey().color);
                        RenderHelper.highlightBlock(camera, poseStack, color.getRed() / 255f, color.getGreen() / 255f, color.getBlue() / 255f, entry.getKey().start, entry.getKey().end);
                    });
            var ranges = MINER_RANGES.getIfPresent(level);
            if (ranges != null && !ranges.isEmpty()) {
                ranges.forEach(pos -> {
                    var blockEntity = LoadedChunks.blockEntity(level, pos);
                    if (blockEntity != null && !blockEntity.isRemoved() && MetaMachine.getMachine(blockEntity) instanceof SingleDigitalMiner miner) {
                        var area = miner.getMinerArea();
                        // 采矿循环的 X、Z 上界不包含在内，Y 则从最高层开始挖。
                        RenderHelper.highlightBox(camera, poseStack, 1, 1, 1, 0.25f, 1, 1, 1, 0.5f, 3, true,
                                area.minX, area.minY, area.minZ, area.maxX, area.maxY + 1, area.maxZ);
                    }
                });
            }
            if (ClientCache.machineNotFormedHighlight) {
                MultiblockControllerMachine.getHighlightCache(level).forEach(p -> {
                    var pos = BlockPos.of(p);
                    RenderHelper.highlightBlock(camera, poseStack, 1, 0.1f, 0.1f, pos, pos);
                });
            }
        }
    }

    /**
     * 开发环境（runClient）里自动确认"实验性设置"警告：整合包的数据驱动世界生成让世界的生命周期不是 stable，
     * Forge 在每个世界第一次载入时（{@code ForgeHooksClient.createWorldConfirmationScreen}）、原版在新建世界时
     * （{@code WorldOpenFlows.confirmWorldCreation}）都会弹这个确认框，测试时反复手点。只在非生产环境生效。
     */
    @Nullable
    private static Screen autoConfirmedScreen;

    public static void autoConfirmExperimentalWarning(ScreenEvent.Init.Post event) {
        if (FMLEnvironment.production || !(event.getScreen() instanceof ConfirmScreen screen)) return;
        if (!(screen.getTitle().getContents() instanceof TranslatableContents title)) return;
        var key = title.getKey();
        if (!"selectWorld.backupQuestion.experimental".equals(key) && !"selectWorld.warning.experimental.title".equals(key)) return;
        // 同一个确认框可能初始化不止一次（窗口尺寸变化等），只点一次：第一次确认后载入过程中会处理任务队列，
        // 若队列里还有第二次点击，会在载入中途再次载入同一存档
        if (screen == autoConfirmedScreen) return;
        autoConfirmedScreen = screen;
        // ConfirmScreen 先加"是"按钮（Forge 这里是"继续"），再加"否"
        for (var child : screen.children()) {
            if (child instanceof Button button) {
                // 必须推迟到下一帧：Forge 弹出确认框后才关闭存档的文件锁，当场确认会重新载入同一存档而撞上文件锁
                var mc = Minecraft.getInstance();
                mc.tell(() -> {
                    autoConfirmedScreen = null;
                    if (mc.screen != screen) return;
                    GTOCore.LOGGER.info("[dev] auto-confirmed experimental settings warning");
                    button.onPress();
                });
                return;
            }
        }
    }

    public static void replacePlanetsScreen(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof PlanetsScreen screen) event.setNewScreen(RocketMapScreen.create(screen.getMenu()));
    }

    public static void replaceTitleScreen(ScreenEvent.Opening event) {
        if (event.getNewScreen() != null && event.getNewScreen().getClass() == TitleScreen.class) {
            event.setNewScreen(new GTOTitleScreen());
        }
    }

    public static void styleStarMapTooltip(RenderTooltipEvent.Color event) {
        if (Minecraft.getInstance().screen == null || !UIStyleManager.isOverriddenBy(UIStyleManager.STARFIELD_ID)) return;
        event.setBackground(0xF80E1430);
        event.setBorderStart(0xFF3A5190);
        event.setBorderEnd(0xFF243360);
    }

    public static void registerCommands(RegisterClientCommandsEvent evt) {
        GTOClientCommands.init(evt.getDispatcher());
    }

    public static void onClientLoggedIn(ClientPlayerNetworkEvent.LoggingIn event) {
        String langCode = Minecraft.getInstance().getLanguageManager().getSelected();
        Message.serverLangSync.send(buf -> buf.writeUtf(langCode));
    }

    public static void onClientDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        TeamResearchSavedData.clearClientInstance();
        TechTreeSavedData.clearClientInstance();
        WirelessClientCache.clear();
        ReceiverTransmitterHandler.unloadClient();
        PartProxyConnections.unloadClient();
        ReceiverTransmitterClientHandler.clear();
        FXManager.clearFXs();
        RuleManager.leaveRemoteWorld();
        ClientQuestData.clear();
        QuestBookScreen.releaseCaches();
        QuestBookSession.clear();
        FrostCoatLayer.clearCache();
        CraftingStationEmiHooks.clear();
        ProjectedItemMaskProvider.release();
        CUstomHighlightNeeds.clear();
        blockHighlightPos = null;
        blockHighlightSeconds = 0;
        highlightingPos = null;
        highlightingTime = 0;
        autoConfirmedScreen = null;
        AdvancedTesseractMachine.HIGHLIGHTS.clear();
        TravelSavedData.clearClientInstance();
        GTORenderManager.INSTANCE.getTasks().clear();
    }

    /**
     * 高亮指定维度内两个坐标点之间的立方体区域
     * 
     * @param dimension     目标维度
     * @param start         立方体对角点1
     * @param end           立方体对角点2
     * @param color         高亮颜色 (ARGB)
     * @param durationTicks 持续时间(tick)，20 tick = 1秒，默认 1200 tick = 60秒
     */
    public static void highlightRegion(ResourceKey<Level> dimension, BlockPos start, BlockPos end, int color, int durationTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.level.dimension() != dimension) return;
        ForgeClientEvent.HighlightNeed need = new ForgeClientEvent.HighlightNeed(start, end, color);
        CUstomHighlightNeeds.put(need, durationTicks);
    }

    /**
     * 手动解除某个区域的高亮
     */
    public static void stopHighlight(BlockPos start, BlockPos end) {
        CUstomHighlightNeeds.object2IntEntrySet().removeIf(entry -> entry.getKey().start.equals(start) && entry.getKey().end.equals(end));
    }

    public record HighlightNeed(BlockPos start, BlockPos end, int color) {}

    public static boolean isMinerRangeVisible(SingleDigitalMiner miner) {
        var ranges = MINER_RANGES.getIfPresent(miner.getLevel());
        return ranges != null && ranges.contains(miner.getPos());
    }

    public static void setMinerRangeVisible(SingleDigitalMiner miner, boolean visible) {
        var level = miner.getLevel();
        if (visible) {
            MINER_RANGES.get(level).add(miner.getPos());
        } else {
            var ranges = MINER_RANGES.getIfPresent(level);
            if (ranges != null) ranges.remove(miner.getPos());
        }
    }

    private static void updateHudScreen(Minecraft mc) {
        boolean inGame = mc.level != null && mc.player != null;
        while (GTOKeyBind.hudLayout.consumeClick()) {
            if (inGame && mc.screen == null) MonitorHud.OPEN.send();
        }
        boolean keyDown = isHudInteractPhysicallyDown(mc);
        if (mc.screen instanceof MonitorHudScreen) {
            if (!keyDown || !inGame) {
                mc.setScreen(null);
            }
            return;
        }
        if (keyDown && inGame && mc.screen == null) {
            mc.setScreen(new MonitorHudScreen(GTOKeyBind.hudLayout.getTranslatedKeyMessage()));
        }
    }

    private static boolean isHudInteractPhysicallyDown(Minecraft mc) {
        var key = GTOKeyBind.hudInteract.getKey();
        long window = mc.getWindow().getWindow();
        if (key == InputConstants.UNKNOWN) {
            return false;
        }
        return switch (key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(window, key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
            case SCANCODE -> GTOKeyBind.hudInteract.isDown();
        };
    }
}

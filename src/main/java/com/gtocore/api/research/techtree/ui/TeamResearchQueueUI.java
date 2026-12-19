package com.gtocore.api.research.techtree.ui;

import com.gtocore.api.research.TeamDataCenterSavedData;
import com.gtocore.api.research.TeamDataCenterSavedData.DataCenterPos;
import com.gtocore.api.research.techtree.TechNode;
import com.gtocore.api.research.techtree.TechTreeSavedData;
import com.gtocore.common.data.GTORecipeDataKeys;
import com.gtocore.common.data.machines.ExResearchMachines;
import com.gtocore.common.machine.multiblock.electric.research.DataCenter;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.common.machine.owner.MachineOwner;
import com.gregtechceu.gtceu.uipro.Horizontal;
import com.gregtechceu.gtceu.uipro.LayoutStyle;
import com.gregtechceu.gtceu.uipro.Level;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.data.RPC;
import com.gregtechceu.gtceu.uipro.data.SyncValue;
import com.gregtechceu.gtceu.uipro.elements.Button;
import com.gregtechceu.gtceu.uipro.elements.InfoIcon;
import com.gregtechceu.gtceu.uipro.elements.ItemView;
import com.gregtechceu.gtceu.uipro.elements.Label;
import com.gregtechceu.gtceu.uipro.elements.ProgressBar;
import com.gregtechceu.gtceu.uipro.elements.ScrollerView;
import com.gregtechceu.gtceu.uipro.elements.ServerList;
import com.gregtechceu.gtceu.uipro.elements.StatusPanel;
import com.gregtechceu.gtceu.uipro.elements.TextLine;
import com.gregtechceu.gtceu.uipro.render.UIDraw;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uipro.window.Popup;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.gto.datasynclib.datastream.codec.ByteBufCodecs;
import com.gto.datasynclib.datastream.codec.StreamCodec;
import com.gto.fastcollection.fastutil.O2OOpenCacheHashMap;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 科技树右侧研究队列与选槽弹窗：读取当前队伍自动绑定的科研数据中心，支持先选槽再点研究或直接点研究弹窗选槽。
 */
@DataGeneratorScanned
public final class TeamResearchQueueUI {

    public static final int PANEL_WIDTH = UISizes.CONTENT_WIDTH + 4;
    private static final int HEAVY_REFRESH_TICKS = 20;
    private static final Component NONE = Component.literal("—");

    @RegisterLanguage(cn = "研究队列", en = "Research Queue")
    private static final Component HEADER_QUEUE = Component.translatable("gtocore.techtree.queue.header");
    @RegisterLanguage(cn = "科研数据中心", en = "Research Data Centers")
    private static final Component LINE_CENTERS = Component.translatable("gtocore.techtree.queue.centers");
    @RegisterLanguage(cn = "算力上限合计", en = "Total Max CWU")
    private static final Component LINE_TOTAL_CWU = Component.translatable("gtocore.techtree.queue.total_cwu");
    @RegisterLanguage(cn = "暂无已绑定的科研数据中心", en = "No bound Research Data Centers")
    private static final Component EMPTY_QUEUE = Component.translatable("gtocore.techtree.queue.empty");
    @RegisterLanguage(cn = "放置科研数据中心后将自动绑定至队伍并新增一个研究槽位", en = "Placing a Research Data Center binds it to your team and adds a research slot")
    private static final Component HELP_BIND = Component.translatable("gtocore.techtree.queue.help.bind");
    @RegisterLanguage(cn = "先点选右侧槽位再点击开始研究，可直接在该槽位启动研究", en = "Select a slot on the right first, then click Launch Research to start on that slot")
    private static final Component HELP_SELECT = Component.translatable("gtocore.techtree.queue.help.select");
    @RegisterLanguage(cn = "未选中槽位时点击开始研究，将弹出槽位选择界面", en = "Click Launch Research without selecting a slot to open the slot picker")
    private static final Component HELP_PICK = Component.translatable("gtocore.techtree.queue.help.pick");
    @RegisterLanguage(cn = "%s 台（研究中 %s，空闲 %s）", en = "%s (%s active, %s idle)")
    private static final String VALUE_CENTERS = "gtocore.techtree.queue.value.centers";
    @RegisterLanguage(cn = "槽位 #%s", en = "Slot #%s")
    private static final String SLOT_NAME = "gtocore.techtree.queue.slot_name";
    @RegisterLanguage(cn = "(%s, %s, %s) %s", en = "(%s, %s, %s) %s")
    private static final String SLOT_LOCATION = "gtocore.techtree.queue.slot_location";
    @RegisterLanguage(cn = "已选中，再次点击取消选中", en = "Selected; click again to deselect")
    private static final Component SLOT_SELECTED_TIP = Component.translatable("gtocore.techtree.queue.slot_selected_tip");
    @RegisterLanguage(cn = "点击选中此研究槽位", en = "Click to select this research slot")
    private static final Component SLOT_SELECT_TIP = Component.translatable("gtocore.techtree.queue.slot_select_tip");
    @RegisterLanguage(cn = "移除失效槽位", en = "Remove missing slot")
    private static final Component REMOVE_MISSING_TIP = Component.translatable("gtocore.techtree.queue.remove_missing_tip");
    @RegisterLanguage(cn = "在槽位 #%s 开始研究", en = "Start on Slot #%s")
    private static final String LAUNCH_ON_SLOT = "gtocore.techtree.queue.launch_on_slot";
    @RegisterLanguage(cn = "取消槽位 #%s 的研究", en = "Cancel Slot #%s")
    private static final String CANCEL_ON_SLOT = "gtocore.techtree.queue.cancel_on_slot";
    @RegisterLanguage(cn = "开始研究", en = "Start Research")
    private static final Component LAUNCH_RESEARCH = Component.translatable("gtocore.techtree.queue.launch");
    @RegisterLanguage(cn = "点击选择用于研究的科研数据中心槽位", en = "Click to choose a Research Data Center slot")
    private static final Component LAUNCH_PICK_TIP = Component.translatable("gtocore.techtree.queue.launch_pick_tip");
    @RegisterLanguage(cn = "选择研究槽位", en = "Select Research Slot")
    private static final Component PICKER_TITLE = Component.translatable("gtocore.techtree.queue.picker.title");
    @RegisterLanguage(cn = "目标科技：%s", en = "Target: %s")
    private static final String PICKER_TARGET = "gtocore.techtree.queue.picker.target";
    @RegisterLanguage(cn = "选择该槽位开始研究", en = "Start research on this slot")
    private static final Component PICKER_USE_SLOT = Component.translatable("gtocore.techtree.queue.picker.use_slot");
    @RegisterLanguage(cn = "当前队伍尚未绑定科研数据中心", en = "No Research Data Center is bound to your team")
    private static final Component REASON_NO_CENTER = Component.translatable("gtocore.techtree.queue.reason.no_center");
    @RegisterLanguage(cn = "没有空闲的科研数据中心", en = "No idle Research Data Center available")
    private static final Component REASON_NO_IDLE = Component.translatable("gtocore.techtree.queue.reason.no_idle");
    @RegisterLanguage(cn = "所选槽位当前不可用或正在研究中", en = "Selected slot is busy or unavailable")
    private static final Component REASON_SLOT_UNAVAILABLE = Component.translatable("gtocore.techtree.queue.reason.slot_unavailable");
    @RegisterLanguage(cn = "该槽位当前无法启动研究", en = "This slot cannot start research right now")
    private static final Component REASON_PICK_SLOT_UNAVAILABLE = Component.translatable("gtocore.techtree.queue.reason.pick_slot_unavailable");
    @RegisterLanguage(cn = "研究中", en = "Researching")
    private static final String STATE_RESEARCHING = "gtocore.techtree.queue.state.researching";
    @RegisterLanguage(cn = "已暂停", en = "Paused")
    private static final String STATE_PAUSED = "gtocore.techtree.queue.state.paused";
    @RegisterLanguage(cn = "空闲", en = "Idle")
    private static final String STATE_IDLE = "gtocore.techtree.queue.state.idle";
    @RegisterLanguage(cn = "未成型", en = "Not formed")
    private static final String STATE_UNFORMED = "gtocore.techtree.queue.state.unformed";
    @RegisterLanguage(cn = "未加载", en = "Unloaded")
    private static final String STATE_UNLOADED = "gtocore.techtree.queue.state.unloaded";
    @RegisterLanguage(cn = "已移除", en = "Missing")
    private static final String STATE_MISSING = "gtocore.techtree.queue.state.missing";
    @RegisterLanguage(cn = "无权限", en = "No access")
    private static final String STATE_NO_ACCESS = "gtocore.techtree.queue.state.no_access";
    @RegisterLanguage(cn = "玻璃 %s，槽位 %s，配方 %s", en = "Glass %s, Slots %s, Recipes %s")
    private static final String DETAIL_CAPACITY = "gtocore.techtree.queue.detail.capacity";
    @RegisterLanguage(cn = "正在研究中（%s 台）", en = "Researching (%s)")
    private static final String RESEARCHING_COUNT = "gtocore.techtree.queue.researching_count";
    @RegisterLanguage(cn = "点击取消该科技正在进行的研究", en = "Click to cancel ongoing research for this node")
    private static final Component CANCEL_NODE_TIP = Component.translatable("gtocore.techtree.queue.cancel_node_tip");
    @RegisterLanguage(cn = "上限 %s", en = "Cap %s")
    private static final String CAP_LINE = "gtocore.techtree.queue.cap_line";
    @RegisterLanguage(cn = "发起人", en = "Initiator")
    private static final Component LINE_REQUESTER = Component.translatable("gtocore.techtree.queue.requester");
    @RegisterLanguage(cn = "区块未加载，无法读取或推进研究", en = "Chunk unloaded; research cannot progress")
    private static final Component DETAIL_UNLOADED = Component.translatable("gtocore.techtree.queue.detail.unloaded");
    @RegisterLanguage(cn = "该位置已不存在科研数据中心，可点击右上角移除", en = "No Research Data Center at this position; click remove")
    private static final Component DETAIL_MISSING = Component.translatable("gtocore.techtree.queue.detail.missing");

    private record LaunchRequest(int nodeCode, int slotIndex) {}

    private static final StreamCodec<FriendlyByteBuf, LaunchRequest> LAUNCH_CODEC = new StreamCodec<>() {

        @Override
        public void encode(FriendlyByteBuf buf, LaunchRequest value) {
            buf.writeVarInt(value.nodeCode());
            buf.writeVarInt(value.slotIndex());
        }

        @Override
        public LaunchRequest decode(FriendlyByteBuf buf) {
            return new LaunchRequest(buf.readVarInt(), buf.readVarInt());
        }
    };

    private TeamResearchQueueUI() {}

    public enum SlotState {

        RESEARCHING(STATE_RESEARCHING, Level.GOOD),
        PAUSED(STATE_PAUSED, Level.WARNING),
        IDLE(STATE_IDLE, Level.NORMAL),
        UNFORMED(STATE_UNFORMED, Level.ERROR),
        UNLOADED(STATE_UNLOADED, Level.WARNING),
        MISSING(STATE_MISSING, Level.ERROR),
        NO_ACCESS(STATE_NO_ACCESS, Level.ERROR);

        private final Component text;
        private final Level level;

        SlotState(String key, Level level) {
            this.text = Component.translatable(key);
            this.level = level;
        }
    }

    public static final class Context {

        private final Player player;
        @Nullable
        private final MinecraftServer server;
        private final O2OOpenCacheHashMap<DataCenterPos, Entry> entries = new O2OOpenCacheHashMap<>();
        private final ArrayList<Entry> current = new ArrayList<>();
        private final ArrayList<TechNode> researching = new ArrayList<>();
        private List<DataCenterPos> positions = Collections.emptyList();
        private int lastModCount = -1;
        private int version;
        private int refreshedTick = Integer.MIN_VALUE;
        private int researchingCount;
        private int idleCount;
        private long totalCwu = -1;
        private Component totalCwuText = NONE;
        private int summaryTotal = -1, summaryActive = -1, summaryIdle = -1;
        private Component summaryText = NONE;
        @Nullable
        private DataCenterPos selectedPos;

        public Context(Player player, @Nullable DataCenterPos initialSelected) {
            this.player = player;
            this.server = player.level().isClientSide ? null : player.getServer();
            this.selectedPos = initialSelected;
        }

        public Player player() {
            return player;
        }

        private void refresh() {
            if (server == null) return;
            int tick = server.getTickCount();
            if (tick == refreshedTick) return;
            refreshedTick = tick;
            int mod = TeamDataCenterSavedData.getModCount();
            if (mod != lastModCount) {
                lastModCount = mod;
                positions = new ArrayList<>(TeamDataCenterSavedData.getTeamDataCenters(player.getUUID()));
                version++;
            }
            current.clear();
            researching.clear();
            researchingCount = 0;
            idleCount = 0;
            long cwu = 0;
            for (var pos : positions) {
                var entry = entries.computeIfAbsent(pos, Entry::new);
                entry.update(server, player, tick);
                current.add(entry);
                if (entry.machine != null && entry.node != null) {
                    researchingCount++;
                    if (!researching.contains(entry.node)) researching.add(entry.node);
                }
                if (entry.isIdle()) idleCount++;
                if (entry.machine != null) cwu += entry.maxCwu;
            }
            if (selectedPos != null && !positions.contains(selectedPos)) {
                selectedPos = null;
            }
            if (cwu != totalCwu) {
                totalCwu = cwu;
                totalCwuText = Component.literal(FormattingUtil.formatNumbers(cwu) + " CWU/t");
            }
            if (positions.size() != summaryTotal || researchingCount != summaryActive || idleCount != summaryIdle) {
                summaryTotal = positions.size();
                summaryActive = researchingCount;
                summaryIdle = idleCount;
                summaryText = Component.translatable(VALUE_CENTERS, summaryTotal, summaryActive, summaryIdle);
            }
        }

        private void invalidate() {
            refreshedTick = Integer.MIN_VALUE;
        }

        public List<DataCenterPos> positions() {
            refresh();
            return positions;
        }

        public int version() {
            refresh();
            return version;
        }

        public List<TechNode> researchingNodes() {
            refresh();
            return researching;
        }

        public int selectedIndex() {
            refresh();
            return selectedPos == null ? -1 : positions.indexOf(selectedPos);
        }

        public void toggleSelect(int index) {
            refresh();
            if (index < 0 || index >= positions.size()) {
                selectedPos = null;
                return;
            }
            var target = positions.get(index);
            selectedPos = target.equals(selectedPos) ? null : target;
        }

        public void toggleSelectPos(DataCenterPos pos) {
            refresh();
            if (!positions.contains(pos)) {
                selectedPos = null;
                return;
            }
            selectedPos = pos.equals(selectedPos) ? null : pos;
        }

        @Nullable
        private Entry entry(DataCenterPos pos) {
            refresh();
            return server == null ? null : entries.get(pos);
        }

        @Nullable
        private Entry entryAt(int index) {
            refresh();
            if (index < 0 || index >= current.size()) return null;
            return current.get(index);
        }

        private int indexOf(DataCenterPos pos) {
            refresh();
            return positions.indexOf(pos);
        }

        private int researchingCountFor(TechNode node) {
            refresh();
            int count = 0;
            for (var entry : current) {
                if (entry.machine != null && entry.node == node) count++;
            }
            return count;
        }

        private boolean hasAnyIdle() {
            refresh();
            return idleCount > 0;
        }

        private boolean isSelectedIdle() {
            var entry = entryAt(selectedIndex());
            return entry != null && entry.isIdle();
        }

        private boolean isSelectedResearching(TechNode node) {
            var entry = entryAt(selectedIndex());
            return entry != null && entry.machine != null && entry.node == node;
        }

        public boolean startOnSlot(TechNode node, int slotIndex) {
            if (server == null) return false;
            invalidate();
            var entry = entryAt(slotIndex);
            if (entry == null || !entry.isIdle() || entry.machine == null) return false;
            var team = TechTreeSavedData.getTeamUUID(player);
            if (TechTreeSavedData.isUnlocked(team, node) || !TechTreeSavedData.isPrerequisitesUnlocked(team, node)) return false;
            if (DataCenter.tryRecheckResearch(player, node)) {
                invalidate();
                return true;
            }
            entry.machine.startResearch(player, node);
            invalidate();
            return true;
        }

        public void cancelNode(TechNode node) {
            if (server == null) return;
            invalidate();
            for (var entry : current) {
                if (entry.machine != null && entry.node == node) entry.machine.cancelResearch(player);
            }
            invalidate();
        }

        public void cancelSlot(DataCenterPos pos) {
            if (server == null) return;
            invalidate();
            var entry = entry(pos);
            if (entry != null && entry.machine != null && entry.node != null) {
                entry.machine.cancelResearch(player);
                invalidate();
            }
        }

        public void removeMissing(DataCenterPos pos) {
            if (server == null) return;
            invalidate();
            var entry = entry(pos);
            if (entry != null && entry.state == SlotState.MISSING) {
                TeamDataCenterSavedData.unregister(player.getUUID(), pos);
                if (pos.equals(selectedPos)) selectedPos = null;
                invalidate();
            }
        }
    }

    private static final class Entry {

        private final DataCenterPos pos;
        @Nullable
        private DataCenter machine;
        private SlotState state = SlotState.UNLOADED;
        @Nullable
        private TechNode node;
        @Nullable
        private UUID requester;
        private long maxCwu;
        private int slots;
        private int recipes;
        private int glassTier;
        private int heavyTick = Integer.MIN_VALUE;
        @Nullable
        private UUID requesterTextFor;
        private Component requesterText = NONE;
        private long maxCwuTextFor = -1;
        private Component maxCwuText = NONE;
        private Component capacityText = Component.empty();
        private Component detailText = Component.empty();

        private Entry(DataCenterPos pos) {
            this.pos = pos;
        }

        private void update(MinecraftServer server, Player player, int tick) {
            machine = null;
            node = null;
            requester = null;
            var level = server.getLevel(pos.dimension());
            var blockPos = pos.pos();
            if (level == null) {
                state = SlotState.MISSING;
            } else if (!level.isLoaded(blockPos)) {
                state = SlotState.UNLOADED;
            } else if (!(MetaMachine.getMachine(level, blockPos) instanceof DataCenter center)) {
                state = SlotState.MISSING;
            } else if (!MachineOwner.canOpenOwnerMachine(player, center)) {
                state = SlotState.NO_ACCESS;
            } else {
                machine = center;
                node = center.getSelectedNode();
                requester = node == null ? null : center.getResearchRequester();
                if (!center.isFormed()) state = SlotState.UNFORMED;
                else if (node == null) state = SlotState.IDLE;
                else state = center.isActive() && !center.isResearchBlocked() ? SlotState.RESEARCHING : SlotState.PAUSED;
                if (tick < heavyTick || tick - heavyTick >= HEAVY_REFRESH_TICKS) {
                    heavyTick = tick;
                    boolean formed = center.isFormed();
                    maxCwu = formed ? center.getCWUInputLimit() : 0L;
                    int newSlots = center.getTotalDataSlots();
                    int newRecipes = formed ? center.getExistRecipes().size() : 0;
                    int newGlass = Math.max(0, Math.min(center.getCasingTier(GTORecipeDataKeys.GLASS_TIER), GTValues.VNF.length - 1));
                    if (newSlots != slots || newRecipes != recipes || newGlass != glassTier || capacityText.getContents() == Component.empty().getContents()) {
                        slots = newSlots;
                        recipes = newRecipes;
                        glassTier = newGlass;
                        capacityText = Component.translatable(DETAIL_CAPACITY, GTValues.VNF[glassTier], FormattingUtil.formatNumbers(slots), FormattingUtil.formatNumbers(recipes));
                    }
                }
            }
            if (requester == null ? requesterTextFor != null : !requester.equals(requesterTextFor)) {
                requesterTextFor = requester;
                requesterText = requester == null ? NONE : Component.literal(server.getProfileCache() == null ? requester.toString() :
                        server.getProfileCache().get(requester).map(profile -> profile.getName()).orElse(requester.toString()));
            }
            long shownCwu = machine == null ? -1 : maxCwu;
            if (shownCwu != maxCwuTextFor) {
                maxCwuTextFor = shownCwu;
                maxCwuText = shownCwu < 0 ? NONE : Component.literal(FormattingUtil.formatNumbers(shownCwu) + " CWU/t");
            }
            detailText = switch (state) {
                case PAUSED -> machine != null && machine.isResearchBlocked() ? DataCenter.LANG_PREREQUISITES_NOT_RESEARCHED : Component.translatable(DataCenter.LANG_RESEARCH_IDLE);
                case UNLOADED -> DETAIL_UNLOADED;
                case MISSING -> DETAIL_MISSING;
                default -> Component.empty();
            };
        }

        private boolean isIdle() {
            return machine != null && state == SlotState.IDLE;
        }
    }

    public static Component locationText(DataCenterPos pos) {
        var p = pos.pos();
        var id = pos.dimension().location();
        return Component.translatable(SLOT_LOCATION, p.getX(), p.getY(), p.getZ(), "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString());
    }

    public static UIElement createPanel(Context context, Consumer<TechNode> focusNode, boolean remote, int height) {
        var panel = UIElement.column(PANEL_WIDTH).layout(l -> l.height(height).gapAll(UISizes.GAP));

        var summary = new StatusPanel();
        summary.addLine(LINE_CENTERS, () -> {
            context.refresh();
            return context.summaryText;
        });
        summary.addLine(LINE_TOTAL_CWU, () -> {
            context.refresh();
            return context.totalCwuText;
        });
        panel.addChild(summary);

        var titleRow = UIElement.centeredRow(UISizes.CONTROL_HEIGHT);
        var title = TextLine.constant(0, HEADER_QUEUE);
        title.layout(l -> l.flex(1));
        titleRow.addChildren(title, InfoIcon.info(HELP_BIND, HELP_SELECT, HELP_PICK));
        panel.addChild(titleRow);

        int fixedHeight = StatusPanel.heightFor(2) + UISizes.CONTROL_HEIGHT + UISizes.GAP * 2;
        int trayHeight = Math.max(UISizes.SLOT_SIZE * 4, height - fixedHeight);
        var tray = new ScrollerView("techtree.queue.tray", PANEL_WIDTH, trayHeight).setResizable(false);
        tray.setBackground(UITheme.TRAY);
        tray.setViewportInset(1);

        var cards = ServerList.of(TeamDataCenterSavedData.POS_CODEC, context::positions, pos -> slotCard(context, pos, remote, focusNode))
                .version(context::version)
                .emptyText(EMPTY_QUEUE)
                .rowsLayout(l -> l.column().width(PANEL_WIDTH - 2 - UISizes.GAP * 2).gapAll(UISizes.GAP));
        var content = UIElement.column(LayoutStyle.AUTO).layout(l -> l.paddingAll(UISizes.GAP)).addChild(cards);
        tray.addScrollViewChild(content);
        panel.addChild(tray);
        return panel;
    }

    private static UIElement slotCard(Context context, DataCenterPos pos, boolean remote, Consumer<TechNode> focusNode) {
        var card = new SelectableSlotCard(context, pos);

        var header = UIElement.centeredRow(UISizes.CONTROL_HEIGHT);
        var slotTitle = TextLine.of(LayoutStyle.AUTO, () -> Component.translatable(SLOT_NAME, Math.max(1, context.indexOf(pos) + 1)));
        slotTitle.layout(l -> l.flex(1));
        var removeBtn = Button.glyph("×").setOnServerClick(() -> context.removeMissing(pos));
        removeBtn.tooltips(REMOVE_MISSING_TIP);
        var removeWrap = UIElement.column(LayoutStyle.AUTO).addChild(removeBtn);
        boolean isMissing = !remote && context.entry(pos) != null && context.entry(pos).state == SlotState.MISSING;
        removeWrap.setDisplay(isMissing);
        card.addSyncValue(SyncValue.ofBool(() -> {
            var e = context.entry(pos);
            return e != null && e.state == SlotState.MISSING;
        }, isMissing).onChanged(removeWrap::setDisplay));
        header.addChildren(ItemView.of(ExResearchMachines.DATA_CENTER.asStack()), slotTitle, removeWrap);
        card.addChild(header);

        var locLine = TextLine.constant(LayoutStyle.AUTO, locationText(pos)).bindClientColor(UITheme::textSecondary);
        card.addChild(locLine);

        var status = new StatusPanel();
        status.addLine(DataCenter.LANG_LINE_STATE, () -> {
            var e = context.entry(pos);
            return e == null ? NONE : e.state.text;
        }).bindLevel(() -> {
            var e = context.entry(pos);
            return e == null ? Level.NORMAL : e.state.level;
        }).bindDetail(() -> {
            var e = context.entry(pos);
            return e == null ? Component.empty() : e.detailText;
        });
        status.addLine(DataCenter.LANG_LINE_MAX_CWU, () -> {
            var e = context.entry(pos);
            return e == null ? NONE : e.maxCwuText;
        }).bindDetail(() -> {
            var e = context.entry(pos);
            return e == null || e.machine == null ? Component.empty() : e.capacityText;
        });
        status.addLine(TechNodeLine.client(DataCenter.LANG_LINE_RESEARCH, () -> {
            var e = context.entry(pos);
            return e == null ? null : e.node;
        }, focusNode));
        status.addLine(LINE_REQUESTER, () -> {
            var e = context.entry(pos);
            return e == null ? NONE : e.requesterText;
        });
        card.addChild(status);

        var progress = ProgressBar.of(LayoutStyle.AUTO, Component.translatable(DataCenter.LANG_RESEARCH_PROGRESS), 0, () -> {
            var e = context.entry(pos);
            return e == null || e.machine == null || e.node == null ? new ProgressBar.Progress(0, 1, 0) : e.machine.researchProgress();
        }).bindClientColor(UITheme::barProgress);
        progress.layout(l -> l.flex(1));
        var cancel = Button.text(UISizes.BUTTON_WIDTH, DataCenter.LANG_CANCEL_BUTTON)
                .setVariant(UITheme.ButtonVariant.DANGER)
                .setOnServerClick(() -> context.cancelSlot(pos));
        var researchRow = UIElement.centeredRow(LayoutStyle.AUTO).addChildren(progress, cancel);
        boolean researching = !remote && context.entry(pos) != null && context.entry(pos).machine != null && context.entry(pos).node != null;
        researchRow.setDisplay(researching);
        card.addSyncValue(SyncValue.ofBool(() -> {
            var e = context.entry(pos);
            return e != null && e.machine != null && e.node != null;
        }, researching).onChanged(researchRow::setDisplay));
        card.addChild(researchRow);

        return card;
    }

    private static final class SelectableSlotCard extends UIElement {

        private final Context context;
        private final DataCenterPos pos;
        private final SyncValue<Boolean> selected;
        private final RPC<Boolean> toggleRpc;

        private SelectableSlotCard(Context context, DataCenterPos pos) {
            this.context = context;
            this.pos = pos;
            layout(l -> l.column().widthAuto().paddingAll(UISizes.GAP + 2).gapAll(UISizes.GAP));
            selected = addSyncValue(SyncValue.ofBool(() -> pos.equals(context.selectedPos), false));
            toggleRpc = addRPC(ByteBufCodecs.BOOL, (p, ignored) -> context.toggleSelectPos(pos));
            bindTooltip(() -> selected.getValue() ? SLOT_SELECTED_TIP : SLOT_SELECT_TIP);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            boolean isSel = selected.getValue();
            int x = getPositionX(), y = getPositionY(), w = getSizeWidth(), h = getSizeHeight();
            (isSel ? UITheme.CARD_PRESSED : UITheme.CARD).draw(graphics, mouseX, mouseY, x, y, w, h);
            if (isSel) {
                UIDraw.fillRect(graphics, x + 1, y + 2, 2, h - 4, UITheme.STATUS_ONLINE);
            } else if (isMouseOverElement(mouseX, mouseY)) {
                UIDraw.fillRect(graphics, x + 2, y + 2, w - 4, h - 4, UITheme.SEGMENT_HOVER);
            }
            super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (super.mouseClicked(mouseX, mouseY, button)) return true;
            if (button == 0 && isMouseOverElement(mouseX, mouseY)) {
                toggleRpc.send(true);
                playButtonClickSound();
                return true;
            }
            return false;
        }
    }

    public static void attachNodeResearchControls(UIElement section, TechNode node, Context context, Consumer<TechNode> openPicker) {
        var selectedIdx = section.addSyncValue(SyncValue.ofInt(context::selectedIndex, -1));
        var selectedBusySelf = section.addSyncValue(SyncValue.ofBool(() -> context.isSelectedResearching(node), false));
        var anyResearching = section.addSyncValue(SyncValue.ofInt(() -> context.researchingCountFor(node), 0));
        var recheck = section.addSyncValue(SyncValue.ofBool(() -> DataCenter.canRecheckResearch(context.player(), node), false));

        var launchRpc = section.addRPC(LAUNCH_CODEC, (p, req) -> {
            var target = TechTreeView.decodeNode(req.nodeCode());
            if (target == null) return;
            if (DataCenter.tryRecheckResearch(p, target)) {
                context.invalidate();
                return;
            }
            context.startOnSlot(target, req.slotIndex());
        });
        var cancelRpc = section.addRPC(ByteBufCodecs.VAR_INT, (p, code) -> {
            var target = TechTreeView.decodeNode(code);
            if (target == null) return;
            int sel = context.selectedIndex();
            if (sel >= 0 && context.isSelectedResearching(target)) {
                var e = context.entryAt(sel);
                if (e != null && e.machine != null) e.machine.cancelResearch(p);
                context.invalidate();
            } else {
                context.cancelNode(target);
            }
        });
        var recheckRpc = section.addRPC(ByteBufCodecs.VAR_INT, (p, code) -> {
            var target = TechTreeView.decodeNode(code);
            if (target != null) {
                DataCenter.tryRecheckResearch(p, target);
                context.invalidate();
            }
        });

        int nodeCode = TechTreeView.encodeNode(node);
        var button = Button.of(LayoutStyle.AUTO)
                .bindClientText(() -> {
                    if (recheck.getValue()) return Component.translatable(DataCenter.LANG_DATA_ACCESS_RECHECK_RESEARCH).getString();
                    int sel = selectedIdx.getValue();
                    if (sel >= 0) {
                        if (selectedBusySelf.getValue()) return Component.translatable(CANCEL_ON_SLOT, sel + 1).getString();
                        return Component.translatable(LAUNCH_ON_SLOT, sel + 1).getString();
                    }
                    int count = anyResearching.getValue();
                    if (count > 0) return Component.translatable(RESEARCHING_COUNT, count).getString();
                    return LAUNCH_RESEARCH.getString();
                })
                .bindClientVariant(() -> {
                    if (recheck.getValue()) return UITheme.ButtonVariant.CONFIRM;
                    int sel = selectedIdx.getValue();
                    if (sel >= 0) return selectedBusySelf.getValue() ? UITheme.ButtonVariant.DANGER : UITheme.ButtonVariant.CONFIRM;
                    return anyResearching.getValue() > 0 ? UITheme.ButtonVariant.DANGER : UITheme.ButtonVariant.CONFIRM;
                })
                .setOnClientClick(() -> {
                    if (recheck.getValue()) {
                        recheckRpc.send(nodeCode);
                        return;
                    }
                    int sel = selectedIdx.getValue();
                    if (sel >= 0) {
                        if (selectedBusySelf.getValue()) cancelRpc.send(nodeCode);
                        else launchRpc.send(new LaunchRequest(nodeCode, sel));
                    } else if (anyResearching.getValue() > 0) {
                        cancelRpc.send(nodeCode);
                    } else {
                        openPicker.accept(node);
                    }
                })
                .bindTooltip(() -> {
                    if (recheck.getValue()) return Component.translatable(DataCenter.LANG_DATA_ACCESS_RECHECK_RESEARCH);
                    int sel = selectedIdx.getValue();
                    if (sel >= 0) {
                        if (selectedBusySelf.getValue()) return Component.translatable(DataCenter.LANG_DATA_ACCESS_CANCEL_RESEARCH);
                        return Component.translatable(LAUNCH_ON_SLOT, sel + 1);
                    }
                    if (anyResearching.getValue() > 0) return CANCEL_NODE_TIP;
                    return LAUNCH_PICK_TIP;
                });

        button.disabled(() -> TechTreeSavedData.isUnlocked(TechTreeSavedData.getTeamUUID(context.player()), node), TechNodeDetails.ALREADY_UNLOCKED_TIP);

        var idleGate = UIElement.column(LayoutStyle.AUTO).addChild(button);
        idleGate.disabled(() -> !DataCenter.canRecheckResearch(context.player(), node) &&
                context.selectedIndex() < 0 &&
                context.researchingCountFor(node) == 0 &&
                !context.positions().isEmpty() &&
                !context.hasAnyIdle(), REASON_NO_IDLE);

        var slotGate = UIElement.column(LayoutStyle.AUTO).addChild(idleGate);
        slotGate.disabled(() -> !DataCenter.canRecheckResearch(context.player(), node) &&
                context.selectedIndex() >= 0 &&
                !context.isSelectedResearching(node) &&
                !context.isSelectedIdle(), REASON_SLOT_UNAVAILABLE);

        var centerGate = UIElement.column(LayoutStyle.AUTO).addChild(slotGate);
        centerGate.disabled(() -> !DataCenter.canRecheckResearch(context.player(), node) &&
                context.positions().isEmpty(), REASON_NO_CENTER);

        section.disabled(() -> context.researchingCountFor(node) == 0 && !TechTreeSavedData.isPrerequisitesUnlocked(TechTreeSavedData.getTeamUUID(context.player()), node),
                DataCenter.LANG_PREREQUISITES_NOT_RESEARCHED);
        section.addChild(centerGate);
    }

    public static Popup createSlotPickerPopup(TechNode node, Context context, Runnable onPicked) {
        int nodeCode = TechTreeView.encodeNode(node);
        return Popup.of(() -> PICKER_TITLE, column -> {
            column.addChild(Label.constant(UISizes.POPUP_CONTENT_WIDTH, Component.translatable(PICKER_TARGET, node.getDisplayName())));
            var pickRpc = column.addRPC(LAUNCH_CODEC, (p, req) -> {
                var target = TechTreeView.decodeNode(req.nodeCode());
                if (target != null && context.startOnSlot(target, req.slotIndex())) {
                    context.invalidate();
                }
            });
            var scroller = new ScrollerView("techtree.queue.picker", UISizes.POPUP_CONTENT_WIDTH, UISizes.SLOT_SIZE * 4)
                    .setResizable(false)
                    .setAdaptiveHeight(UISizes.SLOT_SIZE * 10);
            scroller.setBackground(UITheme.TRAY);
            scroller.setViewportInset(1);
            int rowWidth = UISizes.POPUP_CONTENT_WIDTH - 2 - UISizes.GAP * 2;
            var list = ServerList.of(TeamDataCenterSavedData.POS_CODEC, context::positions, pos -> {
                var row = UIElement.section(rowWidth);
                var idx = row.addSyncValue(SyncValue.ofInt(() -> context.indexOf(pos), 0));
                var header = UIElement.centeredRow(UISizes.CONTROL_HEIGHT);
                var name = TextLine.of(LayoutStyle.AUTO, () -> Component.translatable(SLOT_NAME, Math.max(1, context.indexOf(pos) + 1)));
                name.layout(l -> l.flex(1));
                var stateLabel = TextLine.of(48, () -> {
                    var e = context.entry(pos);
                    return e == null ? NONE : e.state.text;
                }).setTextAlign(Horizontal.RIGHT).bindLevel(() -> {
                    var e = context.entry(pos);
                    return e == null ? Level.NORMAL : e.state.level;
                });
                header.addChildren(ItemView.of(ExResearchMachines.DATA_CENTER.asStack()), name, stateLabel);
                row.addChild(header);

                var info = TextLine.of(LayoutStyle.AUTO, () -> {
                    var e = context.entry(pos);
                    return Component.translatable(CAP_LINE, e == null ? NONE : e.maxCwuText);
                }).bindClientColor(UITheme::textSecondary);
                row.addChild(info);

                var pickBtn = Button.text(LayoutStyle.AUTO, PICKER_USE_SLOT)
                        .setVariant(UITheme.ButtonVariant.CONFIRM)
                        .setOnClientClick(() -> {
                            int i = idx.getValue();
                            if (i >= 0) {
                                pickRpc.send(new LaunchRequest(nodeCode, i));
                                onPicked.run();
                            }
                        })
                        .disabled(() -> {
                            var e = context.entry(pos);
                            return e == null || !e.isIdle();
                        }, REASON_PICK_SLOT_UNAVAILABLE);
                row.addChild(pickBtn);
                return row;
            }).version(context::version).emptyText(EMPTY_QUEUE).rowsLayout(l -> l.column().width(rowWidth).gapAll(UISizes.GAP));
            scroller.addScrollViewChild(UIElement.column(LayoutStyle.AUTO).layout(l -> l.paddingAll(UISizes.GAP)).addChild(list));
            column.addChild(scroller);
        });
    }
}

package com.gtocore.api.research.techtree.ui;

import com.gtocore.api.research.TeamDataCenterSavedData;
import com.gtocore.api.research.techtree.TechNode;
import com.gtocore.api.research.techtree.TechTreeManager;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.gui.fancy.FancyMachineUIWidget;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyUIProvider;
import com.gregtechceu.gtceu.api.gui.fancy.TabsWidget;
import com.gregtechceu.gtceu.uipro.LayoutStyle;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.data.SyncValue;
import com.gregtechceu.gtceu.uipro.data.UIStructure;
import com.gregtechceu.gtceu.uipro.elements.Button;
import com.gregtechceu.gtceu.uipro.elements.Form;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.window.MachineWindow;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.gto.datasynclib.datastream.codec.ByteBufCodecs;

import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 科技树界面的两种场合，用的是同一个组件（{@link TechTreeView}：画布 + 右侧悬浮的节点详情卡片），只是尺寸不同：
 * <ul>
 * <li>{@link #window}：研究窗口（数据中心的"科技树"独立窗口、科技树调试器）。<b>一个研究类别一个页面标签</b>，
 * 排在窗口顶上（{@code MachineWindow} 的标签栏），画布按屏幕撑大。详情里跳到别的树的节点时先切到那棵树的标签，再定位、打开它的详情。</li>
 * <li>EMI 配方页（{@code TechTreeEmiRecipe}）：纯客户端界面，节点所在的树，一开始打开该节点的详情；
 * 跳到别的树的节点时换成那个节点的配方页。</li>
 * </ul>
 */
public final class TechTreePage {

    public static final int CANVAS_WIDTH = 20 * UISizes.SLOT_SIZE;
    public static final int CANVAS_HEIGHT = 10 * UISizes.SLOT_SIZE;
    private static final int CANVAS_MIN_WIDTH = 14 * UISizes.SLOT_SIZE;
    private static final int CANVAS_MIN_HEIGHT = 10 * UISizes.SLOT_SIZE;
    private static final float SCREEN_FILL_RATIO = 0.90f;
    /// 研究窗口里画布以外占的宽：窗口左右内边距（详情卡片浮在画布里，不另占宽度）
    private static final int RESERVED_WIDTH = 2 * UISizes.WINDOW_PADDING_X;
    /// 画布以外占的高：顶上标签栏 + 窗口上下内边距 + 标题栏与间距
    private static final int RESERVED_HEIGHT = UISizes.PAGE_TAB_HEIGHT + UISizes.PAGE_TAB_RAISE + UISizes.WINDOW_PADDING_TOP +
            UISizes.CONTROL_HEIGHT + UISizes.SECTION_GAP + UISizes.WINDOW_PADDING_BOTTOM;

    private TechTreePage() {}

    /** 研究窗口的选项。 */
    public static final class Options {

        boolean force;
        @Nullable
        BiConsumer<UIElement, TechNode> extra;
        @Nullable
        Supplier<TechNode> initialFocus;
        @Nullable
        Supplier<TechNode> researching;
        @Nullable
        Supplier<? extends Collection<TechNode>> researchingAll;
        @Nullable
        Function<Consumer<TechNode>, IFancyUIProvider> home;
        @Nullable
        TeamResearchQueueUI.Context queueContext;

        /** 调试器：详情里显示"强制解锁"。 */
        public Options force() {
            this.force = true;
            return this;
        }

        /** 详情末尾追加的区块（两端都会调用），参数是新区块与节点。 */
        public Options extra(BiConsumer<UIElement, TechNode> extra) {
            this.extra = extra;
            return this;
        }

        /** 正在研究的节点（服务端取值，如数据中心当前的研究）：在树上用专门的样式标出。 */
        public Options researching(Supplier<TechNode> researching) {
            this.researching = researching;
            return this;
        }

        public Options researchingAll(Supplier<? extends Collection<TechNode>> researching) {
            this.researchingAll = researching;
            return this;
        }

        public Options home(Function<Consumer<TechNode>, IFancyUIProvider> home) {
            this.home = home;
            return this;
        }

        public Options teamQueue(Player player, @Nullable TeamDataCenterSavedData.DataCenterPos initialSlot) {
            this.queueContext = new TeamResearchQueueUI.Context(player, initialSlot);
            this.researchingAll = this.queueContext::researchingNodes;
            return this;
        }

        /** 打开窗口时切到这个节点所在的树、定位并打开它的详情（服务端取值，如数据中心正在研究的节点）。 */
        public Options initialFocus(Supplier<TechNode> initialFocus) {
            this.initialFocus = initialFocus;
            return this;
        }
    }

    /**
     * 研究窗口（两端都会调用）：窗口顶上每棵树一个标签，{@code extraTabs} 排在所有树之后（如开发用的编辑器）。
     * 画布按屏幕撑大，窗口始终按屏幕居中（拖拽缩放后用动画回到正中）。
     */
    public static MachineWindow window(Options options, IFancyUIProvider... extraTabs) {
        var tabs = new Tabs(options, List.of(extraTabs));
        return new MachineWindow(tabs.mainTab()).setCentered(true).setTitleFollowsTab(true);
    }

    public static UIElement inline(FancyMachineUIWidget window, Function<Consumer<TechNode>, IFancyUIProvider> home, Options options) {
        return new InlinePages(window, home, options).page;
    }

    private static final class InlinePages {

        private final List<TechTreeManager> trees = TechTreeManager.managersById();
        private final FancyMachineUIWidget window;
        private final IFancyUIProvider home;
        private final Options options;
        private final UIElement page = Form.page();
        private final UIElement content = UIElement.column(LayoutStyle.AUTO);
        private final UIStructure<Integer> selection;
        private int selected;
        @Nullable
        private TechNode pendingFocus;

        private InlinePages(FancyMachineUIWidget window, Function<Consumer<TechNode>, IFancyUIProvider> home, Options options) {
            this.window = window;
            this.home = home.apply(this::focus);
            this.options = options;
            selection = page.addStructure(ByteBufCodecs.VAR_INT, () -> selected)
                    .validate(index -> index >= 0 && index <= trees.size())
                    .apply(this::show).onRejected(() -> pendingFocus = null);
            var navigation = UIElement.centeredRow(UISizes.CONTROL_HEIGHT).layout(l -> l.gapAll(UISizes.GAP));
            navigation.addChild(tab(0, this.home.getTabIcon(), this.home.getTitle()));
            for (int i = 0; i < trees.size(); i++) {
                var tree = trees.get(i);
                navigation.addChild(tab(i + 1, tree.getIcon(), TechTreeManager.getTreeName(tree)));
            }
            page.addChildren(navigation, content);
            show(0);
        }

        private Button tab(int index, IGuiTexture icon, Component title) {
            return Button.icon(icon).setOnClientClick(() -> {
                pendingFocus = null;
                selection.request(index);
            }).setSelected(() -> selected == index).tooltips(title);
        }

        private void show(int index) {
            selected = index;
            content.clearAllWidgets();
            if (index == 0) {
                content.addChild(home.createMainPage(window));
                return;
            }
            var tree = trees.get(index - 1);
            boolean remote = window.getGui() != null ? window.getGui().entityPlayer.level().isClientSide : GTCEu.isClientThread();
            int[] size = remote ? computeClientCanvasSize(false, UISizes.CONTROL_HEIGHT + UISizes.SECTION_GAP) : new int[] { CANVAS_WIDTH, CANVAS_HEIGHT };
            var view = createView(tree, options, size[0], size[1]).setOnClientOtherTree(this::focus);
            content.addChild(view);
            if (pendingFocus != null && pendingFocus.getManager() == tree) {
                var node = pendingFocus;
                pendingFocus = null;
                runAfterOpen(() -> {
                    if (page.getParent() != null && view.getParent() == content) view.showDetails(node);
                });
            }
        }

        private void focus(TechNode node) {
            int index = trees.indexOf(node.getManager());
            if (index < 0) return;
            pendingFocus = node;
            selection.request(index + 1);
        }
    }

    /** 一个研究窗口的所有标签与跨标签的状态（两端各一份）。 */
    private static final class Tabs {

        private final Options options;
        private final List<TreeTab> trees;
        private final List<IFancyUIProvider> extraTabs;
        @Nullable
        private final IFancyUIProvider home;
        @Nullable
        private MachineWindow window;
        /// 客户端：从别的树跳过来、新页面建好后要定位并打开详情的节点
        @Nullable
        private TechNode pendingFocus;
        /// 客户端：初始定位已处理（换标签重建页面后不再重复）
        private boolean initialFocusHandled;

        private Tabs(Options options, List<IFancyUIProvider> extraTabs) {
            this.options = options;
            this.extraTabs = extraTabs;
            this.home = options.home == null ? null : new HomeTab(this, options.home.apply(this::focus));
            var managers = TechTreeManager.managersById();
            this.trees = new ArrayList<>(managers.size());
            for (var manager : managers) trees.add(new TreeTab(this, manager));
        }

        private IFancyUIProvider mainTab() {
            return home != null ? home : trees.get(0);
        }

        private void attachTabs(TabsWidget sideTabs) {
            var main = mainTab();
            sideTabs.setMainTab(main);
            for (var tree : trees) {
                if (tree != main) sideTabs.attachSubTab(tree);
            }
            for (var extra : extraTabs) sideTabs.attachSubTab(extra);
        }

        private void focus(TechNode node) {
            var target = tabOf(node.getManager());
            if (target == null || window == null) return;
            pendingFocus = node;
            window.selectTab(target);
        }

        @Nullable
        private TreeTab tabOf(TechTreeManager manager) {
            for (var tab : trees) {
                if (tab.manager == manager) return tab;
            }
            return null;
        }
    }

    /** 一棵树的页面标签。 */
    private static final class TreeTab implements IFancyUIProvider {

        private final Tabs tabs;
        private final TechTreeManager manager;

        private TreeTab(Tabs tabs, TechTreeManager manager) {
            this.tabs = tabs;
            this.manager = manager;
        }

        @Override
        public Widget createMainPage(FancyMachineUIWidget widget) {
            return create(widget, this);
        }

        /** 每棵树的标签都挂同一组标签。 */
        @Override
        public void attachSideTabs(TabsWidget sideTabs) {
            tabs.attachTabs(sideTabs);
        }

        @Override
        public IGuiTexture getTabIcon() {
            return manager.getIcon();
        }

        @Override
        public List<Component> getTabTooltips() {
            return List.of(TechTreeManager.getTreeName(manager));
        }

        @Override
        public Component getTitle() {
            return TechTreeManager.getTreeName(manager);
        }

        /** 科技树页不放玩家背包：高度留给画布。 */
        @Override
        public boolean hasPlayerInventory() {
            return false;
        }
    }

    private record HomeTab(Tabs tabs, IFancyUIProvider delegate) implements IFancyUIProvider {

        @Override
        public Widget createMainPage(FancyMachineUIWidget widget) {
            if (widget instanceof MachineWindow machineWindow) tabs.window = machineWindow;
            return delegate.createMainPage(widget);
        }

        @Override
        public void attachSideTabs(TabsWidget sideTabs) {
            tabs.attachTabs(sideTabs);
        }

        @Override
        public IGuiTexture getTabIcon() {
            return delegate.getTabIcon();
        }

        @Override
        public List<Component> getTabTooltips() {
            return delegate.getTabTooltips();
        }

        @Override
        public Component getTitle() {
            return delegate.getTitle();
        }

        @Override
        public boolean hasPlayerInventory() {
            return delegate.hasPlayerInventory();
        }
    }

    /** 一棵树的页面（两端都会执行）。 */
    private static Widget create(FancyMachineUIWidget widget, TreeTab tab) {
        var tabs = tab.tabs;
        var options = tabs.options;
        boolean remote = widget.getGui() != null ? widget.getGui().entityPlayer.level().isClientSide : GTCEu.isClientThread();
        boolean hasQueue = options.queueContext != null;
        int[] size = remote ? computeClientCanvasSize(hasQueue, 0) : new int[] { CANVAS_WIDTH, CANVAS_HEIGHT };
        var view = createView(tab.manager, options, size[0], size[1]);
        if (hasQueue) view.setQueueContext(options.queueContext);
        if (widget instanceof MachineWindow window) {
            tabs.window = window;
            view.setOnClientOtherTree(node -> {
                var target = tabs.tabOf(node.getManager());
                if (target == null) return;
                tabs.pendingFocus = node;
                window.selectTab(target);
            });
            // 客户端：从别的树跳过来——切标签重建了本页，定位并打开该节点的详情
            var pending = tabs.pendingFocus;
            if (pending != null && pending.getManager() == tab.manager) {
                tabs.pendingFocus = null;
                view.showDetails(pending);
            }
            if (options.initialFocus != null) bindInitialFocus(view, tabs, options.initialFocus);
        }
        if (!hasQueue) return view;
        Consumer<TechNode> focusNode = node -> {
            if (node.getManager() == tab.manager) view.showDetails(node);
            else tabs.focus(node);
        };
        var row = UIElement.row(LayoutStyle.AUTO).layout(l -> l.gapAll(UISizes.SECTION_GAP));
        row.addChildren(view, TeamResearchQueueUI.createPanel(options.queueContext, focusNode, remote, size[1]));
        return row;
    }

    private static TechTreeView createView(TechTreeManager manager, Options options, int width, int height) {
        var view = new TechTreeView(manager, "techtree.canvas.v2", width, height)
                .setDetailsOptions(options.force, options.extra);
        if (options.researching != null) view.setResearching(options.researching);
        if (options.researchingAll != null) view.setResearchingAll(options.researchingAll);
        return view;
    }

    @OnlyIn(Dist.CLIENT)
    private static int[] computeClientCanvasSize(boolean hasQueue, int extraHeight) {
        var mcWindow = Minecraft.getInstance().getWindow();
        int screenW = mcWindow.getGuiScaledWidth();
        int screenH = mcWindow.getGuiScaledHeight();
        var area = MachineWindow.clientScreenArea();
        double ratio = (double) screenW / Math.max(1, screenH);
        int winW = Math.min(Math.round(screenW * SCREEN_FILL_RATIO), area.width());
        int winH = Math.min(Math.round(screenH * SCREEN_FILL_RATIO), area.height());
        int fromH = (int) Math.round(winH * ratio);
        if (winW > fromH) {
            winW = fromH;
        } else {
            winH = (int) Math.round(winW / ratio);
        }
        int reservedW = RESERVED_WIDTH + (hasQueue ? TeamResearchQueueUI.PANEL_WIDTH + UISizes.SECTION_GAP : 0);
        int reservedH = RESERVED_HEIGHT + extraHeight;
        int canvasW = Math.max(CANVAS_MIN_WIDTH, winW - reservedW);
        int canvasH = Math.max(CANVAS_MIN_HEIGHT, winH - reservedH);
        return new int[] { canvasW, canvasH };
    }

    /**
     * 初始定位：服务端在打开窗口时取一次节点（之后不再跟随）、下发；客户端第一次收到时定位并打开详情，
     * 节点在别的树里就先切过去（换标签重建页面后不再重复）。
     */
    private static void bindInitialFocus(TechTreeView view, Tabs tabs, Supplier<TechNode> focus) {
        var latched = new int[] { Integer.MIN_VALUE };
        var initial = SyncValue.ofInt(() -> {
            if (latched[0] == Integer.MIN_VALUE) {
                var node = focus.get();
                latched[0] = node == null ? -1 : TechTreeView.encodeNode(node);
            }
            return latched[0];
        }, -1);
        initial.onChanged(code -> {
            if (tabs.initialFocusHandled || !view.isRemote()) return;
            var node = TechTreeView.decodeNode(code);
            if (node == null) return;
            tabs.initialFocusHandled = true;
            runAfterOpen(() -> view.showDetails(node));
        });
        view.addSyncValue(initial);
    }

    @OnlyIn(Dist.CLIENT)
    private static void runAfterOpen(Runnable task) {
        Minecraft.getInstance().tell(task);
    }
}

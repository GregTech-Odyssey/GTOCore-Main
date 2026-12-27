package com.gtocore.common.wireless.energy.map;

import com.gtolib.GTOCore;
import com.gtolib.api.wireless.energy.topology.GridBody;
import com.gtolib.api.wireless.energy.view.GridView;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UIStyleManager;
import com.gregtechceu.gtceu.uipro.window.ScreenHost;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import com.lowdragmc.lowdraglib.gui.factory.UIFactory;
import com.lowdragmc.lowdraglib.gui.modular.IUIHolder;
import com.lowdragmc.lowdraglib.gui.modular.ModularUI;
import org.jetbrains.annotations.Nullable;

public final class GridMapUIFactory extends UIFactory<GridMapTarget> {

    public static final GridMapUIFactory INSTANCE = new GridMapUIFactory();
    private static final int TERMINAL_CHROME_HEIGHT = UISizes.PAGE_TAB_HEIGHT + UISizes.PAGE_TAB_RAISE + UISizes.WINDOW_PADDING_TOP +
            UISizes.CONTROL_HEIGHT + UISizes.SECTION_GAP + UISizes.WINDOW_PADDING_BOTTOM;

    private GridMapUIFactory() {
        super(GTOCore.id("wireless_grid_map"));
    }

    public static void init() {
        UIFactory.register(INSTANCE);
    }

    public static boolean open(ServerPlayer player, int focusDimRef) {
        return INSTANCE.openUI(new GridMapTarget(focusDimRef, GridMapMode.VIEW), player);
    }

    public static ModularUI createUI(IUIHolder holder, Player player, @Nullable MetaMachine machine, int focusDimRef, GridMapMode mode) {
        var map = new GridMapRoot(new GridMapContext(player, machine, focusDimRef, mode));
        var screen = new ScreenHost() {

            @Override
            protected void onScreenResized(int width, int height) {
                map.canvas().setPreferredSize(width, height);
            }

            @Override
            protected void onUIClosed() {
                super.onUIClosed();
                if (!isRemote()) map.close();
            }
        };
        screen.setStyleOverride(UIStyleManager.STARFIELD_ID, UIStyleManager.STARFIELD_ID);
        screen.addChild(map);
        return ScreenHost.createUI(screen, holder, player);
    }

    public static GridMapRoot createPage(Player player) {
        int focus = GridView.dimRef(GridBody.of(player.level().dimension()));
        var map = new GridMapRoot(new GridMapContext(player, null, focus, GridMapMode.VIEW));
        map.canvas().setPreferredSize(12 * UISizes.SLOT_SIZE, 8 * UISizes.SLOT_SIZE)
                .fillScreen(2 * UISizes.WINDOW_PADDING_X, TERMINAL_CHROME_HEIGHT, 40 * UISizes.SLOT_SIZE, 24 * UISizes.SLOT_SIZE);
        return map;
    }

    @Override
    protected @Nullable ModularUI createUITemplate(@Nullable GridMapTarget holder, Player player) {
        return holder == null ? null : holder.createUI(player);
    }

    @Override
    protected @Nullable GridMapTarget readHolderFromSyncData(FriendlyByteBuf syncData) {
        return GridMapTarget.CODEC.decode(syncData);
    }

    @Override
    protected void writeHolderToSyncData(FriendlyByteBuf syncData, GridMapTarget holder) {
        GridMapTarget.CODEC.encode(syncData, holder);
    }
}

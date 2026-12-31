package com.gtocore.api.gui;

import com.gtolib.GTOCore;
import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;

import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.animation.UIClock;
import com.gregtechceu.gtceu.uipro.data.SyncValue;
import com.gregtechceu.gtceu.uipro.render.UIDraw;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.lowdragmc.lowdraglib.utils.Position;
import com.mojang.blaze3d.systems.RenderSystem;
import org.jetbrains.annotations.Nullable;

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

/** 裂变堆左侧压力表。压力条与表盘共用实际压力，只有表盘留有超压区间。 */
@DataGeneratorScanned
public final class PressureGauge extends UIElement {

    @RegisterLanguage(cn = "当前堆压：%s MPa", en = "Reactor pressure: %s MPa")
    private static final String CURRENT = "gtocore.machine.aqueous.gauge.current";
    @RegisterLanguage(cn = "高温增压：%s MPa/s", en = "Heat: %s MPa/s")
    private static final String THERMAL = "gtocore.machine.aqueous.gauge.thermal";
    @RegisterLanguage(cn = "水冷增压：%s MPa/s", en = "Water cooling: %s MPa/s")
    private static final String COOLING = "gtocore.machine.aqueous.gauge.cooling";
    @RegisterLanguage(cn = "发电降压：%s MPa/s", en = "Power generation: %s MPa/s")
    private static final String GENERATION = "gtocore.machine.aqueous.gauge.generation";
    @RegisterLanguage(cn = "实时压变：%s MPa/s（最近 1 秒）", en = "Pressure change: %s MPa/s (last second)")
    private static final String CHANGE = "gtocore.machine.aqueous.gauge.change";

    public enum Scale {

        HV(20, 25),
        EV(40, 50),
        IV(80, 90);

        private final int barMaxMPa;
        private final int dialMaxMPa;

        Scale(int barMaxMPa, int dialMaxMPa) {
            this.barMaxMPa = barMaxMPa;
            this.dialMaxMPa = dialMaxMPa;
        }

        public int barMaxMPa() {
            return barMaxMPa;
        }

        public int dialMaxMPa() {
            return dialMaxMPa;
        }

        boolean overload(int tenths) {
            return tenths > barMaxMPa * 10;
        }

        boolean warningFace(int tenths, long millis) {
            return overload(tenths) && millis / 500 % 2 == 1;
        }

        boolean danger(int tenths) {
            return this == HV && tenths >= 230;
        }

        float angle(int tenths) {
            return 135f + 270f * Math.clamp((tenths - 1f) / (dialMaxMPa * 10 - 1), 0f, 1f);
        }
    }

    // 图集上两行是三档白底、橙黄底表盘，末行左端是固定的像素轴心。
    private static final ResourceLocation ATLAS = GTOCore.id("textures/gui/uipro/pressure_gauge.png");
    private static final int DIAL = 73;
    private static final int CENTER = DIAL / 2;
    private static final int NEEDLE_RADIUS = 18;
    private static final int HUB = 9;
    private static final int ATLAS_WIDTH = DIAL * 3;
    private static final int ATLAS_HEIGHT = DIAL * 2 + HUB;
    private static final int WIDTH = DIAL + 2 * UISizes.WINDOW_PADDING_X + UISizes.SECTION_GAP;
    private static final int HEIGHT = DIAL + UISizes.WINDOW_PADDING_TOP + UISizes.WINDOW_PADDING_BOTTOM;

    private final Scale scale;
    private final SyncValue<Integer> reading;
    @Nullable
    private Details details;
    private int displayed = -1;
    private int needleX, needleY;

    public PressureGauge(Scale scale, IntSupplier pressureTenths) {
        this.scale = scale;
        layout(l -> l.size(WIDTH, HEIGHT));
        reading = addSyncValue(SyncValue.ofInt(pressureTenths::getAsInt, 1));
    }

    public void bindDetails(DoubleSupplier pressure, DoubleSupplier thermal, DoubleSupplier cooling, DoubleSupplier generationLoss, IntSupplier tick) {
        details = new Details(pressure, thermal, cooling, generationLoss, tick);
    }

    // 仅在均相堆界面打开时采样。按百分位同步悬浮信息，独立于指针的十分位读数。
    private final class Details {

        private final SyncValue<Integer> current, thermal, cooling, generation, change;
        private int sampleTick = -1;
        private double samplePressure;
        private int lastChange;
        private boolean dirty = true;

        private Details(DoubleSupplier pressure, DoubleSupplier heatRate, DoubleSupplier coolingRate, DoubleSupplier loss, IntSupplier tick) {
            current = bind(() -> hundredths(pressure.getAsDouble()));
            thermal = bind(() -> hundredths(heatRate.getAsDouble()));
            cooling = bind(() -> hundredths(coolingRate.getAsDouble()));
            generation = bind(() -> -hundredths(loss.getAsDouble()));
            change = bind(() -> sampleChange(pressure.getAsDouble(), tick.getAsInt()));
        }

        private SyncValue<Integer> bind(IntSupplier value) {
            return addSyncValue(SyncValue.ofInt(value::getAsInt, 0).onChanged(ignored -> dirty = true));
        }

        private int sampleChange(double pressure, int tick) {
            // 直接用泄压后的堆压作差，不用三项舍入值相加。
            if (sampleTick < 0 || tick < sampleTick) {
                lastChange = 0;
            } else if (tick - sampleTick >= 20) {
                lastChange = hundredths((pressure - samplePressure) * 20 / (tick - sampleTick));
            } else return lastChange;
            sampleTick = tick;
            samplePressure = pressure;
            return lastChange;
        }

        @OnlyIn(Dist.CLIENT)
        private void refresh() {
            if (!dirty) return;
            dirty = false;
            int delta = change.getValue();
            int hundredths = current.getValue();
            setHoverTooltips(
                    Component.translatable(CURRENT, decimal(hundredths, false)).withStyle(
                            hundredths >= 2300 ? ChatFormatting.RED : hundredths > 2000 ? ChatFormatting.GOLD : ChatFormatting.WHITE),
                    Component.translatable(THERMAL, decimal(thermal.getValue(), true)).withStyle(ChatFormatting.GOLD),
                    Component.translatable(COOLING, decimal(cooling.getValue(), true)).withStyle(ChatFormatting.GOLD),
                    Component.translatable(GENERATION, decimal(generation.getValue(), true)).withStyle(ChatFormatting.AQUA),
                    Component.translatable(CHANGE, decimal(delta, true)).withStyle(
                            delta > 0 ? ChatFormatting.RED : delta < 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        }
    }

    private static int hundredths(double value) {
        return (int) Math.round(value * 100);
    }

    private static String decimal(int value, boolean signed) {
        int magnitude = Math.abs(value);
        var text = new StringBuilder(8);
        if (value < 0) text.append('−');
        else if (signed && value > 0) text.append('+');
        return text.append(magnitude / 100).append('.').append(magnitude / 10 % 10).append(magnitude % 10).toString();
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (details != null && isMouseOverElement(mouseX, mouseY)) details.refresh();
        super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
    }

    // 配置按钮在建页结束时才排完。面板跟随按钮列底部，连接杆贴住主窗口左边缘。
    @OnlyIn(Dist.CLIENT)
    private void place() {
        var panel = getParent();
        int right = panel.getSizeWidth() - 1;
        int top = panel.getSizeHeight() + UISizes.SECTION_GAP;
        int available = Math.min(panel.getPositionX() + right, gui.getScreenHeight() - panel.getPositionY() - top + WIDTH - HEIGHT);
        int width = Math.clamp(available - UISizes.GAP, 1, WIDTH);
        if (width != getSizeWidth()) layout(l -> l.size(width, Math.max(1, width - WIDTH + HEIGHT)));
        if (getSelfPositionX() != right - width || getSelfPositionY() != top) setSelfPosition(new Position(right - width, top));
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        place();
        super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
        int x = getPositionX(), y = getPositionY();
        int width = getSizeWidth() - UISizes.SECTION_GAP, height = getSizeHeight();
        if (width < UISizes.SLOT_SIZE) return;
        UITheme.drawWindowConnector(graphics, x + width, y + height / 6, UISizes.SECTION_GAP);
        UITheme.drawWindowConnector(graphics, x + width, y + height * 5 / 6, UISizes.SECTION_GAP);
        UITheme.WINDOW.draw(graphics, mouseX, mouseY, x, y, width, height);

        int value = reading.getValue();
        if (displayed != value) {
            displayed = value;
            double angle = Math.toRadians(scale.angle(value));
            needleX = (int) Math.round(Math.cos(angle) * NEEDLE_RADIUS);
            needleY = (int) Math.round(Math.sin(angle) * NEEDLE_RADIUS);
            if (details == null) setHoverTooltips(Component.literal(Double.toString(value / 10.0)).append(" MPa").withStyle(
                    scale.danger(value) ? ChatFormatting.RED : scale.overload(value) ? ChatFormatting.GOLD : ChatFormatting.WHITE),
                    Component.literal("0.1–").append(Integer.toString(scale.dialMaxMPa())).append(" MPa").withStyle(ChatFormatting.GRAY));
        }

        // 保持窗口边框、连杆为原生尺寸，窄屏只缩放表盘。
        int padding = Math.max(4, Math.round(width * UISizes.WINDOW_PADDING_X / (float) (WIDTH - UISizes.SECTION_GAP)));
        float zoom = (width - 2 * padding) / (float) DIAL;
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x + padding, y + padding + UISizes.WINDOW_PADDING_TOP - UISizes.WINDOW_PADDING_X, 0);
        pose.scale(zoom, zoom, 1);
        RenderSystem.enableBlend();
        int row = scale.warningFace(value, UIClock.millis()) ? DIAL : 0;
        boolean critical = row != 0 && scale.danger(value);
        if (critical) RenderSystem.setShaderColor(1f, 0.42f, 0.42f, 1f);
        graphics.blit(ATLAS, 0, 0, scale.ordinal() * DIAL, row, DIAL, DIAL, ATLAS_WIDTH, ATLAS_HEIGHT);
        if (critical) RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        drawNeedle(graphics);
        pose.popPose();
    }

    @OnlyIn(Dist.CLIENT)
    private void drawNeedle(GuiGraphics graphics) {
        int tailX = CENTER - needleX / 3, tailY = CENTER - needleY / 3;
        int tipX = CENTER + needleX, tipY = CENTER + needleY;
        UIDraw.line(graphics, tailX, tailY, tipX, tipY, 2, 0xFF2750A3, 0, 0, DIAL, DIAL);
        UIDraw.line(graphics, tailX, tailY, tipX, tipY, 1, 0xFF2F66D8, 0, 0, DIAL, DIAL);
        UIDraw.endLines(graphics);
        RenderSystem.enableBlend();
        graphics.blit(ATLAS, CENTER - HUB / 2, CENTER - HUB / 2, 0, DIAL * 2, HUB, HUB, ATLAS_WIDTH, ATLAS_HEIGHT);
    }
}

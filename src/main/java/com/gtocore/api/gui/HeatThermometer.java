package com.gtocore.api.gui;

import com.gtocore.common.cover.HeatInterfaceCover;

import com.gtolib.GTOCore;
import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.capability.IHeatContainer;
import com.gtolib.api.machine.heat.AmbientTemperature;
import com.gtolib.api.machine.heat.HeatHandler;
import com.gtolib.api.machine.heat.feature.IHeatContainerMachine;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.IExplosionMachine;
import com.gregtechceu.gtceu.uipro.Level;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.animation.UIClock;
import com.gregtechceu.gtceu.uipro.data.SyncValue;
import com.gregtechceu.gtceu.uipro.render.UIClip;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uipro.window.MachineWindow;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.gto.datasynclib.datastream.codec.StreamCodec;

import com.mojang.blaze3d.systems.RenderSystem;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;

/** A UIPro window accessory; only open UIs sample and synchronize thermal telemetry. */
@DataGeneratorScanned
public final class HeatThermometer extends UIElement {

    /** 没有热容器时，仅显示环境温度，不向外提供热量接口。 */
    public interface AmbientDisplay {

        long getThermometerScale();
    }

    /** 堆温独立于热容器。只在显示绝对温度时换算单位，温变速率不加偏移量。 */
    public interface ReactorDisplay {

        double KELVIN_OFFSET = 273.15;

        default boolean useKelvin() {
            return false;
        }

        double temperatureC();

        int temperatureLimitC();

        int normalTemperatureC();

        double heatingRateC();

        double ambientLossC();

        double coolingRateC();

        static Level warning(double temperature, int normalTemperature) {
            if (temperature >= (normalTemperature == 820 ? 880 : 450)) return Level.ERROR;
            return temperature > normalTemperature ? Level.WARNING : Level.NORMAL;
        }
    }

    @RegisterLanguage(cn = "当前堆温：%s °C", en = "Core temperature: %s °C")
    private static final String CORE = "gtocore.machine.aqueous.thermometer.core";
    @RegisterLanguage(cn = "环境温度：%s °C", en = "Ambient temperature: %s °C")
    private static final String AMBIENT = "gtocore.machine.aqueous.thermometer.ambient";
    @RegisterLanguage(cn = "正常工作温度：%s °C", en = "Operating temperature: %s °C")
    private static final String OPERATING = "gtocore.machine.aqueous.thermometer.operating";
    @RegisterLanguage(cn = "裂变升温：%s °C/s", en = "Fission heating: %s °C/s")
    private static final String HEATING = "gtocore.machine.aqueous.thermometer.heating";
    @RegisterLanguage(cn = "环境散热：%s °C/s", en = "Ambient cooling: %s °C/s")
    private static final String PASSIVE_LOSS = "gtocore.machine.aqueous.thermometer.passive";
    @RegisterLanguage(cn = "水冷降温：%s °C/s", en = "Water cooling: %s °C/s")
    private static final String WATER_COOLING = "gtocore.machine.aqueous.thermometer.water";
    @RegisterLanguage(cn = "实时温变：%s °C/s（最近 1 秒）", en = "Temperature change: %s °C/s (last second)")
    private static final String CHANGE = "gtocore.machine.aqueous.thermometer.change";
    @RegisterLanguage(cn = "当前堆温：%s K", en = "Core temperature: %s K")
    private static final String CORE_K = "gtocore.machine.sodium.thermometer.core";
    @RegisterLanguage(cn = "裂变升温：%s K/s", en = "Fission heating: %s K/s")
    private static final String HEATING_K = "gtocore.machine.sodium.thermometer.heating";
    @RegisterLanguage(cn = "环境散热：%s K/s", en = "Ambient cooling: %s K/s")
    private static final String PASSIVE_LOSS_K = "gtocore.machine.sodium.thermometer.passive";
    @RegisterLanguage(cn = "冷却降温：%s K/s", en = "Coolant heat removal: %s K/s")
    private static final String COOLING_K = "gtocore.machine.sodium.thermometer.cooling";

    public static final int WIDTH = 16;
    private static final int CAP_HEIGHT = 4;
    private static final int BULB_HEIGHT = 14;
    private static final ResourceLocation ATLAS = GTOCore.id("textures/gui/uipro/thermometer.png");
    private static final ResourceLocation SPECTRUM = GTOCore.id("textures/gui/uipro/thermometer_spectrum.png");

    private record ReactorRates(int normalTemperature, double heating, double ambientLoss, double cooling, boolean kelvin) {}

    private record Reading(boolean enabled, double temperature, double capacity, double transfer, double cooldown,
                           double ambient, double change, long heat, long maximum, long explosion, @Nullable ReactorRates rates) {

        private static final Reading HIDDEN = new Reading(false, 0, 0, 0, 0, 0, 0, 0, 0, 0, null);

        private static Reading reactor(double temperature, double change, long limit, ReactorRates rates) {
            return new Reading(true, temperature, 0, 0, 0, 20, change, 0, limit, limit, rates);
        }
    }

    private static final StreamCodec<FriendlyByteBuf, Reading> CODEC = new StreamCodec<>() {

        @Override
        public void encode(FriendlyByteBuf buffer, Reading value) {
            // 0 隐藏，1 热容器，2 摄氏堆温，3 开尔文堆温。两种堆温共用同一组原始读数。
            if (value.rates() != null) {
                buffer.writeByte(value.rates().kelvin() ? 3 : 2);
                buffer.writeDouble(value.temperature());
                buffer.writeDouble(value.change());
                buffer.writeVarLong(value.explosion());
                buffer.writeVarInt(value.rates().normalTemperature());
                buffer.writeDouble(value.rates().heating());
                buffer.writeDouble(value.rates().ambientLoss());
                buffer.writeDouble(value.rates().cooling());
                return;
            }
            buffer.writeBoolean(value.enabled());
            if (!value.enabled()) return;
            buffer.writeDouble(value.temperature());
            buffer.writeDouble(value.capacity());
            buffer.writeDouble(value.transfer());
            buffer.writeDouble(value.cooldown());
            buffer.writeDouble(value.ambient());
            buffer.writeDouble(value.change());
            buffer.writeVarLong(value.heat());
            buffer.writeVarLong(value.maximum());
            buffer.writeVarLong(value.explosion());
        }

        @Override
        public Reading decode(FriendlyByteBuf buffer) {
            byte type = buffer.readByte();
            if (type == 0) return Reading.HIDDEN;
            if (type == 2 || type == 3) {
                return Reading.reactor(buffer.readDouble(), buffer.readDouble(), buffer.readVarLong(),
                        new ReactorRates(buffer.readVarInt(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), type == 3));
            }
            return new Reading(true, buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                    buffer.readDouble(), buffer.readDouble(), buffer.readVarLong(), buffer.readVarLong(), buffer.readVarLong(), null);
        }
    };

    private final MachineWindow window;
    private final SyncValue<Reading> reading;
    private Reading sampled = Reading.HIDDEN;
    @Nullable
    private Object sampledSource;
    private int sampleTime;
    private double sampleTemperature;
    private double temperatureChange;
    @Nullable
    private Reading tooltipReading;
    private final ArrayList<Component> tooltip = new ArrayList<>(10);

    public HeatThermometer(MachineWindow window) {
        this.window = window;
        layout(l -> l.size(WIDTH, CAP_HEIGHT + BULB_HEIGHT).minHeight(24));
        setVisible(false);
        // Always attach the same widget on both sides, even when covers/thermal fields are not client-synchronized.
        reading = addSyncValue(SyncValue.of(this::sample, CODEC, Reading.HIDDEN).onChanged(value -> updateVisibility(value.enabled())));
    }

    private Reading sample() {
        var value = sampleReading();
        // SyncValue's initial write does not run onChanged on the server.
        updateVisibility(value.enabled());
        return value;
    }

    private void updateVisibility(boolean enabled) {
        if (isVisible() == enabled) return;
        setVisible(enabled);
        window.onContentResized(this);
    }

    private Reading sampleReading() {
        if (!(window.getCurrentPage() instanceof MetaMachine machine) || machine.getLevel() == null) return hide();
        if (machine instanceof ReactorDisplay reactor) {
            double measured = reactor.temperatureC();
            double temperature = hundredths(measured);
            int limit = reactor.temperatureLimitC();
            int normal = reactor.normalTemperatureC();
            sampleChange(reactor, measured, machine.getOffsetTimer());
            double change = hundredths(temperatureChange);
            double heating = hundredths(reactor.heatingRateC());
            double loss = hundredths(reactor.ambientLossC());
            double cooling = hundredths(reactor.coolingRateC());
            var rates = sampled.rates();
            if (rates == null || rates.normalTemperature() != normal || rates.heating() != heating || rates.ambientLoss() != loss ||
                    rates.cooling() != cooling || rates.kelvin() != reactor.useKelvin()) {
                rates = new ReactorRates(normal, heating, loss, cooling, reactor.useKelvin());
            }
            if (rates != sampled.rates() || sampled.temperature() != temperature || sampled.explosion() != limit || sampled.change() != change) {
                sampled = Reading.reactor(temperature, change, limit, rates);
            }
            return sampled;
        }
        var heat = heatContainer(machine);
        if (heat == null) {
            if (!(machine instanceof AmbientDisplay display)) return hide();
            if (sampledSource != display) {
                sampledSource = display;
                double ambient = AmbientTemperature.calculate(machine.getLevel(), machine.getPos());
                sampled = new Reading(true, ambient, 0, 0, 0, ambient, 0, 0, display.getThermometerScale(), 0, null);
            }
            return sampled;
        }
        double temperature = heat.getTemperature();
        if (!Double.isFinite(temperature)) temperature = 0;
        temperature = Math.max(0, temperature);
        sampleChange(heat, temperature, machine.getOffsetTimer());
        double capacity = heat.getHeatCapacity(), transfer = heat.getBaseTransferRate(), cooldown = heat.getCooldownRate();
        double ambient = heat.getAmbientTemperature();
        long current = heat.getCurrentHeat(), maximum = heat.getMaxTemperature();
        // Solar multiblock controllers explicitly suppress HeatHandler.doExplosion().
        long explosion = heat instanceof HeatHandler h &&
                machine instanceof IExplosionMachine &&
                h.isAllowExplosion() ? Math.max(0, maximum) : 0;
        if (sampled.enabled() && sampled.rates() == null && sampled.temperature() == temperature && sampled.capacity() == capacity &&
                sampled.transfer() == transfer && sampled.cooldown() == cooldown && sampled.ambient() == ambient &&
                sampled.change() == temperatureChange && sampled.heat() == current && sampled.maximum() == maximum &&
                sampled.explosion() == explosion)
            return sampled;
        sampled = new Reading(true, temperature, capacity, transfer, cooldown, ambient, temperatureChange, current, maximum, explosion, null);
        return sampled;
    }

    private static double hundredths(double value) {
        return Math.round(value * 100) / 100.0;
    }

    private void sampleChange(Object source, double temperature, int time) {
        if (source != sampledSource || time < sampleTime) {
            sampledSource = source;
            temperatureChange = 0;
        } else if (time - sampleTime >= 20) {
            temperatureChange = (temperature - sampleTemperature) * 20 / (time - sampleTime);
        } else return;
        sampleTime = time;
        sampleTemperature = temperature;
    }

    private Reading hide() {
        sampledSource = null;
        sampled = Reading.HIDDEN;
        return sampled;
    }

    @Nullable
    private static IHeatContainer heatContainer(MetaMachine machine) {
        if (machine instanceof IHeatContainerMachine thermal && thermal.testHeatCapability(null)) {
            return thermal.getHeatContainer();
        }
        // Cover capability lives on the holder; a machine's EMPTY container can mask it.
        var coverHeat = machine.getCoverContainer().getGTCapability(IHeatContainer.class, null);
        return coverHeat instanceof IHeatContainer heat ? heat : null;
    }

    private double scale(Reading value) {
        if (value.rates() != null) return value.maximum();
        if (value.maximum() > 0) return value.maximum() * (value.explosion() > 0 ? 1.2 : 1.0);
        return Math.max(1000, value.temperature());
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
        var value = reading.getValue();
        if (!value.enabled()) return;
        int x = getPositionX(), y = getPositionY(), height = getSizeHeight();
        int shaftHeight = Math.max(1, height - CAP_HEIGHT - BULB_HEIGHT);
        int columnHeight = shaftHeight + 7;
        int columnTop = y + 3, columnBottom = columnTop + columnHeight;
        boolean kelvin = value.rates() != null && value.rates().kelvin();
        double offset = kelvin ? ReactorDisplay.KELVIN_OFFSET : 0;
        double scale = scale(value) + offset;
        int filled = (int) Math.ceil(columnHeight * Math.clamp((value.temperature() + offset) / scale, 0.0, 1.0));
        RenderSystem.enableBlend();
        drawShell(graphics, x, y, shaftHeight, 0);
        if (filled > 0) {
            UIClip.push(graphics, x + 5, columnBottom - filled, 6, filled);
            graphics.blit(SPECTRUM, x + 5, columnTop, 6, columnHeight, 0, 0, 6, 128, 8, 128);
            UIClip.pop(graphics);
            graphics.blit(ATLAS, x, y + CAP_HEIGHT + shaftHeight, WIDTH, BULB_HEIGHT, 0, 20, WIDTH, BULB_HEIGHT, 48, 34);
            if (value.rates() != null && !kelvin) {
                var level = ReactorDisplay.warning(value.temperature(), value.rates().normalTemperature());
                if (level == Level.WARNING || (level == Level.ERROR && UIClock.millis() / 500 % 2 == 1)) {
                    graphics.fill(x + 5, columnBottom - filled, x + 11, columnBottom, level == Level.ERROR ? 0xFFFF3030 : 0xFFFFAA20);
                }
            }
        }
        drawShell(graphics, x, y, shaftHeight, 16);
        if (value.explosion() > 0 && !kelvin) {
            int marker = columnBottom - (int) Math.round(columnHeight * value.explosion() / scale);
            graphics.fill(x + 3, marker, x + 13, marker + 1, UITheme.STATUS_TEXT_ERROR);
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static void drawShell(GuiGraphics graphics, int x, int y, int shaftHeight, int u) {
        graphics.blit(ATLAS, x, y, WIDTH, CAP_HEIGHT, u, 0, WIDTH, CAP_HEIGHT, 48, 34);
        graphics.blit(ATLAS, x, y + CAP_HEIGHT, WIDTH, shaftHeight, u, CAP_HEIGHT, WIDTH, 1, 48, 34);
        graphics.blit(ATLAS, x, y + CAP_HEIGHT + shaftHeight, WIDTH, BULB_HEIGHT, u, 5, WIDTH, BULB_HEIGHT, 48, 34);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        var value = reading.getValue();
        if (!value.enabled() || !isMouseOverElement(mouseX, mouseY)) return;
        if (tooltipReading != value) {
            tooltipReading = value;
            tooltip.clear();
            if (value.rates() != null) {
                addReactorTooltip(value, value.rates());
            } else {
                boolean ambientOnly = window.getCurrentPage() instanceof AmbientDisplay && value.capacity() == 0;
                if (!ambientOnly) tooltip.add(Component.translatable("gtocore.machine.current_temperature", number(value.temperature())));
                tooltip.add(Component.translatable("gtocore.machine.thermometer.ambient", number(value.ambient())));
                if (!ambientOnly) {
                    tooltip.add(Component.translatable(HeatInterfaceCover.HEAT_CAPACITY, number(value.capacity())));
                    tooltip.add(Component.translatable("gtocore.machine.thermometer.conductivity", number(value.transfer())));
                    tooltip.add(Component.translatable("gtocore.machine.thermometer.cooldown", number(value.cooldown())));
                    tooltip.add(Component.translatable("gtocore.machine.thermometer.change", number(value.change()))
                            .withStyle(value.change() > 0 ? ChatFormatting.RED : value.change() < 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
                    tooltip.add(Component.translatable("gtocore.machine.thermometer.heat", FormattingUtil.formatNumbers(value.heat())));
                }
                tooltip.add(Component.translatable("gtocore.machine.thermometer.scale", number(scale(value))));
                if (value.explosion() > 0) {
                    tooltip.add(Component.translatable("gtocore.machine.thermometer.explosion", FormattingUtil.formatNumbers(value.explosion()))
                            .withStyle(ChatFormatting.RED));
                }
            }
            setHoverTooltips(tooltip.toArray(Component[]::new));
        }
        super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
    }

    @OnlyIn(Dist.CLIENT)
    private void addReactorTooltip(Reading value, ReactorRates rates) {
        if (rates.kelvin()) {
            double offset = ReactorDisplay.KELVIN_OFFSET;
            tooltip.add(Component.translatable(CORE_K, number(value.temperature() + offset)));
            tooltip.add(Component.translatable("gtocore.machine.thermometer.ambient", number(value.ambient() + offset)).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable(HEATING_K, number(rates.heating())).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable(PASSIVE_LOSS_K, number(rates.ambientLoss())).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable(COOLING_K, number(rates.cooling())).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("gtocore.machine.thermometer.change", number(value.change())));
            return;
        }
        var level = ReactorDisplay.warning(value.temperature(), rates.normalTemperature());
        tooltip.add(Component.translatable(CORE, number(value.temperature()))
                .withStyle(level == Level.ERROR ? ChatFormatting.RED : level == Level.WARNING ? ChatFormatting.GOLD : ChatFormatting.WHITE));
        tooltip.add(Component.translatable(AMBIENT, number(value.ambient())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(OPERATING, rates.normalTemperature()).withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable(HEATING, number(rates.heating())).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable(PASSIVE_LOSS, number(rates.ambientLoss())).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable(WATER_COOLING, number(rates.cooling())).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable(CHANGE, number(value.change()))
                .withStyle(value.change() > 0 ? ChatFormatting.RED : value.change() < 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
    }

    private static String number(double value) {
        return FormattingUtil.formatNumber2Places(value);
    }
}

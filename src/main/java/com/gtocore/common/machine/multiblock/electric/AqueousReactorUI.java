package com.gtocore.common.machine.multiblock.electric;

import com.gtocore.api.gui.HeatThermometer;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;

import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyConfiguratorButton;
import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.uipro.Level;
import com.gregtechceu.gtceu.uipro.animation.UIClock;
import com.gregtechceu.gtceu.uipro.data.SyncValue;
import com.gregtechceu.gtceu.uipro.data.UIChannel;
import com.gregtechceu.gtceu.uipro.elements.ProgressBar;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uiwidgets.display.MachineScreen;
import com.gregtechceu.gtceu.uiwidgets.multiblock.ControlPanel;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;

import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

@DataGeneratorScanned
final class AqueousReactorUI {

    private static final Component UNKNOWN_TIME = Component.literal("—");

    @RegisterLanguage(cn = "反应系数", en = "Reaction")
    private static final Component REACTION = Component.translatable("gtocore.machine.aqueous.reaction");
    @RegisterLanguage(cn = "反应系数范围为 25%%～100%%。使用电源开关停堆。", en = "Reaction range: 25%%–100%%. Use the power switch to stop the reactor.")
    private static final Component REACTION_HINT = Component.translatable("gtocore.machine.aqueous.reaction_hint");
    @RegisterLanguage(cn = "自动泄压", en = "Auto relief")
    private static final Component RELIEF = Component.translatable("gtocore.machine.aqueous.relief");
    @RegisterLanguage(cn = "泄压至20MPa", en = "Vent to 20 MPa")
    private static final Component RELIEF_HINT = Component.translatable("gtocore.machine.aqueous.relief_hint");
    private static final List<Component> RELIEF_TOOLTIP = List.of(RELIEF_HINT);
    @RegisterLanguage(cn = "启用冷却", en = "Enable cooling")
    private static final Component COOLING = Component.translatable("gtocore.machine.aqueous.cooling");
    @RegisterLanguage(cn = "断水后自动关闭。恢复供水后需手动启用。", en = "Cooling switches off when water runs out. Re-enable it after restoring the supply.")
    private static final Component COOLING_SWITCH_HINT = Component.translatable("gtocore.machine.aqueous.cooling_switch_hint");
    @RegisterLanguage(cn = "启用冷却后可调节流量。", en = "Enable cooling to adjust the flow.")
    private static final Component ENABLE_COOLING_HINT = Component.translatable("gtocore.machine.aqueous.enable_cooling_hint");
    @RegisterLanguage(cn = "冷却流量", en = "Flow")
    private static final Component FLOW = Component.translatable("gtocore.machine.aqueous.flow");
    @RegisterLanguage(cn = "100%% 流量为Ⅰ型 4096 mB/s，Ⅱ型 3072 mB/s。", en = "100%% flow is 4096 mB/s for I and 3072 mB/s for II.")
    private static final Component FLOW_HINT = Component.translatable("gtocore.machine.aqueous.flow_hint");
    @RegisterLanguage(cn = "水冷降温并增压，蒸汽无法排出时冷却中断。", en = "Cooling lowers temperature and raises pressure. Blocked steam output stops cooling.")
    private static final Component COOLING_HINT = Component.translatable("gtocore.machine.aqueous.cooling_hint");
    @RegisterLanguage(cn = "燃料余量", en = "Fuel left")
    private static final Component FUEL = Component.translatable("gtocore.machine.aqueous.fuel");
    @RegisterLanguage(cn = "燃耗", en = "Fuel use")
    private static final Component BURN = Component.translatable("gtocore.machine.aqueous.burn");
    @RegisterLanguage(cn = "剩余反应时间", en = "Time left")
    private static final Component TIME_LEFT = Component.translatable("gtocore.machine.aqueous.time_left");
    @RegisterLanguage(cn = "发电功率", en = "Output")
    private static final Component POWER = Component.translatable("gtocore.machine.aqueous.power");
    @RegisterLanguage(cn = "冷却水", en = "Coolant")
    private static final Component WATER = Component.translatable("gtocore.machine.aqueous.water");
    @RegisterLanguage(cn = "堆温达到 920°C 或堆压达到 25 MPa 时爆炸。", en = "Explodes at 920°C or 25 MPa.")
    private static final Component LIMITS = Component.translatable("gtocore.machine.aqueous.limits");
    @RegisterLanguage(cn = "蒸汽排出受阻", en = "Steam blocked")
    private static final Component STEAM_BLOCKED = Component.translatable("gtocore.machine.aqueous.steam_blocked");
    @RegisterLanguage(cn = "冷却水不足", en = "Low coolant")
    private static final Component LOW_WATER = Component.translatable("gtocore.machine.aqueous.low_water");
    @RegisterLanguage(cn = "乏燃料排出受阻", en = "Spent fuel blocked")
    private static final Component SPENT_BLOCKED = Component.translatable("gtocore.machine.aqueous.spent_blocked");
    @RegisterLanguage(cn = "等待燃料", en = "Awaiting fuel")
    private static final Component NO_FUEL = Component.translatable("gtocore.machine.aqueous.no_fuel");
    @RegisterLanguage(cn = "堆温过高", en = "Overheating")
    private static final Component OVERHEAT = Component.translatable("gtocore.machine.aqueous.overheat");
    @RegisterLanguage(cn = "堆压过高", en = "High pressure")
    private static final Component HIGH_PRESSURE = Component.translatable("gtocore.machine.aqueous.high_pressure");

    private AqueousReactorUI() {}

    static void attachConfigurators(AqueousReactorMachine reactor, ConfiguratorPanel panel) {
        panel.attachConfigurators(new IFancyConfiguratorButton.Toggle(AqueousReactorIcon.VENT_OFF, AqueousReactorIcon.VENT_ON,
                reactor::autoRelief, (click, enabled) -> reactor.setAutoRelief(enabled)).setTooltipsSupplier(enabled -> RELIEF_TOOLTIP),
                new CoolingButton(reactor));
    }

    private static final class CoolingButton extends IFancyConfiguratorButton.Toggle {

        private static final List<Component> ON = List.of(switchText(COOLING, true), COOLING_HINT, COOLING_SWITCH_HINT);
        private static final List<Component> OFF = List.of(switchText(COOLING, false), COOLING_HINT, COOLING_SWITCH_HINT);
        private static final List<Component> EMPTY = List.of(LOW_WATER.copy().withStyle(ChatFormatting.RED));
        private final SyncValue<Boolean> available;

        private CoolingButton(AqueousReactorMachine reactor) {
            super(AqueousReactorIcon.WATER_OFF, AqueousReactorIcon.WATER_ON, reactor::coolingEnabled, (click, enabled) -> {
                if (!enabled || reactor.coolantAvailable()) reactor.setCoolingEnabled(enabled);
            });
            available = SyncValue.ofBool(reactor::coolantAvailable);
        }

        @Override
        public void bindSync(UIChannel.Host host) {
            super.bindSync(host);
            host.addSyncValue(available);
        }

        @Override
        public IGuiTexture getIcon() {
            return available.getValue() ? super.getIcon() : AqueousReactorIcon.WATER_EMPTY;
        }

        @Override
        public List<Component> getTooltips() {
            return !available.getValue() ? EMPTY : isPressed() ? ON : OFF;
        }
    }

    static void addControls(AqueousReactorMachine reactor, ControlPanel controls) {
        controls.addDecimal(REACTION.copy().append(" (%)"), reactor::reactionPercent, reactor::setReactionPercent,
                AqueousReactorMachine.MIN_REACTION_PERCENT, AqueousReactorMachine.MAX_REACTION_PERCENT, 0.1, REACTION_HINT, LIMITS)
                .disabled(() -> !reactor.isFormed(), MultiblockPage.STATE_UNFORMED);
        controls.addDecimal(FLOW.copy().append(" (%)"), reactor::coolantPercent, reactor::setCoolantPercent, 0, 200, 0.1, FLOW_HINT, COOLING_HINT)
                .disabled(() -> !reactor.isFormed() || !reactor.coolingEnabled(), ENABLE_COOLING_HINT);
    }

    static void addReadouts(AqueousReactorMachine reactor, MachineScreen screen, Component temperature, Component pressure, Component steam) {
        screen.addLine(Component.empty(), MultiblockPage.pairText(() -> Math.round(reactor.temperatureC() * 10),
                () -> Math.round(reactor.pressureMPa() * 100), AqueousReactorUI::readings));
        var heat = screen.addBar(temperature, UITheme::barHeat, progress(() -> Math.round(reactor.temperatureC() * 10), () -> reactor.temperatureLimitC() * 10L))
                .percent().bindDetail(trend(reactor, reactor::temperatureC, "°C"));
        var normal = heat.addSyncValue(SyncValue.ofInt(reactor::normalTemperatureC, AqueousReactorLogic.TYPE_II.normalTemperature));
        heat.bindClientColor(() -> {
            var reading = heat.getProgress();
            var level = HeatThermometer.ReactorDisplay.warning(reading.current() / 10.0, normal.getValue());
            if (level == Level.ERROR && UIClock.millis() / 500 % 2 == 1) return UITheme.barAlarm();
            return level == Level.NORMAL ? UITheme.barHeat() : UITheme.barEnergy();
        });
        var bar = screen.addBar(pressure, UITheme::barSteam, progress(() -> Math.round(reactor.pressureMPa() * 100) - 10, () -> 1990))
                .percent().addMarker(1790, UITheme.FLOW_GREEN_MID).addMarker(1990, UITheme.FLOW_CYAN_BRIGHT)
                .bindDetail(trend(reactor, reactor::pressureMPa, "MPa"));
        bar.bindClientColor(() -> {
            long value = bar.getProgress().current();
            if (value <= 1990 || UIClock.millis() / 500 % 2 == 0) return UITheme.barSteam();
            return value >= 2290 ? UITheme.barAlarm() : UITheme.barEnergy();
        });
        LongSupplier power = () -> Math.round(reactor.generatedEUt());
        screen.addLine(POWER, MultiblockPage.numberText(power, "EU/t"))
                .bindDetail(MultiblockPage.cached(power, ElectricText::flowOf))
                .bindLevel(() -> reactor.powerBlocked() ? Level.WARNING : Level.NORMAL);
        screen.addLine(TIME_LEFT, MultiblockPage.cached(() -> remainingSeconds(reactor), AqueousReactorUI::timeLeft))
                .bindLevel(() -> reactor.spentBlocked() ? Level.WARNING : Level.NORMAL)
                .bindDetail(MultiblockPage.pairText(reactor::fuelType, () -> Math.round(reactor.fuelRemainingMb() * 10),
                        (type, amount) -> FUEL.copy().append("  ").append(fuelReading(type, amount))));
        screen.addLine(BURN, MultiblockPage.decimalText(reactor::burnMbPerSecond, "mB/s"));
        screen.addLine(WATER, MultiblockPage.numberText(() -> Math.round(reactor.waterMbPerSecond()), "mB/s"))
                .bindDetail(() -> reactor.missingWater() ? LOW_WATER : COOLING_HINT).bindLevel(() -> reactor.missingWater() ? Level.ERROR : Level.NORMAL);
        screen.addLine(steam, MultiblockPage.decimalText(reactor::steamBucketsPerSecond, "B/s"))
                .bindDetail(() -> reactor.steamBlocked() ? STEAM_BLOCKED : COOLING_HINT).bindLevel(() -> reactor.steamBlocked() ? Level.ERROR : Level.NORMAL);
    }

    private static Component fuelReading(long type, long amount) {
        return type == 0 ? MultiblockPage.NO_VALUE : Component.literal(type == 1 ? "I   " : "II   ")
                .append(Double.toString(amount / 10.0)).append(" mB");
    }

    private static Component readings(long temperature, long pressure) {
        return Component.literal(Double.toString(temperature / 10.0)).append(" °C    ")
                .append(Double.toString(pressure / 100.0)).append(" MPa");
    }

    // 只在开屏期间取样，不往机器或存档附加历史读数。
    private static Supplier<Component> trend(AqueousReactorMachine reactor, DoubleSupplier value, String unit) {
        return new Supplier<>() {

            private int lastTick;
            private double lastValue;
            private Component text;

            @Override
            public Component get() {
                int tick = reactor.getOffsetTimer();
                if (text == null || tick < lastTick || tick - lastTick >= 20) {
                    double current = value.getAsDouble();
                    double rate = text == null || tick <= lastTick ? 0 : (current - lastValue) * 20 / (tick - lastTick);
                    text = Component.literal(FormattingUtil.formatNumber2Places(current)).append(" ").append(unit)
                            .append(rate > 0 ? "   +" : "   ").append(FormattingUtil.formatNumber2Places(rate)).append(" ").append(unit).append("/s");
                    lastTick = tick;
                    lastValue = current;
                }
                return text;
            }
        };
    }

    private static long remainingSeconds(AqueousReactorMachine reactor) {
        double fuel = reactor.fuelRemainingMb();
        if (fuel <= 0) return 0;
        double burn = reactor.burnMbPerSecond();
        return burn > 0 ? (long) Math.ceil(fuel / burn) : -1;
    }

    private static Component timeLeft(long seconds) {
        if (seconds < 0) return UNKNOWN_TIME;
        var text = new StringBuilder(8);
        if (seconds < 600) text.append('0');
        text.append(seconds / 60).append(':');
        if (seconds % 60 < 10) text.append('0');
        return Component.literal(text.append(seconds % 60).toString());
    }

    private static Supplier<ProgressBar.Progress> progress(LongSupplier current, LongSupplier total) {
        return new Supplier<>() {

            private ProgressBar.Progress last = ProgressBar.Progress.EMPTY;

            @Override
            public ProgressBar.Progress get() {
                long value = current.getAsLong(), limit = total.getAsLong();
                if (value != last.current() || limit != last.total()) last = new ProgressBar.Progress(value, limit, 0);
                return last;
            }
        };
    }

    static Component stateText(AqueousReactorMachine reactor) {
        // 耗水或排汽本身不决定反应是否运行。各读数独立告警，反应状态由控制器判定。
        if (!reactor.isWorkingEnabled()) return MultiblockPage.STATE_PAUSED;
        if (reactor.reacting()) return MultiblockPage.STATE_RUNNING;
        if (reactor.spentBlocked()) return SPENT_BLOCKED;
        return reactor.fuelRemainingMb() <= 0 ? NO_FUEL : MultiblockPage.STATE_WAITING;
    }

    static Level stateLevel(AqueousReactorMachine reactor) {
        if (!reactor.isWorkingEnabled()) return Level.WARNING;
        return reactor.reacting() ? Level.GOOD : Level.WARNING;
    }

    private static Component switchText(Component label, boolean enabled) {
        return label.copy().append("  ").append((enabled ? MultiblockPage.ON : MultiblockPage.OFF).copy()
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.GRAY));
    }

    private static Component reading(Component label, String value, String unit) {
        return label.copy().append("  ").append(value).append(unit);
    }

    static void addOverview(AqueousReactorMachine reactor, List<Component> lines, Component temperature, Component pressure, Component steam) {
        lines.add(MultiblockPage.STATE.copy().append("  ").append(stateText(reactor)));
        lines.add(reading(temperature, FormattingUtil.formatNumber2Places(reactor.temperatureC()), " °C"));
        lines.add(reading(pressure, FormattingUtil.formatNumber2Places(reactor.pressureMPa()), " MPa"));
        lines.add(reading(POWER, FormattingUtil.formatNumbers(Math.round(reactor.generatedEUt())), " EU/t"));
        lines.add(TIME_LEFT.copy().append("  ").append(timeLeft(remainingSeconds(reactor))));
        lines.add(FUEL.copy().append("  ").append(fuelReading(reactor.fuelType(), Math.round(reactor.fuelRemainingMb() * 10))));
        lines.add(reading(BURN, FormattingUtil.formatNumber2Places(reactor.burnMbPerSecond()), " mB/s"));
        lines.add(reading(WATER, FormattingUtil.formatNumbers(Math.round(reactor.waterMbPerSecond())), " mB/s"));
        lines.add(reading(steam, FormattingUtil.formatNumber2Places(reactor.steamBucketsPerSecond()), " B/s"));
        lines.add(reading(REACTION, Double.toString(reactor.reactionPercent()), "%"));
        lines.add(reading(FLOW, Double.toString(reactor.coolantPercent()), "%"));
        lines.add(switchText(RELIEF, reactor.autoRelief()));
        lines.add(switchText(COOLING, reactor.coolingEnabled()));
        if (HeatThermometer.ReactorDisplay.warning(reactor.temperatureC(), reactor.normalTemperatureC()) == Level.ERROR) {
            lines.add(OVERHEAT.copy().withStyle(ChatFormatting.RED));
        }
        if (reactor.pressureMPa() >= 23) lines.add(HIGH_PRESSURE.copy().withStyle(ChatFormatting.RED));
    }
}

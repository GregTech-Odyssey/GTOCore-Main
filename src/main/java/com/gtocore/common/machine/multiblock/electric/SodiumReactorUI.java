package com.gtocore.common.machine.multiblock.electric;

import com.gtocore.api.gui.HeatThermometer;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;

import com.gregtechceu.gtceu.api.tooltip.ElectricText;
import com.gregtechceu.gtceu.uipro.Level;
import com.gregtechceu.gtceu.uipro.elements.ProgressBar;
import com.gregtechceu.gtceu.uipro.elements.RichText;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uiwidgets.display.MachineScreen;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

@DataGeneratorScanned
final class SodiumReactorUI {

    private static final long MAX_SPEED_PERCENT = Math.round(100 * SodiumReactorLogic.speed(SodiumReactorLogic.LIMIT, 1, 0, 0));
    private static final Component TEMPERATURE = Component.translatable("gtocore.machine.fission_reactor.temperature");
    private static final Component POWER = Component.translatable("gtocore.machine.aqueous.power");
    private static final Component TIME_LEFT = Component.translatable("gtocore.machine.aqueous.time_left");
    private static final Component NO_FUEL = Component.translatable("gtocore.machine.aqueous.no_fuel");
    private static final Component STEAM = Component.translatable("material.gtocore.high_pressure_steam");
    private static final Component HOT_ALLOY = Component.translatable("material.gtocore.hot_sodium_potassium");

    @RegisterLanguage(cn = "增殖程度", en = "Breeding")
    private static final Component BREEDING = Component.translatable("gtocore.machine.sodium.breeding");
    @RegisterLanguage(cn = "中子速度", en = "Neutron speed")
    private static final Component SPEED = Component.translatable("gtocore.machine.sodium.speed");
    @RegisterLanguage(cn = "燃料棒", en = "Rods")
    private static final Component RODS = Component.translatable("gtocore.machine.sodium.rods");
    @RegisterLanguage(cn = "激发 %s + 铀 %s", en = "Exciter %s + U %s")
    private static final String URANIUM = "gtocore.machine.sodium.uranium";
    @RegisterLanguage(cn = "激发 %s + 钍 %s", en = "Exciter %s + Th %s")
    private static final String THORIUM = "gtocore.machine.sodium.thorium";
    @RegisterLanguage(cn = "物品输出受阻", en = "Item output blocked")
    private static final Component SPENT_BLOCKED = Component.translatable("gtocore.machine.sodium.spent_blocked");
    @RegisterLanguage(cn = "冷却产物排出受阻", en = "Coolant output blocked")
    private static final Component COOLING_BLOCKED = Component.translatable("gtocore.machine.sodium.cooling_blocked");
    @RegisterLanguage(cn = "冷却剂不足", en = "Low coolant")
    private static final Component LOW_COOLANT = Component.translatable("gtocore.machine.sodium.low_coolant");
    @RegisterLanguage(cn = "耗水量：%s mB/s", en = "Water use: %s mB/s")
    private static final String WATER_USE = "gtocore.machine.sodium.water_use";
    @RegisterLanguage(cn = "钠钾合金消耗量：%s mB/s", en = "Sodium potassium use: %s mB/s")
    private static final String ALLOY_USE = "gtocore.machine.sodium.alloy_use";

    private SodiumReactorUI() {}

    static Component stateText(SodiumReactorMachine reactor) {
        if (!reactor.isWorkingEnabled()) return MultiblockPage.STATE_PAUSED;
        if (reactor.spentBlocked()) return SPENT_BLOCKED;
        if (reactor.reacting()) return MultiblockPage.STATE_RUNNING;
        return reactor.rodCount() == 0 ? NO_FUEL : MultiblockPage.STATE_WAITING;
    }

    static Level stateLevel(SodiumReactorMachine reactor) {
        if (reactor.spentBlocked()) return Level.WARNING;
        return reactor.reacting() ? Level.GOOD : Level.NORMAL;
    }

    static void addReadouts(SodiumReactorMachine reactor, MachineScreen screen) {
        screen.addLine(TEMPERATURE, MultiblockPage.cached(() -> temperature(reactor), SodiumReactorUI::temperatureText))
                .bindDetail(MultiblockPage.cached(() -> Math.round(100 * (reactor.heatingRateC() - reactor.ambientLossC() - reactor.coolingRateC())),
                        value -> Component.literal(value > 0 ? "+" : "").append(FormattingUtil.formatNumber2Places(value / 100.0)).append(" K/s")));
        screen.addBar(BREEDING, UITheme::barProgress, progress(() -> breeding(reactor), 10000)).percent()
                .bindDetail(MultiblockPage.pairText(() -> breeding(reactor), () -> rate(reactor), SodiumReactorUI::breedingText));
        screen.addBar(SPEED, UITheme::barSteam, progress(() -> Math.round(reactor.neutronSpeed() * 100), MAX_SPEED_PERCENT))
                .currentOnly().setUnit("%").addMarker(100, UITheme.FLOW_CYAN_BRIGHT)
                .bindDetail(MultiblockPage.cached(() -> speed(reactor), SodiumReactorUI::speedText));
        LongSupplier power = () -> Math.round(reactor.generatedEUt());
        screen.addLine(POWER, MultiblockPage.numberText(power, "EU/t")).bindDetail(MultiblockPage.cached(power, ElectricText::flowOf))
                .bindLevel(() -> reactor.powerBlocked() ? Level.WARNING : Level.NORMAL);
        screen.addLine(TIME_LEFT, MultiblockPage.cached(() -> seconds(reactor), SodiumReactorUI::timeText));
        screen.addLine(RODS, MultiblockPage.pairText(reactor::fuelType, reactor::rodCount,
                (type, rods) -> rodText(type, rods, reactor.exciterCount())));
        screen.addLine(STEAM, MultiblockPage.decimalText(() -> steam(reactor), "B/s"))
                .bindDetail(MultiblockPage.cached(() -> water(reactor), value -> consumption(WATER_USE, value)));
        screen.addLine(HOT_ALLOY, MultiblockPage.decimalText(reactor::alloyMbPerSecond, "mB/s"))
                .bindDetail(MultiblockPage.cached(() -> alloy(reactor), value -> consumption(ALLOY_USE, value)));
        var issue = new RichText().darkBackground().collapseEmpty();
        issue.textSupplier(reactor.isRemote() ? null : lines -> addCoolingIssue(reactor, lines));
        screen.addChild(issue);
    }

    static void addOverview(SodiumReactorMachine reactor, List<Component> lines) {
        lines.add(line(MultiblockPage.STATE, stateText(reactor)));
        lines.add(line(TEMPERATURE, temperatureText(temperature(reactor))));
        lines.add(line(BREEDING, breedingText(breeding(reactor), rate(reactor))));
        lines.add(line(SPEED, speedText(speed(reactor))));
        lines.add(line(POWER, Component.literal(FormattingUtil.formatNumbers(Math.round(reactor.generatedEUt()))).append(" EU/t")));
        lines.add(line(TIME_LEFT, timeText(seconds(reactor))));
        lines.add(line(RODS, rodText(reactor.fuelType(), reactor.rodCount(), reactor.exciterCount())));
        lines.add(consumption(WATER_USE, water(reactor)));
        lines.add(line(STEAM, Component.literal(FormattingUtil.formatNumber2Places(steam(reactor))).append(" B/s")));
        lines.add(consumption(ALLOY_USE, alloy(reactor)));
        lines.add(line(HOT_ALLOY, Component.literal(FormattingUtil.formatNumber2Places(reactor.alloyMbPerSecond())).append(" mB/s")));
        addCoolingIssue(reactor, lines);
    }

    private static Component line(Component label, Component value) {
        return label.copy().append("  ").append(value);
    }

    private static void addCoolingIssue(SodiumReactorMachine reactor, List<Component> lines) {
        if (reactor.coolingBlocked()) lines.add(COOLING_BLOCKED);
        else if (reactor.missingCoolant()) lines.add(LOW_COOLANT);
    }

    private static long temperature(SodiumReactorMachine reactor) {
        return Math.round((reactor.temperatureC() + HeatThermometer.ReactorDisplay.KELVIN_OFFSET) * 100);
    }

    private static Component temperatureText(long value) {
        return Component.literal(FormattingUtil.formatNumber2Places(value / 100.0)).append(" K");
    }

    private static long breeding(SodiumReactorMachine reactor) {
        return (long) (reactor.breedingPercent() * 100);
    }

    private static long rate(SodiumReactorMachine reactor) {
        return Math.round(reactor.breedingRate() * 1000);
    }

    private static Component breedingText(long value, long rate) {
        return Component.literal(FormattingUtil.formatNumber2Places(value / 100.0)).append("%    +")
                .append(Double.toString(rate / 1000.0)).append("%/s");
    }

    private static long speed(SodiumReactorMachine reactor) {
        return Math.round(reactor.neutronSpeed() * 1000);
    }

    private static Component speedText(long value) {
        return Component.literal("×").append(Double.toString(value / 1000.0));
    }

    private static long seconds(SodiumReactorMachine reactor) {
        return (long) Math.ceil(reactor.remainingSeconds());
    }

    private static Component timeText(long seconds) {
        if (seconds <= 0) return MultiblockPage.NO_VALUE;
        var time = new StringBuilder(8);
        if (seconds < 600) time.append('0');
        time.append(seconds / 60).append(':');
        if (seconds % 60 < 10) time.append('0');
        return Component.literal(time.append(seconds % 60).toString());
    }

    private static Component rodText(long type, long rods, int exciters) {
        if (type == 0) return MultiblockPage.NO_VALUE;
        return Component.translatable(type == 1 ? URANIUM : THORIUM, exciters, rods);
    }

    private static long water(SodiumReactorMachine reactor) {
        return Math.round(reactor.waterMbPerSecond() * 100);
    }

    private static long alloy(SodiumReactorMachine reactor) {
        return Math.round(reactor.alloyMbPerSecond() * 100);
    }

    private static double steam(SodiumReactorMachine reactor) {
        return reactor.waterMbPerSecond() * SodiumReactorPorts.STEAM_PER_WATER / 1000;
    }

    private static Component consumption(String key, long value) {
        return Component.translatable(key, FormattingUtil.formatNumber2Places(value / 100.0));
    }

    private static Supplier<ProgressBar.Progress> progress(LongSupplier current, long total) {
        return new Supplier<>() {

            private ProgressBar.Progress last = ProgressBar.Progress.EMPTY;

            @Override
            public ProgressBar.Progress get() {
                long value = current.getAsLong();
                if (last.current() != value || last.total() != total) last = new ProgressBar.Progress(value, total, 0);
                return last;
            }
        };
    }
}

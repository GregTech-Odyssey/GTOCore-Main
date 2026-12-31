package com.gtocore.common.machine.multiblock.electric;

import com.gtocore.api.gui.HeatThermometer;
import com.gtocore.api.gui.PressureGauge;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;
import com.gtolib.api.machine.multiblock.NoRecipeLogicMultiblockMachine;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.ConfiguratorPanel;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiblockFancyUIMachine;
import com.gregtechceu.gtceu.api.machine.multiblockpro.assembly.StructureIssue;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.uipro.LayoutStyle;
import com.gregtechceu.gtceu.uipro.Level;
import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.data.SyncValue;
import com.gregtechceu.gtceu.uipro.elements.ProgressBar;
import com.gregtechceu.gtceu.uipro.elements.RichText;
import com.gregtechceu.gtceu.uipro.elements.StatusLine;
import com.gregtechceu.gtceu.uipro.styletemplate.MachineEra;
import com.gregtechceu.gtceu.uipro.styletemplate.UITheme;
import com.gregtechceu.gtceu.uiwidgets.display.MachineDisplay;
import com.gregtechceu.gtceu.uiwidgets.display.MachineScreen;
import com.gregtechceu.gtceu.uiwidgets.multiblock.ControlPanel;
import com.gregtechceu.gtceu.uiwidgets.multiblock.MultiblockPage;
import com.gregtechceu.gtceu.uiwidgets.recipe.RecipeIOList;
import com.gregtechceu.gtceu.uiwidgets.structure.StructureIssueOverlay;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.gto.datasynclib.annotations.SaveToDisk;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

@DataGeneratorScanned
public class FissionReactorControllerMachine extends NoRecipeLogicMultiblockMachine implements IMultiblockFancyUIMachine, HeatThermometer.AmbientDisplay {

    private static final Component FORMED = Component.translatable("gtceu.top.valid_structure").withStyle(ChatFormatting.GREEN);
    private static final Component UNFORMED_HINT = Component.translatable("gtceu.multiblock.invalid_structure.tooltip");
    private static final Component TEMPERATURE = Component.translatable("gtceu.multiblock.large_boiler.temperature.label");
    private static final Component STEAM_OUTPUT = Component.translatable("gtceu.multiblock.large_boiler.steam_output.label");
    private static final Component STEAM_BUFFER = Component.translatable("gtceu.multiblock.large_boiler.steam_buffer.label");
    private static final ProgressBar.Progress ZERO_PERCENT = new ProgressBar.Progress(0, 100, 0);
    private static final double MAX_TARGET_PRESSURE_MPA = 100.0;

    @RegisterLanguage(cn = "压力", en = "Pressure")
    private static final Component PRESSURE = Component.translatable("gtocore.machine.fission_reactor.pressure");

    @RegisterLanguage(cn = "目标压力 (MPa)", en = "Target pressure (MPa)")
    private static final Component TARGET_PRESSURE = Component.translatable("gtocore.machine.fission_reactor.target_pressure.label");

    @RegisterLanguage(cn = "目标压力：%s MPa", en = "Target pressure: %s MPa")
    private static final String TARGET_PRESSURE_TEXT = "gtocore.machine.fission_reactor.target_pressure";

    @RegisterLanguage(cn = "反应暂未启用", en = "Reactions are disabled")
    private static final Component STRUCTURE_ONLY = Component.translatable("gtocore.machine.fission_reactor.structure_only").withStyle(ChatFormatting.GRAY);

    private final PressureGauge.Scale pressureScale;

    // 轻水压水堆的待机仪表。均相堆直接读取运行中的堆压。
    @SaveToDisk(defaultValue = "1")
    private int pressureTenths = 1;
    @SaveToDisk(defaultValue = "0.1")
    private double targetPressureMPa = 0.1;

    public FissionReactorControllerMachine(MetaMachineBlockEntity holder) {
        super(holder);
        pressureScale = switch (getDefinition().getTier()) {
            case GTValues.HV -> PressureGauge.Scale.HV;
            case GTValues.EV -> PressureGauge.Scale.EV;
            case GTValues.IV -> PressureGauge.Scale.IV;
            default -> throw new IllegalStateException("Unknown fission reactor tier");
        };
    }

    @Override
    public void attachConfigurators(ConfiguratorPanel panel) {
        super.attachConfigurators(panel);
        if (this instanceof SodiumReactorMachine) return;
        var gauge = new PressureGauge(pressureScale, () -> this instanceof AqueousReactorMachine reactor ?
                (int) Math.round(reactor.pressureMPa() * 10) : pressureTenths);
        if (this instanceof AqueousReactorMachine reactor) {
            AqueousReactorUI.attachConfigurators(reactor, panel);
            gauge.bindDetails(reactor::pressureMPa, reactor::thermalPressureRate, reactor::coolingPressureRate,
                    reactor::generationPressureLoss, reactor::getOffsetTimer);
        }
        panel.addWidget(gauge);
    }

    @Override
    public long getThermometerScale() {
        // 沿用大型钨钢锅炉右侧温度计的开尔文刻度。
        return ConfigHolder.INSTANCE.machines.largeBoilers.tungstensteelBoilerMaxTemperature + 274L;
    }

    @Override
    public UIElement createUIWidget() {
        return MachineDisplay.screenPage(this, this::addReadouts, this::addControls);
    }

    private void addReadouts(MachineScreen screen) {
        screen.setSprite(MachineEra.CLASSIC.getScreen());
        var diagnosis = new StructureDiagnosis();
        var state = addStateLine(screen).bindLevel(this::stateLevel);
        state.addSyncValue(SyncValue.ofLong(diagnosis::position, StructureIssue.NO_POS).onChanged(pos -> {
            if (isRemote()) showIssue(pos);
        }));
        var detail = new RichText().darkBackground().collapseEmpty();
        detail.textSupplier(isRemote() ? null : diagnosis::addLines);
        screen.addChild(detail);

        if (this instanceof AqueousReactorMachine reactor) {
            AqueousReactorUI.addReadouts(reactor, screen, TEMPERATURE, PRESSURE, STEAM_OUTPUT);
            return;
        }
        if (this instanceof SodiumReactorMachine reactor) {
            SodiumReactorUI.addReadouts(reactor, screen);
            return;
        }

        // 反应逻辑接入前保持待机。百分比条的总量为零时会显示满格。
        screen.addBar(MultiblockPage.PROGRESS, UITheme::barProgress, () -> ProgressBar.Progress.EMPTY).ticks();
        screen.addBar(TEMPERATURE, UITheme::barHeat, () -> ZERO_PERCENT).percent().bindDetail(() -> STRUCTURE_ONLY);
        addPressureBar(screen);
        screen.addLine(STEAM_OUTPUT, MultiblockPage.numberText(() -> 0, "mB/t"));
        screen.addBar(STEAM_BUFFER, UITheme::barSteam, () -> ZERO_PERCENT).percent().bindDetail(() -> STRUCTURE_ONLY);
        screen.addChild(RecipeIOList.of(() -> RecipeIOList.Snapshot.EMPTY));
    }

    private StatusLine addStateLine(MachineScreen screen) {
        if (!(this instanceof HeatThermometer.ReactorDisplay)) {
            return screen.addLine(MultiblockPage.STATE, this::stateText).bindDetail(() -> isFormed() ? STRUCTURE_ONLY : UNFORMED_HINT);
        }
        // 已接入反应逻辑的堆只显示状态文字，不弹出重复提示。
        return screen.addLine(new StatusLine(LayoutStyle.AUTO, MultiblockPage.STATE, this::stateText) {

            @Override
            public boolean isMouseOverElement(double mouseX, double mouseY) {
                return false;
            }
        });
    }

    private void addPressureBar(MachineScreen screen) {
        screen.addBar(PRESSURE, UITheme::barSteam, pressureProgress()).percent()
                .bindDetail(MultiblockPage.cached(() -> Math.round(targetPressureMPa * 10), value -> Component.translatable(TARGET_PRESSURE_TEXT, value / 10.0)))
                .bindRange(pressureMarker(), UITheme.FLOW_AMBER_MID);
    }

    private Supplier<ProgressBar.Progress> pressureProgress() {
        return new Supplier<>() {

            private ProgressBar.Progress last = ProgressBar.Progress.EMPTY;

            @Override
            public ProgressBar.Progress get() {
                int current = pressureTenths - 1;
                if (last == ProgressBar.Progress.EMPTY || last.current() != current) {
                    last = new ProgressBar.Progress(current, pressureScale.barMaxMPa() * 10L - 1, 0);
                }
                return last;
            }
        };
    }

    private Supplier<ProgressBar.Range> pressureMarker() {
        return new Supplier<>() {

            private ProgressBar.Range marker = ProgressBar.Range.NONE;
            private final int span = pressureScale.barMaxMPa() * 10 - 1;
            private final int width = Math.round(span / 100f);

            @Override
            public ProgressBar.Range get() {
                // 刻线占量程的 1%，只限制刻线位置，保留超量程的设定值。
                double ratio = (targetPressureMPa * 10 - 1) / span;
                long position = Math.round(Math.min(1, ratio) * (span - width));
                if (marker.isEmpty() || marker.from() != position) marker = new ProgressBar.Range(position, position + width);
                return marker;
            }
        };
    }

    private void addControls(ControlPanel controls) {
        if (this instanceof AqueousReactorMachine reactor) {
            AqueousReactorUI.addControls(reactor, controls);
            return;
        }
        if (this instanceof SodiumReactorMachine) return;
        controls.addDecimal(TARGET_PRESSURE, () -> targetPressureMPa, value -> targetPressureMPa = value,
                0.1, MAX_TARGET_PRESSURE_MPA, 0.1, STRUCTURE_ONLY)
                .disabled(() -> !isFormed(), MultiblockPage.STATE_UNFORMED);
    }

    private Component stateText() {
        if (!isFormed()) return MultiblockPage.STATE_UNFORMED;
        if (this instanceof AqueousReactorMachine reactor) return AqueousReactorUI.stateText(reactor);
        if (this instanceof SodiumReactorMachine reactor) return SodiumReactorUI.stateText(reactor);
        return isWorkingEnabled() ? MultiblockPage.STATE_IDLE : MultiblockPage.STATE_PAUSED;
    }

    private Level stateLevel() {
        if (!isFormed()) return Level.ERROR;
        if (this instanceof AqueousReactorMachine reactor) return AqueousReactorUI.stateLevel(reactor);
        if (this instanceof SodiumReactorMachine reactor) return SodiumReactorUI.stateLevel(reactor);
        return isWorkingEnabled() ? Level.NORMAL : Level.WARNING;
    }

    private final class StructureDiagnosis {

        @Nullable
        private StructureIssue issue;
        private Long pos = StructureIssue.NO_POS;
        private List<Component> lines = List.of(StructureIssue.UNCHECKED);

        private void refresh() {
            var current = isFormed() ? null : getMultiblockState().getReportedIssue();
            if (current == issue) return;
            issue = current;
            pos = current == null ? StructureIssue.NO_POS : current.getPosLong();
            lines = StructureIssue.lines(current);
        }

        private Long position() {
            refresh();
            return pos;
        }

        private void addLines(List<Component> text) {
            if (isFormed()) return;
            refresh();
            text.addAll(lines);
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void showIssue(long pos) {
        StructureIssueOverlay.show(getPos(), pos);
    }

    @Override
    public void customText(@NotNull List<Component> textList) {
        super.customText(textList);
        textList.add(FORMED);
        if (this instanceof AqueousReactorMachine reactor) {
            AqueousReactorUI.addOverview(reactor, textList, TEMPERATURE, PRESSURE, STEAM_OUTPUT);
            return;
        }
        if (this instanceof SodiumReactorMachine reactor) {
            SodiumReactorUI.addOverview(reactor, textList);
            return;
        }
        textList.add(Component.translatable(TARGET_PRESSURE_TEXT, targetPressureMPa));
        textList.add(STRUCTURE_ONLY);
    }
}

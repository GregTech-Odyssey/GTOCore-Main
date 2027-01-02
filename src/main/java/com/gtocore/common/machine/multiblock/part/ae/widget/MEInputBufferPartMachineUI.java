package com.gtocore.common.machine.multiblock.part.ae.widget;

import com.gtocore.common.machine.multiblock.part.ae.MEInputBufferPartMachine;
import com.gtocore.common.machine.multiblock.part.ae.MEInputBufferPartMachine.RestockMode;
import com.gtocore.common.machine.multiblock.part.ae.MEPatternPartUI;

import com.gtolib.api.ae2.MEHatchCapacity;

import com.gregtechceu.gtceu.uipro.UIElement;
import com.gregtechceu.gtceu.uipro.elements.ButtonGroup;
import com.gregtechceu.gtceu.uipro.elements.ItemSlot;
import com.gregtechceu.gtceu.uipro.elements.Switch;
import com.gregtechceu.gtceu.uipro.elements.ae.AEKeySlot;
import com.gregtechceu.gtceu.uipro.elements.ae.PhantomAEKeySlot;
import com.gregtechceu.gtceu.uipro.styletemplate.UISizes;

import net.minecraft.network.chat.Component;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;

import java.util.List;

import static com.gtocore.common.machine.multiblock.part.ae.MEPatternBufferPartMachine.*;

/**
 * ME 输入总成的单槽配置，包括特殊输入、补货条件、输入乘数与样板配置。
 */
public final class MEInputBufferPartMachineUI {

    private MEInputBufferPartMachineUI() {}

    public static void buildSlotConfig(UIElement column, MEInputBufferPartMachine machine, int index) {
        var slot = machine.getInternalInventory()[index];
        column.addChild(MEHatchCapacity.statusPanel(machine.capacityTracker(), true, true));

        var itemHandlers = slot.itemUiHandlers;
        var items = MEPatternPartUI.section(column, ITEM_SPECIAL);
        MEPatternPartUI.slotRows(items, itemHandlers.length,
                i -> MEPatternPartUI.missingVirtualInputOverlay(ItemSlot.of(itemHandlers[i], i), () -> slot.isMissingVirtualItemSlot(i)));

        MEPatternPartUI.fluidSlots(MEPatternPartUI.section(column, FLUID_SPECIAL), slot.getFluidUiHandlers(),
                (i, tank) -> MEPatternPartUI.missingVirtualInputOverlay(tank, () -> slot.isMissingVirtualFluidSlot(i)));

        var circuitStorage = slot.circuitInventory.storage;
        MEPatternPartUI.section(column, CIRCUIT_SPECIAL).addChild(MEPatternPartUI.circuitRow(
                MEPatternPartUI.readOnlyCircuitSlot(circuitStorage),
                () -> MEPatternPartUI.circuitOf(circuitStorage),
                slot::setCircuitConfiguration));

        var restock = UIElement.section(column.getContentWidth());
        column.addChild(restock);
        int width = restock.getContentWidth();
        var modes = RestockMode.values();
        var labels = new String[] { ALWAYS_RESTOCK, LOW_STOCK_TRIGGERING_MODE, HIGH_STOCK, EMITTING_CRAFTING_MODE };
        var mode = ButtonGroup.single(modes.length, i -> Component.translatable(labels[i]),
                () -> slot.getMode().ordinal(), i -> slot.setMode(modes[i])).compact()
                .optionDisabled(i -> modes[i] == RestockMode.EMITTER && slot.reportingKey == null, EMITTING_CRAFTING_MODE_NEED_PATTERN)
                .optionTooltips(i -> switch (modes[i]) {
                    case ALWAYS -> List.of(Component.translatable(ALWAYS_RESTOCK));
                    case LOW -> List.of(Component.translatable(LOW_STOCK_TRIGGERING_MODE_TOOLTIP));
                    case HIGH -> List.of(Component.translatable(HIGH_STOCK_TOOLTIP), Component.translatable(HIGH_STOCK_PAUSE));
                    case EMITTER -> List.of(Component.translatable(EMITTING_CRAFTING_MODE_TOOLTIP));
                });
        var monitor = PhantomAEKeySlot.of(slot::getMonitorKey, slot::setMonitorKey,
                key -> key instanceof AEItemKey || key instanceof AEFluidKey).xeiPhantom();
        var threshold = MEPatternPartUI.longField(width - 3 * UISizes.SLOT_SIZE - UISizes.GAP,
                () -> Math.max(slot.minThreshold, 0), slot::setMinThreshold, 0);
        threshold.setHoverTooltips(Component.translatable(STOCK_UNITS));
        restock.addChildren(mode,
                MEPatternPartUI.labeledRow(width, MONITOR_KEY, MONITOR_KEY_TOOLTIP, monitor)
                        .disabled(() -> !slot.monitorsStock(), null),
                MEPatternPartUI.labeledRow(width, MONITORED_KEY, null, AEKeySlot.display(slot::getMonitoredKey)),
                MEPatternPartUI.labeledRow(width, STOCK_THRESHOLD, STOCK_UNITS, threshold)
                        .disabled(() -> !slot.monitorsStock(), null),
                MEPatternPartUI.labeledRow(width, KEEP_STOCK, KEEP_STOCK_TOOLTIP,
                        Switch.of(slot::isKeepStock, slot::setKeepStock).disabled(() -> !slot.canKeepStock(), Component.translatable(KEEP_STOCK_TOOLTIP))),
                MEPatternPartUI.labeledRow(width, REQUEST_CRAFTING_WHEN_INSUFFICIENT, REQUEST_CRAFTING_TOOLTIP,
                        Switch.of(() -> slot.useRequest, slot::setUseRequest)));

        var multiplier = MEPatternPartUI.section(column, PASSIVE_INPUT_MULTIPLIER);
        var multiplierField = MEPatternPartUI.longField(multiplier.getContentWidth(), () -> Math.max(slot.multiplier, 1), slot::setMultiplier, 1);
        multiplierField.setHoverTooltips(Component.translatable(PASSIVE_INPUT_MULTIPLIER_TOOLTIP));
        multiplier.addChild(multiplierField);

        var config = MEPatternPartUI.section(column, PATTERN_CONFIGURATION);
        // 每行 9 格，与上方物品、流体输入槽对齐
        var itemConfig = new AEItemConfigWidget(0, 0, slot.exportOnlyItemList, UISizes.SLOTS_PER_ROW);
        itemConfig.setShowAmount(true);
        var fluidConfig = new AEFluidConfigWidget(0, 0, slot.exportOnlyFluidList, UISizes.SLOTS_PER_ROW);
        fluidConfig.setShowAmount(true);
        config.addChildren(itemConfig, fluidConfig);
    }
}

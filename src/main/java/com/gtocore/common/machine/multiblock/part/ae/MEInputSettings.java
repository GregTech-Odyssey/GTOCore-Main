package com.gtocore.common.machine.multiblock.part.ae;

import com.gtocore.common.machine.multiblock.part.ae.slots.ExportOnlyAESlot;

import com.gregtechceu.gtceu.api.transfer.key.KeyCodecs;
import com.gregtechceu.gtceu.datasynclib.GTDataFixer;

import appeng.api.stacks.GenericStack;

import com.gto.datasynclib.DataSyncCodec;
import com.gto.datasynclib.datastream.codec.ValueCodec;

/** A configuration view of an ME input. Actual slot stocks are never included. */
public record MEInputSettings(boolean distinct, int circuit, GenericStack[] configs) {

    public static void init() {
        // 模组并行构造时 GTM 可能尚未注册 GenericStack，提前按类型查数组会缓存空的元素编解码器。
        var configs = ValueCodec.array(GenericStack.class, KeyCodecs.GENERIC_STACK_DATA_CODEC.optional());
        DataSyncCodec.register(MEInputSettings.class, GTDataFixer.VERSION, ValueCodec.composite(
                ValueCodec.BOOLEAN, MEInputSettings::distinct,
                ValueCodec.INT, MEInputSettings::circuit,
                configs.optional(), MEInputSettings::configs,
                MEInputSettings::new));
    }

    static MEInputSettings capture(boolean distinct, int circuit, boolean copySlots, ExportOnlyAESlot[] slots) {
        GenericStack[] configs = null;
        if (copySlots) {
            configs = new GenericStack[slots.length];
            for (int i = 0; i < slots.length; i++) configs[i] = slots[i].getConfig();
        }
        return new MEInputSettings(distinct, circuit, configs);
    }

    void applyConfigs(ExportOnlyAESlot[] slots) {
        if (configs == null) return;
        for (int i = 0; i < slots.length; i++) slots[i].setConfig(i < configs.length ? configs[i] : null);
    }
}

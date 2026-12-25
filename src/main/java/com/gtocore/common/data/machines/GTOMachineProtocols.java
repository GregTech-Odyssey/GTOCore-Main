package com.gtocore.common.data.machines;

import com.gtocore.common.data.GTOBlocks;

import com.gtolib.GTOCore;
import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;

import com.gregtechceu.gtceu.api.machine.multiblockpro.connection.StructureConnection;
import com.gregtechceu.gtceu.api.machine.multiblockpro.shape.StructurePortKey;
import com.gregtechceu.gtceu.api.pattern.Predicates;

@DataGeneratorScanned
public final class GTOMachineProtocols {

    @RegisterLanguage(cn = "太空电梯模块", en = "Space Elevator Module")
    private static final String SPACE_ELEVATOR_MODULE_NAME = "gtocore.machine_protocol.space_elevator_module";
    @RegisterLanguage(cn = "巨型太空电梯模块", en = "Mega Space Elevator Module")
    private static final String MEGA_SPACE_ELEVATOR_MODULE_NAME = "gtocore.machine_protocol.mega_space_elevator_module";
    @RegisterLanguage(cn = "纳米集成加工模块", en = "Nanites Processing Module")
    private static final String NANITES_MODULE_NAME = "gtocore.machine_protocol.nanites_module";
    @RegisterLanguage(cn = "衔接舱接口", en = "Docking Port")
    private static final String STATION_DOCKING_NAME = "gtocore.machine_protocol.station_docking";
    @RegisterLanguage(cn = "舱段接口", en = "Module Port")
    private static final String STATION_JUNCTION_NAME = "gtocore.machine_protocol.station_junction";
    @RegisterLanguage(cn = "光伏帆板接口", en = "Photovoltaic Sail Dock")
    private static final String PHOTOVOLTAIC_SAIL_NAME = "gtocore.machine_protocol.photovoltaic_sail";
    @RegisterLanguage(cn = "生物振荡电刺激器", en = "Bio-Oscillation Electric Stimulator")
    private static final String BIO_STIMULATOR_NAME = "gtocore.machine_protocol.bio_stimulator";

    public static final StructureConnection SPACE_ELEVATOR_MODULE = StructureConnection.parentChild(GTOCore.id("space_elevator_module"), SPACE_ELEVATOR_MODULE_NAME);
    public static final StructureConnection MEGA_SPACE_ELEVATOR_MODULE = StructureConnection.parentChild(GTOCore.id("mega_space_elevator_module"), MEGA_SPACE_ELEVATOR_MODULE_NAME);
    public static final StructureConnection NANITES_MODULE = StructureConnection.parentChild(GTOCore.id("nanites_module"), NANITES_MODULE_NAME);
    public static final StructureConnection BIO_STIMULATOR = StructureConnection.parentChild(GTOCore.id("bio_stimulator"), BIO_STIMULATOR_NAME);

    public static final StructureConnection STATION_DOCKING = StructureConnection.parentChild(GTOCore.id("station_docking"), STATION_DOCKING_NAME,
            () -> Predicates.blocks(GTOBlocks.TITANIUM_ALLOY_FRAME_INTERNAL.get()));
    public static final StructureConnection STATION_JUNCTION = StructureConnection.parentChild(GTOCore.id("station_junction"), STATION_JUNCTION_NAME,
            () -> Predicates.blocks(GTOBlocks.TITANIUM_ALLOY_FRAME_INTERNAL.get()));

    public static final StructureConnection PHOTOVOLTAIC_SAIL = StructureConnection.parentChild(GTOCore.id("photovoltaic_sail"), PHOTOVOLTAIC_SAIL_NAME, Predicates::any);

    public static final StructurePortKey MODULE_PORT = StructurePortKey.of("module_port");
    public static final StructurePortKey SAIL_PORT = StructurePortKey.of("sail_port");
    public static final StructurePortKey STATION_RING = StructurePortKey.of("station_ring");
    public static final StructurePortKey MEGA_MODULE_PORT = StructurePortKey.of("mega_module_port");

    private GTOMachineProtocols() {}
}

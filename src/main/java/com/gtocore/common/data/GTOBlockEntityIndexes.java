package com.gtocore.common.data;

import com.gtocore.common.blockentity.AlfheimPortalBlockEntity;
import com.gtocore.integration.ae.wireless.WirelessMachine;

import com.gtolib.api.machine.trait.MEStorageCapacity;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.machine.WorkableTieredMachine;
import com.gregtechceu.gtceu.api.machine.feature.multiblock.IMultiController;
import com.gregtechceu.gtceu.common.blockentity.CableBlockEntity;

import com.suried.gtoutils.spatial.BlockEntityIndex;
import vazkii.botania.common.BotaniaBlocks;
import vazkii.botania.common.block.block_entity.PylonBlockEntity;

/**
 * GTOCore 全部按范围查找方块实体所用的索引，由 GTOUtils 在区块增删方块实体时自动维护；模组构造时调用 {@link #init()} 完成创建。
 */
public final class GTOBlockEntityIndexes {

    public static final BlockEntityIndex<MetaMachineBlockEntity> WIRELESS_MACHINES = BlockEntityIndex.create(MetaMachineBlockEntity.class,
            be -> be.getMetaMachine() instanceof WirelessMachine);
    public static final BlockEntityIndex<MetaMachineBlockEntity> CAPACITY_MACHINES = BlockEntityIndex.create(MetaMachineBlockEntity.class,
            be -> be.getMetaMachine().getTraits(MEStorageCapacity.class).length != 0);
    public static final BlockEntityIndex<MetaMachineBlockEntity> MULTIBLOCK_CONTROLLERS = BlockEntityIndex.create(MetaMachineBlockEntity.class,
            be -> !be.getLevel().isClientSide() && be.getMetaMachine() instanceof IMultiController);
    public static final BlockEntityIndex<MetaMachineBlockEntity> TIERED_WORKABLE_MACHINES = BlockEntityIndex.create(MetaMachineBlockEntity.class,
            be -> !be.getLevel().isClientSide() && be.getMetaMachine() instanceof WorkableTieredMachine);
    public static final BlockEntityIndex<MetaMachineBlockEntity> MACHINES = BlockEntityIndex.create(MetaMachineBlockEntity.class,
            be -> !be.getLevel().isClientSide());
    public static final BlockEntityIndex<CableBlockEntity> CABLES = BlockEntityIndex.create(CableBlockEntity.class,
            cable -> !cable.getLevel().isClientSide());
    public static final BlockEntityIndex<PylonBlockEntity> NATURA_PYLONS = BlockEntityIndex.create(PylonBlockEntity.class,
            pylon -> !pylon.getLevel().isClientSide() && pylon.getBlockState().is(BotaniaBlocks.NATURA_PYLON.get()));
    public static final BlockEntityIndex<AlfheimPortalBlockEntity> CLIENT_ALFHEIM_PORTALS = BlockEntityIndex.create(AlfheimPortalBlockEntity.class,
            portal -> portal.getLevel().isClientSide());

    private GTOBlockEntityIndexes() {}

    public static void init() {}
}

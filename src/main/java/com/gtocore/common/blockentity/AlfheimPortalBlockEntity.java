package com.gtocore.common.blockentity;

import com.gtocore.common.machine.mana.AlfheimPortalMachine;

import com.gtolib.api.machine.mana.feature.IManaMachine;

import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import vazkii.botania.api.BotaniaForgeCapabilities;
import vazkii.botania.api.block.AlfheimPortalAccess;

/** 精灵门核心机器的方块实体：暴露魔力接收能力，并向客户端提供门状态。 */
public final class AlfheimPortalBlockEntity extends MetaMachineBlockEntity implements AlfheimPortalAccess {

    private AlfheimPortalBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public static AlfheimPortalBlockEntity createBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        return new AlfheimPortalBlockEntity(type, pos, blockState);
    }

    @Override
    @NotNull
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == BotaniaForgeCapabilities.MANA_CONTAINER) {
            return BotaniaForgeCapabilities.MANA_CONTAINER.orEmpty(cap, LazyOptional.of(this::getManaMachine));
        }
        return super.getCapability(cap, side);
    }

    private IManaMachine getManaMachine() {
        return (IManaMachine) getMetaMachine();
    }

    @Override
    public boolean isPortalActive() {
        return getMetaMachine() instanceof AlfheimPortalMachine machine && machine.isPortalActive();
    }

    @Override
    public int getPortalTicksOpen() {
        return getMetaMachine() instanceof AlfheimPortalMachine machine ? machine.getPortalTicksOpen() : 0;
    }

    @Override
    public int getPortalOrientation() {
        return getMetaMachine() instanceof AlfheimPortalMachine machine ? machine.getPortalOrientation() : 0;
    }
}

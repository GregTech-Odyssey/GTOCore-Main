package com.gtocore.common.machine.generator;

import com.gtocore.common.item.KineticRotorItem;
import com.gtocore.config.GTORules;

import com.gtolib.api.data.GTODimensions;
import com.gtolib.api.machine.part.ItemPartMachine;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity;
import com.gregtechceu.gtceu.api.gui.fancy.IFancyTooltip;
import com.gregtechceu.gtceu.api.gui.fancy.TooltipsPanel;
import com.gregtechceu.gtceu.api.machine.TieredEnergyMachine;
import com.gregtechceu.gtceu.api.machine.feature.IFancyUIMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMachineLife;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableEnergyContainer;
import com.gregtechceu.gtceu.api.machine.trait.NotifiableStackInventory;
import com.gregtechceu.gtceu.api.recipe.handler.IO;
import com.gregtechceu.gtceu.uiwidgets.icon.WidgetIcons;
import com.gregtechceu.gtceu.utils.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.gto.datasynclib.annotations.SaveToDisk;
import com.gto.datasynclib.annotations.SyncToClient;

import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.mojang.blaze3d.MethodsReturnNonnullByDefault;
import com.suried.gtoutils.schedule.Task;
import earth.terrarium.adastra.api.planets.Planet;
import earth.terrarium.adastra.api.planets.PlanetApi;
import lombok.Getter;

import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

import static com.gtocore.common.machine.generator.WindTurbineBalance.GENERATION_INTERVAL;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class WindMillTurbineMachine extends TieredEnergyMachine implements IMachineLife, IFancyUIMachine {

    private enum RotorSpace {
        CLEAR,
        BLOCKED,
        UNLOADED
    }

    @SaveToDisk
    private final NotifiableStackInventory inventory;
    @Getter
    @SaveToDisk(defaultValue = "0")
    @SyncToClient
    private float spinSpeed;
    @Getter
    private float bladeAngle;
    @Getter
    @SyncToClient
    private int material;
    @Getter
    @SyncToClient
    private boolean hasRotor;
    @SyncToClient
    private boolean obstructed;
    @SyncToClient
    private float wind;
    @SyncToClient
    private int generatedEnergy;
    private Task energySubs;
    private Task tickSubscription;

    public WindMillTurbineMachine(MetaMachineBlockEntity holder, int tier, Object... args) {
        super(holder, tier, args);
        inventory = createMachineStorage();
    }

    public static int getAmperage_out() {
        return GTORules.WIND_MILL_AMPERAGE.get();
    }

    public static long getBufferCapacity(int tier) {
        return GTValues.V[tier] * Math.max(64, (long) GENERATION_INTERVAL * getAmperage_out());
    }

    private NotifiableStackInventory createMachineStorage() {
        var storage = new NotifiableStackInventory(this, 1, IO.NONE, IO.BOTH);
        storage.storage.setFilter(i -> i.getItem() instanceof KineticRotorItem);
        storage.addChangedListener(this::requestSync);
        return storage;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (isRemote()) {
            tickSubscription = subscribeClientTick(tickSubscription, this::tickUpdate);
        } else {
            energySubs = subscribeServerTick(energySubs, this::checkEnergy, GENERATION_INTERVAL);
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        unsubscribe();
        tickSubscription = Task.cancel(tickSubscription);
    }

    @OnlyIn(Dist.CLIENT)
    private void tickUpdate() {
        bladeAngle += spinSpeed;
    }

    private void unsubscribe() {
        if (energySubs != null) {
            energySubs.cancel();
            energySubs = null;
        }
    }

    private void checkEnergy() {
        Level level = getLevel();
        if (level == null) return;
        boolean wasGenerating = generatedEnergy > 0;
        generatedEnergy = 0;
        obstructed = false;
        ItemStack stack = inventory.storage.getStackInSlot(0);
        if (!GTODimensions.isOverworld(level.dimension())) {
            Planet planet = PlanetApi.API.getPlanet(level);
            if (planet == null || !planet.oxygen()) {
                wind = 0;
                spinSpeed = 0;
                requestSync();
                unsubscribe();
                return;
            }
        }
        BlockPos pos = getPos();
        float multiplier = level.isThundering() ? 2 : level.isRaining() ? 1.5F : 1;
        wind = WindTurbineBalance.windSpeed(pos.getY(), multiplier, GTValues.RNG.nextFloat());
        int damage = stack.getDamageValue();
        int maxDamage = stack.getMaxDamage();
        if (damage < maxDamage && stack.getItem() instanceof KineticRotorItem rotorItem) {
            hasRotor = true;
            material = rotorItem.getMaterial();
            AABB bounds = WindTurbineBalance.rotorBounds(pos, getFrontFacing());
            RotorSpace space = checkRotorSpace(level, bounds);
            obstructed = space != RotorSpace.CLEAR;
            if (space == RotorSpace.UNLOADED || (obstructed && spinSpeed == 0)) {
                spinSpeed = 0;
                requestSync();
                return;
            }
            var entities = level.getEntitiesOfClass(Entity.class, bounds);
            if (!entities.isEmpty()) {
                obstructed = true;
                if (spinSpeed > 0) {
                    for (Entity entity : entities) {
                        if (entity instanceof LivingEntity living) living.hurt(living.damageSources().genericKill(), 20 * spinSpeed);
                    }
                }
            }
            int unbreakingFactor = stack.getEnchantmentLevel(Enchantments.UNBREAKING) + 1;
            int newDamage = damage;

            if (obstructed) {
                newDamage += (int) Math.ceil((40 * spinSpeed) / unbreakingFactor);
                spinSpeed = 0;
            } else {
                int outputTier = Math.min(tier, rotorItem.getOutputTier());
                int ratedWind = WindTurbineBalance.ratedWind(outputTier);
                float targetSpin = WindTurbineBalance.targetSpin(wind, rotorItem.getMinWind(), ratedWind);
                if (targetSpin > 0) {
                    spinSpeed = Math.min(targetSpin, spinSpeed + WindTurbineBalance.SPIN_STEP);
                    int power = WindTurbineBalance.power(spinSpeed, ratedWind, GTValues.V[outputTier], getMaxInputOutputAmperage(), rotorItem.getEfficiencyPercent());
                    int offered = GENERATION_INTERVAL * power;
                    generatedEnergy = (int) energyContainer.addEnergy(offered);
                    if (generatedEnergy > 0) {
                        double wear = WindTurbineBalance.wear(wind, rotorItem.getMaxWind(), unbreakingFactor);
                        newDamage += WindTurbineBalance.damage(wear, generatedEnergy, offered, GTValues.RNG.nextFloat());
                    }
                } else {
                    spinSpeed = Math.max(0, spinSpeed - WindTurbineBalance.SPIN_STEP);
                }
            }
            if (newDamage >= maxDamage) {
                inventory.storage.setStackInSlot(0, ItemStack.EMPTY);
                hasRotor = false;
                spinSpeed = 0;
            } else if (newDamage != damage) {
                stack.setDamageValue(newDamage);
                inventory.storage.onContentsChanged(0);
            } else {
                requestSync();
            }
        } else {
            if (hasRotor || wasGenerating) requestSync();
            if (hasRotor) inventory.storage.setStackInSlot(0, ItemStack.EMPTY);
            spinSpeed = 0;
            hasRotor = false;
        }
    }

    private boolean hasUsableRotor() {
        var stack = inventory.storage.getStackInSlot(0);
        return stack.getItem() instanceof KineticRotorItem && stack.getDamageValue() < stack.getMaxDamage();
    }

    private RotorSpace checkRotorSpace(Level level, AABB bounds) {
        // 转子占 3×3×1 格。所有可能与它相交的机身都在向外扩一格的范围内。
        var cursor = new BlockPos.MutableBlockPos();
        var source = level.getChunkSource();
        boolean blocked = false;
        int maxChunkX = (int) bounds.maxX >> 4;
        int maxChunkZ = (int) bounds.maxZ >> 4;
        for (int cx = ((int) bounds.minX - 1) >> 4; cx <= maxChunkX; cx++) {
            for (int cz = ((int) bounds.minZ - 1) >> 4; cz <= maxChunkZ; cz++) {
                var chunk = source.getChunkNow(cx, cz);
                if (chunk == null) return RotorSpace.UNLOADED;
                // 发现障碍后仍要确认其余区块已加载，否则本轮不结算碰撞。
                if (!blocked) blocked = isRotorBlocked(chunk, bounds, cursor);
            }
        }
        return blocked ? RotorSpace.BLOCKED : RotorSpace.CLEAR;
    }

    private boolean isRotorBlocked(LevelChunk chunk, AABB bounds, BlockPos.MutableBlockPos cursor) {
        var pos = chunk.getPos();
        int maxX = Math.min((int) bounds.maxX, pos.getMaxBlockX());
        int maxZ = Math.min((int) bounds.maxZ, pos.getMaxBlockZ());
        for (int x = Math.max((int) bounds.minX - 1, pos.getMinBlockX()); x <= maxX; x++) {
            for (int z = Math.max((int) bounds.minZ - 1, pos.getMinBlockZ()); z <= maxZ; z++) {
                for (int y = (int) bounds.minY - 1; y <= bounds.maxY; y++) {
                    cursor.set(x, y, z);
                    if (bounds.contains(x + 0.5, y + 0.5, z + 0.5)) {
                        if (!chunk.getBlockState(cursor).isAir()) return true;
                    } else if (chunk.getBlockEntities().get(cursor) instanceof MetaMachineBlockEntity holder &&
                            holder.getMetaMachine() instanceof WindMillTurbineMachine other && other != this &&
                            other.hasUsableRotor() &&
                            bounds.intersects(WindTurbineBalance.rotorBounds(cursor, other.getFrontFacing()))) {
                                return true;
                            }
                }
            }
        }
        return false;
    }

    @Override
    public Widget createUIWidget() {
        return ItemPartMachine.createSLOTWidget(inventory);
    }

    @Override
    public void attachTooltips(TooltipsPanel tooltipsPanel) {
        tooltipsPanel.attachTooltips(new Basic(() -> WidgetIcons.STATUS_OBSTRUCTED, () -> List.of(Component.translatable("gtceu.multiblock.large_combustion_engine.obstructed").setStyle(Style.EMPTY.withColor(ChatFormatting.RED))), this::isObstructed, () -> null));
        tooltipsPanel.attachTooltips(new IFancyTooltip.Basic(() -> WidgetIcons.STATUS_INFO, () -> {
            var power = Component.translatable("gtceu.electric.power", FormattingUtil.formatNumbers(WindTurbineBalance.averagePower(generatedEnergy)));
            return List.of(Component.translatable("gtocore.machine.wind_mill_turbine.wind", FormattingUtil.formatNumbers(wind)),
                    Component.translatable("gtocore.machine.wind_mill_turbine.actualPower", power));
        }, () -> true, () -> null));
    }

    @Override
    public void onMachineRemoved() {
        clearInventory(inventory.storage);
    }

    @Override
    protected NotifiableEnergyContainer createEnergyContainer(Object... args) {
        long tierVoltage = GTValues.V[getTier()];
        NotifiableEnergyContainer energyContainer = NotifiableEnergyContainer.emitterContainer(this, getBufferCapacity(getTier()), tierVoltage, getMaxInputOutputAmperage());
        energyContainer.setSideOutputCondition(side -> !hasFrontFacing() || side == getFrontFacing());
        return energyContainer;
    }

    @Override
    protected boolean isEnergyEmitter() {
        return true;
    }

    @Override
    protected long getMaxInputOutputAmperage() {
        return GTORules.WIND_MILL_AMPERAGE.get();
    }

    private boolean isObstructed() {
        return this.obstructed;
    }
}

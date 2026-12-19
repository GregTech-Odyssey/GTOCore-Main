package com.gtocore.mixin.jumbofurnace;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;

import commoble.jumbofurnace.JumboFurnace;
import commoble.jumbofurnace.jumbo_furnace.JumboFurnaceCoreBlockEntity;
import commoble.jumbofurnace.recipes.ClaimableRecipeWrapper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.botania.api.BotaniaForgeCapabilities;
import vazkii.botania.api.block.ExoflameHeatable;

/**
 * Mixins for JumboFurnaceCoreBlockEntity.
 */
@Mixin(JumboFurnaceCoreBlockEntity.class)
public abstract class JumboFurnaceCoreBlockEntityMixin extends BlockEntity implements ExoflameHeatable {

    @Shadow(remap = false)
    public int burnTimeRemaining;

    @Shadow(remap = false)
    public int lastItemBurnedValue;

    @Shadow(remap = false)
    public int cookProgress;

    @Shadow(remap = false)
    public ClaimableRecipeWrapper cachedRecipes;

    @Shadow(remap = false)
    private boolean needsRecipeUpdate;

    @Unique
    private LazyOptional<ExoflameHeatable> gtocore$exoflameOptional;

    @Unique
    private boolean gtocore$capsInvalidated;

    protected JumboFurnaceCoreBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    @Shadow(remap = false)
    public abstract boolean isBurning();

    @Shadow(remap = false)
    public abstract int getBurnConsumption();

    @Shadow(remap = false)
    public abstract void updateRecipes();

    @Shadow(remap = false)
    public abstract void updateBurningBlockstates(boolean burning);

    /**
     * Fix #1550: smelting an item with a crafting-remaining item (e.g. the gold knife, whose
     * remainder is itself) in the Jumbo Furnace left the input un-consumed and duplicated it.
     *
     * craft() calls recipe.getRemainingItems(wrapper) once per simultaneous recipe, and that method
     * scans the SHARED items-being-smelted handler. So every smelted input that has a crafting
     * remainder gets refunded N times (N = parallel recipe count): the gold knife is never consumed
     * (N=1) and is multiplied (N>1, parallel with other ores) - exactly the report.
     *
     * Vanilla furnaces never refund crafting-remainder items on smelting inputs. Returning no
     * remainders here makes the Jumbo Furnace consume inputs identically to a vanilla furnace.
     * (Fuel-slot container return is handled separately in consumeFuel() and is unaffected.)
     */
    @Redirect(
              method = "craft",
              at = @At(
                       value = "INVOKE",
                       target = "Lnet/minecraft/world/item/crafting/Recipe;getRemainingItems(Lnet/minecraft/world/Container;)Lnet/minecraft/core/NonNullList;",
                       remap = true),
              remap = false)
    private NonNullList<ItemStack> gtocore$noSmeltingInputRefund(Recipe<?> recipe, Container inv) {
        return NonNullList.create();
    }

    /**
     * Fix: when the output inventory changes, re-evaluate recipes so the machine can resume
     * after output space becomes available.
     *
     * Without this, if output was full when updateRecipes() ran, matchAndClaimInputs() returns
     * false for all recipes, cachedRecipes becomes empty, hasRecipes becomes false, and the
     * machine stops. Clearing output only triggers needsOutputUpdate, not needsRecipeUpdate,
     * so updateRecipes() is never called again — the machine stays stuck forever.
     */
    @Inject(method = "onOutputInventoryChanged", at = @At("HEAD"), remap = false)
    private void gtocore$revalidateRecipesOnOutputChange(CallbackInfo ci) {
        needsRecipeUpdate = true;
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == BotaniaForgeCapabilities.EXOFLAME_HEATABLE) {
            if (this.gtocore$capsInvalidated || this.isRemoved()) {
                return LazyOptional.empty();
            }
            if (this.gtocore$exoflameOptional == null) {
                this.gtocore$exoflameOptional = LazyOptional.of(() -> this);
            }
            return this.gtocore$exoflameOptional.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        this.gtocore$capsInvalidated = false;
        this.gtocore$exoflameOptional = null;
    }

    @Inject(method = "invalidateCaps", at = @At("TAIL"), remap = false)
    private void gtocore$invalidateExoflameCap(CallbackInfo ci) {
        this.gtocore$capsInvalidated = true;
        if (this.gtocore$exoflameOptional != null) {
            this.gtocore$exoflameOptional.invalidate();
        }
    }

    @Override
    public boolean canSmelt() {
        if (this.level == null || this.level.isClientSide) {
            return false;
        }
        if (this.needsRecipeUpdate) {
            this.updateRecipes();
        }
        return this.cachedRecipes.getRecipeCount() > 0;
    }

    @Override
    public int getBurnTime() {
        if (this.burnTimeRemaining <= 0) {
            return 0;
        }
        int consumption = this.getBurnConsumption();
        return this.burnTimeRemaining <= consumption ? 1 : this.burnTimeRemaining;
    }

    @Override
    public void boostBurnTime() {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        if (!this.isBurning()) {
            this.updateBurningBlockstates(true);
        }
        int burnTime = Math.max(0, this.burnTimeRemaining) + 200;
        this.burnTimeRemaining = burnTime;
        this.lastItemBurnedValue = Math.max(200, burnTime);
        this.setChanged();
    }

    @Override
    public void boostCookTime() {
        if (this.level == null || this.level.isClientSide || !this.isBurning()) {
            return;
        }
        int cookTime = JumboFurnace.get().serverConfig.jumboFurnaceCookTime().get();
        if (cookTime <= 1) {
            return;
        }
        this.cookProgress = Math.min(cookTime - 1, this.cookProgress + 1);
    }
}

package com.gtocore.config;

import com.gtocore.integration.Mods;

import com.gtolib.api.misc.AbstractMixinConfigPlugin;

import net.minecraftforge.fml.loading.FMLLoader;

public final class MixinConfigPlugin extends AbstractMixinConfigPlugin {

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.startsWith("com.gtocore.mixin.balm.")) {
            return Mods.BALM.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.xaero.minimap.")) {
            return Mods.XAERO_MINIMAP.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.xaero.")) {
            return Mods.XAERO_WORLDMAP.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.morered.")) {
            return Mods.MORE_RED.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.flerovium.")) {
            return Mods.FLEROVIUM.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.inventoryessentials.")) {
            if (mixinClassName.endsWith(".ServerInventoryTransfersMixin")) return Mods.INVENTORY_ESSENTIALS.isLoaded() && Mods.CHISEL.isLoaded();
            return Mods.INVENTORY_ESSENTIALS.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.mousetweaks.")) {
            return Mods.MOUSETWEAKS.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.ftbxmodcompat.")) {
            return Mods.FTB_XMOD_COMPAT.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.renderblender.")) {
            return Mods.RENDER_BLENDER.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.corpse.")) {
            return Mods.CORPSE.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.curios.")) {
            return Mods.CURIOS.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.toolbelt.")) {
            return Mods.TOOLBELT.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.geckolib.")) {
            return Mods.GECKOLIB.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.ftblibrary.")) {
            return Mods.FTBLIBRARY.isLoaded();
        }
        if (mixinClassName.startsWith("com.gtocore.mixin.easyvillagers.")) {
            return Mods.EASY_VILLAGERS.isLoaded();
        }
        return switch (mixinClassName) {
            case "com.gtocore.mixin.mc.EntityFluidStreamMixin" -> FMLLoader.getLoadingModList().getModFileById("radium") == null && FMLLoader.getLoadingModList().getModFileById("alltheleaks") == null;
            case "com.gtocore.mixin.sophisticatedcore.CraftingUpgradeTweakUIPartMixin" -> Mods.SOPHISTICATEDCORE.isLoaded() && FMLLoader.getLoadingModList().getModFileById("craftingtweaks") != null;
            case "com.gtocore.mixin.ae2.search.RepoSearchMixin", "com.gtocore.mixin.ae2.search.AEKeyMixin" -> Mods.LANG.isLoaded();
            case "com.gtocore.mixin.adastra.ServerboundLandOnSpaceStationPacketMixin" -> Mods.FTBTEAMS.isLoaded();
            case "com.gtocore.mixin.sophisticatedbackpacks.ToolSwapperUpgradeWrapperMixin" -> Mods.SOPHISTICATEDBACKPACKS.isLoaded();
            case "com.gtocore.mixin.sophisticatedcore.MagnetUpgradeWrapperMixin" -> Mods.SOPHISTICATEDCORE.isLoaded();
            default -> true;
        };
    }
}

package com.gtocore.integration;

import net.minecraftforge.fml.loading.FMLLoader;

import lombok.Getter;

public enum Mods {

    SFM("sfm"),
    FARMERSDELIGHT("farmersdelight"),
    MODULARROUTERS("modularrouters"),
    COMPUTERCRAFT("computercraft"),
    FUNCTIONALSTORAGE("functionalstorage"),
    IMMERSIVE_AIRCRAFT("immersive_aircraft"),
    CHISEL("chisel"),
    SOPHISTICATEDBACKPACKS("sophisticatedbackpacks"),
    SOPHISTICATEDSTORAGE("sophisticatedstorage"),
    SOPHISTICATEDCORE("sophisticatedcore"),
    BIOMESOPLENTY("biomesoplenty"),
    BIOMESWEVEGONE("biomeswevegone"),
    PIPEZ("pipez"),
    FTBQUESTS("ftbquests"),
    FTBTEAMS("ftbteams"),
    FTBLIBRARY("ftblibrary"),
    FTB_ESSENTIALS("ftbessentials"),
    CONSTRUCTION_WAND("constructionwand"),
    JECHARACTERS("jecharacters"),
    LANG("moremorelang"),
    EFFORTLESS("effortlessbuilding"),
    FACTORY_BLOCKS("factory_blocks"),
    MYTHICBOTANY("mythicbotany"),
    MOUSETWEAKS("mousetweaks"),
    AE2_TOGGLEABLE_VIEW_CELL("ae2_toggleable_view_cell"),
    INVENTORY_ESSENTIALS("inventoryessentials"),
    MORE_RED("morered"),
    FLEROVIUM("flerovium"),
    FTB_XMOD_COMPAT("ftbxmodcompat"),
    RENDER_BLENDER("renderblender"),
    BALM("balm"),
    XAERO_WORLDMAP("xaeroworldmap"),
    XAERO_MINIMAP("xaerominimap"),
    OPEN_PARTIES_AND_CLAIMS("openpartiesandclaims"),
    TOOLBELT("toolbelt"),
    CORPSE("corpse"),
    FTB_TEAMS("ftbteams"),
    CURIOS("curios"),
    ARCHITECTURY("architectury"),
    GECKOLIB("geckolib"),
    EASY_VILLAGERS("easy_villagers"),
    FINDME("findme");

    @Getter
    private final boolean loaded;

    Mods(String modId) {
        loaded = FMLLoader.getLoadingModList().getModFileById(modId) != null;
    }
}

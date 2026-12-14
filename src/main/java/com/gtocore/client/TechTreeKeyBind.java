package com.gtocore.client;

import com.gtocore.api.research.techtree.ui.TechTreeBrowser;

import com.gtolib.api.annotation.DataGeneratorScanned;
import com.gtolib.api.annotation.language.RegisterLanguage;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.settings.KeyConflictContext;

import com.mojang.blaze3d.platform.InputConstants;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import org.lwjgl.glfw.GLFW;

@OnlyIn(Dist.CLIENT)
@DataGeneratorScanned
public final class TechTreeKeyBind {

    @RegisterLanguage(cn = "打开科技树", en = "Open Tech Tree")
    static final String KEY_NAME = "key.gtocore.open_tech_tree";

    public static final KeyMapping KEY = new KeyMapping(KEY_NAME,
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.keybinding.gtocore");

    private TechTreeKeyBind() {}

    static void init() {
        KeyMappingRegistry.register(KEY);
    }

    public static void tick(Minecraft mc) {
        while (KEY.consumeClick()) {
            if (mc.screen == null && mc.player != null) {
                TechTreeBrowser.requestOpen();
            }
        }
    }
}

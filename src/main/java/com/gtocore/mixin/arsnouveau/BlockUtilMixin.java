package com.gtocore.mixin.arsnouveau;

import net.minecraftforge.common.UsernameCache;

import com.hollingsworth.arsnouveau.api.ANFakePlayer;
import com.hollingsworth.arsnouveau.api.util.BlockUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.UUID;

@Mixin(value = BlockUtil.class, remap = false)
public final class BlockUtilMixin {

    @Redirect(method = "breakExtraBlock", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/common/UsernameCache;getLastKnownUsername(Ljava/util/UUID;)Ljava/lang/String;"))
    private static String gtocore$fallbackFakePlayerName(UUID source) {
        String name = UsernameCache.getLastKnownUsername(source);
        if (name != null && !name.isEmpty()) {
            return name;
        }
        return ANFakePlayer.PROFILE.getId().equals(source) ? ANFakePlayer.PROFILE.getName() : "[GTO]";
    }
}

package com.gtocore.mixin.ftbq;

import dev.ftb.mods.ftbquests.quest.BaseQuestFile;
import dev.ftb.mods.ftbquests.quest.Quest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;
import java.util.Collections;
import java.util.function.Consumer;

@Mixin(BaseQuestFile.class)
public abstract class BaseQuestFileMixin {

    @Shadow(remap = false)
    public abstract void forAllQuests(Consumer<Quest> consumer);

    @Shadow(remap = false)
    public abstract void refreshIDMap();

    @Inject(method = "readDataFull", at = @At("TAIL"), remap = false)
    private void gtocore$clearQuestRewards(Path folder, CallbackInfo ci) {
        forAllQuests(quest -> quest.setRewardList(Collections.emptyList()));
        refreshIDMap();
    }
}

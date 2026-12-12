package com.gtocore.mixin.easyvillagers;

import de.maxhenkel.easyvillagers.corelib.CachedMap;
import de.maxhenkel.easyvillagers.items.VillagerItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = VillagerItem.class, remap = false)
public interface VillagerItemAccessor {

    @Accessor("cachedVillagers")
    CachedMap<?, ?> gtocore$getCachedVillagers();
}

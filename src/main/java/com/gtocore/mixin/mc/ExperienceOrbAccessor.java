package com.gtocore.mixin.mc;

import net.minecraft.world.entity.ExperienceOrb;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ExperienceOrb.class)
public interface ExperienceOrbAccessor {

    @Accessor("count")
    int gtocore$getCount();

    @Accessor("count")
    void gtocore$setCount(int count);
}

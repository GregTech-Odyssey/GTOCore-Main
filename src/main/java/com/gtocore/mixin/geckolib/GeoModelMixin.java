package com.gtocore.mixin.geckolib;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.molang.MolangQueries;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.util.RenderUtils;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.ref.WeakReference;
import java.util.function.DoubleSupplier;

@Mixin(value = GeoModel.class, remap = false)
public class GeoModelMixin {

    @Unique
    private static final Object gtocore$MOLANG_PARSER;
    @Unique
    private static final MethodHandle gtocore$SET_MEMOIZED_VALUE;

    static {
        Object parser = null;
        MethodHandle mh = null;
        try {
            Class<?> cls = Class.forName("software.bernie.geckolib.core.molang.MolangParser");
            parser = cls.getField("INSTANCE").get(null);
            mh = MethodHandles.publicLookup().findVirtual(
                    cls, "setMemoizedValue", MethodType.methodType(void.class, String.class, DoubleSupplier.class));
        } catch (Throwable ignored) {
            // 反射解析失败时在下方安全跳过
        }
        gtocore$MOLANG_PARSER = parser;
        gtocore$SET_MEMOIZED_VALUE = mh;
    }

    @Unique
    private static void gtocore$setMemoized(String name, DoubleSupplier value) {
        if (gtocore$SET_MEMOIZED_VALUE == null) return;
        try {
            gtocore$SET_MEMOIZED_VALUE.invoke(gtocore$MOLANG_PARSER, name, value);
        } catch (Throwable ignored) {
            // Molang 变量更新失败时不中断实体渲染
        }
    }

    /**
     * @author GTO
     * @reason Use WeakReference in MolangParser memoized lambdas so unloaded ClientLevel/Entity are not pinned
     *         statically.
     */
    @Overwrite
    public <T extends GeoAnimatable> void applyMolangQueries(T animatable, double animTime) {
        Minecraft mc = Minecraft.getInstance();

        gtocore$setMemoized(MolangQueries.LIFE_TIME, () -> animTime / 20.0);
        if (mc.level == null) return;
        var weakLevel = new WeakReference<>(mc.level);
        gtocore$setMemoized(MolangQueries.ACTOR_COUNT, () -> {
            var level = weakLevel.get();
            return level == null ? 0 : level.getEntityCount();
        });
        gtocore$setMemoized(MolangQueries.TIME_OF_DAY, () -> {
            var level = weakLevel.get();
            return level == null ? 0 : (double) ((float) level.getDayTime() / 24000.0F);
        });
        gtocore$setMemoized(MolangQueries.MOON_PHASE, () -> {
            var level = weakLevel.get();
            return level == null ? 0 : level.getMoonPhase();
        });

        if (animatable instanceof Entity entity) {
            var weakEntity = new WeakReference<>(entity);
            gtocore$setMemoized(MolangQueries.DISTANCE_FROM_CAMERA, () -> {
                var e = weakEntity.get();
                return e == null ? 0 : mc.gameRenderer.getMainCamera().getPosition().distanceTo(e.position());
            });
            gtocore$setMemoized(MolangQueries.IS_ON_GROUND, () -> {
                var e = weakEntity.get();
                return e == null ? 0 : RenderUtils.booleanToFloat(e.onGround());
            });
            gtocore$setMemoized(MolangQueries.IS_IN_WATER, () -> {
                var e = weakEntity.get();
                return e == null ? 0 : RenderUtils.booleanToFloat(e.isInWater());
            });
            gtocore$setMemoized(MolangQueries.IS_IN_WATER_OR_RAIN, () -> {
                var e = weakEntity.get();
                return e == null ? 0 : RenderUtils.booleanToFloat(e.isInWaterRainOrBubble());
            });

            if (entity instanceof LivingEntity livingEntity) {
                var weakLiving = new WeakReference<>(livingEntity);
                gtocore$setMemoized(MolangQueries.HEALTH, () -> {
                    var l = weakLiving.get();
                    return l == null ? 0 : l.getHealth();
                });
                gtocore$setMemoized(MolangQueries.MAX_HEALTH, () -> {
                    var l = weakLiving.get();
                    return l == null ? 0 : l.getMaxHealth();
                });
                gtocore$setMemoized(MolangQueries.IS_ON_FIRE, () -> {
                    var l = weakLiving.get();
                    return l == null ? 0 : RenderUtils.booleanToFloat(l.isOnFire());
                });
                gtocore$setMemoized(MolangQueries.GROUND_SPEED, () -> {
                    var l = weakLiving.get();
                    if (l == null) return 0;
                    Vec3 velocity = l.getDeltaMovement();
                    return Mth.sqrt((float) (velocity.x * velocity.x + velocity.z * velocity.z));
                });
                gtocore$setMemoized(MolangQueries.YAW_SPEED, () -> {
                    var l = weakLiving.get();
                    return l == null ? 0 : l.getViewYRot((float) animTime - l.getViewYRot((float) animTime - 0.1F));
                });
            }
        }
    }

    @SuppressWarnings("MixinAnnotationTarget")
    @ModifyArg(method = "handleAnimations", at = @At(value = "INVOKE", target = "Lsoftware/bernie/geckolib/core/molang/MolangParser;setValue(Ljava/lang/String;Ljava/util/function/DoubleSupplier;)V"), index = 1)
    private DoubleSupplier gtocore$weakAnimationState(DoubleSupplier value, @Local AnimationState<?> animationState) {
        var weakState = new WeakReference<>(animationState);
        return () -> {
            var state = weakState.get();
            return state == null ? 0 : state.getController().getAnimationSpeed();
        };
    }
}

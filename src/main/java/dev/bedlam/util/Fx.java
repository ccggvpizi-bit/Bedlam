package dev.bedlam.util;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** Эффекты по строковому id ("speed", "jump_boost"...) — не зависит от переименований констант. */
public final class Fx {
    private Fx() {}

    public static Holder<MobEffect> effect(String path) {
        return BuiltInRegistries.MOB_EFFECT
                .getHolder(ResourceKey.create(Registries.MOB_EFFECT, ResourceLocation.withDefaultNamespace(path)))
                .orElseThrow();
    }

    public static void give(LivingEntity entity, String path, int ticks, int amplifier) {
        entity.addEffect(new MobEffectInstance(effect(path), ticks, amplifier, false, false));
    }

    public static void clear(LivingEntity entity, String path) {
        entity.removeEffect(effect(path));
    }
}

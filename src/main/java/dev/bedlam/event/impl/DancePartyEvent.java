package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Sheep;
import org.joml.Vector3f;

/** Дискотека: все существа вокруг прыгают в такт, светятся, в воздухе ноты и цветные огни; овцы становятся радужными. */
public class DancePartyEvent extends BedlamEvent {
    private static final float[] SCALE = {0.5F, 0.56F, 0.63F, 0.67F, 0.75F, 0.84F, 0.94F, 1.0F, 1.12F, 1.26F};
    private final List<Sheep> rainbow = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("ДИСКОТЕКА").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Все танцуют. Это не обсуждается.").withStyle(ChatFormatting.AQUA);
    }

    @Override
    public int durationTicks() {
        return 20 * 45;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        boolean beat = age % 10 == 0;
        for (ServerPlayer p : ctx.players()) {
            if (age % 40 == 0) {
                Fx.give(p, "jump_boost", 100, 1);
                Fx.give(p, "glowing", 100, 0);
            }
            // цветные огни
            level.sendParticles(new DustParticleOptions(new Vector3f(r.nextFloat(), r.nextFloat(), r.nextFloat()), 2.0F),
                    p.getX(), p.getY() + 3, p.getZ(), 25, 8, 3, 8, 0.0);
            if (beat) {
                level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.RECORDS,
                        2.0F, SCALE[(age / 10) % SCALE.length]);
                if ((age / 10) % 4 == 0) {
                    level.playSound(null, p.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.RECORDS, 1.5F, 0.5F);
                }
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(32))) {
                    if (e instanceof ServerPlayer || e.isSpectator()) {
                        continue;
                    }
                    if (e.onGround()) {
                        e.setDeltaMovement(e.getDeltaMovement().add((r.nextDouble() - 0.5) * 0.2, 0.42, (r.nextDouble() - 0.5) * 0.2));
                        e.hurtMarked = true;
                    }
                    level.sendParticles(ParticleTypes.NOTE, e.getX(), e.getY() + e.getBbHeight() + 0.5, e.getZ(), 1, 0, 0, 0, 1.0);
                    if (age % 40 == 0 && e instanceof Mob) {
                        Fx.give(e, "glowing", 100, 0);
                    }
                    if (e instanceof Sheep s && !s.hasCustomName()) {
                        s.setCustomName(Component.literal("jeb_")); // радужная шерсть
                        rainbow.add(s);
                    }
                }
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (Sheep s : rainbow) {
            if (s.isAlive()) {
                s.setCustomName(null);
            }
        }
        rainbow.clear();
        for (ServerPlayer p : ctx.players()) {
            Fx.clear(p, "glowing");
        }
    }
}

package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Shockwaves;
import dev.bedlam.util.Spawns;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * 7. Метеоритный дождь: раскалённые глыбы (падающие блоки магмы) летят по заданной траектории,
 * на ударе — мощный взрыв (уважает mobGriefing), огонь и ударная волна.
 */
public class MeteorShowerEvent extends BedlamEvent {
    private static final double SPEED = 1.7;

    private static final class Meteor {
        final FallingBlockEntity entity;
        final Vec3 velocity;
        final double targetY;

        Meteor(FallingBlockEntity entity, Vec3 velocity, double targetY) {
            this.entity = entity;
            this.velocity = velocity;
            this.targetY = targetY;
        }
    }

    private final List<Meteor> meteors = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("МЕТЕОРИТНЫЙ ДОЖДЬ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Смотрите вверх. Нет, лучше не надо.").withStyle(ChatFormatting.RED);
    }

    @Override
    public int durationTicks() {
        return 20 * 25;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        ServerLevel level = ctx.level();
        if (age % 14 == 0 && age < durationTicks() - 60) {
            for (ServerPlayer p : ctx.players()) {
                launch(ctx, p);
            }
        }
        for (int i = meteors.size() - 1; i >= 0; i--) {
            Meteor m = meteors.get(i);
            FallingBlockEntity e = m.entity;
            if (e.isRemoved()) {
                meteors.remove(i);
                continue;
            }
            e.setDeltaMovement(m.velocity);
            e.hurtMarked = true;
            level.sendParticles(ParticleTypes.FLAME, e.getX(), e.getY(), e.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY(), e.getZ(), 3, 0.3, 0.3, 0.3, 0.02);
            if (e.getY() <= m.targetY + 0.5) {
                impact(level, e.getX(), m.targetY, e.getZ());
                e.discard();
                meteors.remove(i);
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (Meteor m : meteors) {
            if (!m.entity.isRemoved()) {
                m.entity.discard();
            }
        }
        meteors.clear();
    }

    private void launch(EventContext ctx, ServerPlayer p) {
        ServerLevel level = ctx.level();
        if (!level.canSeeSky(p.blockPosition())) {
            return;
        }
        BlockPos target = Spawns.surfaceAround(level, p.blockPosition(), 6, 26);
        if (target == null) {
            return;
        }
        RandomSource r = ctx.random();
        double sx = target.getX() + 0.5 + (r.nextDouble() - 0.5) * 22;
        double sy = target.getY() + 32;
        double sz = target.getZ() + 0.5 + (r.nextDouble() - 0.5) * 22;
        Vec3 vel = new Vec3(target.getX() + 0.5 - sx, target.getY() - sy, target.getZ() + 0.5 - sz).normalize().scale(SPEED);
        FallingBlockEntity fe = FallingBlockEntity.fall(level, BlockPos.containing(sx, sy, sz), Blocks.MAGMA_BLOCK.defaultBlockState());
        fe.setNoGravity(true);
        fe.noPhysics = true; // летит сквозь всё, пока не достигнет цели (иначе приземлится блоком)
        fe.dropItem = false;
        fe.setDeltaMovement(vel);
        meteors.add(new Meteor(fe, vel, target.getY()));
    }

    private void impact(ServerLevel level, double x, double y, double z) {
        level.explode(null, x, y + 0.5, z, 3.4F, true, Level.ExplosionInteraction.MOB);
        Shockwaves.spawn(level, x, y, z, 34, 2.2, 5.0F, 1.5, true);
    }
}

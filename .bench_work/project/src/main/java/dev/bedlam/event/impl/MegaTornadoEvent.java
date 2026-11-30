package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import dev.bedlam.util.Spawns;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Мега-торнадо: воронка бродит по карте (визуал — частицы), срывает блоки и деревья и крутит их в небе
 * (падающие блоки), подхватывает существ. Игрокам и мобам даётся парение, чтобы не разбиться.
 */
public class MegaTornadoEvent extends BedlamEvent {
    private static final double SPEED = 0.30;
    private static final int TEAR_RADIUS = 11;
    private static final int MAX_FLYING = 120;
    private static final int SPIN_TICKS = 120;

    private static final class Flying {
        final FallingBlockEntity entity;
        final int born;

        Flying(FallingBlockEntity entity, int born) {
            this.entity = entity;
            this.born = born;
        }
    }

    private final List<Flying> flying = new ArrayList<>();
    private double x;
    private double z;
    private double dir;
    private int groundY;

    @Override
    public Component title() {
        return Component.literal("МЕГА-ТОРНАДО").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Держитесь за что-нибудь тяжёлое").withStyle(ChatFormatting.DARK_GRAY);
    }

    @Override
    public int durationTicks() {
        return 20 * 90;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        List<ServerPlayer> players = ctx.players();
        ServerPlayer anchor = players.get(ctx.random().nextInt(players.size()));
        BlockPos start = null;
        for (int i = 0; i < 15 && start == null; i++) {
            start = Spawns.surfaceAround(level, anchor.blockPosition(), 45, 60);
        }
        if (start == null) {
            return false;
        }
        x = start.getX() + 0.5;
        z = start.getZ() + 0.5;
        // курс примерно на игрока
        dir = Math.atan2(anchor.getZ() - z, anchor.getX() - x) + (ctx.random().nextDouble() - 0.5) * 1.2;
        level.setWeatherParameters(0, durationTicks() + 400, true, true);
        Component msg = Component.literal("Торнадо замечен в точке %d %d".formatted((int) x, (int) z)).withStyle(ChatFormatting.GRAY);
        for (ServerPlayer p : players) {
            p.sendSystemMessage(msg);
        }
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();

        // движение: плавно виляет, разворачивается у края загруженных чанков
        dir += (r.nextDouble() - 0.5) * 0.06;
        double nx = x + Math.cos(dir) * SPEED;
        double nz = z + Math.sin(dir) * SPEED;
        if (!level.hasChunkAt(new BlockPos((int) nx, 64, (int) nz))) {
            dir += Math.PI;
        } else {
            x = nx;
            z = nz;
        }
        groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) x, (int) z);

        drawFunnel(ctx, age);
        if (age % 8 == 0) {
            level.playSound(null, x, groundY + 10, z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.WEATHER, 3.0F, 0.5F);
        }
        if (age % 2 == 0) {
            tearBlocks(level, r, age);
        }
        spinBlocks(age);
        liftEntities(level, age);
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (Flying f : flying) {
            if (!f.entity.isRemoved()) {
                f.entity.setNoGravity(false);
            }
        }
        flying.clear();
        ctx.level().setWeatherParameters(6000, 0, false, false);
    }

    // ------------------------------------------------------------------ визуал

    private void drawFunnel(EventContext ctx, int age) {
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            if (p.distanceToSqr(x, p.getY(), z) > 200.0 * 200.0) {
                continue;
            }
            for (int h = 0; h <= 45; h += 3) {
                double radius = 1.5 + h * 0.28;
                double base = age * 0.5 + h * 0.35;
                for (int k = 0; k < 3; k++) {
                    double a = base + k * 2.094;
                    double px = x + Math.cos(a) * radius;
                    double pz = z + Math.sin(a) * radius;
                    level.sendParticles(p, h < 12 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CLOUD, true,
                            px, groundY + h, pz, 1, 0.3, 0.3, 0.3, 0.0);
                }
            }
        }
    }

    // ------------------------------------------------------------------ срывание блоков

    private static boolean tearable(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity()) {
            return false;
        }
        float hardness = s.getDestroySpeed(level, pos);
        return hardness >= 0 && hardness <= 5.0F; // не бедрок и не обсидиан
    }

    private void tearBlocks(ServerLevel level, RandomSource r, int age) {
        for (int i = 0; i < 4 && flying.size() < MAX_FLYING; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = r.nextDouble() * TEAR_RADIUS;
            int bx = (int) (x + Math.cos(a) * d);
            int bz = (int) (z + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(bx, 64, bz))) {
                continue;
            }
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
            BlockPos pos = new BlockPos(bx, top - r.nextInt(3), bz);
            BlockState s = level.getBlockState(pos);
            if (!tearable(level, pos, s)) {
                continue;
            }
            FallingBlockEntity fe = FallingBlockEntity.fall(level, pos, s);
            fe.setNoGravity(true);
            fe.setDeltaMovement(0.0, 0.3, 0.0);
            flying.add(new Flying(fe, age));
        }
    }

    private void spinBlocks(int age) {
        for (int i = flying.size() - 1; i >= 0; i--) {
            Flying f = flying.get(i);
            FallingBlockEntity e = f.entity;
            if (e.isRemoved()) {
                flying.remove(i);
                continue;
            }
            double dx = e.getX() - x;
            double dz = e.getZ() - z;
            double d = Math.max(Math.sqrt(dx * dx + dz * dz), 0.5);
            if (age - f.born >= SPIN_TICKS) {
                // отпускаем: летит по касательной наружу и приземляется где придётся
                e.setNoGravity(false);
                e.setDeltaMovement(dx / d * 0.9 - dz / d * 0.4, 0.25, dz / d * 0.9 + dx / d * 0.4);
                e.hurtMarked = true;
                flying.remove(i);
                continue;
            }
            double tx = -dz / d;
            double tz = dx / d;
            double up = e.getY() > groundY + 40 ? 0.0 : 0.22;
            e.setDeltaMovement(tx * 0.55 - dx / d * 0.06, up, tz * 0.55 - dz / d * 0.06);
            e.hurtMarked = true;
        }
    }

    // ------------------------------------------------------------------ существа

    private void liftEntities(ServerLevel level, int age) {
        AABB box = new AABB(x - 14, groundY - 4, z - 14, x + 14, groundY + 45, z + 14);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (e.isSpectator()) {
                continue;
            }
            double dx = e.getX() - x;
            double dz = e.getZ() - z;
            double d = Math.sqrt(dx * dx + dz * dz);
            double reach = 7.0 + Math.max(0.0, e.getY() - groundY) * 0.25;
            if (d > reach) {
                continue;
            }
            double nd = Math.max(d, 0.5);
            Vec3 v = e.getDeltaMovement();
            double vy = Math.min(v.y + 0.14, 0.75);
            e.setDeltaMovement(v.x * 0.6 + (-dz / nd) * 0.25 - dx / nd * 0.10,
                    vy,
                    v.z * 0.6 + (dx / nd) * 0.25 - dz / nd * 0.10);
            e.hurtMarked = true;
            e.fallDistance = 0.0F;
            if (age % 20 == 0) {
                Fx.give(e, "slow_falling", 300, 0); // чтобы не разбиться при падении
            }
            if (d < 2.5 && age % 10 == 0) {
                e.hurt(level.damageSources().generic(), 2.0F);
            }
        }
    }
}

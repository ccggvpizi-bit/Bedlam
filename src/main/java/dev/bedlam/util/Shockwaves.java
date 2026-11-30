package dev.bedlam.util;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Расходящаяся ударная волна: видимое кольцо пыли, отбрасывание и урон по существам и предметам,
 * срывание хрупких блоков (листва, трава, цветы, стекло, снег). Используется астероидом, метеоритами, вулканом.
 */
public final class Shockwaves {
    private static final class Wave {
        final ServerLevel level;
        final double x;
        final double y;
        final double z;
        final double maxR;
        final double speed;
        final float damage;
        final double push;
        final boolean breakBlocks;
        final Set<UUID> hit = new HashSet<>();
        double r;

        Wave(ServerLevel level, double x, double y, double z, double maxR, double speed,
             float damage, double push, boolean breakBlocks) {
            this.level = level;
            this.x = x;
            this.y = y;
            this.z = z;
            this.maxR = maxR;
            this.speed = speed;
            this.damage = damage;
            this.push = push;
            this.breakBlocks = breakBlocks;
        }
    }

    private static final List<Wave> WAVES = new ArrayList<>();

    private Shockwaves() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Shockwaves::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> WAVES.clear());
    }

    /**
     * @param maxR        до какого радиуса идёт волна
     * @param speed       блоков за тик (2-4)
     * @param damage      урон в эпицентре (падает с расстоянием), 0 = без урона
     * @param push        сила отбрасывания в эпицентре
     * @param breakBlocks срывать ли хрупкие блоки
     */
    public static void spawn(ServerLevel level, double x, double y, double z, double maxR, double speed,
                             float damage, double push, boolean breakBlocks) {
        WAVES.add(new Wave(level, x, y, z, maxR, speed, damage, push, breakBlocks));
        float volume = (float) Math.min(10.0, 1.0 + maxR / 20.0);
        level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, volume, 0.5F);
    }

    private static void tick(MinecraftServer server) {
        if (WAVES.isEmpty()) {
            return;
        }
        Iterator<Wave> it = WAVES.iterator();
        while (it.hasNext()) {
            Wave w = it.next();
            w.r += w.speed;
            if (w.r > w.maxR) {
                it.remove();
                continue;
            }
            ring(w);
            entities(w);
            if (w.breakBlocks) {
                blocks(w);
            }
        }
    }

    private static void ring(Wave w) {
        int n = (int) Math.min(90, Math.max(16, w.r * 1.2));
        double offset = w.level.getRandom().nextDouble() * Math.PI * 2;
        for (ServerPlayer p : w.level.players()) {
            double dx = p.getX() - w.x;
            double dz = p.getZ() - w.z;
            if (dx * dx + dz * dz > (w.maxR + 64) * (w.maxR + 64)) {
                continue;
            }
            for (int i = 0; i < n; i++) {
                double a = offset + Math.PI * 2 * i / n;
                double px = w.x + Math.cos(a) * w.r;
                double pz = w.z + Math.sin(a) * w.r;
                if (!w.level.hasChunkAt(new BlockPos((int) px, 64, (int) pz))) {
                    continue;
                }
                double py = w.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) px, (int) pz) + 0.3;
                w.level.sendParticles(p, ParticleTypes.CLOUD, true, px, py, pz, 2, 0.4, 0.5, 0.4, 0.08);
                if (i % 3 == 0) {
                    w.level.sendParticles(p, ParticleTypes.LARGE_SMOKE, true, px, py + 0.5, pz, 1, 0.3, 0.6, 0.3, 0.02);
                }
            }
        }
    }

    private static void entities(Wave w) {
        double reach = w.r + 3;
        AABB box = new AABB(w.x - reach, w.y - 50, w.z - reach, w.x + reach, w.y + 60, w.z + reach);
        double band = w.speed * 1.5 + 1.0;
        for (Entity e : w.level.getEntitiesOfClass(Entity.class, box,
                en -> en instanceof LivingEntity || en instanceof ItemEntity)) {
            if (e.isSpectator() || w.hit.contains(e.getUUID())) {
                continue;
            }
            double dx = e.getX() - w.x;
            double dz = e.getZ() - w.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (Math.abs(d - w.r) > band) {
                continue;
            }
            w.hit.add(e.getUUID());
            double falloff = Math.max(0.15, 1.0 - w.r / w.maxR);
            double n = Math.max(d, 1.0);
            e.push(dx / n * w.push * falloff, 0.45 * w.push * falloff, dz / n * w.push * falloff);
            e.hurtMarked = true;
            if (w.damage > 0 && e instanceof LivingEntity le) {
                le.hurt(w.level.damageSources().generic(), (float) (w.damage * falloff));
            }
        }
    }

    /** Срывает только хрупкое (твёрдость 0..0.3): листву, траву, цветы, стекло, снег, факелы. */
    private static void blocks(Wave w) {
        int samples = (int) Math.min(400, Math.PI * 2 * w.r * w.speed * 0.5);
        for (int i = 0; i < samples; i++) {
            double a = w.level.getRandom().nextDouble() * Math.PI * 2;
            double rr = w.r - w.level.getRandom().nextDouble() * w.speed;
            int x = (int) (w.x + Math.cos(a) * rr);
            int z = (int) (w.z + Math.sin(a) * rr);
            if (!w.level.hasChunkAt(new BlockPos(x, 64, z))) {
                continue;
            }
            int top = w.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            for (int dy = 0; dy <= 1; dy++) {
                BlockPos pos = new BlockPos(x, top - dy, z);
                BlockState s = w.level.getBlockState(pos);
                if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity()) {
                    continue;
                }
                float hardness = s.getDestroySpeed(w.level, pos);
                if (hardness >= 0.0F && hardness <= 0.3F) {
                    w.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
        }
    }
}

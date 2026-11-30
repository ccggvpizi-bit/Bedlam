package dev.bedlam.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;

public final class Spawns {
    private Spawns() {}

    /**
     * Случайная точка на поверхности в кольце minR..maxR вокруг center.
     * Возвращает позицию первого свободного блока над землёй, либо null, если чанк не загружен.
     */
    public static BlockPos surfaceAround(ServerLevel level, BlockPos center, int minR, int maxR) {
        RandomSource r = level.getRandom();
        double angle = r.nextDouble() * Math.PI * 2.0;
        double dist = minR + r.nextDouble() * Math.max(1, maxR - minR);
        int x = center.getX() + (int) Math.round(Math.cos(angle) * dist);
        int z = center.getZ() + (int) Math.round(Math.sin(angle) * dist);
        if (!level.hasChunkAt(new BlockPos(x, center.getY(), z))) {
            return null;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return new BlockPos(x, y, z);
    }

    public static <T extends Entity> T spawn(ServerLevel level, EntityType<T> type, double x, double y, double z) {
        T entity = type.create(level);
        if (entity == null) {
            return null;
        }
        entity.moveTo(x, y, z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        if (entity instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
        level.addFreshEntity(entity);
        return entity;
    }

    public static void puff(ServerLevel level, double x, double y, double z) {
        level.sendParticles(ParticleTypes.POOF, x, y + 0.5, z, 10, 0.3, 0.4, 0.3, 0.02);
    }
}

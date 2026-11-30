package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Shockwaves;
import it.unimi.dsi.fastutil.longs.LongArrayList;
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
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Извержение супервулкана. Ищет поблизости вершину горы (биом гор), через 5 секунд предупреждений вершина
 * взрывается: огромная ударная волна, кратер, лавовое озеро. Потом ~80 секунд извержения: столб дыма и пепла,
 * лавовые бомбы (падающие блоки магмы, которые бьют при падении), лава течёт с края кратера.
 * В конце лавовые потоки убираются, озеро остывает в обсидиан — вулкан с кратером остаётся.
 * Если гор рядом нет, ивент не стартует.
 */
public class SuperVolcanoEvent extends BedlamEvent {
    private static final int CRATER_R = 11;
    private static final int WARN_TICKS = 100;
    private static final int MIN_PEAK_Y = 85;

    private static final class Bomb {
        final FallingBlockEntity entity;
        double lx;
        double ly;
        double lz;

        Bomb(FallingBlockEntity entity) {
            this.entity = entity;
            this.lx = entity.getX();
            this.ly = entity.getY();
            this.lz = entity.getZ();
        }
    }

    private final List<Bomb> bombs = new ArrayList<>();
    private final LongArrayList lake = new LongArrayList();
    private final LongArrayList rimLava = new LongArrayList();
    private BlockPos peak;
    private int digY;
    private int digEnd;
    private boolean digging;
    private int bombCount;

    @Override
    public Component title() {
        return Component.literal("СУПЕРВУЛКАН").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Гора проснулась. Она не в духе.").withStyle(ChatFormatting.GOLD);
    }

    @Override
    public int durationTicks() {
        return WARN_TICKS + 20 * 80;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        peak = findPeak(ctx);
        if (peak == null) {
            return false; // гор рядом нет
        }
        Component msg = Component.literal("Вулкан просыпается в точке %d %d %d".formatted(
                peak.getX(), peak.getY(), peak.getZ())).withStyle(ChatFormatting.RED);
        for (ServerPlayer p : ctx.players()) {
            p.sendSystemMessage(msg);
        }
        return true;
    }

    // ------------------------------------------------------------------ поиск вершины

    private BlockPos findPeak(EventContext ctx) {
        ServerLevel level = ctx.level();
        List<ServerPlayer> players = ctx.players();
        RandomSource r = ctx.random();
        BlockPos best = null;
        for (int i = 0; i < 160; i++) {
            ServerPlayer p = players.get(r.nextInt(players.size()));
            double a = r.nextDouble() * Math.PI * 2;
            double d = 45 + r.nextDouble() * 115;
            int x = (int) (p.getX() + Math.cos(a) * d);
            int z = (int) (p.getZ() + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
                continue;
            }
            if (!level.getBiome(new BlockPos(x, 120, z)).is(BiomeTags.IS_MOUNTAIN)) {
                continue;
            }
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (best == null || h > best.getY()) {
                best = new BlockPos(x, h, z);
            }
        }
        if (best == null || best.getY() < MIN_PEAK_Y) {
            return null;
        }
        // забираемся на настоящую вершину
        for (int iter = 0; iter < 20; iter++) {
            BlockPos next = best;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int x = best.getX() + dx * 6;
                    int z = best.getZ() + dz * 6;
                    if ((dx == 0 && dz == 0) || !level.hasChunkAt(new BlockPos(x, 64, z))) {
                        continue;
                    }
                    int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (h > next.getY()) {
                        next = new BlockPos(x, h, z);
                    }
                }
            }
            if (next.equals(best)) {
                break;
            }
            best = next;
        }
        return best;
    }

    // ------------------------------------------------------------------ ход события

    @Override
    public void onTick(EventContext ctx, int age) {
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        double px = peak.getX() + 0.5;
        double pz = peak.getZ() + 0.5;

        if (age < WARN_TICKS) {
            if (age == 0) {
                level.setWeatherParameters(0, durationTicks() + 400, true, true);
            }
            if (age % 10 == 0) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, px, peak.getY() + 2, pz, 25, 3, 2, 3, 0.05);
                level.playSound(null, px, peak.getY(), pz, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.AMBIENT, 8.0F, 0.4F);
            }
            if (age % 40 == 0) {
                Shockwaves.spawn(level, px, peak.getY(), pz, 55, 1.6, 0.0F, 0.35, false); // подземные толчки
            }
            return;
        }

        if (age == WARN_TICKS) {
            blast(ctx);
        }
        if (digging) {
            dig(level, 8);
        }
        if (digging) {
            return; // пока копается кратер, ждём
        }

        int e = age - WARN_TICKS;
        smokeAndAsh(ctx, px, pz, e);
        if (e % 8 == 0 && bombs.size() < 45) {
            launchBomb(level, r, px, pz);
        }
        if (e % 60 == 0 && rimLava.size() < 30) {
            rimFlow(level, r);
        }
        if (e % 100 == 0) {
            Shockwaves.spawn(level, px, peak.getY(), pz, 60, 1.8, 0.0F, 0.5, false);
        }
        trackBombs(level, r);
    }

    @Override
    public void onEnd(EventContext ctx) {
        if (peak == null) {
            return;
        }
        ServerLevel level = ctx.level();
        if (digging) {
            dig(level, 1000);
        }
        for (Bomb b : bombs) {
            if (!b.entity.isRemoved()) {
                b.entity.setNoGravity(false); // долетит и упадёт как обычный блок
            }
        }
        bombs.clear();
        // убираем лавовые потоки (источники на склонах)
        for (int i = 0; i < rimLava.size(); i++) {
            BlockPos p = BlockPos.of(rimLava.getLong(i));
            if (level.hasChunkAt(p) && level.getBlockState(p).is(Blocks.LAVA)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        rimLava.clear();
        // лавовое озеро остывает: обсидиан, местами магма
        RandomSource r = level.getRandom();
        for (int i = 0; i < lake.size(); i++) {
            BlockPos p = BlockPos.of(lake.getLong(i));
            if (level.hasChunkAt(p) && level.getBlockState(p).is(Blocks.LAVA)) {
                level.setBlock(p, (r.nextInt(10) < 7 ? Blocks.OBSIDIAN : Blocks.MAGMA_BLOCK).defaultBlockState(), 3);
            }
        }
        lake.clear();
        level.setWeatherParameters(6000, 0, false, false);
    }

    // ------------------------------------------------------------------ взрыв вершины и кратер

    private void blast(EventContext ctx) {
        ServerLevel level = ctx.level();
        double px = peak.getX() + 0.5;
        double pz = peak.getZ() + 0.5;
        double py = peak.getY();
        level.explode(null, px, py, pz, 10.0F, Level.ExplosionInteraction.NONE);
        level.explode(null, px, py + 6, pz, 8.0F, Level.ExplosionInteraction.NONE);
        Shockwaves.spawn(level, px, py, pz, 150, 3.0, 14.0F, 3.0, true);
        for (ServerPlayer p : ctx.players()) {
            level.sendParticles(p, ParticleTypes.EXPLOSION_EMITTER, true, px, py + 5, pz, 6, 6, 3, 6, 0.0);
            level.sendParticles(p, ParticleTypes.LAVA, true, px, py + 3, pz, 80, 5, 3, 5, 0.3);
        }
        digY = peak.getY() - 3 + CRATER_R;
        digEnd = peak.getY() - 3 - CRATER_R;
        digging = true;
    }

    /** Копает шар радиуса CRATER_R, а на дне заливает озеро лавы. */
    private void dig(ServerLevel level, int slices) {
        int cx = peak.getX();
        int cz = peak.getZ();
        int cy = peak.getY() - 3;
        int lakeTop = peak.getY() - 8;
        for (int s = 0; s < slices && digY >= digEnd; s++, digY--) {
            int dy = digY - cy;
            for (int dx = -CRATER_R; dx <= CRATER_R; dx++) {
                for (int dz = -CRATER_R; dz <= CRATER_R; dz++) {
                    if (dx * dx + dy * dy + dz * dz > CRATER_R * CRATER_R) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(cx + dx, digY, cz + dz);
                    if (!level.hasChunkAt(pos)) {
                        continue;
                    }
                    BlockState st = level.getBlockState(pos);
                    if (st.is(Blocks.BEDROCK)) {
                        continue;
                    }
                    if (digY <= lakeTop) {
                        level.setBlock(pos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_CLIENTS);
                        lake.add(pos.asLong());
                    } else if (!st.isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        }
        if (digY < digEnd) {
            digging = false;
        }
    }

    // ------------------------------------------------------------------ извержение

    private void smokeAndAsh(EventContext ctx, double px, double pz, int e) {
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            if (p.distanceToSqr(px, p.getY(), pz) < 250.0 * 250.0 && e % 2 == 0) {
                level.sendParticles(p, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, px, peak.getY() + 2, pz, 4, 2.5, 1.0, 2.5, 0.03);
                level.sendParticles(p, ParticleTypes.LARGE_SMOKE, true, px, peak.getY() + 10, pz, 8, 4.0, 8.0, 4.0, 0.04);
                level.sendParticles(p, ParticleTypes.LAVA, true, px, peak.getY() + 1, pz, 5, 4.0, 0.5, 4.0, 0.0);
            }
            if (e % 4 == 0 && p.distanceToSqr(px, p.getY(), pz) < 160.0 * 160.0) {
                level.sendParticles(ParticleTypes.ASH, p.getX(), p.getY() + 8, p.getZ(), 25, 10, 6, 10, 0.05);
            }
        }
    }

    private void launchBomb(ServerLevel level, RandomSource r, double px, double pz) {
        FallingBlockEntity fe = FallingBlockEntity.fall(level,
                BlockPos.containing(px, peak.getY() + 3, pz), Blocks.MAGMA_BLOCK.defaultBlockState());
        fe.dropItem = false;
        fe.setHurtsEntities(2.0F, 40);
        double a = r.nextDouble() * Math.PI * 2;
        double hs = 0.35 + r.nextDouble() * 0.9;
        double vy = 1.1 + r.nextDouble() * 1.0;
        fe.setDeltaMovement(Math.cos(a) * hs, vy, Math.sin(a) * hs);
        fe.hurtMarked = true;
        bombs.add(new Bomb(fe));
    }

    private void trackBombs(ServerLevel level, RandomSource r) {
        for (int i = bombs.size() - 1; i >= 0; i--) {
            Bomb b = bombs.get(i);
            FallingBlockEntity en = b.entity;
            if (en.isRemoved()) {
                bombCount++;
                // приземление: у каждой четвёртой — взрыв и волна (остальные просто оставляют магму)
                if (bombCount % 4 == 0) {
                    level.explode(null, b.lx, b.ly + 0.5, b.lz, 2.6F, true, Level.ExplosionInteraction.MOB);
                    Shockwaves.spawn(level, b.lx, b.ly, b.lz, 14, 1.8, 2.0F, 0.7, false);
                }
                bombs.remove(i);
                continue;
            }
            b.lx = en.getX();
            b.ly = en.getY();
            b.lz = en.getZ();
            level.sendParticles(ParticleTypes.FLAME, b.lx, b.ly, b.lz, 2, 0.15, 0.15, 0.15, 0.01);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, b.lx, b.ly, b.lz, 1, 0.15, 0.15, 0.15, 0.01);
        }
    }

    /** Лава начинает течь с края кратера по склону. */
    private void rimFlow(ServerLevel level, RandomSource r) {
        double a = r.nextDouble() * Math.PI * 2;
        int x = (int) (peak.getX() + Math.cos(a) * (CRATER_R + 1));
        int z = (int) (peak.getZ() + Math.sin(a) * (CRATER_R + 1));
        if (!level.hasChunkAt(new BlockPos(x, 64, z))) {
            return;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos pos = new BlockPos(x, y, z);
        if (level.getBlockState(pos).isAir()) {
            level.setBlock(pos, Blocks.LAVA.defaultBlockState(), 3);
            rimLava.add(pos.asLong());
        }
    }
}

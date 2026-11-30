package dev.bedlam.event.impl;

import dev.bedlam.entity.WaterElemental;
import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.registry.ModEntities;
import dev.bedlam.util.Fx;
import dev.bedlam.util.Spawns;
import dev.bedlam.util.WaterTracker;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Цунами: вокруг игроков вода поднимается на 7 блоков над их уровнем (слой за слоем), появляются водяные
 * элементали, потом вода уходит. Всё, что поставили мы, убирается обратно.
 */
public class TsunamiEvent extends BedlamEvent {
    private static final int RADIUS = 40;
    private static final int RISE = 7;
    private static final int COLS_PER_TICK = 1500;
    private static final int LAYER_DELAY = 10;
    private static final int RECEDE_AT = 20 * 60;
    private static final int DRAIN_PER_TICK = 800;

    private static final class Flood {
        final LongArrayList cols = new LongArrayList();
        final LongArrayList placed = new LongArrayList();
        final BlockPos center;
        final int baseY;
        int level;
        int cursor;
        int wait;
        boolean risen;

        Flood(BlockPos center) {
            this.center = center;
            this.baseY = center.getY();
            this.level = baseY;
            for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    if (dx * dx + dz * dz <= RADIUS * RADIUS) {
                        cols.add(BlockPos.asLong(center.getX() + dx, 0, center.getZ() + dz));
                    }
                }
            }
        }

        int waterY() {
            return baseY + RISE;
        }
    }

    private final List<Flood> floods = new ArrayList<>();
    private final List<WaterElemental> elementals = new ArrayList<>();
    private boolean elementalsSpawned;
    private boolean receding;

    @Override
    public Component title() {
        return Component.literal("ЦУНАМИ").withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Океан решил вас навестить. С друзьями.").withStyle(ChatFormatting.AQUA);
    }

    @Override
    public int durationTicks() {
        return RECEDE_AT + 20 * 15;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        for (ServerPlayer p : ctx.players()) {
            boolean covered = false;
            for (Flood f : floods) {
                int dx = f.center.getX() - p.getBlockX();
                int dz = f.center.getZ() - p.getBlockZ();
                if (dx * dx + dz * dz < 30 * 30) {
                    covered = true;
                    break;
                }
            }
            if (!covered) {
                floods.add(new Flood(p.blockPosition()));
            }
        }
        ctx.level().setWeatherParameters(0, durationTicks() + 400, true, true);
        return !floods.isEmpty();
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        ServerLevel level = ctx.level();

        if (age < RECEDE_AT) {
            boolean allRisen = true;
            for (Flood f : floods) {
                if (!f.risen) {
                    f.risen = stepRise(level, f);
                }
                allRisen &= f.risen;
            }
            if (allRisen && !elementalsSpawned) {
                elementalsSpawned = true;
                spawnElementals(ctx, 3);
            }
            if (elementalsSpawned && age % 300 == 0) {
                spawnElementals(ctx, 2);
            }
            if (age % 40 == 0) {
                for (ServerPlayer p : ctx.players()) {
                    Fx.give(p, "dolphins_grace", 100, 0); // плыть — весело
                }
            }
        } else {
            if (!receding) {
                receding = true;
                for (WaterElemental e : elementals) {
                    if (e.isAlive()) {
                        Spawns.puff(level, e.getX(), e.getY(), e.getZ());
                        e.discard();
                    }
                }
                elementals.clear();
            }
            drain(level, DRAIN_PER_TICK);
        }
        elementals.removeIf(e -> !e.isAlive());
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (WaterElemental e : elementals) {
            if (e.isAlive()) {
                e.discard();
            }
        }
        elementals.clear();
        drain(level, Integer.MAX_VALUE); // добираем остатки (например, при остановке сервера)
        level.setWeatherParameters(6000, 0, false, false);
    }

    // ------------------------------------------------------------------ подъём воды

    /** Обрабатывает порцию колонок текущего слоя. true — все слои готовы. */
    private boolean stepRise(ServerLevel level, Flood f) {
        if (f.wait > 0) {
            f.wait--;
            return false;
        }
        int end = Math.min(f.cols.size(), f.cursor + COLS_PER_TICK);
        for (; f.cursor < end; f.cursor++) {
            long c = f.cols.getLong(f.cursor);
            int x = BlockPos.getX(c);
            int z = BlockPos.getZ(c);
            BlockPos pos = new BlockPos(x, f.level, z);
            if (!level.hasChunkAt(pos)) {
                continue;
            }
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (h > f.level) {
                continue; // земля выше этого слоя или здесь уже вода
            }
            BlockState s = level.getBlockState(pos);
            if (s.isAir() || (s.canBeReplaced() && s.getFluidState().isEmpty())) {
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);
                f.placed.add(pos.asLong());
            }
        }
        if (f.cursor >= f.cols.size()) {
            f.cursor = 0;
            f.level++;
            f.wait = LAYER_DELAY;
            return f.level > f.waterY();
        }
        return false;
    }

    /** Убирает воду с самых верхних слоёв вниз (порядок обратный постановке). */
    private void drain(ServerLevel level, int budget) {
        int left = budget;
        left -= WaterTracker.drain(level, left);
        for (Flood f : floods) {
            while (left > 0 && !f.placed.isEmpty()) {
                BlockPos p = BlockPos.of(f.placed.removeLong(f.placed.size() - 1));
                if (level.hasChunkAt(p) && level.getBlockState(p).is(Blocks.WATER)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
                left--;
            }
        }
    }

    private void spawnElementals(EventContext ctx, int perPlayer) {
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            int near = level.getEntitiesOfClass(WaterElemental.class, p.getBoundingBox().inflate(40)).size();
            for (int i = 0; i < perPlayer && near < 14; i++, near++) {
                BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 6, 20);
                if (pos == null) {
                    continue;
                }
                WaterElemental e = Spawns.spawn(level, ModEntities.WATER_ELEMENTAL,
                        pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (e != null) {
                    elementals.add(e);
                }
            }
        }
    }
}

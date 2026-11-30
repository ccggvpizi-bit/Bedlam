package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import dev.bedlam.util.Spawns;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Ледниковый период: вокруг игроков вода замерзает, всё покрывается снегом, игроки мёрзнут (иней на экране,
 * замедление), бродят скелеты-стражи. Потом всё тает, а снег и лёд убираются обратно.
 */
public class IceAgeEvent extends BedlamEvent {
    private static final int RADIUS = 36;
    private static final int COLS_PER_TICK = 1200;
    private static final int RECEDE_AT = 20 * 55;
    private static final int DRAIN_PER_TICK = 900;

    private static final class Zone {
        final LongArrayList cols = new LongArrayList();
        final int centerX;
        final int centerZ;
        int cursor;
        boolean done;

        Zone(BlockPos c) {
            this.centerX = c.getX();
            this.centerZ = c.getZ();
            for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    if (dx * dx + dz * dz <= RADIUS * RADIUS) {
                        cols.add(BlockPos.asLong(c.getX() + dx, 0, c.getZ() + dz));
                    }
                }
            }
        }
    }

    private final List<Zone> zones = new ArrayList<>();
    private final LongArrayList snow = new LongArrayList();
    private final LongArrayList ice = new LongArrayList();
    private final List<Entity> strays = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("ЛЕДНИКОВЫЙ ПЕРИОД").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Вода встала. Вы — тоже, почти.").withStyle(ChatFormatting.WHITE);
    }

    @Override
    public int durationTicks() {
        return RECEDE_AT + 20 * 10;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            boolean covered = false;
            for (Zone z : zones) {
                int dx = z.centerX - p.getBlockX();
                int dz = z.centerZ - p.getBlockZ();
                if (dx * dx + dz * dz < 30 * 30) {
                    covered = true;
                    break;
                }
            }
            if (!covered) {
                zones.add(new Zone(p.blockPosition()));
            }
            for (int i = 0; i < 3; i++) {
                BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 12, 26);
                if (pos != null) {
                    Entity s = Spawns.spawn(level, EntityType.STRAY, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                    if (s != null) {
                        strays.add(s);
                    }
                }
            }
        }
        level.setWeatherParameters(0, durationTicks() + 400, true, false);
        return !zones.isEmpty();
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        ServerLevel level = ctx.level();
        if (age < RECEDE_AT) {
            for (Zone z : zones) {
                if (!z.done) {
                    freeze(level, z);
                }
            }
            if (age % 20 == 0) {
                for (ServerPlayer p : ctx.players()) {
                    p.setTicksFrozen(100); // иней на экране без урона
                    Fx.give(p, "slowness", 60, 0);
                }
            }
        } else {
            thaw(level, DRAIN_PER_TICK);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        thaw(level, Integer.MAX_VALUE);
        for (Entity s : strays) {
            if (s.isAlive()) {
                s.discard();
            }
        }
        strays.clear();
        for (ServerPlayer p : ctx.players()) {
            Fx.clear(p, "slowness");
        }
        level.setWeatherParameters(6000, 0, false, false);
    }

    private void freeze(ServerLevel level, Zone z) {
        int end = Math.min(z.cols.size(), z.cursor + COLS_PER_TICK);
        for (; z.cursor < end; z.cursor++) {
            long c = z.cols.getLong(z.cursor);
            int x = BlockPos.getX(c);
            int zz = BlockPos.getZ(c);
            if (!level.hasChunkAt(new BlockPos(x, 64, zz))) {
                continue;
            }
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, zz);
            BlockPos pos = new BlockPos(x, h, zz);
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (belowState.is(Blocks.WATER) && belowState.getFluidState().isSource()) {
                level.setBlock(below, Blocks.ICE.defaultBlockState(), 3);
                ice.add(below.asLong());
            } else if (level.getBlockState(pos).isAir() && Blocks.SNOW.defaultBlockState().canSurvive(level, pos)) {
                level.setBlock(pos, Blocks.SNOW.defaultBlockState(), 3);
                snow.add(pos.asLong());
            }
        }
        if (z.cursor >= z.cols.size()) {
            z.done = true;
        }
    }

    /** Убирает снег и возвращает воду на месте льда (с конца, порциями). */
    private void thaw(ServerLevel level, int budget) {
        int left = budget;
        while (left > 0 && !snow.isEmpty()) {
            BlockPos p = BlockPos.of(snow.removeLong(snow.size() - 1));
            if (level.hasChunkAt(p) && level.getBlockState(p).is(Blocks.SNOW)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            left--;
        }
        while (left > 0 && !ice.isEmpty()) {
            BlockPos p = BlockPos.of(ice.removeLong(ice.size() - 1));
            if (level.hasChunkAt(p) && level.getBlockState(p).is(Blocks.ICE)) {
                level.setBlock(p, Blocks.WATER.defaultBlockState(), 3);
            }
            left--;
        }
    }
}

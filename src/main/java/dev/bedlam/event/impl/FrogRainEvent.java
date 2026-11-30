package dev.bedlam.event.impl;

import dev.bedlam.entity.ChaosFrog;
import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.registry.ModEntities;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** 1. Дождь из лягушек: идёт дождь, с неба падают злые лягушки без урона от падения. */
public class FrogRainEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ЛЯГУШАЧИЙ ДОЖДЬ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Небо плачет земноводными. Они злые.").withStyle(ChatFormatting.DARK_GREEN);
    }

    @Override
    public int durationTicks() {
        return 20 * 40;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ctx.level().setWeatherParameters(0, durationTicks() + 400, true, false);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 12 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            if (!level.canSeeSky(p.blockPosition())) {
                continue; // под землёй лягушки застряли бы в камне
            }
            int nearby = level.getEntitiesOfClass(ChaosFrog.class, p.getBoundingBox().inflate(48)).size();
            if (nearby > 40) {
                continue;
            }
            BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 2, 14);
            if (pos == null) {
                continue;
            }
            Spawns.spawn(level, ModEntities.CHAOS_FROG,
                    pos.getX() + 0.5, p.getY() + 22 + ctx.random().nextInt(8), pos.getZ() + 0.5);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        ctx.level().setWeatherParameters(6000, 0, false, false);
    }
}

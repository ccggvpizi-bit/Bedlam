package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Slime;

/** Желейный апокалипсис: огромные прыгучие слаймы, которые делятся на всё более мелких. */
public class SlimeApocalypseEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ЖЕЛЕЙНЫЙ АПОКАЛИПСИС").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Земля стала упругой. И голодной.").withStyle(ChatFormatting.DARK_GREEN);
    }

    @Override
    public int durationTicks() {
        return 20 * 40;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        wave(ctx, 4);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age > 0 && age % 200 == 0) {
            wave(ctx, 3);
        }
    }

    private void wave(EventContext ctx, int perPlayer) {
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            for (int i = 0; i < perPlayer; i++) {
                BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 8, 18);
                if (pos == null) {
                    continue;
                }
                // без setPersistenceRequired: после ивента слаймы сами рассосутся
                Slime s = EntityType.SLIME.create(level);
                if (s == null) {
                    continue;
                }
                s.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
                s.setSize(4 + ctx.random().nextInt(2), true);
                level.addFreshEntity(s);
                Fx.give(s, "speed", 20 * 60, 1);
                Fx.give(s, "jump_boost", 20 * 60, 1);
            }
        }
    }
}

package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Невесомость: раз в 6 секунд всё живое вокруг взмывает вверх, а потом медленно планирует вниз. */
public class ZeroGravityEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("НЕВЕСОМОСТЬ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Всё живое поплыло вверх").withStyle(ChatFormatting.BLUE);
    }

    @Override
    public int durationTicks() {
        return 20 * 60;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 120 != 40) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(48))) {
                if (e.isSpectator()) {
                    continue;
                }
                Fx.give(e, "levitation", 80, 5);
                Fx.give(e, "slow_falling", 500, 0); // чтобы не разбиться
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (ServerPlayer p : ctx.players()) {
            Fx.clear(p, "levitation");
            Fx.give(p, "slow_falling", 200, 0);
        }
    }
}

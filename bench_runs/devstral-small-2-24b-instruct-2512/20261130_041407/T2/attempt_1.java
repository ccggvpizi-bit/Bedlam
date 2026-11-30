package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public class BenchGlowEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ВСЁ СВЕТИТСЯ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Все вокруг светятся").withStyle(ChatFormatting.DARK_PURPLE);
    }

    @Override
    public int durationTicks() {
        return 800;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 40 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            Fx.give(p, "night_vision", 400, 0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(40))) {
                if (!e.isSpectator()) {
                    Fx.give(e, "glowing", 100, 0);
                }
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (ServerPlayer p : ctx.players()) {
            Fx.clear(p, "night_vision");
            Fx.clear(p, "glowing");
        }
    }
}

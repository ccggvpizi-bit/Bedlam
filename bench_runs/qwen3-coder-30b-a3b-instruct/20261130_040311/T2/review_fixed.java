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
        return Component.literal("Призрачные тени вспыхивают");
    }

    @Override
    public int durationTicks() {
        return 20 * 40;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 40 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(40))) {
                Fx.give(e, "glowing", 100, 0);
            }
            Fx.give(p, "night_vision", 400, 0);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            Fx.clear(p, "glowing");
            Fx.clear(p, "night_vision");
        }
        // Clear glowing effect from all living entities in the world
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, level.getWorldBorder().getBounds())) {
            if (!e.isSpectator()) {
                Fx.clear(e, "glowing");
            }
        }
    }
}

package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;

/** Зельеварение: каждые 5 секунд все существа рядом с игроками получают случайный эффект — хороший или плохой. */
public class PotionChaosEvent extends BedlamEvent {
    // id, длительность (тики), уровень
    private static final Object[][] EFFECTS = {
            {"speed", 200, 2}, {"jump_boost", 200, 3}, {"regeneration", 160, 1}, {"strength", 200, 1},
            {"night_vision", 300, 0}, {"invisibility", 200, 0}, {"glowing", 300, 0}, {"resistance", 160, 1},
            {"slowness", 160, 2}, {"nausea", 160, 0}, {"blindness", 60, 0}, {"weakness", 200, 1},
            {"hunger", 200, 2}, {"darkness", 120, 0}, {"mining_fatigue", 200, 1}};

    @Override
    public Component title() {
        return Component.literal("ЗЕЛЬЕВАРЕНИЕ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("В воздухе что-то булькает...").withStyle(ChatFormatting.DARK_PURPLE);
    }

    @Override
    public int durationTicks() {
        return 20 * 60;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 100 != 20) {
            return;
        }
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        for (ServerPlayer p : ctx.players()) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(32))) {
                if (e.isSpectator()) {
                    continue;
                }
                Object[] fx = EFFECTS[r.nextInt(EFFECTS.length)];
                Fx.give(e, (String) fx[0], (Integer) fx[1], (Integer) fx[2]);
            }
        }
    }
}

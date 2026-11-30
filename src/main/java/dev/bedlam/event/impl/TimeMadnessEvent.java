package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;

/** 10. Время сходит с ума: солнце и луна носятся по небу, всё растёт, игроки бегают. */
public class TimeMadnessEvent extends BedlamEvent {
    private int originalRandomTick = 3;
    private boolean changed;

    @Override
    public Component title() {
        return Component.literal("ВРЕМЯ СХОДИТ С УМА").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Сутки пролетают за секунды").withStyle(ChatFormatting.GOLD);
    }

    @Override
    public int durationTicks() {
        return 20 * 45;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        GameRules.IntegerValue rule = ctx.server().getGameRules().getRule(GameRules.RULE_RANDOMTICKING);
        originalRandomTick = rule.get();
        rule.set(100, ctx.server()); // трава, посевы и саженцы растут как бешеные
        changed = true;
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        ServerLevel level = ctx.level();
        level.setDayTime(level.getDayTime() + 40);
        if (age % 40 == 0) {
            for (ServerPlayer p : ctx.players()) {
                Fx.give(p, "speed", 100, 1);
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        if (changed) {
            ctx.server().getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(originalRandomTick, ctx.server());
            changed = false;
        }
        for (ServerPlayer p : ctx.players()) {
            Fx.clear(p, "speed");
        }
    }
}

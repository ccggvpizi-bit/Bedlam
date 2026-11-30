package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** 4. Лунная гравитация: огромные прыжки и плавное падение. */
public class MoonGravityEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ЛУННАЯ ГРАВИТАЦИЯ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Земля тяжелеет реже, чем кажется").withStyle(ChatFormatting.DARK_AQUA);
    }

    @Override
    public int durationTicks() {
        return 20 * 90;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 40 != 0) {
            return; // обновляем эффекты, чтобы подхватить зашедших позже
        }
        for (ServerPlayer p : ctx.players()) {
            Fx.give(p, "jump_boost", 100, 3);
            Fx.give(p, "slow_falling", 100, 0);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (ServerPlayer p : ctx.players()) {
            Fx.clear(p, "jump_boost");
            Fx.clear(p, "slow_falling");
        }
    }
}

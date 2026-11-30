package dev.bedlam.event.impl;

import dev.bedlam.entity.Ufo;
import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.registry.ModEntities;
import dev.bedlam.util.Spawns;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Нападение пришельцев: прилетает флотилия тарелок. Нечётные похищают дружелюбных мобов
 * (именованные и прирученные в безопасности), чётные стреляют лазерами по игрокам и враждебным мобам.
 */
public class AlienInvasionEvent extends BedlamEvent {
    private final List<Ufo> ufos = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("НАПАДЕНИЕ ПРИШЕЛЬЦЕВ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Одни забирают. Другие стреляют.").withStyle(ChatFormatting.DARK_GREEN);
    }

    @Override
    public int durationTicks() {
        return 20 * 100;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        List<ServerPlayer> players = ctx.players();
        ServerPlayer anchor = players.get(ctx.random().nextInt(players.size()));
        int count = Math.min(8, 3 + players.size());
        for (int i = 0; i < count; i++) {
            BlockPos pos = Spawns.surfaceAround(level, anchor.blockPosition(), 90, 120);
            if (pos == null) {
                continue;
            }
            Ufo u = Spawns.spawn(level, ModEntities.UFO, pos.getX() + 0.5, pos.getY() + 60, pos.getZ() + 0.5);
            if (u != null) {
                u.setShooter(i % 2 == 1);
                ufos.add(u);
            }
        }
        return !ufos.isEmpty();
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age == durationTicks() - 80) {
            for (Ufo u : ufos) {
                if (u.isAlive()) {
                    u.beginLeaving(); // улетают
                }
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (Ufo u : ufos) {
            if (u.isAlive()) {
                u.discard();
            }
        }
        ufos.clear();
    }
}

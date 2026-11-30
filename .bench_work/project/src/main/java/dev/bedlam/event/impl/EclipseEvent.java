package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import dev.bedlam.util.Spawns;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/** Затмение: внезапная ночь, пульсирующая тьма и фантомы. После — рассвет. */
public class EclipseEvent extends BedlamEvent {
    private final List<Entity> phantoms = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("ЗАТМЕНИЕ").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Солнце погасло. Сверху кто-то машет крыльями.").withStyle(ChatFormatting.GRAY);
    }

    @Override
    public int durationTicks() {
        return 20 * 60;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        level.setDayTime(level.getDayTime() / 24000L * 24000L + 18000L);
        wave(ctx, 4);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 200 == 0) {
            for (ServerPlayer p : ctx.players()) {
                Fx.give(p, "darkness", 100, 0);
            }
        }
        if (age > 0 && age % 300 == 0) {
            wave(ctx, 3);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        level.setDayTime((level.getDayTime() / 24000L + 1L) * 24000L); // рассвет
        for (Entity e : phantoms) {
            if (e.isAlive()) {
                Spawns.puff(level, e.getX(), e.getY(), e.getZ());
                e.discard();
            }
        }
        phantoms.clear();
    }

    private void wave(EventContext ctx, int perPlayer) {
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            for (int i = 0; i < perPlayer; i++) {
                BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 8, 20);
                if (pos == null) {
                    continue;
                }
                Entity ph = Spawns.spawn(level, EntityType.PHANTOM,
                        pos.getX() + 0.5, p.getY() + 12 + ctx.random().nextInt(8), pos.getZ() + 0.5);
                if (ph != null) {
                    phantoms.add(ph);
                }
            }
        }
    }
}

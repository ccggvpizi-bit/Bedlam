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
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.monster.Zombie;

/** 5. Куриный наезд: орда быстрых куриных жокеев (баби-зомби на ускоренных курах). */
public class ChickenJockeysEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("КУРИНЫЙ НАЕЗД").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Они едут. Они быстрые. Они кудахчут.").withStyle(ChatFormatting.GOLD);
    }

    @Override
    public int durationTicks() {
        return 20 * 30;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        wave(ctx, 5);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age == 300) {
            wave(ctx, 5);
        }
    }

    private void wave(EventContext ctx, int perPlayer) {
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            for (int i = 0; i < perPlayer; i++) {
                BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 10, 22);
                if (pos == null) {
                    continue;
                }
                double x = pos.getX() + 0.5;
                double z = pos.getZ() + 0.5;
                Chicken chicken = Spawns.spawn(level, EntityType.CHICKEN, x, pos.getY(), z);
                Zombie rider = Spawns.spawn(level, EntityType.ZOMBIE, x, pos.getY(), z);
                if (chicken == null || rider == null) {
                    continue;
                }
                chicken.setChickenJockey(true);
                rider.setBaby(true);
                rider.startRiding(chicken, true);
                Fx.give(chicken, "speed", 20 * 60, 2);
                Fx.give(rider, "fire_resistance", 20 * 60, 0); // чтобы не сгорали на солнце
            }
        }
    }
}

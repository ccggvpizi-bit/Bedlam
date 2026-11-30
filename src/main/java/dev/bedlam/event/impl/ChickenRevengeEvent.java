package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import dev.bedlam.util.Spawns;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.monster.Zombie;

/** ТРИГГЕР: слишком много убитых куриц -> курицы мстят. Куриный король и орда жокеев — на виновника. */
public class ChickenRevengeEvent extends BedlamEvent {
    /** Кто убивал кур (ставится из Triggers). */
    public static UUID offender;

    private ServerPlayer target;

    @Override
    public Component title() {
        return Component.literal("КУРИНАЯ МЕСТЬ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Вы убили слишком много кур. Они помнят.").withStyle(ChatFormatting.RED);
    }

    @Override
    public int durationTicks() {
        return 20 * 40;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        List<ServerPlayer> players = ctx.players();
        if (offender != null) {
            target = players.stream().filter(p -> p.getUUID().equals(offender)).findFirst().orElse(null);
        }
        if (target == null) {
            target = players.get(ctx.random().nextInt(players.size()));
        }
        wave(ctx, 12);
        king(ctx);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age == 400 && target != null && target.isAlive()) {
            wave(ctx, 8);
        }
    }

    private void wave(EventContext ctx, int count) {
        ServerLevel level = ctx.level();
        for (int i = 0; i < count; i++) {
            BlockPos pos = Spawns.surfaceAround(level, target.blockPosition(), 8, 16);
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
            rider.setTarget(target);
            Fx.give(chicken, "speed", 20 * 60, 2);
            Fx.give(rider, "fire_resistance", 20 * 60, 0);
        }
    }

    private void king(EventContext ctx) {
        ServerLevel level = ctx.level();
        BlockPos pos = Spawns.surfaceAround(level, target.blockPosition(), 10, 14);
        if (pos == null) {
            return;
        }
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        Chicken chicken = Spawns.spawn(level, EntityType.CHICKEN, x, pos.getY(), z);
        Zombie rider = Spawns.spawn(level, EntityType.ZOMBIE, x, pos.getY(), z);
        if (chicken == null || rider == null) {
            return;
        }
        chicken.getAttribute(Attributes.SCALE).setBaseValue(3.5);
        chicken.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0);
        chicken.setHealth(60.0F);
        chicken.setChickenJockey(true);
        chicken.setCustomName(Component.literal("Куриный Король").withStyle(ChatFormatting.GOLD));
        chicken.setCustomNameVisible(true);
        rider.setBaby(true);
        rider.startRiding(chicken, true);
        rider.setTarget(target);
        Fx.give(chicken, "speed", 20 * 60, 3);
        Fx.give(rider, "fire_resistance", 20 * 60, 0);
    }
}

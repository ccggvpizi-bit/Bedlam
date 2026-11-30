package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;

/** 6. Стейкопад: коровы падают с неба и разбиваются о землю, оставляя мясо. */
public class SteakRainEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("СТЕЙКОПАД").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Ожидается облачность с коровами").withStyle(ChatFormatting.RED);
    }

    @Override
    public int durationTicks() {
        return 20 * 20;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 4 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            if (!level.canSeeSky(p.blockPosition())) {
                continue;
            }
            if (level.getEntitiesOfClass(Cow.class, p.getBoundingBox().inflate(40)).size() > 50) {
                continue;
            }
            BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 3, 16);
            if (pos == null) {
                continue;
            }
            Spawns.spawn(level, EntityType.COW, pos.getX() + 0.5, p.getY() + 30, pos.getZ() + 0.5);
        }
    }
}

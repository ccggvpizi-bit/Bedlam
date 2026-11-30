package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import java.util.ArrayList;
import java.util.List;

public class BenchSpiderSwarmEvent extends BedlamEvent {
    private final List<Entity> spiders = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("ПАУЧЬЕ ГНЕЗДО").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Пауки атакуют!").withStyle(ChatFormatting.RED);
    }

    @Override
    public int durationTicks() {
        return 900;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        spawnSpiders(ctx.level(), ctx.players());
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 100 == 0) {
            spawnSpiders(ctx.level(), ctx.players());
        }
        spiders.removeIf(Entity::isRemoved);
    }

    private void spawnSpiders(ServerLevel level, List<ServerPlayer> players) {
        if (spiders.size() >= 30) return;
        for (ServerPlayer p : players) {
            int toSpawn = Math.min(3, 30 - spiders.size());
            for (int i = 0; i < toSpawn; i++) {
                BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 8, 16);
                if (pos == null) continue;
                Entity spider = Spawns.spawn(level, EntityType.CAVE_SPIDER, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (spider != null) {
                    spiders.add(spider);
                }
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (Entity spider : spiders) {
            Spawns.puff(ctx.level(), spider.getX(), spider.getY(), spider.getZ());
            spider.discard();
        }
        spiders.clear();
    }
}

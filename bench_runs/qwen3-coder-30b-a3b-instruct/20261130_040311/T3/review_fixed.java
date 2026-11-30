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
import java.util.Iterator;
import java.util.List;

public class BenchSpiderSwarmEvent extends BedlamEvent {
    private final List<Entity> spiders = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("ПАУЧЬЕ ГНЕЗДО").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Скоро будет пучок").withStyle(ChatFormatting.RED);
    }

    @Override
    public int durationTicks() {
        return 900;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        // Удаляем мертвых пауков
        Iterator<Entity> iterator = spiders.iterator();
        while (iterator.hasNext()) {
            Entity spider = iterator.next();
            if (!spider.isAlive()) {
                iterator.remove();
            }
        }

        if (age % 100 == 0) {
            ServerLevel level = ctx.level();
            int totalSpidersToSpawn = 30 - spiders.size();
            for (ServerPlayer p : ctx.players()) {
                if (totalSpidersToSpawn <= 0) break;
                for (int i = 0; i < Math.min(3, totalSpidersToSpawn); i++) {
                    BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 8, 16);
                    if (pos != null) {
                        Entity spider = Spawns.spawn(level, EntityType.CAVE_SPIDER, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                        if (spider != null) {
                            spiders.add(spider);
                            totalSpidersToSpawn--;
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        for (Entity spider : spiders) {
            if (spider.isAlive()) {
                Spawns.puff(ctx.level(), spider.getX(), spider.getY(), spider.getZ());
                spider.discard();
            }
        }
        spiders.clear();
    }
}

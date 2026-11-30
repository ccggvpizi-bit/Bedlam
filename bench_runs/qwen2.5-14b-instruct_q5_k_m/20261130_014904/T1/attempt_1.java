package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class BenchPumpkinHailEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ТЫКВЕННЫЙ ГРАД").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Осторожно: тыквенный дождь!").withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public int durationTicks() {
        return 400;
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
            BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 2, 12);
            if (pos == null) {
                continue;
            }
            double x = pos.getX() + 0.5;
            double y = p.getY() + 25;
            double z = pos.getZ() + 0.5;
            level.addFreshEntity(new ItemEntity(level, x, y, z, new ItemStack(Items.CARVED_PUMPKIN, 1 + ctx.random().nextInt(3))));
        }
    }
}

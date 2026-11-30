package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Лутопад: с неба сыплется всё подряд — золото, еда, изумруды... и мусор. */
public class LootRainEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ЛУТОПАД").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Ловите! (Часть — мусор)").withStyle(ChatFormatting.GOLD);
    }

    @Override
    public int durationTicks() {
        return 20 * 25;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age % 3 != 0) {
            return;
        }
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        for (ServerPlayer p : ctx.players()) {
            if (!level.canSeeSky(p.blockPosition())) {
                continue;
            }
            BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 1, 14);
            if (pos == null) {
                continue;
            }
            double x = pos.getX() + 0.5;
            double y = p.getY() + 25;
            double z = pos.getZ() + 0.5;
            if (r.nextInt(12) == 0) {
                ExperienceOrb.award(level, new Vec3(x, y, z), 5 + r.nextInt(10));
            } else {
                level.addFreshEntity(new ItemEntity(level, x, y, z, roll(r)));
            }
        }
    }

    private static ItemStack roll(RandomSource r) {
        int n = r.nextInt(100);
        if (n < 25) return new ItemStack(Items.GOLD_INGOT, 1 + r.nextInt(3));
        if (n < 40) return new ItemStack(Items.GOLD_NUGGET, 3 + r.nextInt(7));
        if (n < 50) return new ItemStack(Items.EMERALD, 1 + r.nextInt(2));
        if (n < 58) return new ItemStack(Items.COOKED_BEEF, 2 + r.nextInt(3));
        if (n < 63) return new ItemStack(Items.APPLE, 1 + r.nextInt(3));
        if (n < 65) return new ItemStack(Items.DIAMOND);
        if (n < 66) return new ItemStack(Items.GOLDEN_APPLE);
        if (n < 80) return new ItemStack(Items.ROTTEN_FLESH, 2 + r.nextInt(5));
        if (n < 90) return new ItemStack(Items.DIRT, 4 + r.nextInt(12));
        if (n < 95) return new ItemStack(Items.POISONOUS_POTATO);
        return new ItemStack(Items.BONE, 1 + r.nextInt(3));
    }
}

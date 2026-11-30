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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class BenchSlimeKingEvent extends BedlamEvent {
    private Slime slime;
    private BlockPos lastPos = null;
    private boolean rewardGiven = false;
    private int endAge = 20 * 120;

    @Override
    public Component title() {
        return Component.literal("СЛИЗНЕВЫЙ КОРОЛЬ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Убейте короля!").withStyle(ChatFormatting.DARK_GREEN);
    }

    @Override
    public int durationTicks() {
        return endAge;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (int i = 0; i < 10; i++) {
            BlockPos pos = Spawns.surfaceAround(level, ctx.players().get(ctx.random().nextInt(ctx.players().size())).blockPosition(), 20, 30);
            if (pos != null) {
                slime = Spawns.spawn(level, EntityType.SLIME, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (slime == null) continue;
                slime.setSize(8, true);
                slime.getAttribute(LivingEntity.getAttribute(LivingEntity.MAX_HEALTH)).setBaseValue(150.0);
                slime.setHealth(150.0F);
                slime.setCustomName(Component.literal("Слизневый король").withStyle(ChatFormatting.GREEN));
                slime.setCustomNameVisible(true);
                return true;
            }
        }
        return false;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (slime != null && slime.isAlive()) {
            lastPos = slime.blockPosition();
        } else if (!rewardGiven) {
            rewardGiven = true;
            ServerLevel level = ctx.level();
            if (lastPos != null) {
                double x = lastPos.getX() + 0.5;
                double y = lastPos.getY();
                double z = lastPos.getZ() + 0.5;
                level.addFreshEntity(new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.SLIME_BLOCK, 8)));
                level.addFreshEntity(new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 2)));
                ExperienceOrb.award(level, Vec3.atLowerCornerOf(lastPos.above()), 150);
            }
            for (ServerPlayer p : ctx.players()) {
                p.displayClientMessage(Component.literal("Король побеждён!").withStyle(ChatFormatting.GREEN), true);
            }
            endAge = age + 100;
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        if (slime != null && slime.isAlive()) {
            Spawns.puff(ctx.level(), slime.getX(), slime.getY(), slime.getZ());
            slime.discard();
        }
    }
}

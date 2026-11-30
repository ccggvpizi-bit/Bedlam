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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class BenchSlimeKingEvent extends BedlamEvent {
    private Slime slime;
    private BlockPos lastPos = null;
    private int endAge = 20 * 120;
    private boolean rewardGiven = false;

    @Override
    public Component title() {
        return Component.literal("СЛИЗНЕВЫЙ КОРОЛЬ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Убейте короля слизей!").withStyle(ChatFormatting.DARK_GREEN);
    }

    @Override
    public int durationTicks() {
        return endAge;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (int i = 0; i < 10; i++) {
            BlockPos pos = Spawns.surfaceAround(level, ctx.players().get(0).blockPosition(), 20, 30);
            if (pos != null) {
                slime = Spawns.spawn(level, EntityType.SLIME, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (slime != null) {
                    slime.setSize(8, true);
                    slime.getAttribute(Attributes.MAX_HEALTH).setBaseValue(150.0);
                    slime.setHealth(150.0F);
                    slime.setCustomName(Component.literal("Слизневый король").withStyle(ChatFormatting.GREEN));
                    slime.setCustomNameVisible(true);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (slime != null && !slime.isAlive()) {
            if (!rewardGiven) {
                ServerLevel level = ctx.level();
                BlockPos pos = lastPos != null ? lastPos : slime.blockPosition();
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, new net.minecraft.world.item.ItemStack(Items.SLIME_BLOCK, 8)));
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 2)));
                ExperienceOrb.award(level, new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), 150);
                for (ServerPlayer p : ctx.players()) {
                    p.displayClientMessage(Component.literal("Слизневый король побеждён!").withStyle(ChatFormatting.GREEN), true);
                }
                endAge = age + 100;
                rewardGiven = true;
            }
        } else if (slime != null && slime.isAlive()) {
            lastPos = slime.blockPosition();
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

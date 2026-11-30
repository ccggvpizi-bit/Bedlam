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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class BenchSlimeKingEvent extends BedlamEvent {
    private Slime slime;
    private BlockPos lastPos;
    private int endAge = 20 * 120;
    private boolean rewardGiven = false;

    @Override
    public Component title() {
        return Component.literal("СЛИЗНЕВЫЙ КОРОЛЬ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Победи слизневого короля!").withStyle(ChatFormatting.GRAY);
    }

    @Override
    public int durationTicks() {
        return endAge;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        BlockPos center = null;
        if (ctx.players().isEmpty()) {
            return false;
        }
        
        // Pick a random player
        ServerPlayer p = ctx.players().get(r.nextInt(ctx.players().size()));
        center = p.blockPosition();

        BlockPos pos = null;
        for (int i = 0; i < 10; i++) {
            pos = Spawns.surfaceAround(level, center, 20, 30);
            if (pos != null && level.canSeeSky(pos)) {
                break;
            }
        }
        if (pos == null) {
            return false;
        }

        slime = Spawns.spawn(level, EntityType.SLIME, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (slime == null) {
            return false;
        }

        slime.setSize(8, true);
        slime.getAttribute(Attributes.MAX_HEALTH).setBaseValue(150.0);
        slime.setHealth(150.0F);
        slime.setCustomName(Component.literal("Слизневый король").withStyle(ChatFormatting.GREEN));
        slime.setCustomNameVisible(true);

        lastPos = slime.blockPosition();
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (slime == null || !slime.isAlive()) {
            if (!rewardGiven) {
                ServerLevel level = ctx.level();
                double x = lastPos.getX() + 0.5;
                double y = lastPos.getY() + 1.0;
                double z = lastPos.getZ() + 0.5;

                ItemEntity item1 = new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.SLIME_BLOCK, 8));
                level.addFreshEntity(item1);

                ItemEntity item2 = new ItemEntity(level, x, y, z, new net.minecraft.world.item.ItemStack(Items.DIAMOND, 2));
                level.addFreshEntity(item2);

                net.minecraft.world.entity.ExperienceOrb.award(level, new Vec3(x, y, z), 150);

                for (ServerPlayer p : ctx.players()) {
                    p.displayClientMessage(Component.literal("Слизневый король повержен!").withStyle(ChatFormatting.GREEN), true);
                }

                endAge = age + 100;
                rewardGiven = true;
            }
        } else {
            lastPos = slime.blockPosition();
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        if (slime != null && slime.isAlive()) {
            Spawns.puff(ctx.level(), lastPos.getX() + 0.5, lastPos.getY(), lastPos.getZ() + 0.5);
            slime.discard();
        }
    }
}

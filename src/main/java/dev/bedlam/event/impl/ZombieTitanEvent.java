package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Fx;
import dev.bedlam.util.Spawns;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Зомби-Титан: гигантский босс. Убьёшь — награда. Не убьёшь за 2.5 минуты — уйдёт сам. */
public class ZombieTitanEvent extends BedlamEvent {
    private Zombie titan;
    private int endAge = 20 * 150;
    private boolean rewarded;

    @Override
    public Component title() {
        return Component.literal("ЗОМБИ-ТИТАН").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Земля дрожит. Он идёт за вами.").withStyle(ChatFormatting.GREEN);
    }

    @Override
    public int durationTicks() {
        return endAge;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        List<ServerPlayer> players = ctx.players();
        ServerPlayer anchor = players.get(ctx.random().nextInt(players.size()));
        BlockPos pos = null;
        for (int i = 0; i < 10 && pos == null; i++) {
            pos = Spawns.surfaceAround(level, anchor.blockPosition(), 28, 38);
        }
        if (pos == null) {
            return false;
        }
        titan = Spawns.spawn(level, EntityType.ZOMBIE, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (titan == null) {
            return false;
        }
        titan.setBaby(false);
        titan.getAttribute(Attributes.SCALE).setBaseValue(5.0);
        titan.getAttribute(Attributes.MAX_HEALTH).setBaseValue(160.0);
        titan.setHealth(160.0F);
        titan.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(10.0);
        titan.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.3);
        titan.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(64.0);
        titan.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        titan.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        titan.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_AXE));
        titan.setCustomName(Component.literal("ЗОМБИ-ТИТАН").withStyle(ChatFormatting.DARK_GREEN));
        titan.setCustomNameVisible(true);
        Fx.give(titan, "fire_resistance", 20 * 200, 0);
        titan.setTarget(anchor);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (titan == null || rewarded) {
            return;
        }
        if (!titan.isAlive()) {
            rewarded = true;
            endAge = age + 100;
            reward(ctx);
            return;
        }
        if (age % 40 == 0 && titan.getTarget() == null) {
            ServerPlayer nearest = null;
            double best = Double.MAX_VALUE;
            for (ServerPlayer p : ctx.players()) {
                double d = p.distanceToSqr(titan);
                if (d < best) {
                    best = d;
                    nearest = p;
                }
            }
            titan.setTarget(nearest);
        }
    }

    private void reward(EventContext ctx) {
        ServerLevel level = ctx.level();
        double x = titan.getX();
        double y = titan.getY() + 1.0;
        double z = titan.getZ();
        level.addFreshEntity(new ItemEntity(level, x, y, z, new ItemStack(Items.NETHERITE_SCRAP, 2)));
        level.addFreshEntity(new ItemEntity(level, x, y, z, new ItemStack(Items.DIAMOND, 8)));
        level.addFreshEntity(new ItemEntity(level, x, y, z, new ItemStack(Items.TOTEM_OF_UNDYING)));
        ExperienceOrb.award(level, new Vec3(x, y, z), 200);
        for (ServerPlayer p : ctx.players()) {
            p.displayClientMessage(Component.literal("Титан повержен!").withStyle(ChatFormatting.GOLD), true);
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        if (titan != null && titan.isAlive()) {
            Spawns.puff(ctx.level(), titan.getX(), titan.getY(), titan.getZ());
            titan.discard();
            for (ServerPlayer p : ctx.players()) {
                p.displayClientMessage(Component.literal("Титан ушёл обратно под землю.").withStyle(ChatFormatting.GRAY), true);
            }
        }
    }
}

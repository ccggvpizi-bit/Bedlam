package dev.bedlam.event.impl;

import dev.bedlam.entity.Goblin;
import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.registry.ModEntities;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 3. Лондонская заварушка: ливень с грозой, вокруг игроков вылезают маленькие гоблины с ножами
 * (они на стороне игрока) и уличные "бандиты" — им есть с кем подраться.
 */
public class LondonMessEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ЛОНДОНСКАЯ ЗАВАРУШКА").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Дождь, туман, бандиты... и гоблины с ножами").withStyle(ChatFormatting.GRAY);
    }

    @Override
    public int durationTicks() {
        return 20 * 75;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ctx.level().setWeatherParameters(0, durationTicks() + 400, true, true);
        wave(ctx, 5, 4);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age > 0 && age % 300 == 0) {
            wave(ctx, 2, 2); // подкрепление
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        ctx.level().setWeatherParameters(6000, 0, false, false);
    }

    private void wave(EventContext ctx, int goblins, int thugs) {
        ServerLevel level = ctx.level();
        for (ServerPlayer p : ctx.players()) {
            for (int i = 0; i < goblins; i++) {
                BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 3, 7);
                if (pos == null) {
                    continue;
                }
                Goblin g = Spawns.spawn(level, ModEntities.GOBLIN, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (g != null) {
                    g.setLifeTicks(20 * 100);
                    Spawns.puff(level, g.getX(), g.getY(), g.getZ());
                }
            }
            for (int i = 0; i < thugs; i++) {
                BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 12, 18);
                if (pos == null) {
                    continue;
                }
                Zombie z = Spawns.spawn(level, EntityType.ZOMBIE, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (z != null) {
                    z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // "кепка"
                    z.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
                }
            }
        }
    }
}

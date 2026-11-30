package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Посылка из Энда: эндермены-курьеры с драгоценными блоками в руках (и иногда с сюрпризом). Убьёшь — заберёшь. */
public class EnderParcelsEvent extends BedlamEvent {
    private static final Block[] PARCELS = {
            Blocks.GOLD_BLOCK, Blocks.GOLD_BLOCK, Blocks.IRON_BLOCK, Blocks.IRON_BLOCK, Blocks.LAPIS_BLOCK,
            Blocks.REDSTONE_BLOCK, Blocks.EMERALD_BLOCK, Blocks.DIAMOND_BLOCK, Blocks.TNT, Blocks.CAKE};

    private final List<EnderMan> couriers = new ArrayList<>();

    @Override
    public Component title() {
        return Component.literal("ПОСЫЛКА ИЗ ЭНДА").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Курьеры доставят. Если вы их поймаете.").withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    @Override
    public int durationTicks() {
        return 20 * 60;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        wave(ctx, 4);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        if (age == 20 * 25) {
            wave(ctx, 3);
        }
        couriers.removeIf(e -> !e.isAlive());
    }

    @Override
    public void onEnd(EventContext ctx) {
        ServerLevel level = ctx.level();
        for (EnderMan e : couriers) {
            if (e.isAlive()) {
                level.sendParticles(ParticleTypes.PORTAL, e.getX(), e.getY() + 1, e.getZ(), 30, 0.4, 1.0, 0.4, 0.3);
                e.discard(); // не успели поймать — курьер уходит с посылкой
            }
        }
        couriers.clear();
    }

    private void wave(EventContext ctx, int perPlayer) {
        ServerLevel level = ctx.level();
        RandomSource r = ctx.random();
        for (ServerPlayer p : ctx.players()) {
            for (int i = 0; i < perPlayer; i++) {
                BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 10, 24);
                if (pos == null) {
                    continue;
                }
                EnderMan e = Spawns.spawn(level, EntityType.ENDERMAN, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (e == null) {
                    continue;
                }
                e.setCarriedBlock(PARCELS[r.nextInt(PARCELS.length)].defaultBlockState());
                e.setCustomName(Component.literal("Курьер из Энда").withStyle(ChatFormatting.LIGHT_PURPLE));
                e.setCustomNameVisible(true);
                level.sendParticles(ParticleTypes.PORTAL, e.getX(), e.getY() + 1, e.getZ(), 40, 0.4, 1.0, 0.4, 0.5);
                couriers.add(e);
            }
        }
    }
}

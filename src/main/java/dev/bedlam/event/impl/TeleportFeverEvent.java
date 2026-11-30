package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;

/** 9. Телепортационная лихорадка: раз в 5 секунд всех случайно перебрасывает по округе. */
public class TeleportFeverEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("ТЕЛЕПОРТ-ЛИХОРАДКА").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Пространство передумало, где вы стоите").withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    @Override
    public int durationTicks() {
        return 20 * 40;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        ServerLevel level = ctx.level();
        if (age % 100 == 20) {
            for (ServerPlayer p : ctx.players()) {
                p.displayClientMessage(Component.literal("Что-то тянет вас за пупок...").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            }
            return;
        }
        if (age % 100 != 40) {
            return;
        }
        for (ServerPlayer p : ctx.players()) {
            if (p.isPassenger()) {
                continue;
            }
            BlockPos pos = Spawns.surfaceAround(level, p.blockPosition(), 8, 30);
            if (pos == null || level.getFluidState(pos.below()).is(FluidTags.LAVA)) {
                continue;
            }
            Spawns.puff(level, p.getX(), p.getY(), p.getZ());
            p.connection.teleport(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, p.getYRot(), p.getXRot());
            Spawns.puff(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            level.playSound(null, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }
}

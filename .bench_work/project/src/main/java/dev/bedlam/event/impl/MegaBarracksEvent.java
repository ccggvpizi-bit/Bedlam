package dev.bedlam.event.impl;

import dev.bedlam.barracks.Barracks;
import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Мега-барак: закладывает колонию. Сам ивент короткий, но барак после него НЕ исчезает:
 * жители продолжают строить и расширять его (см. barracks.Barracks), пока кто-то из них жив.
 */
public class MegaBarracksEvent extends BedlamEvent {
    @Override
    public Component title() {
        return Component.literal("МЕГА-БАРАК").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Жители решили строиться. Остановить их нельзя.").withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public int durationTicks() {
        return 20 * 15;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        ServerLevel level = ctx.level();
        List<ServerPlayer> players = ctx.players();
        ServerPlayer anchor = players.get(ctx.random().nextInt(players.size()));
        for (int i = 0; i < 20; i++) {
            BlockPos p = Spawns.surfaceAround(level, anchor.blockPosition(), 35, 55);
            if (p == null || !level.getFluidState(p.below()).isEmpty()) {
                continue;
            }
            if (Barracks.found(level, p)) {
                Component msg = Component.literal("Жители заложили барак в точке %d %d %d".formatted(
                        p.getX(), p.getY(), p.getZ())).withStyle(ChatFormatting.GOLD);
                for (ServerPlayer pl : players) {
                    pl.sendSystemMessage(msg);
                }
                return true;
            }
        }
        return false; // нет места или уже слишком много бараков
    }
}

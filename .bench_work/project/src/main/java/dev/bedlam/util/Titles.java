package dev.bedlam.util;

import java.util.Collection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Огромная надпись посреди экрана (ванильный title) + зловещий звук. Клиентский код не нужен. */
public final class Titles {
    private Titles() {}

    public static void announce(Collection<ServerPlayer> players, Component title, Component subtitle) {
        for (ServerPlayer p : players) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.MASTER, 0.6F, 0.6F);
        }
    }
}

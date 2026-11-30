package dev.bedlam.event;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/** Всё, что нужно ивенту: сервер, мир и актуальный список игроков. Пока все ивенты — в Верхнем мире. */
public record EventContext(MinecraftServer server) {

    public ServerLevel level() {
        return server.overworld();
    }

    public RandomSource random() {
        return level().getRandom();
    }

    /** Живые игроки в Верхнем мире (не наблюдатели). Список каждый раз свежий. */
    public List<ServerPlayer> players() {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level().dimension() == Level.OVERWORLD && p.isAlive() && !p.isSpectator()) {
                out.add(p);
            }
        }
        return out;
    }
}

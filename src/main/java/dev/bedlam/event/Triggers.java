package dev.bedlam.event;

import dev.bedlam.event.impl.ChickenRevengeEvent;
import dev.bedlam.event.impl.TraderCampEvent;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Chicken;

/**
 * Ивенты, которые провоцирует игрок:
 *  - сломал часть торгового табора или ударил торговца -> табор в ярости (внутри TraderCampEvent);
 *  - убил 6 куриц меньше чем за минуту -> куриная месть.
 */
public final class Triggers {
    private static final int CHICKENS_NEEDED = 6;
    private static final long WINDOW_TICKS = 20L * 60;
    private static final long COOLDOWN_TICKS = 20L * 60 * 5;

    private static final Map<UUID, ArrayDeque<Long>> CHICKEN_KILLS = new HashMap<>();
    private static long lastRevenge = -COOLDOWN_TICKS;

    private Triggers() {}

    public static void init() {
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer sp && EventManager.currentEvent() instanceof TraderCampEvent camp) {
                camp.onBlockBroken(sp, pos);
            }
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (source.getEntity() instanceof ServerPlayer sp
                    && EventManager.currentEvent() instanceof TraderCampEvent camp) {
                camp.onEntityHurt(sp, entity);
            }
            return true;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof Chicken) || !(source.getEntity() instanceof ServerPlayer sp)) {
                return;
            }
            if (EventManager.currentEvent() != null) {
                return; // во время других ивентов не считаем (иначе куриный наезд сам запустит месть)
            }
            long now = entity.level().getGameTime();
            ArrayDeque<Long> kills = CHICKEN_KILLS.computeIfAbsent(sp.getUUID(), id -> new ArrayDeque<>());
            kills.addLast(now);
            while (!kills.isEmpty() && now - kills.peekFirst() > WINDOW_TICKS) {
                kills.pollFirst();
            }
            if (kills.size() >= CHICKENS_NEEDED && now - lastRevenge >= COOLDOWN_TICKS) {
                kills.clear();
                lastRevenge = now;
                ChickenRevengeEvent.offender = sp.getUUID();
                EventManager.queue("chicken_revenge");
            }
        });
    }
}

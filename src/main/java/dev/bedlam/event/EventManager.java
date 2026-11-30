package dev.bedlam.event;

import dev.bedlam.Bedlam;
import dev.bedlam.BedlamConfig;
import dev.bedlam.util.Titles;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;

/** Таймер, выбор и запуск ивентов. Одновременно идёт максимум один ивент. */
public final class EventManager {
    private record Entry(String id, int weight, Supplier<BedlamEvent> factory) {}

    private static final List<Entry> ENTRIES = new ArrayList<>();

    private static BedlamEvent current;
    private static String currentId = "";
    private static String lastId = "";
    private static int age;
    private static int cooldown = BedlamConfig.FIRST_COOLDOWN_TICKS;
    private static boolean enabled = true;
    private static String queued;

    private EventManager() {}

    public static void register(String id, int weight, Supplier<BedlamEvent> factory) {
        ENTRIES.add(new Entry(id, weight, factory));
    }

    public static List<String> ids() {
        return ENTRIES.stream().map(Entry::id).toList();
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(EventManager::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            current = null;
            cooldown = BedlamConfig.FIRST_COOLDOWN_TICKS;
        });
        // важно: вернуть погоду, правила игры, блоки и т.п., если сервер закрыли посреди ивента
        ServerLifecycleEvents.SERVER_STOPPING.register(EventManager::stop);
    }

    // ------------------------------------------------------------------ tick

    private static void tick(MinecraftServer server) {
        if (current != null) {
            try {
                current.onTick(new EventContext(server), age);
            } catch (Exception ex) {
                Bedlam.LOGGER.error("Ивент {} упал в onTick, останавливаю", currentId, ex);
                stop(server);
                return;
            }
            if (++age >= current.durationTicks()) {
                stop(server);
            }
            return;
        }
        if (!enabled || server.getPlayerList().getPlayerCount() == 0) {
            return;
        }
        if (queued != null) {
            String id = queued;
            queued = null;
            start(server, id);
            return;
        }
        if (--cooldown <= 0) {
            startRandom(server);
        }
    }

    // ------------------------------------------------------------------ start / stop

    public static boolean start(MinecraftServer server, String id) {
        if (current != null) {
            return false;
        }
        for (Entry e : ENTRIES) {
            if (e.id().equals(id)) {
                return tryStart(server, e);
            }
        }
        return false;
    }

    private static boolean tryStart(MinecraftServer server, Entry entry) {
        EventContext ctx = new EventContext(server);
        if (ctx.players().isEmpty()) {
            return false;
        }
        BedlamEvent ev = entry.factory().get();
        boolean ok;
        try {
            ok = ev.onStart(ctx);
        } catch (Exception ex) {
            Bedlam.LOGGER.error("Ивент {} упал в onStart", entry.id(), ex);
            try {
                ev.onEnd(ctx);
            } catch (Exception ignored) {
                // best effort
            }
            return false;
        }
        if (!ok) {
            return false;
        }
        current = ev;
        currentId = entry.id();
        lastId = entry.id();
        age = 0;
        Titles.announce(ctx.players(), ev.title(), ev.subtitle());
        Bedlam.LOGGER.info("Старт ивента: {}", entry.id());
        return true;
    }

    private static void startRandom(MinecraftServer server) {
        List<Entry> pool = new ArrayList<>(ENTRIES);
        pool.removeIf(e -> e.weight() <= 0); // вес 0 = только по триггеру/команде
        if (pool.size() > 1) {
            pool.removeIf(e -> e.id().equals(lastId)); // без повтора подряд
        }
        RandomSource rnd = server.overworld().getRandom();
        while (!pool.isEmpty()) {
            Entry pick = weighted(pool, rnd);
            if (tryStart(server, pick)) {
                return;
            }
            pool.remove(pick);
        }
        cooldown = 30 * 20; // ничего не получилось запустить — попробуем через 30 секунд
    }

    private static Entry weighted(List<Entry> pool, RandomSource rnd) {
        int total = pool.stream().mapToInt(Entry::weight).sum();
        int roll = rnd.nextInt(Math.max(1, total));
        for (Entry e : pool) {
            roll -= e.weight();
            if (roll < 0) {
                return e;
            }
        }
        return pool.get(0);
    }

    public static boolean stop(MinecraftServer server) {
        if (current == null) {
            return false;
        }
        BedlamEvent ev = current;
        current = null;
        resetCooldown();
        try {
            ev.onEnd(new EventContext(server));
        } catch (Exception ex) {
            Bedlam.LOGGER.error("Ивент {} упал в onEnd", currentId, ex);
        }
        Bedlam.LOGGER.info("Конец ивента: {}", currentId);
        return true;
    }

    // ------------------------------------------------------------------ состояние для команд

    private static void resetCooldown() {
        cooldown = ThreadLocalRandom.current().nextInt(
                BedlamConfig.MIN_COOLDOWN_TICKS, BedlamConfig.MAX_COOLDOWN_TICKS + 1);
    }

    public static int cooldownTicks() {
        return cooldown;
    }

    public static void setCooldownTicks(int ticks) {
        cooldown = ticks;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    /** Поставить ивент в очередь: стартует, как только закончится текущий (или сразу, если ничего не идёт). */
    public static void queue(String id) {
        queued = id;
    }

    public static BedlamEvent currentEvent() {
        return current;
    }

    public static String currentId() {
        return current == null ? null : currentId;
    }
}

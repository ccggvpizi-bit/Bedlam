package dev.bedlam.barracks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.bedlam.Bedlam;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Менеджер колоний барака. Живёт независимо от таймера ивентов: ивент "mega_barracks" только закладывает
 * колонию, дальше она растёт сама, пока в ней есть живые жители (с тегом bedlam_barracks).
 * Состояние пишется в файл bedlam_barracks.json в папке мира.
 */
public final class Barracks {
    public static final String TAG = "bedlam_barracks";
    private static final int MAX_COLONIES = 3;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final List<Colony> COLONIES = new ArrayList<>();
    private static boolean dirty;
    private static Path file;

    private Barracks() {}

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(Barracks::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            save();
            COLONIES.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (COLONIES.isEmpty()) {
                return;
            }
            ServerLevel level = server.overworld();
            for (Colony c : COLONIES) {
                c.tick(level);
            }
            if (dirty && level.getGameTime() % 100 == 0) {
                save();
            }
        });
    }

    /** Закладывает новую колонию. false — слишком близко к существующей или лимит достигнут. */
    public static boolean found(ServerLevel level, BlockPos center) {
        int aliveCount = 0;
        for (Colony c : COLONIES) {
            if (c.alive) {
                aliveCount++;
            }
            long dx = c.center.getX() - center.getX();
            long dz = c.center.getZ() - center.getZ();
            if (dx * dx + dz * dz < 140L * 140L) {
                return false;
            }
        }
        if (aliveCount >= MAX_COLONIES) {
            return false;
        }
        COLONIES.add(Colony.found(level, center));
        markDirty();
        return true;
    }

    static void markDirty() {
        dirty = true;
    }

    private static void load(MinecraftServer server) {
        COLONIES.clear();
        file = server.getWorldPath(LevelResource.ROOT).resolve("bedlam_barracks.json");
        if (!Files.exists(file)) {
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement e : root.getAsJsonArray("colonies")) {
                COLONIES.add(Colony.fromJson(e.getAsJsonObject()));
            }
            Bedlam.LOGGER.info("Загружено колоний барака: {}", COLONIES.size());
        } catch (Exception ex) {
            Bedlam.LOGGER.error("Не удалось прочитать bedlam_barracks.json", ex);
        }
    }

    private static void save() {
        dirty = false;
        if (file == null) {
            return;
        }
        try {
            JsonArray arr = new JsonArray();
            for (Colony c : COLONIES) {
                arr.add(c.toJson());
            }
            JsonObject root = new JsonObject();
            root.add("colonies", arr);
            Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            Bedlam.LOGGER.error("Не удалось сохранить bedlam_barracks.json", ex);
        }
    }
}

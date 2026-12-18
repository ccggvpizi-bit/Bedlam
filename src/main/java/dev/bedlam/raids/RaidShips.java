package dev.bedlam.raids;

import com.mojang.brigadier.Command;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "bedlam")
public final class RaidShips {
    private static final int SECTOR_SIZE = 416;
    private static final int OBSERVATION_RANGE = 104;
    private static final int CLEARANCE = 9;
    private static final long SEED_SALT = 0x4845495354L;
    private static final RaidShipType[] TYPES = RaidShipType.values();
    private static final SavedData.Factory<Sectors> SECTORS = new SavedData.Factory<>(Sectors::new, Sectors::load);

    private RaidShips() {}

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Level.OVERWORLD)
                || !available()) return;
        SableRaidShips.tickFlight(level);
        if (SableRaidShips.hasAero() && level.getGameTime() % 20L == 0L && !level.players().isEmpty()) scout(level);
    }

    private static boolean available() {
        return ModList.get().getModContainerById("sable")
                .map(mod -> mod.getModInfo().getVersion().toString().startsWith("2.0."))
                .orElse(false);
    }

    private static void scout(ServerLevel level) {
        Sectors sectors = level.getDataStorage().computeIfAbsent(SECTORS, "bedlam_raid_ship_sectors");
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !player.isAlive() || SableRaidShips.isOnShip(level, player)) continue;
            for (int sx = Math.floorDiv(player.getBlockX() - OBSERVATION_RANGE, SECTOR_SIZE);
                 sx <= Math.floorDiv(player.getBlockX() + OBSERVATION_RANGE, SECTOR_SIZE); sx++) {
                for (int sz = Math.floorDiv(player.getBlockZ() - OBSERVATION_RANGE, SECTOR_SIZE);
                     sz <= Math.floorDiv(player.getBlockZ() + OBSERVATION_RANGE, SECTOR_SIZE); sz++) {
                    if (trySector(level, player, sectors, sx, sz)) return;
                }
            }
        }
    }

    private static boolean trySector(ServerLevel level, ServerPlayer player, Sectors sectors, int sx, int sz) {
        long key = ChunkPos.asLong(sx, sz);
        if (sectors.visited.contains(key)) return false;
        RandomSource random = RandomSource.create(level.getSeed() ^ SEED_SALT
                ^ (sx * 341873128712L) ^ (sz * 132897987541L));
        int x = sx * SECTOR_SIZE + 100 + random.nextInt(SECTOR_SIZE - 200);
        int z = sz * SECTOR_SIZE + 100 + random.nextInt(SECTOR_SIZE - 200);
        int dx = x - player.getBlockX();
        int dz = z - player.getBlockZ();
        if (dx * dx + dz * dz > OBSERVATION_RANGE * OBSERVATION_RANGE) return false;

        RaidShipType type = TYPES[random.nextInt(TYPES.length)];
        if (!SableRaidShips.hullChunksLoaded(level, x, z, type)) return false;
        int y = Math.max(130 + random.nextInt(18), level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 32);
        for (int attempt = 0; attempt < 3 && y + 15 < level.getMaxBuildHeight(); attempt++, y += CLEARANCE) {
            BlockPos origin = new BlockPos(x, y, z);
            if (SableRaidShips.launch(level, origin, type)) {
                sectors.mark(key);
                return true;
            }
        }
        sectors.mark(key);
        return false;
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        var command = Commands.literal("bedlam_raidship").requires(source -> source.hasPermission(2));
        for (RaidShipType type : TYPES) {
            command.then(Commands.literal(type.name().toLowerCase(Locale.ROOT)).executes(context -> {
                var source = context.getSource();
                if (!available() || !SableRaidShips.hasAero() || !source.getLevel().dimension().equals(Level.OVERWORLD)) {
                    source.sendFailure(Component.literal("Рейдерским кораблям нужен Sable 2.0.x и Верхний мир."));
                    return 0;
                }
                BlockPos launch = BlockPos.containing(source.getPosition()).relative(
                        net.minecraft.core.Direction.fromYRot(source.getRotation().y), 64).above(32);
                if (!SableRaidShips.launch(source.getLevel(), launch, type)) {
                    source.sendFailure(Component.literal("Для корабля нужны свободное небо и загруженные чанки."));
                    return 0;
                }
                source.sendSuccess(() -> Component.literal(type.title + " вышел на патруль."), true);
                return Command.SINGLE_SUCCESS;
            }));
        }
        event.getDispatcher().register(command);
    }

    private static final class Sectors extends SavedData {
        private final Set<Long> visited = new HashSet<>();

        static Sectors load(CompoundTag tag, HolderLookup.Provider lookup) {
            Sectors sectors = new Sectors();
            Arrays.stream(tag.getLongArray("visited")).forEach(sectors.visited::add);
            return sectors;
        }

        void mark(long sector) {
            if (visited.add(sector)) setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            tag.putLongArray("visited", visited.stream().mapToLong(Long::longValue).toArray());
            return tag;
        }
    }
}

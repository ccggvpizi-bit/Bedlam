package dev.bedlam.barracks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.bedlam.util.Spawns;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;

/**
 * Одна колония барака. Состояние хранится в файле мира (см. Barracks). Строит модули ("пристройки")
 * друг за другом, пока жив хотя бы один помеченный житель.
 */
final class Colony {
    record Rect(int x1, int z1, int x2, int z2, int floorY, int height, boolean tower) {}

    record Placement(BlockPos pos, BlockState state, int flags) {}

    record Palette(Block foundation, Block floor, Block wall, Block pillar, Block roof) {}

    private static final Palette[] PALETTES = {
            new Palette(Blocks.COBBLESTONE, Blocks.SPRUCE_PLANKS, Blocks.STONE_BRICKS, Blocks.SPRUCE_LOG, Blocks.DARK_OAK_PLANKS),
            new Palette(Blocks.STONE_BRICKS, Blocks.OAK_PLANKS, Blocks.BRICKS, Blocks.DARK_OAK_LOG, Blocks.SPRUCE_PLANKS),
            new Palette(Blocks.DEEPSLATE_BRICKS, Blocks.DARK_OAK_PLANKS, Blocks.DEEPSLATE_TILES, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.DEEPSLATE_BRICKS),
            new Palette(Blocks.COBBLED_DEEPSLATE, Blocks.BIRCH_PLANKS, Blocks.WHITE_TERRACOTTA, Blocks.STRIPPED_OAK_LOG, Blocks.RED_TERRACOTTA)};
    private static final Block[] BEDS = {Blocks.RED_BED, Blocks.BLUE_BED, Blocks.GREEN_BED, Blocks.WHITE_BED, Blocks.BLACK_BED};
    private static final VillagerProfession[] PROFESSIONS = {
            VillagerProfession.ARMORER, VillagerProfession.WEAPONSMITH, VillagerProfession.MASON,
            VillagerProfession.TOOLSMITH, VillagerProfession.FLETCHER};

    private static final String[] RANKS = {"Сержант", "Рядовой", "Бригадир", "Прораб", "Каменщик", "Плотник", "Штукатур",
            "Кирпичный", "Генерал", "Капрал", "Архитектор", "Сметчик", "Крановщик", "Маляр", "Мастер"};
    private static final String[] NICKS = {"Гвоздь", "Кирпич", "Бревно", "Молоток", "Раствор", "Отвес", "Рубанок", "Цемент",
            "Уровень", "Шпатель", "Арматура", "Доска", "Мастерок", "Бетон", "Фундамент", "Перекрытие"};

    private static final int BUILD_PER_TICK = 6;
    private static final int MAX_RADIUS = 110;

    final BlockPos center;
    final List<Rect> rects = new ArrayList<>();
    boolean alive = true;
    int expansions;
    int nameCounter;
    long nextJobAt;

    private final ArrayDeque<Placement> queue = new ArrayDeque<>();
    private Rect pendingRect;
    private int pendingVillagers;
    private boolean everPopulated;

    Colony(BlockPos center) {
        this.center = center;
    }

    // ------------------------------------------------------------------ создание

    static Colony found(ServerLevel level, BlockPos center) {
        Colony c = new Colony(center);
        Rect hall = new Rect(center.getX() - 10, center.getZ() - 4, center.getX() + 10, center.getZ() + 4,
                center.getY(), 5, false);
        c.rects.add(hall);
        Set<Long> skip = new HashSet<>();
        for (int z : new int[] {hall.z1(), hall.z2()}) {
            for (int x = center.getX(); x <= center.getX() + 1; x++) {
                for (int up = 1; up <= 3; up++) {
                    skip.add(new BlockPos(x, hall.floorY() + up, z).asLong());
                }
            }
        }
        c.queueModule(level, hall, skip, new ArrayList<>(), List.of(center.getX()), 6);
        c.expansions = 1;
        return c;
    }

    // ------------------------------------------------------------------ тик

    void tick(ServerLevel level) {
        if (!level.hasChunkAt(center) || !nearPlayer(level)) {
            return;
        }
        long now = level.getGameTime();
        if (nextJobAt == 0) {
            nextJobAt = now + 600;
        }
        if (!queue.isEmpty()) {
            build(level);
            return;
        }
        if (pendingRect != null) {
            finishModule(level);
        }
        if (now % 100 == 0 && everPopulated && alive) {
            checkAlive(level);
        }
        if (alive && now >= nextJobAt) {
            startExpansion(level, now);
        }
    }

    private boolean nearPlayer(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - center.getX();
            double dz = p.getZ() - center.getZ();
            if (dx * dx + dz * dz < 150.0 * 150.0) {
                return true;
            }
        }
        return false;
    }

    private void build(ServerLevel level) {
        Placement last = null;
        for (int i = 0; i < BUILD_PER_TICK && !queue.isEmpty(); i++) {
            Placement p = queue.poll();
            if (!level.hasChunkAt(p.pos())) {
                continue;
            }
            level.setBlock(p.pos(), p.state(), p.flags());
            if (!p.state().isAir()) {
                last = p;
            }
        }
        long now = level.getGameTime();
        if (last != null && now % 4 == 0) {
            level.playSound(null, last.pos(), last.state().getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.9F);
        }
        if (last != null && now % 40 == 0) {
            for (Villager v : tagged(level, 60)) {
                if (level.getRandom().nextInt(3) == 0) {
                    v.getNavigation().moveTo(last.pos().getX(), last.pos().getY(), last.pos().getZ(), 0.6);
                    v.swing(InteractionHand.MAIN_HAND);
                }
            }
        }
    }

    private List<Villager> tagged(ServerLevel level, int radius) {
        return level.getEntitiesOfClass(Villager.class, new AABB(center).inflate(radius),
                v -> v.getTags().contains(Barracks.TAG));
    }

    private void checkAlive(ServerLevel level) {
        if (tagged(level, 150).isEmpty()) {
            alive = false;
            Barracks.markDirty();
            broadcast(level, Component.literal("Барак опустел. Строить больше некому.").withStyle(ChatFormatting.GRAY));
        }
    }

    private void broadcast(ServerLevel level, Component msg) {
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - center.getX();
            double dz = p.getZ() - center.getZ();
            if (dx * dx + dz * dz < 200.0 * 200.0) {
                p.displayClientMessage(msg, true);
            }
        }
    }

    // ------------------------------------------------------------------ расширение

    private void startExpansion(ServerLevel level, long now) {
        RandomSource r = level.getRandom();
        for (int attempt = 0; attempt < 40; attempt++) {
            Rect base = rects.get(r.nextInt(rects.size()));
            boolean tower = expansions > 2 && r.nextInt(5) == 0;
            int along = tower ? 5 : 7 + r.nextInt(5);
            int depth = tower ? 5 : 7 + r.nextInt(7);
            Direction side = Direction.from2DDataValue(r.nextInt(4));
            Rect n = adjacent(base, side, along, depth, tower, r);
            if (overlaps(n) || tooFar(n)) {
                continue;
            }
            rects.add(n);
            Set<Long> skip = new HashSet<>();
            List<BlockPos> carve = new ArrayList<>();
            List<Integer> doorXs = new ArrayList<>();
            doors(base, n, side, skip, carve, doorXs);
            queueModule(level, n, skip, carve, doorXs, tower ? 1 : 3);
            expansions++;
            nextJobAt = now + 20 * 40 + r.nextInt(20 * 40);
            Barracks.markDirty();
            broadcast(level, Component.literal("Барак расширяется: " + (tower ? "башня" : "пристройка") + " №" + expansions)
                    .withStyle(ChatFormatting.GOLD));
            return;
        }
        nextJobAt = now + 20 * 20; // места не нашли, попробуем позже
    }

    /** Новый прямоугольник вплотную к стороне base; общая стенка перекрывается минимум на 4 клетки. */
    private static Rect adjacent(Rect base, Direction side, int along, int depth, boolean tower, RandomSource r) {
        int h = tower ? 9 : 5;
        if (side == Direction.NORTH || side == Direction.SOUTH) {
            int baseW = base.x2() - base.x1() + 1;
            int off = r.nextInt(baseW + along - 7) - (along - 4);
            int x1 = base.x1() + off;
            int x2 = x1 + along - 1;
            if (side == Direction.NORTH) {
                int z2 = base.z1() - 1;
                return new Rect(x1, z2 - depth + 1, x2, z2, base.floorY(), h, tower);
            }
            int z1 = base.z2() + 1;
            return new Rect(x1, z1, x2, z1 + depth - 1, base.floorY(), h, tower);
        }
        int baseD = base.z2() - base.z1() + 1;
        int off = r.nextInt(baseD + along - 7) - (along - 4);
        int z1 = base.z1() + off;
        int z2 = z1 + along - 1;
        if (side == Direction.WEST) {
            int x2 = base.x1() - 1;
            return new Rect(x2 - depth + 1, z1, x2, z2, base.floorY(), h, tower);
        }
        int x1 = base.x2() + 1;
        return new Rect(x1, z1, x1 + depth - 1, z2, base.floorY(), h, tower);
    }

    private boolean overlaps(Rect n) {
        for (Rect o : rects) {
            if (n.x1() <= o.x2() && n.x2() >= o.x1() && n.z1() <= o.z2() && n.z2() >= o.z1()) {
                return true;
            }
        }
        return false;
    }

    private boolean tooFar(Rect n) {
        return Math.abs(n.x1() - center.getX()) > MAX_RADIUS || Math.abs(n.x2() - center.getX()) > MAX_RADIUS
                || Math.abs(n.z1() - center.getZ()) > MAX_RADIUS || Math.abs(n.z2() - center.getZ()) > MAX_RADIUS;
    }

    /** Проём 2x3 в общей стенке: клетки новой стены не строим (skip), в старой стене вырезаем (carve). */
    private static void doors(Rect base, Rect n, Direction side, Set<Long> skip, List<BlockPos> carve, List<Integer> doorXs) {
        int y = base.floorY();
        if (side == Direction.NORTH || side == Direction.SOUTH) {
            int a1 = Math.max(n.x1(), base.x1()) + 1;
            int a2 = Math.min(n.x2(), base.x2()) - 1;
            int m = (a1 + a2) / 2;
            int wallBase = side == Direction.NORTH ? base.z1() : base.z2();
            int wallNew = side == Direction.NORTH ? base.z1() - 1 : base.z2() + 1;
            for (int x = m; x <= m + 1; x++) {
                for (int up = 1; up <= 3; up++) {
                    skip.add(new BlockPos(x, y + up, wallNew).asLong());
                    carve.add(new BlockPos(x, y + up, wallBase));
                }
            }
            doorXs.add(m);
        } else {
            int a1 = Math.max(n.z1(), base.z1()) + 1;
            int a2 = Math.min(n.z2(), base.z2()) - 1;
            int m = (a1 + a2) / 2;
            int wallBase = side == Direction.WEST ? base.x1() : base.x2();
            int wallNew = side == Direction.WEST ? base.x1() - 1 : base.x2() + 1;
            for (int z = m; z <= m + 1; z++) {
                for (int up = 1; up <= 3; up++) {
                    skip.add(new BlockPos(wallNew, y + up, z).asLong());
                    carve.add(new BlockPos(wallBase, y + up, z));
                }
            }
        }
    }

    private void finishModule(ServerLevel level) {
        Rect r = pendingRect;
        pendingRect = null;
        spawnVillagers(level, r, pendingVillagers);
        pendingVillagers = 0;
        everPopulated = true;
        Barracks.markDirty();
    }

    // ------------------------------------------------------------------ генерация блоков

    private void queueModule(ServerLevel level, Rect n, Set<Long> skip, List<BlockPos> carve,
                             List<Integer> doorXs, int villagers) {
        RandomSource r = level.getRandom();
        Palette pal = PALETTES[r.nextInt(PALETTES.length)];
        Block bed = BEDS[r.nextInt(BEDS.length)];
        List<Placement> out = new ArrayList<>();
        int y0 = n.floorY();
        int h = n.height();
        int ladderX = n.x1() + 2;
        int ladderZ = n.z1() + 1;

        for (int x = n.x1(); x <= n.x2(); x++) {
            for (int z = n.z1(); z <= n.z2(); z++) {
                if (!level.hasChunkAt(new BlockPos(x, y0, z))) {
                    continue;
                }
                // фундамент: подсыпаем под пол, пока не упрёмся в твёрдое (до 12 блоков)
                for (int y = y0 - 1; y >= y0 - 12; y--) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty()) {
                        out.add(new Placement(p, pal.foundation().defaultBlockState(), 2));
                    } else {
                        break;
                    }
                }
                // расчистка объёма
                for (int y = y0 + 1; y <= y0 + h + 3; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!level.getBlockState(p).isAir()) {
                        out.add(new Placement(p, Blocks.AIR.defaultBlockState(), 2));
                    }
                }
                out.add(new Placement(new BlockPos(x, y0, z), pal.floor().defaultBlockState(), 2));

                boolean edgeX = x == n.x1() || x == n.x2();
                boolean edgeZ = z == n.z1() || z == n.z2();
                boolean corner = edgeX && edgeZ;
                if (edgeX || edgeZ) {
                    int idx = edgeZ ? x - n.x1() : z - n.z1();
                    for (int up = 1; up <= h; up++) {
                        BlockPos p = new BlockPos(x, y0 + up, z);
                        if (skip.contains(p.asLong())) {
                            continue;
                        }
                        BlockState st;
                        int flags = 2;
                        if (corner) {
                            st = pal.pillar().defaultBlockState();
                        } else if ((up == 2 || (n.tower() && up == 6)) && idx % 3 == 1) {
                            st = Blocks.GLASS_PANE.defaultBlockState();
                            flags = 3;
                        } else {
                            st = pal.wall().defaultBlockState();
                        }
                        out.add(new Placement(p, st, flags));
                    }
                }
                boolean hatch = n.tower() && x == ladderX && z == ladderZ;
                if (!hatch) {
                    out.add(new Placement(new BlockPos(x, y0 + h + 1, z), pal.roof().defaultBlockState(), 2));
                }
                if (n.tower() && (edgeX || edgeZ)) {
                    out.add(new Placement(new BlockPos(x, y0 + h + 2, z), Blocks.COBBLESTONE_WALL.defaultBlockState(), 3));
                }
            }
        }

        // интерьер
        if (n.tower()) {
            for (int up = 1; up <= h; up++) {
                out.add(new Placement(new BlockPos(ladderX, y0 + up, ladderZ),
                        Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), 2));
            }
            out.add(new Placement(new BlockPos((n.x1() + n.x2()) / 2, y0 + h, (n.z1() + n.z2()) / 2),
                    Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2));
        } else {
            int zm = (n.z1() + n.z2()) / 2;
            for (int x = n.x1() + 2; x <= n.x2() - 2; x += 4) {
                out.add(new Placement(new BlockPos(x, y0 + h, zm),
                        Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2));
            }
            int depthZ = n.z2() - n.z1() + 1;
            for (int x = n.x1() + 2; x <= n.x2() - 2; x += 2) {
                if (nearDoor(x, doorXs)) {
                    continue;
                }
                bed(out, bed, x, y0 + 1, n.z1() + 2, Direction.NORTH);
                if (depthZ >= 6) {
                    bed(out, bed, x, y0 + 1, n.z2() - 2, Direction.SOUTH);
                }
            }
            if (depthZ >= 7) {
                out.add(new Placement(new BlockPos(n.x1() + 1, y0 + 1, n.z1() + 3), Blocks.BARREL.defaultBlockState(), 2));
                out.add(new Placement(new BlockPos(n.x2() - 1, y0 + 1, n.z2() - 3), Blocks.CRAFTING_TABLE.defaultBlockState(), 2));
            }
        }

        for (BlockPos p : carve) {
            out.add(new Placement(p, Blocks.AIR.defaultBlockState(), 2));
        }
        out.sort(Comparator.comparingInt((Placement p) -> p.pos().getY())); // стабильно: снизу вверх
        queue.addAll(out);
        pendingRect = n;
        pendingVillagers = villagers;
    }

    private static boolean nearDoor(int x, List<Integer> doorXs) {
        for (int d : doorXs) {
            if (x >= d - 1 && x <= d + 2) {
                return true;
            }
        }
        return false;
    }

    /** Кровать: изголовье у стены, ножки — на клетку внутрь. facing у ножек смотрит в сторону изголовья. */
    private static void bed(List<Placement> out, Block bed, int x, int y, int footZ, Direction towardHead) {
        BlockPos foot = new BlockPos(x, y, footZ);
        BlockPos head = foot.relative(towardHead);
        BlockState base = bed.defaultBlockState().setValue(BedBlock.FACING, towardHead);
        out.add(new Placement(foot, base.setValue(BedBlock.PART, BedPart.FOOT), 2));
        out.add(new Placement(head, base.setValue(BedBlock.PART, BedPart.HEAD), 2));
    }

    // ------------------------------------------------------------------ жители

    private void spawnVillagers(ServerLevel level, Rect r, int count) {
        RandomSource rnd = level.getRandom();
        for (int i = 0; i < count; i++) {
            double x = r.x1() + 2 + rnd.nextInt(Math.max(1, r.x2() - r.x1() - 3)) + 0.5;
            double z = r.z1() + 2 + rnd.nextInt(Math.max(1, r.z2() - r.z1() - 3)) + 0.5;
            Villager v = Spawns.spawn(level, EntityType.VILLAGER, x, r.floorY() + 1, z);
            if (v == null) {
                continue;
            }
            v.addTag(Barracks.TAG);
            v.setCustomName(Component.literal(nextName(rnd)).withStyle(ChatFormatting.GOLD));
            v.setCustomNameVisible(true);
            v.setVillagerData(v.getVillagerData().setProfession(PROFESSIONS[rnd.nextInt(PROFESSIONS.length)]));
            v.setVillagerXp(10);
        }
    }

    private String nextName(RandomSource rnd) {
        nameCounter++;
        String name = RANKS[rnd.nextInt(RANKS.length)] + " " + NICKS[rnd.nextInt(NICKS.length)];
        return nameCounter > 40 ? name + " №" + nameCounter : name;
    }

    // ------------------------------------------------------------------ сохранение

    JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("x", center.getX());
        o.addProperty("y", center.getY());
        o.addProperty("z", center.getZ());
        o.addProperty("alive", alive);
        o.addProperty("expansions", expansions);
        o.addProperty("names", nameCounter);
        JsonArray arr = new JsonArray();
        for (Rect r : rects) {
            JsonArray a = new JsonArray();
            a.add(r.x1());
            a.add(r.z1());
            a.add(r.x2());
            a.add(r.z2());
            a.add(r.floorY());
            a.add(r.height());
            a.add(r.tower() ? 1 : 0);
            arr.add(a);
        }
        o.add("rects", arr);
        return o;
    }

    static Colony fromJson(JsonObject o) {
        Colony c = new Colony(new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt()));
        c.alive = o.get("alive").getAsBoolean();
        c.expansions = o.get("expansions").getAsInt();
        c.nameCounter = o.get("names").getAsInt();
        c.everPopulated = true;
        for (JsonElement e : o.getAsJsonArray("rects")) {
            JsonArray a = e.getAsJsonArray();
            c.rects.add(new Rect(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), a.get(3).getAsInt(),
                    a.get(4).getAsInt(), a.get(5).getAsInt(), a.get(6).getAsInt() == 1));
        }
        return c;
    }
}

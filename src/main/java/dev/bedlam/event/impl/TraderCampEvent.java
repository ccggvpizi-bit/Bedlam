package dev.bedlam.event.impl;

import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.util.Spawns;
import dev.bedlam.util.Titles;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 2. Торговый табор: рядом с игроком вырастает лагерь из трёх палаток с торговцами,
 * костром и ламами. По окончании лагерь исчезает, а местность возвращается как была.
 */
public class TraderCampEvent extends BedlamEvent {
    private static final Block[] WOOL = {
            Blocks.RED_WOOL, Blocks.WHITE_WOOL, Blocks.ORANGE_WOOL,
            Blocks.YELLOW_WOOL, Blocks.BLUE_WOOL, Blocks.GREEN_WOOL, Blocks.PURPLE_WOOL};

    private final Map<BlockPos, BlockState> backup = new LinkedHashMap<>();
    private final List<Entity> spawned = new ArrayList<>();
    private final Set<BlockPos> structure = new HashSet<>();
    private ServerLevel level;
    private BlockPos center;
    private boolean wrath;
    private int endAge = 20 * 60 * 6;
    private int now;

    @Override
    public Component title() {
        return Component.literal("ТОРГОВЫЙ ТАБОР").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Рядом встали палатки. Несите золото.").withStyle(ChatFormatting.YELLOW);
    }

    @Override
    public int durationTicks() {
        return endAge;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        level = ctx.level();
        List<ServerPlayer> players = ctx.players();
        ServerPlayer anchor = players.get(ctx.random().nextInt(players.size()));
        for (int i = 0; i < 25 && center == null; i++) {
            BlockPos p = Spawns.surfaceAround(level, anchor.blockPosition(), 25, 40);
            if (p != null && isFlat(p)) {
                center = p;
            }
        }
        if (center == null) {
            return false;
        }
        build(ctx.random());
        for (BlockPos pos : backup.keySet()) {
            if (isStructureBlock(level.getBlockState(pos))) {
                structure.add(pos);
            }
        }
        Component msg = Component.literal("Табор разбит в точке %d %d %d".formatted(
                center.getX(), center.getY(), center.getZ())).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : players) {
            p.sendSystemMessage(msg);
        }
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        now = age;
    }

    private static boolean isStructureBlock(BlockState s) {
        return s.is(BlockTags.WOOL) || s.is(Blocks.CAMPFIRE) || s.is(Blocks.HAY_BLOCK)
                || s.is(Blocks.BARREL) || s.is(Blocks.OAK_FENCE) || s.is(Blocks.LANTERN);
    }

    // ------------------------------------------------------------------ триггеры (см. Triggers)

    /** Игрок сломал блок: если это часть лагеря — табор приходит в ярость. */
    public void onBlockBroken(ServerPlayer player, BlockPos pos) {
        if (!wrath && structure.contains(pos)) {
            provoke(player);
        }
    }

    /** Игрок ударил торговца или ламу. */
    public void onEntityHurt(ServerPlayer attacker, LivingEntity victim) {
        if (!wrath && spawned.contains(victim)) {
            provoke(attacker);
        }
    }

    private void provoke(ServerPlayer culprit) {
        if (wrath || level == null) {
            return;
        }
        wrath = true;
        endAge = now + 20 * 150; // лагерь воюет ещё 2.5 минуты
        for (Entity e : new ArrayList<>(spawned)) {
            if (e instanceof WanderingTrader t && t.isAlive()) {
                double x = t.getX();
                double y = t.getY();
                double z = t.getZ();
                Spawns.puff(level, x, y, z);
                t.discard();
                spawned.remove(e);
                Vindicator v = Spawns.spawn(level, EntityType.VINDICATOR, x, y, z);
                if (v != null) {
                    v.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                    v.setCustomName(Component.literal("Разъярённый торговец").withStyle(ChatFormatting.RED));
                    v.setTarget(culprit);
                    spawned.add(v);
                }
            } else if (e instanceof Mob m && m.isAlive() && m.getType() == EntityType.TRADER_LLAMA) {
                m.setTarget(culprit);
            }
        }
        for (int i = 0; i < 4; i++) {
            Pillager p = Spawns.spawn(level, EntityType.PILLAGER,
                    center.getX() + 0.5 + (i - 1.5) * 2, center.getY(), center.getZ() + 3.5);
            if (p != null) {
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
                p.setCustomName(Component.literal("Стрелок табора").withStyle(ChatFormatting.RED));
                p.setTarget(culprit);
                spawned.add(p);
            }
        }
        Evoker elder = Spawns.spawn(level, EntityType.EVOKER, center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
        if (elder != null) {
            elder.setCustomName(Component.literal("Старейшина табора").withStyle(ChatFormatting.DARK_RED));
            elder.setCustomNameVisible(true);
            elder.setTarget(culprit);
            spawned.add(elder);
        }
        Titles.announce(new EventContext(culprit.server).players(),
                Component.literal("ТАБОР В ЯРОСТИ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                Component.literal(culprit.getName().getString() + " разозлил торговцев!").withStyle(ChatFormatting.RED));
    }

    @Override
    public void onEnd(EventContext ctx) {
        if (level == null) {
            return;
        }
        for (Entity e : spawned) {
            if (e.isAlive()) {
                Spawns.puff(level, e.getX(), e.getY(), e.getZ());
                e.discard();
            }
        }
        for (Map.Entry<BlockPos, BlockState> e : backup.entrySet()) {
            level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS);
        }
        backup.clear();
        for (ServerPlayer p : ctx.players()) {
            p.sendSystemMessage(Component.literal("Табор свернулся и уехал.").withStyle(ChatFormatting.GRAY));
        }
    }

    // ------------------------------------------------------------------ поиск места

    /** Ровное место: 9 контрольных точек по краям лагеря, перепад до 2 блоков, без воды/деревьев. */
    private boolean isFlat(BlockPos c) {
        for (int dx = -9; dx <= 9; dx += 9) {
            for (int dz = -9; dz <= 9; dz += 9) {
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                if (!level.hasChunkAt(new BlockPos(x, c.getY(), z))) {
                    return false;
                }
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(h - c.getY()) > 2) {
                    return false;
                }
                BlockPos ground = new BlockPos(x, h - 1, z);
                if (!level.getFluidState(ground).isEmpty()) {
                    return false;
                }
                BlockState s = level.getBlockState(ground);
                if (s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || !s.isFaceSturdy(level, ground, Direction.UP)) {
                    return false;
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ стройка

    private void build(RandomSource r) {
        tent(center.offset(-8, 0, 0), true, wool(r), wool(r));
        tent(center.offset(8, 0, 0), true, wool(r), wool(r));
        tent(center.offset(0, 0, -8), false, wool(r), wool(r));

        // площадка и костёр
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                BlockPos col = center.offset(dx, 0, dz);
                for (int y = 0; y <= 3; y++) {
                    place(col.above(y), Blocks.AIR.defaultBlockState());
                }
                support(col);
                if (dx * dx + dz * dz <= 12) {
                    place(col.below(), Blocks.COARSE_DIRT.defaultBlockState());
                }
            }
        }
        place(center, Blocks.CAMPFIRE.defaultBlockState());
        place(center.offset(2, 0, 0), Blocks.HAY_BLOCK.defaultBlockState());
        place(center.offset(-2, 0, 0), Blocks.HAY_BLOCK.defaultBlockState());
        place(center.offset(0, 0, 2), Blocks.HAY_BLOCK.defaultBlockState());
        place(center.offset(3, 0, -2), Blocks.BARREL.defaultBlockState());
        place(center.offset(-3, 0, -2), Blocks.OAK_FENCE.defaultBlockState());
        place(center.offset(-3, 1, -2), Blocks.LANTERN.defaultBlockState());

        // жители
        trader(center.offset(-8, 0, 0), "Шумный Борис", TraderCampTrades.foodAndFrogs());
        trader(center.offset(8, 0, 0), "Одноглазая Мэгги", TraderCampTrades.adventure());
        trader(center.offset(0, 0, -8), "Лорд Золотой Кошель", TraderCampTrades.riches());

        // ламы у костра
        for (int sx : new int[] {-3, 3}) {
            Entity llama = Spawns.spawn(level, EntityType.TRADER_LLAMA,
                    center.getX() + sx + 0.5, center.getY(), center.getZ() + 3.5);
            if (llama != null) {
                spawned.add(llama);
            }
        }
    }

    /** A-образная палатка 7x5, торцы открыты как входы. */
    private void tent(BlockPos origin, boolean alongX, Block a, Block b) {
        for (int l = -3; l <= 3; l++) {
            Block wool = Math.floorMod(l, 2) == 0 ? a : b;
            for (int w = -2; w <= 2; w++) {
                BlockPos col = alongX ? origin.offset(l, 0, w) : origin.offset(w, 0, l);
                for (int y = 0; y <= 4; y++) {
                    place(col.above(y), Blocks.AIR.defaultBlockState());
                }
                support(col);
                int aw = Math.abs(w);
                if (aw == 2) {
                    place(col, wool.defaultBlockState());
                    place(col.above(), wool.defaultBlockState());
                } else if (aw == 1) {
                    place(col.above(2), wool.defaultBlockState());
                    place(col, Blocks.RED_CARPET.defaultBlockState());
                } else {
                    place(col.above(3), wool.defaultBlockState());
                    place(col, Blocks.RED_CARPET.defaultBlockState());
                }
            }
        }
    }

    private void trader(BlockPos pos, String name, List<MerchantOffer> offers) {
        WanderingTrader t = Spawns.spawn(level, EntityType.WANDERING_TRADER,
                pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (t == null) {
            return;
        }
        t.getOffers().clear();
        t.getOffers().addAll(offers);
        t.setDespawnDelay(durationTicks() + 200);
        t.setCustomName(Component.literal(name).withStyle(ChatFormatting.GOLD));
        t.setCustomNameVisible(true);
        t.restrictTo(center, 14);
        spawned.add(t);
    }

    private static Block wool(RandomSource r) {
        return WOOL[r.nextInt(WOOL.length)];
    }

    private void place(BlockPos pos, BlockState state) {
        backup.putIfAbsent(pos.immutable(), level.getBlockState(pos));
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    /** Подсыпает землю под пол, если рельеф ниже. */
    private void support(BlockPos floorPos) {
        for (int i = 1; i <= 3; i++) {
            BlockPos below = floorPos.below(i);
            if (level.getBlockState(below).canBeReplaced()) {
                place(below, Blocks.DIRT.defaultBlockState());
            } else {
                break;
            }
        }
    }
}

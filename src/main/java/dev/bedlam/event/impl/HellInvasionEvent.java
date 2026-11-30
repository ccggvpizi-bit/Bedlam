package dev.bedlam.event.impl;

import dev.bedlam.entity.Demon;
import dev.bedlam.event.BedlamEvent;
import dev.bedlam.event.EventContext;
import dev.bedlam.registry.ModEntities;
import dev.bedlam.util.Spawns;
import dev.bedlam.util.Titles;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Адское вторжение: огромный портал (внутри 7x12) вырастает перед игроком, земля вокруг превращается в
 * адский камень с синим огнём, из портала волнами выходят демоны: бесы, палачи, инфернала и, наконец, Владыка.
 * Когда всё заканчивается, демоны уходят, портал гаснет, местность возвращается как была.
 */
public class HellInvasionEvent extends BedlamEvent {
    private static final int HALF_W = 3;      // внутри 7 блоков в ширину
    private static final int HEIGHT = 12;     // внутри 12 блоков в высоту
    private static final int MAX_ALIVE = 24;

    private static final String[] IMP_NAMES = {"Бесёнок Шмыг", "Угольок", "Хвостик", "Сажа", "Искорка", "Пепелок"};
    private static final String[] BRUTE_NAMES = {"Грох Палач", "Кровавый Борис", "Топор Бездны", "Мясник Ад-Иваныч"};
    private static final String[] CASTER_NAMES = {"Малфазар", "Пепельный Маг", "Инфернал Зиновий", "Сера Матвеевна"};

    private final Map<BlockPos, BlockState> backup = new LinkedHashMap<>();
    private final List<Demon> demons = new ArrayList<>();
    private ServerLevel level;
    private BlockPos base;        // центр нижней рамы
    private Direction.Axis axis;  // вдоль какой оси идёт плоскость портала
    private Direction facing;     // куда смотрит портал (в сторону игрока)
    private boolean lordSpawned;

    @Override
    public Component title() {
        return Component.literal("АДСКОЕ ВТОРЖЕНИЕ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
    }

    @Override
    public Component subtitle() {
        return Component.literal("Врата открыты. Оттуда кто-то лезет.").withStyle(ChatFormatting.RED);
    }

    @Override
    public int durationTicks() {
        return 20 * 100;
    }

    @Override
    public boolean onStart(EventContext ctx) {
        level = ctx.level();
        List<ServerPlayer> players = ctx.players();
        ServerPlayer anchor = players.get(ctx.random().nextInt(players.size()));
        for (int i = 0; i < 15 && base == null; i++) {
            BlockPos p = Spawns.surfaceAround(level, anchor.blockPosition(), 32, 46);
            if (p != null && level.getFluidState(p.below()).isEmpty()) {
                base = p;
            }
        }
        if (base == null) {
            return false;
        }
        double dx = anchor.getX() - base.getX();
        double dz = anchor.getZ() - base.getZ();
        if (Math.abs(dz) >= Math.abs(dx)) {
            axis = Direction.Axis.X;
            facing = dz >= 0 ? Direction.SOUTH : Direction.NORTH;
        } else {
            axis = Direction.Axis.Z;
            facing = dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        buildPortal(ctx.random());
        level.setWeatherParameters(0, durationTicks() + 400, true, true);
        Component msg = Component.literal("Врата в ад открылись в точке %d %d %d".formatted(
                base.getX(), base.getY(), base.getZ())).withStyle(ChatFormatting.DARK_RED);
        for (ServerPlayer p : players) {
            p.sendSystemMessage(msg);
        }
        wave(ctx.random(), 4, 0, 0);
        return true;
    }

    @Override
    public void onTick(EventContext ctx, int age) {
        RandomSource r = ctx.random();
        BlockPos mid = base.above(HEIGHT / 2);
        if (age % 60 == 0) {
            level.playSound(null, mid, SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT, 4.0F, 0.6F);
        }
        level.sendParticles(ParticleTypes.PORTAL, mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5, 30, 3.0, 5.0, 3.0, 0.6);
        if (age % 4 == 0) {
            level.sendParticles(ParticleTypes.LAVA, base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5, 3, 4.0, 0.5, 4.0, 0.0);
        }

        demons.removeIf(d -> !d.isAlive());
        if (age > 0 && age % 160 == 0 && demons.size() < MAX_ALIVE && age < durationTicks() - 300) {
            wave(r, 3, age >= 320 && r.nextInt(2) == 0 ? 1 : 0, age >= 480 && r.nextInt(5) < 2 ? 1 : 0);
        }
        if (!lordSpawned && age >= 20 * 45) {
            lordSpawned = true;
            spawnDemon(Demon.LORD, "ВЛАДЫКА БЕЗДНЫ");
            Titles.announce(ctx.players(),
                    Component.literal("ВЛАДЫКА БЕЗДНЫ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.literal("Он вышел из портала").withStyle(ChatFormatting.RED));
        }
    }

    @Override
    public void onEnd(EventContext ctx) {
        if (level == null) {
            return;
        }
        for (Demon d : demons) {
            if (d.isAlive()) {
                level.sendParticles(ParticleTypes.FLAME, d.getX(), d.getY() + 1, d.getZ(), 25, 0.4, 0.8, 0.4, 0.05);
                d.discard();
            }
        }
        demons.clear();
        for (Map.Entry<BlockPos, BlockState> e : backup.entrySet()) {
            level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS);
        }
        backup.clear();
        level.setWeatherParameters(6000, 0, false, false);
    }

    // ------------------------------------------------------------------ демоны

    private void wave(RandomSource r, int imps, int brutes, int casters) {
        for (int i = 0; i < imps; i++) {
            spawnDemon(Demon.IMP, IMP_NAMES[r.nextInt(IMP_NAMES.length)]);
        }
        for (int i = 0; i < brutes; i++) {
            spawnDemon(Demon.BRUTE, BRUTE_NAMES[r.nextInt(BRUTE_NAMES.length)]);
        }
        for (int i = 0; i < casters; i++) {
            spawnDemon(Demon.CASTER, CASTER_NAMES[r.nextInt(CASTER_NAMES.length)]);
        }
    }

    private void spawnDemon(int variant, String name) {
        RandomSource r = level.getRandom();
        double along = (r.nextDouble() - 0.5) * 2 * (HALF_W - 0.5);
        double x = base.getX() + 0.5 + (axis == Direction.Axis.X ? along : 0) + facing.getStepX() * 1.5;
        double z = base.getZ() + 0.5 + (axis == Direction.Axis.Z ? along : 0) + facing.getStepZ() * 1.5;
        Demon d = Spawns.spawn(level, ModEntities.DEMON, x, base.getY() + 1, z);
        if (d == null) {
            return;
        }
        d.setup(variant, name);
        d.setDeltaMovement(facing.getStepX() * 0.45, 0.3, facing.getStepZ() * 0.45); // выпрыгивает из портала
        d.hurtMarked = true;
        demons.add(d);
        level.sendParticles(ParticleTypes.FLAME, x, base.getY() + 1.5, z, 15, 0.4, 0.8, 0.4, 0.05);
    }

    // ------------------------------------------------------------------ портал

    private BlockPos at(int along, int up, int depth) {
        int x = base.getX() + (axis == Direction.Axis.X ? along : 0) + facing.getStepX() * depth;
        int z = base.getZ() + (axis == Direction.Axis.Z ? along : 0) + facing.getStepZ() * depth;
        return new BlockPos(x, base.getY() + up, z);
    }

    private void place(BlockPos pos, BlockState state) {
        backup.putIfAbsent(pos.immutable(), level.getBlockState(pos));
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    private void buildPortal(RandomSource r) {
        // 1. расчистить объём перед и вокруг портала
        for (int a = -HALF_W - 4; a <= HALF_W + 4; a++) {
            for (int depth = -3; depth <= 9; depth++) {
                for (int up = 0; up <= HEIGHT + 3; up++) {
                    BlockPos p = at(a, up, depth);
                    if (!level.getBlockState(p).isAir()) {
                        place(p, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        // 2. адская земля: диск радиуса 12 вокруг основания
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                if (dx * dx + dz * dz > 144) {
                    continue;
                }
                BlockPos ground = base.offset(dx, -1, dz);
                if (!level.hasChunkAt(ground)) {
                    continue;
                }
                double x = r.nextDouble();
                BlockState s;
                if (x < 0.62) s = Blocks.NETHERRACK.defaultBlockState();
                else if (x < 0.80) s = Blocks.MAGMA_BLOCK.defaultBlockState();
                else if (x < 0.92) s = Blocks.SOUL_SAND.defaultBlockState();
                else s = Blocks.BLACKSTONE.defaultBlockState();
                place(ground, s);
                // синий огонь на душевом песке (не распространяется)
                if (s.is(Blocks.SOUL_SAND) && level.getBlockState(ground.above()).isAir() && r.nextInt(2) == 0) {
                    place(ground.above(), Blocks.SOUL_FIRE.defaultBlockState());
                }
            }
        }
        // 3. рама из обсидиана (местами плачущего) и сам портал
        for (int a = -HALF_W - 1; a <= HALF_W + 1; a++) {
            for (int up = 0; up <= HEIGHT + 1; up++) {
                boolean frame = a == -HALF_W - 1 || a == HALF_W + 1 || up == 0 || up == HEIGHT + 1;
                BlockPos p = at(a, up, 0);
                if (frame) {
                    place(p, (r.nextInt(5) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState());
                } else {
                    place(p, Blocks.NETHER_PORTAL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, axis));
                }
            }
        }
        // 4. светильники по краям
        for (int side : new int[] {-HALF_W - 2, HALF_W + 2}) {
            place(at(side, 0, 0), Blocks.GLOWSTONE.defaultBlockState());
            place(at(side, HEIGHT + 1, 0), Blocks.GLOWSTONE.defaultBlockState());
        }
    }
}

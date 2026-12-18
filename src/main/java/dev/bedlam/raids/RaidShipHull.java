package dev.bedlam.raids;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class RaidShipHull {
    static final BlockPos CARGO = new BlockPos(0, 1, -7);
    static final BlockPos ENGINE = new BlockPos(0, -2, 0);
    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    private final RaidShipType type;

    private RaidShipHull(RaidShipType type) {
        this.type = type;
    }

    static Map<BlockPos, BlockState> build(RaidShipType type) {
        RaidShipHull hull = new RaidShipHull(type);
        if (type == RaidShipType.PIRATE) hull.buildDeck();
        switch (type) {
            case PIRATE -> hull.buildPirate();
            case COURIER -> hull.buildCourier();
            case ARASAKA -> { return new Kurogane().build(); }
        }
        hull.put(CARGO.getX(), CARGO.getY(), CARGO.getZ(), Blocks.CHEST);
        hull.put(ENGINE.getX(), ENGINE.getY(), ENGINE.getZ(), type.engine());
        AeroDrive.install(hull.blocks, type);
        return hull.blocks;
    }

    private void buildDeck() {
        int length = type.lengthRadius;
        for (int z = -length; z <= length; z++) {
            int width = Math.max(0, type.beam - Math.max(0, Math.abs(z) - length + type.beam));
            for (int x = -width; x <= width; x++) {
                put(x, 0, z, Math.abs(x) == width ? type.trim : type.deck);
                if (Math.abs(x) >= Math.max(0, width - 1) || Math.abs(z) >= length - 2) {
                    put(x, -1, z, type.hull);
                }
                if (Math.abs(x) <= Math.max(0, width - 1)) put(x, -2, z, type.hull);
                if (Math.abs(x) <= Math.max(0, width - 2)) put(x, -3, z, type.frame);
            }
            if (width > 1) {
                for (int sign : new int[]{-1, 1}) {
                    Block railing = type == RaidShipType.PIRATE ? Blocks.DARK_OAK_FENCE : Blocks.IRON_BARS;
                    put(sign * width, 1, z, z % 4 == 0 ? type.frame : railing);
                    if (z % 4 == 0) put(sign * width, 2, z, Blocks.SOUL_LANTERN);
                }
            }
        }
        for (int z = -10; z <= -5; z++) {
            for (int x = -2; x <= 2; x++) {
                put(x, 4, z, type.frame);
                if (Math.abs(x) == 2) {
                    for (int y = 1; y < 4; y++) put(x, y, z, y == 2 ? Blocks.TINTED_GLASS : type.hull);
                }
            }
        }
    }

    private void buildPirate() {
        for (int z : new int[]{-3, 5}) {
            int height = z < 0 ? 11 : 9;
            column(0, 1, height, z, type.frame);
            for (int y = height - 5; y <= height - 1; y++) {
                int width = y == height - 5 || y == height - 1 ? 2 : 3;
                for (int x = -width; x <= width; x++) {
                    int curve = y == height - 3 && Math.abs(x) < 3 ? 1 : 0;
                    put(x, y, z + curve, Math.abs(x) == width || y == height - 3 ? type.trim : type.accent);
                }
                put(0, y, z, type.frame);
            }
            put(1, height, z, type.trim);
            put(2, height, z, type.trim);
        }
        put(0, 1, type.lengthRadius, Blocks.LANTERN);
    }

    private void buildCourier() {
        // Swept blade hull with a long beak, enclosed stern and two ribbed membrane fans.
        for (int z = -18; z <= 22; z++) {
            int w = z < -12 ? 2 : Math.max(0, 4 - Math.max(0, z - 3) / 4);
            for (int x = -w; x <= w; x++) {
                put(x, 0, z, Math.abs(x) == w ? type.frame : type.deck);
                put(x, -1, z, type.hull);
                if (Math.abs(x) < w) put(x, -2, z, type.trim);
                if (z > 7 && Math.abs(x) < w) put(x, 1, z, Blocks.SMOOTH_QUARTZ);
            }
            if (z > 5 && z % 4 == 0) put(0, 2, z, Blocks.SEA_LANTERN);
        }
        cabin(-12, -5, 3, Blocks.PURPUR_PILLAR, Blocks.MAGENTA_STAINED_GLASS);
        for (int sign : new int[]{-1, 1}) {
            for (int i = 0; i <= 11; i++) {
                int x = sign * (3 + i);
                int back = -14 - i / 2;
                int front = 5 - i - i * i / 14;
                int rise = 1 + i / 4;
                for (int z = back; z <= front; z++) {
                    boolean spar = z == front || z == back || i % 4 == 0;
                    put(x, rise, z, spar ? type.trim : type.accent);
                    if (i % 4 == 0) put(x, rise - 1, z, type.frame);
                }
                put(x, rise, back - 1, Blocks.SEA_LANTERN);
            }
            for (int i = 0; i <= 7; i++) {
                put(sign * 2, 1 + i, -3 - i, type.frame);
                put(sign * 2, 2 + i, -3 - i, type.trim);
                for (int z = -11; z < -3 - i; z++) put(sign * 2, 1 + i, z, type.accent);
            }
        }
        column(0, 1, 4, 3, Blocks.AMETHYST_BLOCK);
        put(0, 5, 3, Blocks.SEA_LANTERN);
    }

    private void cabin(int start, int end, int width, Block frame, Block window) {
        for (int z = start; z <= end; z++) {
            for (int x = -width; x <= width; x++) {
                put(x, 4, z, frame);
                if (Math.abs(x) == width || z == start) {
                    column(x, 1, 3, z, frame);
                    if (z % 3 != 0) put(x, 2, z, window);
                }
            }
        }
    }

    private void column(int x, int fromY, int toY, int z, Block block) {
        for (int y = fromY; y <= toY; y++) put(x, y, z, block);
    }

    private void put(int x, int y, int z, Block block) {
        blocks.put(new BlockPos(x, y, z), block.defaultBlockState());
    }
}

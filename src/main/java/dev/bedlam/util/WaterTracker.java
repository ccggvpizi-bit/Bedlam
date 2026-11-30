package dev.bedlam.util;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Запоминает источники воды, созданные ударами водяных элементалей, чтобы потом их убрать. */
public final class WaterTracker {
    private static final LongArrayList POSITIONS = new LongArrayList();

    private WaterTracker() {}

    public static void add(BlockPos pos) {
        POSITIONS.add(pos.asLong());
    }

    public static int size() {
        return POSITIONS.size();
    }

    /** Убирает до max запомненных блоков воды (с конца). Возвращает, сколько обработано. */
    public static int drain(ServerLevel level, int max) {
        int n = 0;
        while (!POSITIONS.isEmpty() && n < max) {
            BlockPos p = BlockPos.of(POSITIONS.removeLong(POSITIONS.size() - 1));
            if (level.hasChunkAt(p) && level.getBlockState(p).is(Blocks.WATER)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            n++;
        }
        return n;
    }
}

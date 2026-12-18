package dev.bedlam;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/** Plot chunks share the parent dimension and emit ordinary NeoForge load events. */
public final class StaticTerrain {
    private StaticTerrain() {}

    public static boolean reserved(ServerLevel level, int chunkX, int chunkZ) {
        return ModList.get().isLoaded("sable") && Plots.contains(level, chunkX, chunkZ);
    }

    // Keep optional API linkage out of the vanilla generation path.
    private static class Plots {
        static boolean contains(ServerLevel level, int x, int z) {
            var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
            return container != null && container.inBounds(x, z);
        }
    }
}

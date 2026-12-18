package dev.bedlam.animations.mixin;

import dev.bedlam.StaticTerrain;
import dev.bedlam.world.QuarryManager;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = QuarryManager.class, remap = false)
abstract class QuarryManagerTerrainMixin {
    // Skip only Bedlam's listener. Never cancel the shared NeoForge event.
    @Inject(method = "lambda$init$3", at = @At("HEAD"), cancellable = true, require = 1)
    private static void bedlam$terrainOnly(ChunkEvent.Load event, CallbackInfo ci) {
        if (event.getLevel() instanceof ServerLevel level) {
            var pos = event.getChunk().getPos();
            if (StaticTerrain.reserved(level, pos.x, pos.z)) ci.cancel();
        }
    }

    // Manual whole-structure queues bypass the load listener.
    @Inject(method = "buildQuarryChunk", at = @At("HEAD"), cancellable = true, require = 1)
    private static void bedlam$checkDestination(ServerLevel level,
            @org.spongepowered.asm.mixin.injection.Coerce Object plan, int x, int z, CallbackInfo ci) {
        if (StaticTerrain.reserved(level, x, z)) ci.cancel();
    }
}

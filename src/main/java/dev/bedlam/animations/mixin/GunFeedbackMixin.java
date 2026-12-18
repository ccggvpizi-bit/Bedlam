package dev.bedlam.animations.mixin;

import dev.bedlam.animations.GunMotion;
import dev.bedlam.codex.BedlamNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BedlamNetworking.class, remap = false)
abstract class GunFeedbackMixin {
    @Inject(method = "sendGunFeedback", at = @At("TAIL"))
    private static void bedlamAnimations$broadcast(ServerPlayer player, float recoil,
                                                   int reloadLeft, int reloadTotal, CallbackInfo ci) {
        int visualRecoil = recoil > 0 ? Math.max(1, Math.round(100 * recoil)) : 0;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new GunMotion(player.getId(), visualRecoil, reloadLeft, reloadTotal));
    }
}

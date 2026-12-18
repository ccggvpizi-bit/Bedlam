package dev.bedlam.animations.mixin;

import dev.bedlam.animations.client.HeldItemPoses;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void bedlamAnimations$pose(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                       float age, float yaw, float pitch, CallbackInfo ci) {
        // PlayerRenderer.renderHand calls setupAnim with age 0 for the first-person skin.
        if (age == 0F || !(entity instanceof AbstractClientPlayer player)) return;
        PlayerModel<?> model = (PlayerModel<?>) (Object) this;
        HeldItemPoses.apply(model, player, age);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
    }
}

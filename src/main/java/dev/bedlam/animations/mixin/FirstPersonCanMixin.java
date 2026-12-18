package dev.bedlam.animations.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.bedlam.animations.BedlamAnimations;
import dev.bedlam.animations.client.CanTab;
import dev.bedlam.animations.client.HeldItemPoses;
import dev.bedlam.item.ModItems;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemInHandRenderer.class)
abstract class FirstPersonCanMixin {
    @Shadow
    private void renderPlayerArm(PoseStack poses, MultiBufferSource buffers, int light,
                                 float equip, float swing, HumanoidArm arm) {
        throw new AssertionError();
    }

    @Shadow
    public abstract void renderItem(LivingEntity owner, ItemStack stack, ItemDisplayContext display,
                                    boolean leftHand, PoseStack poses, MultiBufferSource buffers, int light);

    @WrapMethod(method = "renderArmWithItem")
    private void bedlamAnimations$firstPerson(AbstractClientPlayer player, float partial, float pitch,
                                              InteractionHand hand, float swing, ItemStack stack, float equip,
                                              PoseStack poses, MultiBufferSource buffers, int light,
                                              Operation<Void> original) {
        if (!player.isScoping() && player.isUsingItem() && player.getUseItem().is(ModItems.MONSTER_CAN)) {
            if (hand == player.getUsedItemHand() && stack.is(ModItems.MONSTER_CAN)) {
                bedlamAnimations$renderCan(player, hand, stack, partial, equip, poses, buffers, light);
                return;
            }
            if (hand != player.getUsedItemHand() && stack.isEmpty()) return;
        }
        original.call(player, partial, pitch, hand, swing, stack, equip, poses, buffers, light);
    }

    @Unique
    private void bedlamAnimations$renderCan(AbstractClientPlayer player, InteractionHand hand, ItemStack stack,
                                           float partial, float equip, PoseStack poses,
                                           MultiBufferSource buffers, int light) {
        float tick = HeldItemPoses.elapsedUse(player, partial);
        float lower = HeldItemPoses.lower(tick, stack.getUseDuration(player));
        float inspect = HeldItemPoses.smooth(tick / 5F) * (1F - lower);
        float sip = HeldItemPoses.lift(tick) * (1F - lower);
        float pop = HeldItemPoses.pulse(tick, BedlamAnimations.OPEN_TICK, 1.4F);
        float gulp = Mth.sin((tick - BedlamAnimations.LIFT_TICK) * 1.55F) * sip;
        HumanoidArm arm = HeldItemPoses.useArm(player);
        boolean left = arm == HumanoidArm.LEFT;
        float sign = left ? -1F : 1F;

        poses.pushPose();
        try {
            // Both the grip and the can inherit this transform, including the drinking tilt.
            poses.translate(sign * (0.56F - 0.25F * inspect - 0.13F * sip),
                    -0.52F - 0.6F * equip + 0.14F * inspect + 0.16F * sip + 0.012F * gulp,
                    -0.72F - 0.08F * inspect + 0.12F * sip);
            poses.mulPose(Axis.XP.rotationDegrees(-24F * inspect + 58F * sip - 4F * pop + 2F * gulp));
            poses.mulPose(Axis.YP.rotationDegrees(sign * (8F * inspect - 4F * sip)));
            poses.mulPose(Axis.ZP.rotationDegrees(sign * (5F * inspect + 3F * pop)));
            if (!player.isInvisible()) {
                bedlamAnimations$arms(player, hand, arm, sign, tick, pop, poses, buffers, light);
            }
            ItemDisplayContext display = left
                    ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            CanTab.renderOpened(stack, tick, () -> renderItem(player, stack, display, left, poses, buffers, light));
        } finally {
            poses.popPose();
        }
    }

    @Unique
    private void bedlamAnimations$arms(AbstractClientPlayer player, InteractionHand hand, HumanoidArm arm,
                                       float sign, float tick, float pop, PoseStack poses,
                                       MultiBufferSource buffers, int light) {
        poses.pushPose();
        try {
            poses.translate(-sign * 0.56F, 0.47F, 0.72F);
            renderPlayerArm(poses, buffers, light, 0F, 0F, arm);
        } finally {
            poses.popPose();
        }

        InteractionHand other = hand == InteractionHand.MAIN_HAND
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        float reach = HeldItemPoses.reach(tick);
        if (reach <= 0F || !player.getItemInHand(other).isEmpty()) return;

        poses.pushPose();
        try {
            poses.translate(sign * (0.56F + 0.05F * reach),
                    0.02F + 0.77F * reach + 0.055F * pop, 0.71F - 0.05F * reach);
            renderPlayerArm(poses, buffers, light, 0F, 0F, arm.getOpposite());
        } finally {
            poses.popPose();
        }
    }
}

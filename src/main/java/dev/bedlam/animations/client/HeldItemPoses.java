package dev.bedlam.animations.client;

import dev.bedlam.animations.BedlamAnimations;
import dev.bedlam.client.SignatureItemModels;
import dev.bedlam.item.ModItems;
import dev.bedlam.weapon.WeaponItem;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

public final class HeldItemPoses {
    private HeldItemPoses() {}

    public static void apply(PlayerModel<?> model, AbstractClientPlayer player, float age) {
        if (player.isSwimming() || player.isFallFlying() || player.isSleeping() || player.isSpectator()) return;

        float partial = Mth.clamp(age - player.tickCount, 0F, 1F);
        if (player.isUsingItem() && player.getUseItem().is(ModItems.MONSTER_CAN)) {
            drink(model, player, elapsedUse(player, partial));
            return;
        }
        if (player.isUsingItem()) return;

        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof WeaponItem && model.attackTime <= 0F) {
            weapon(model, player, age);
            return;
        }
        if (model.attackTime > 0F) return;

        carry(arm(model, player.getMainArm()), main);
        carry(arm(model, player.getMainArm().getOpposite()), player.getOffhandItem());
    }

    public static float elapsedUse(AbstractClientPlayer player, float partial) {
        return Math.max(0F, player.getTicksUsingItem() + partial);
    }

    public static HumanoidArm useArm(AbstractClientPlayer player) {
        return player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    private static void drink(PlayerModel<?> model, AbstractClientPlayer player, float tick) {
        HumanoidArm side = useArm(player);
        float sign = side == HumanoidArm.RIGHT ? 1F : -1F;
        float open = smooth(tick / BedlamAnimations.OPEN_TICK);
        float lift = lift(tick);
        int duration = player.getUseItem().getUseDuration(player);
        float lower = lower(tick, duration);
        float sip = lift * (1F - lower);
        float pop = pulse(tick, BedlamAnimations.OPEN_TICK, 1.5F);
        float gulp = Mth.sin((tick - BedlamAnimations.LIFT_TICK) * 1.55F) * sip;
        ModelPart holding = arm(model, side);
        holding.xRot = Mth.lerp(lower, -0.5F - 0.85F * open - 0.93F * lift
                - 0.15F * pop + 0.045F * gulp, holding.xRot - 0.22F);
        holding.yRot = sign * (-0.31F * open + 0.12F * pop) * (1F - lower);
        holding.zRot = sign * (0.13F * open + 0.12F * sip);
        model.head.xRot -= 0.16F * sip + 0.025F * gulp;
        model.hat.copyFrom(model.head);

        InteractionHand freeHand = player.getUsedItemHand() == InteractionHand.MAIN_HAND
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (player.getItemInHand(freeHand).isEmpty()) {
            ModelPart support = arm(model, side.getOpposite());
            float reach = reach(tick);
            support.xRot = Mth.lerp(reach, support.xRot, -1.55F - 0.22F * pop);
            support.yRot = Mth.lerp(reach, support.yRot, 0.68F * sign);
            support.zRot = Mth.lerp(reach, support.zRot, 0.17F * sign);
        }
    }

    private static void weapon(PlayerModel<?> model, AbstractClientPlayer player, float age) {
        HumanoidArm side = player.getMainArm();
        float sign = side == HumanoidArm.RIGHT ? 1F : -1F;
        float recoil = GunPoses.recoil(player, age);
        float reload = GunPoses.reload(player, age);
        float pitch = Mth.clamp(model.head.xRot, -0.95F, 0.85F);
        float yaw = Mth.clamp(model.head.yRot, -0.65F, 0.65F);
        ModelPart trigger = arm(model, side);
        trigger.xRot = -1.46F + pitch - recoil + 0.76F * reload;
        trigger.yRot = yaw - sign * (0.16F + 0.30F * reload);
        trigger.zRot = sign * (0.12F + 0.29F * reload);
        if (player.getOffhandItem().isEmpty()) {
            ModelPart support = arm(model, side.getOpposite());
            support.xRot = -1.36F + pitch - 0.65F * recoil + 0.62F * reload;
            support.yRot = yaw + sign * (0.48F + 0.19F * reload);
            support.zRot = -sign * 0.14F * reload;
        }
    }

    private static void carry(ModelPart arm, ItemStack stack) {
        if (!stack.isEmpty() && SignatureItemModels.get(stack.getItem()) != null) {
            arm.xRot = arm.xRot * 0.55F - 0.26F;
        }
    }

    private static ModelPart arm(PlayerModel<?> model, HumanoidArm arm) {
        return arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
    }

    public static float lift(float tick) {
        return smooth((tick - BedlamAnimations.LIFT_TICK) / BedlamAnimations.LIFT_TICKS);
    }

    public static float lower(float tick, int duration) {
        return smooth((tick - (duration - BedlamAnimations.LOWER_TICKS)) / BedlamAnimations.LOWER_TICKS);
    }

    public static float reach(float tick) {
        return smooth(tick / (BedlamAnimations.OPEN_TICK - 2F))
                * (1F - smooth((tick - BedlamAnimations.OPEN_TICK) / 4F));
    }

    public static float smooth(float fraction) {
        float t = Mth.clamp(fraction, 0F, 1F);
        return t * t * (3F - 2F * t);
    }

    public static float pulse(float tick, float center, float width) {
        return 1F - smooth(Math.abs(tick - center) / width);
    }
}

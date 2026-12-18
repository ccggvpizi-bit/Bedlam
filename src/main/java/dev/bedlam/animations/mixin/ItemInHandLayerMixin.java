package dev.bedlam.animations.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.bedlam.animations.client.CanTab;
import dev.bedlam.animations.client.HeldItemPoses;
import dev.bedlam.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
    @WrapMethod(method = "renderArmWithItem")
    private void bedlamAnimations$pullTab(LivingEntity entity, ItemStack stack, ItemDisplayContext display,
                                          HumanoidArm arm, PoseStack poses, MultiBufferSource buffers,
                                          int light, Operation<Void> original) {
        if (!(entity instanceof AbstractClientPlayer player) || !stack.is(ModItems.MONSTER_CAN)
                || !player.isUsingItem() || !player.getUseItem().is(ModItems.MONSTER_CAN)
                || HeldItemPoses.useArm(player) != arm) {
            original.call(entity, stack, display, arm, poses, buffers, light);
            return;
        }

        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float tick = HeldItemPoses.elapsedUse(player, partial);
        CanTab.renderOpened(stack, tick, () -> original.call(entity, stack, display, arm, poses, buffers, light));
    }
}

package dev.bedlam.animations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bedlam.animations.client.CanTab;
import dev.bedlam.client.SignatureItemRenderer;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SignatureItemRenderer.class)
abstract class SignatureCanLidMixin {
    @WrapOperation(method = "renderByItem", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void bedlamAnimations$renderLid(ModelPart shell, PoseStack poses, VertexConsumer vertices,
                                           int light, int overlay, int color, Operation<Void> original) {
        original.call(shell, poses, vertices, light, overlay, color);
        if (shell.hasChild("pull_tab") && shell.hasChild("top_lip")) {
            CanTab.renderOpenLid(shell, poses, vertices, light, overlay, color);
        }
    }
}

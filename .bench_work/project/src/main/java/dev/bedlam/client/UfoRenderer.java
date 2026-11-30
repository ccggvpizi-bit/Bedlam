package dev.bedlam.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.bedlam.Bedlam;
import dev.bedlam.entity.Ufo;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class UfoRenderer extends MobRenderer<Ufo, UfoModel> {
    private static final ResourceLocation ABDUCTOR = Bedlam.id("textures/entity/ufo_abductor.png");
    private static final ResourceLocation SHOOTER = Bedlam.id("textures/entity/ufo_shooter.png");

    public UfoRenderer(EntityRendererProvider.Context context) {
        super(context, new UfoModel(context.bakeLayer(UfoModel.LAYER)), 0.0F);
    }

    @Override
    protected void scale(Ufo entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(2.4F, 2.4F, 2.4F);
    }

    @Override
    public ResourceLocation getTextureLocation(Ufo entity) {
        return entity.isShooter() ? SHOOTER : ABDUCTOR;
    }
}

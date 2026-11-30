package dev.bedlam.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.bedlam.Bedlam;
import dev.bedlam.entity.WaterElemental;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Водяной элементаль: гуманоидная модель, увеличенная на 20%, синяя водяная текстура. */
public class WaterElementalRenderer extends HumanoidMobRenderer<WaterElemental, HumanoidModel<WaterElemental>> {
    private static final ResourceLocation TEXTURE = Bedlam.id("textures/entity/water_elemental.png");

    public WaterElementalRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
    }

    @Override
    protected void scale(WaterElemental entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.2F, 1.2F, 1.2F);
    }

    @Override
    public ResourceLocation getTextureLocation(WaterElemental entity) {
        return TEXTURE;
    }
}

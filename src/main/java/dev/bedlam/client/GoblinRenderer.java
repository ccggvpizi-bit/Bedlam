package dev.bedlam.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.bedlam.Bedlam;
import dev.bedlam.entity.Goblin;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Гоблин = ванильная гуманоидная модель (как у зомби), уменьшенная до 60% + своя текстура 64x64. */
public class GoblinRenderer extends HumanoidMobRenderer<Goblin, HumanoidModel<Goblin>> {
    private static final ResourceLocation TEXTURE = Bedlam.id("textures/entity/goblin.png");

    public GoblinRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.3F);
    }

    @Override
    protected void scale(Goblin goblin, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.6F, 0.6F, 0.6F);
    }

    @Override
    public ResourceLocation getTextureLocation(Goblin entity) {
        return TEXTURE;
    }
}

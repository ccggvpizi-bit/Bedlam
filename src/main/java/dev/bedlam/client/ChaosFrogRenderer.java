package dev.bedlam.client;

import dev.bedlam.Bedlam;
import dev.bedlam.entity.ChaosFrog;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class ChaosFrogRenderer extends MobRenderer<ChaosFrog, ChaosFrogModel> {
    private static final ResourceLocation TEXTURE = Bedlam.id("textures/entity/chaos_frog.png");

    public ChaosFrogRenderer(EntityRendererProvider.Context context) {
        super(context, new ChaosFrogModel(context.bakeLayer(ChaosFrogModel.LAYER)), 0.4F);
    }

    @Override
    public ResourceLocation getTextureLocation(ChaosFrog entity) {
        return TEXTURE;
    }
}

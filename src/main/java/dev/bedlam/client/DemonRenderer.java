package dev.bedlam.client;

import dev.bedlam.Bedlam;
import dev.bedlam.entity.Demon;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Размер задаётся атрибутом scale (виден и хитбоксу), здесь только текстура по виду демона. */
public class DemonRenderer extends HumanoidMobRenderer<Demon, DemonModel> {
    private static final ResourceLocation[] TEXTURES = {
            Bedlam.id("textures/entity/demon_imp.png"),
            Bedlam.id("textures/entity/demon_brute.png"),
            Bedlam.id("textures/entity/demon_caster.png"),
            Bedlam.id("textures/entity/demon_lord.png")};

    public DemonRenderer(EntityRendererProvider.Context context) {
        super(context, new DemonModel(context.bakeLayer(DemonModel.LAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(Demon entity) {
        int v = Math.max(0, Math.min(TEXTURES.length - 1, entity.variant()));
        return TEXTURES[v];
    }
}

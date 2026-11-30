package dev.bedlam.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.bedlam.Bedlam;
import dev.bedlam.entity.LivingBlock;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Рисует настоящий блок (0.7 размера) + глазки, ручки и ножки отдельной моделью. Имя рисует ванильный код. */
public class LivingBlockRenderer extends EntityRenderer<LivingBlock> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Bedlam.id("living_block"), "main");
    private static final ResourceLocation TEXTURE = Bedlam.id("textures/entity/living_block.png");

    private final ModelPart limbs;
    private final ModelPart legLeft;
    private final ModelPart legRight;
    private final ModelPart armLeft;
    private final ModelPart armRight;
    private final BlockRenderDispatcher blockRenderer;

    public LivingBlockRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.limbs = context.bakeLayer(LAYER);
        this.legLeft = limbs.getChild("leg_left");
        this.legRight = limbs.getChild("leg_right");
        this.armLeft = limbs.getChild("arm_left");
        this.armRight = limbs.getChild("arm_right");
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.4F;
    }

    /** Модель 16x16: ножки (низ), ручки (по бокам блока), глаза (на передней грани). Перед — -Z. */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("leg_left",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
                PartPose.offset(2.5F, 19.0F, 0.0F));
        root.addOrReplaceChild("leg_right",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
                PartPose.offset(-2.5F, 19.0F, 0.0F));
        root.addOrReplaceChild("arm_left",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F),
                PartPose.offset(6.6F, 11.0F, 0.0F));
        root.addOrReplaceChild("arm_right",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F),
                PartPose.offset(-6.6F, 11.0F, 0.0F));
        root.addOrReplaceChild("eye_left",
                CubeListBuilder.create().texOffs(0, 8).addBox(-1.0F, -1.0F, -0.5F, 2.0F, 2.0F, 1.0F),
                PartPose.offset(2.0F, 11.0F, -5.9F));
        root.addOrReplaceChild("eye_right",
                CubeListBuilder.create().texOffs(0, 8).addBox(-1.0F, -1.0F, -0.5F, 2.0F, 2.0F, 1.0F),
                PartPose.offset(-2.0F, 11.0F, -5.9F));
        return LayerDefinition.create(mesh, 16, 16);
    }

    @Override
    public ResourceLocation getTextureLocation(LivingBlock entity) {
        return TEXTURE;
    }

    @Override
    public void render(LivingBlock entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight); // имя над головой

        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));

        // ручки, ножки, глаза (стандартное преобразование из пространства модели)
        poseStack.pushPose();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        float pos = entity.walkAnimation.position(partialTick);
        float speed = Math.min(1.0F, entity.walkAnimation.speed(partialTick));
        float swing = Mth.cos(pos * 0.6662F) * 1.4F * speed;
        this.legLeft.xRot = swing;
        this.legRight.xRot = -swing;
        if (entity.isHostile()) {
            this.armLeft.xRot = -1.5F; // злой: руки вперёд
            this.armRight.xRot = -1.5F;
        } else {
            this.armLeft.xRot = -swing;
            this.armRight.xRot = swing;
        }
        this.limbs.render(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                packedLight, OverlayTexture.NO_OVERLAY, -1);
        poseStack.popPose();

        // сам блок
        poseStack.pushPose();
        poseStack.translate(-0.35, 0.3, -0.35);
        poseStack.scale(0.7F, 0.7F, 0.7F);
        this.blockRenderer.renderSingleBlock(entity.blockState(), poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        poseStack.popPose();
    }
}

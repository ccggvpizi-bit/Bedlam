package dev.bedlam.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bedlam.Bedlam;
import dev.bedlam.entity.ChaosFrog;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Простая коробочная лягушка (текстура 64x32). Перед мордой — -Z. */
public class ChaosFrogModel extends EntityModel<ChaosFrog> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Bedlam.id("chaos_frog"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart hindLeft;
    private final ModelPart hindRight;
    private final ModelPart frontLeft;
    private final ModelPart frontRight;

    public ChaosFrogModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.hindLeft = root.getChild("hind_left");
        this.hindRight = root.getChild("hind_right");
        this.frontLeft = root.getChild("front_left");
        this.frontRight = root.getChild("front_right");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();

        parts.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -4.0F, -5.0F, 8.0F, 5.0F, 10.0F),
                PartPose.offset(0.0F, 20.0F, 1.0F));

        PartDefinition head = parts.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 15).addBox(-3.5F, -2.5F, -5.0F, 7.0F, 3.0F, 5.0F),
                PartPose.offset(0.0F, 17.5F, -4.0F));
        head.addOrReplaceChild("eye_left",
                CubeListBuilder.create().texOffs(0, 23).addBox(1.5F, -4.5F, -4.5F, 2.0F, 2.0F, 2.0F),
                PartPose.ZERO);
        head.addOrReplaceChild("eye_right",
                CubeListBuilder.create().texOffs(0, 23).addBox(-3.5F, -4.5F, -4.5F, 2.0F, 2.0F, 2.0F),
                PartPose.ZERO);

        parts.addOrReplaceChild("hind_left",
                CubeListBuilder.create().texOffs(30, 15).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 3.0F, 4.0F),
                PartPose.offset(4.0F, 21.0F, 5.0F));
        parts.addOrReplaceChild("hind_right",
                CubeListBuilder.create().texOffs(30, 15).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 3.0F, 4.0F),
                PartPose.offset(-4.0F, 21.0F, 5.0F));
        parts.addOrReplaceChild("front_left",
                CubeListBuilder.create().texOffs(30, 23).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 3.0F, 2.0F),
                PartPose.offset(3.5F, 21.0F, -3.0F));
        parts.addOrReplaceChild("front_right",
                CubeListBuilder.create().texOffs(30, 23).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 3.0F, 2.0F),
                PartPose.offset(-3.5F, 21.0F, -3.0F));

        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(ChaosFrog entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.head.yRot = netHeadYaw * ((float) Math.PI / 180.0F);
        this.head.xRot = headPitch * ((float) Math.PI / 180.0F);
        float swing = Mth.cos(limbSwing * 0.8F) * 1.2F * limbSwingAmount;
        this.hindLeft.xRot = swing;
        this.hindRight.xRot = -swing;
        this.frontLeft.xRot = -swing;
        this.frontRight.xRot = swing;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer,
                               int packedLight, int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}

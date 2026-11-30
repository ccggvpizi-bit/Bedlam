package dev.bedlam.client;

import dev.bedlam.Bedlam;
import dev.bedlam.entity.Demon;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Гуманоид + рога на голове и крылья на спине. Текстура 64x64 (рога (0,32), крылья (16,32)). */
public class DemonModel extends HumanoidModel<Demon> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Bedlam.id("demon"), "main");

    public DemonModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.getChild("head");
        head.addOrReplaceChild("horn_left",
                CubeListBuilder.create().texOffs(0, 32).addBox(-1.0F, -4.0F, -1.0F, 2.0F, 4.0F, 2.0F),
                PartPose.offsetAndRotation(3.0F, -7.5F, -1.0F, 0.0F, 0.0F, 0.35F));
        head.addOrReplaceChild("horn_right",
                CubeListBuilder.create().texOffs(0, 32).addBox(-1.0F, -4.0F, -1.0F, 2.0F, 4.0F, 2.0F),
                PartPose.offsetAndRotation(-3.0F, -7.5F, -1.0F, 0.0F, 0.0F, -0.35F));

        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("wing_left",
                CubeListBuilder.create().texOffs(16, 32).addBox(0.0F, 0.0F, 0.0F, 1.0F, 10.0F, 8.0F),
                PartPose.offsetAndRotation(2.0F, 1.0F, 2.0F, 0.0F, 0.6F, 0.2F));
        body.addOrReplaceChild("wing_right",
                CubeListBuilder.create().texOffs(16, 32).addBox(-1.0F, 0.0F, 0.0F, 1.0F, 10.0F, 8.0F),
                PartPose.offsetAndRotation(-2.0F, 1.0F, 2.0F, 0.0F, -0.6F, -0.2F));
        return LayerDefinition.create(mesh, 64, 64);
    }
}

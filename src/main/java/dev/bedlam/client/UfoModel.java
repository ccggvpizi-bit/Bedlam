package dev.bedlam.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bedlam.Bedlam;
import dev.bedlam.entity.Ufo;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Тарелка: диск, купол, нижняя плита и 8 огней по ободу. Вся модель медленно вращается. Текстура 128x64. */
public class UfoModel extends EntityModel<Ufo> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Bedlam.id("ufo"), "main");

    private final ModelPart root;
    private final ModelPart spinner;

    public UfoModel(ModelPart root) {
        this.root = root;
        this.spinner = root.getChild("spinner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition spinner = mesh.getRoot().addOrReplaceChild("spinner", CubeListBuilder.create(), PartPose.ZERO);

        spinner.addOrReplaceChild("disc",
                CubeListBuilder.create().texOffs(0, 0).addBox(-12.0F, -2.0F, -12.0F, 24.0F, 4.0F, 24.0F),
                PartPose.offset(0.0F, 20.0F, 0.0F));
        spinner.addOrReplaceChild("dome",
                CubeListBuilder.create().texOffs(0, 30).addBox(-6.0F, -5.0F, -6.0F, 12.0F, 5.0F, 12.0F),
                PartPose.offset(0.0F, 18.0F, 0.0F));
        spinner.addOrReplaceChild("plate",
                CubeListBuilder.create().texOffs(50, 30).addBox(-7.0F, 0.0F, -7.0F, 14.0F, 2.0F, 14.0F),
                PartPose.offset(0.0F, 22.0F, 0.0F));

        float r = 12.0F;
        float d = 8.5F;
        float[][] lights = {{r, 0}, {-r, 0}, {0, r}, {0, -r}, {d, d}, {-d, d}, {d, -d}, {-d, -d}};
        for (int i = 0; i < lights.length; i++) {
            spinner.addOrReplaceChild("light_" + i,
                    CubeListBuilder.create().texOffs(0, 50).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F),
                    PartPose.offset(lights[i][0], 20.0F, lights[i][1]));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(Ufo entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.spinner.yRot = ageInTicks * 0.12F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer,
                               int packedLight, int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}

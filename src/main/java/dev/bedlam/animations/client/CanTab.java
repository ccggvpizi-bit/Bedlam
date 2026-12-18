package dev.bedlam.animations.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bedlam.animations.BedlamAnimations;
import dev.bedlam.client.SignatureItemModels;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public final class CanTab {
    private static final ModelPart OPEN_LID = buildOpenLid();

    private CanTab() {}

    public static void renderOpened(ItemStack stack, float tick, Runnable render) {
        ModelPart shell = SignatureItemModels.get(stack.getItem()).solid();
        ModelPart tab = shell.getChild("pull_tab");
        ModelPart lid = shell.getChild("top_lip");
        var closed = tab.storePose();
        boolean lidVisible = lid.visible;
        try {
            float open = HeldItemPoses.smooth((tick - BedlamAnimations.OPEN_TICK + 1F) / 2F);
            float angle = -1.32F * open;
            float hingeY = -6.22F;
            float hingeZ = 0.83F;
            tab.xRot += angle;
            tab.y += hingeY * (1F - Mth.cos(angle)) + hingeZ * Mth.sin(angle);
            tab.z += hingeZ * (1F - Mth.cos(angle)) - hingeY * Mth.sin(angle);
            if (tick >= BedlamAnimations.OPEN_TICK) lid.visible = false;
            render.run();
        } finally {
            tab.loadPose(closed);
            lid.visible = lidVisible;
        }
    }

    public static void renderOpenLid(ModelPart shell, PoseStack poses, VertexConsumer vertices,
                                     int light, int overlay, int color) {
        if (shell.getChild("top_lip").visible) return;
        OPEN_LID.getChild("rim").render(poses, vertices, light, overlay, color);
        OPEN_LID.getChild("inside").render(poses, vertices, light, overlay, 0xFF171819);
    }

    private static ModelPart buildOpenLid() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("rim", CubeListBuilder.create().texOffs(34, 34)
                .addBox(-2.6F, -6.1F, -2.6F, 5.2F, 0.6F, 0.65F)
                .addBox(-2.6F, -6.1F, -0.3F, 5.2F, 0.6F, 2.9F)
                .addBox(-2.6F, -6.1F, -1.95F, 1.7F, 0.6F, 1.65F)
                .addBox(0.9F, -6.1F, -1.95F, 1.7F, 0.6F, 1.65F), PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("inside", CubeListBuilder.create().texOffs(34, 34)
                .addBox(-0.9F, -5.75F, -1.95F, 1.8F, 0.1F, 1.65F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128).bakeRoot();
    }
}

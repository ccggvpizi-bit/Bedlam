package dev.bedlam.raids;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;

final class InterceptorRenderer extends EntityRenderer<Interceptor> {
    private final net.minecraft.client.renderer.block.BlockRenderDispatcher blocks;
    InterceptorRenderer(EntityRendererProvider.Context ctx){super(ctx);blocks=ctx.getBlockRenderDispatcher();}
    @Override public ResourceLocation getTextureLocation(Interceptor entity){return TextureAtlas.LOCATION_BLOCKS;}
    @Override public void render(Interceptor e,float yaw,float dt,PoseStack pose,MultiBufferSource buffers,int light){
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.XP.rotationDegrees(e.getXRot()));
        pose.translate(-.5,0,-.5);
        blocks.renderSingleBlock(CarrierParts.PARTS.get("interceptor").defaultBlockState(),pose,buffers,light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}


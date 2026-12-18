package dev.bedlam.raids;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class CarrierRenderer implements BlockEntityRenderer<CarrierMachine> {
    final BlockRenderDispatcher models;
    CarrierRenderer(BlockEntityRendererProvider.Context context){models=context.getBlockRenderDispatcher();}
    private void part(PoseStack pose,MultiBufferSource out,String id,float x,float y,float z,float w,float h,float d,int light,int overlay){
        pose.pushPose();
        pose.translate(x,y,z);
        pose.scale(w,h,d);
        pose.translate(-.5,-.5,-.5);
        models.renderSingleBlock(CarrierParts.PARTS.get(id).defaultBlockState(),pose,out,light,overlay);
        pose.popPose();
    }
    @Override public boolean shouldRenderOffScreen(CarrierMachine machine){return machine.hoseLength>0 || machine.burn>0;}
    @Override public int getViewDistance(){return 144;}
    @Override public void render(CarrierMachine m,float dt,PoseStack pose,MultiBufferSource out,int light,int overlay){
        if(m.getLevel()==null)return;
        if(m.cargo!=null){
            if(m.sample.isEmpty())return;
            pose.pushPose();
            pose.translate(.5, .94, .55);
            pose.scale(.86f,.86f,.86f);
            net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(m.sample,
                    net.minecraft.world.item.ItemDisplayContext.FIXED,light,overlay,pose,out,m.getLevel(),0);
            pose.popPose();
            return;
        }
        long tick=m.getLevel().getGameTime();
        float t=m.active?(tick%3600)+dt:0;
        int glow=m.active?0xf000f0:light;
        pose.pushPose();
        pose.translate(.5,.5,.5);
        if(m.turret()){
            pose.mulPose(Axis.YP.rotation(m.aim));
            pose.mulPose(Axis.XP.rotation(m.elevation));
            pose.translate(0,0,-.25*Math.max(0,1-(tick-m.shot+dt)/8));
            part(pose,out,"turret_head",0,0,0,1,1,1,light,overlay);
        }else if(m.reactor()){
            if(m.hoseLength>0){
                float len=m.hoseLength+2;
                part(pose,out,"armor",0,-4-len/2,0,.28f,len,.28f,light,overlay);
                for(int y=0;y<len;y+=5)part(pose,out,"stripe",0,-4-y,0,.37f,.25f,.37f,light,overlay);
                part(pose,out,"vent",0,-4-len,0,.7f,1,.7f,light,overlay);
            }
            part(pose,out,"plasma",0,0,0,.54f,2.7f,.54f,glow,overlay);
            for(int j=0;j<4;j++){
                pose.pushPose();
                pose.translate(0,(j-1.5)*.57,0);
                pose.mulPose(Axis.YP.rotationDegrees(t*(j%2==0?2:-2)));
                pose.mulPose(Axis.XP.rotationDegrees(j%2==0?13:-13));
                for(int i=0;i<12;i++){
                    pose.mulPose(Axis.YP.rotationDegrees(30));
                    part(pose,out,i%3==0?"plasma":"armor",0,0,1.08f,.57f,.13f,.19f,i%3==0?glow:light,overlay);
                }
                pose.popPose();
            }
        }else{
            var facing=m.getBlockState().getValue(BlockStateProperties.FACING);
            pose.mulPose((facing==net.minecraft.core.Direction.DOWN?Axis.ZP:Axis.YP).rotation(m.vector));
            pose.mulPose(facing.getRotation());
            // Fixed throat and flared, gimballed petals.
            for(int i=0;i<16;i++){
                pose.mulPose(Axis.YP.rotationDegrees(22.5f));
                part(pose,out,"armor",0,.83f,.62f,.26f,.7f,.17f,light,overlay);
                part(pose,out,"rim",0,1.34f,.78f,.31f,.42f,.19f,light,overlay);
                part(pose,out,"plasma",0,1.51f,.69f,.28f,.07f,.07f,glow,overlay);
            }
            if(m.burn>.01f){
                float reach=2.7f+m.burn*7+.18f*(float)Math.sin(t*.85);
                var stream=out.getBuffer(net.minecraft.client.renderer.RenderType.lightning());
                plume(pose,stream,.55f,reach,.64f,25,97,245,145);
                plume(pose,stream,.51f,reach*.79f,.43f,37,220,255,215);
                plume(pose,stream,.5f,reach*.56f,.25f,200,248,255,245);
            }
        }
        pose.popPose();
    }

    private static void plume(PoseStack pose,com.mojang.blaze3d.vertex.VertexConsumer stream,
                              float start,float length,float width,int r,int g,int b,int alpha){
        var mat=pose.last().pose();
        for(int i=0;i<16;i++){
            double a=i*Math.PI/8, next=(i+1)*Math.PI/8;
            float x=width*(float)Math.cos(a),z=width*(float)Math.sin(a);
            float nx=width*(float)Math.cos(next),nz=width*(float)Math.sin(next);
            stream.addVertex(mat,x,start,z).setColor(r,g,b,alpha);
            stream.addVertex(mat,x*.09f,start+length,z*.09f).setColor(r,g,b,0);
            stream.addVertex(mat,nx*.09f,start+length,nz*.09f).setColor(r,g,b,0);
            stream.addVertex(mat,nx,start,nz).setColor(r,g,b,alpha);
        }
    }
}

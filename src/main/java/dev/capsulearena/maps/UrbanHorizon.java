package dev.capsulearena.maps;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Low-detail, view-only city blocks beyond the playable streets. No chunk or entity tickets. */
final class UrbanHorizon {
    static ResourceLocation texture(String period){
        return ResourceLocation.fromNamespaceAndPath(ArenaMaps.ID,"textures/block/far_"+period+".png");
    }
    private static final ResourceLocation DAY=texture("day"),NIGHT=texture("night");
    static void vertex(VertexConsumer out,PoseStack.Pose m,float x,float y,float z,int color,float u,float v){
        out.addVertex(m,x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
           .setLight(LightTexture.FULL_BRIGHT).setNormal(m,0,1,0);
    }
    static void side(VertexConsumer out,PoseStack.Pose m,float x,float z,float X,float Z,float top,int c){
        float v=1-(top-72)/48;
        vertex(out,m,x,72,z,c,0,1);vertex(out,m,X,72,Z,c,1,1);
        vertex(out,m,X,top,Z,c,1,v);vertex(out,m,x,top,z,c,0,v);
    }
    static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var mc=Minecraft.getInstance();if(mc.level==null)return;
        var site=ArenaMaps.current(mc.level);
        if(site!=Site.TOKYO&&site!=Site.BURN)return;
        boolean night=site==Site.BURN;
        var p=event.getCamera().getPosition();
        var stack=event.getPoseStack();var buffers=mc.renderBuffers().bufferSource();
        RenderType layer=RenderType.entityCutoutNoCull(night?NIGHT:DAY);
        var out=buffers.getBuffer(layer);
        stack.pushPose();stack.translate(-p.x,-p.y,-p.z);
        for(int axis=0;axis<=1;axis++)for(int sign:new int[]{-1,1})for(int row=0;row<2;row++){
            int range=night?(axis==0?73:49):59;
            for(int i=-6;i<=6;i++){
                int code=Math.floorMod(i*149+row*179+sign*13+axis*137+i*i*43,197);
                int offset=sign*(range+16+row*18+code%7);
                float x=axis==0?offset:i*13+row*6,z=axis==0?i*13+row*6:offset;
                int w=4+code%3,h=5+code%4;
                float y=86+code%19+row*10;
                int c=night?0xffacb6dc:row==0?0xffbec9db:0xffa1bddc;
                int shade=night?0xff8d9fc0:0xff93a9c2;
                var m=stack.last();
                side(out,m,x-w,z-h,x+w,z-h,y,c);side(out,m,x+w,z+h,x-w,z+h,y,c);
                side(out,m,x-w,z+h,x-w,z-h,y,shade);side(out,m,x+w,z-h,x+w,z+h,y,shade);
                vertex(out,m,x-w,y,z-h,shade,0,0);vertex(out,m,x+w,y,z-h,shade,1,0);
                vertex(out,m,x+w,y,z+h,shade,1,.015f);vertex(out,m,x-w,y,z+h,shade,0,.015f);
            }
        }
        stack.popPose();buffers.endBatch(layer);
    }
}

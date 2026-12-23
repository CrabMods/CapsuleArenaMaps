package dev.capsulearena.maps;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static java.lang.Math.*;

/** Warm cores and cooling, drifting soot occupy the space above each active incident.
 * Emission is evaluated from the shared world clock. No persistent particles or tick entities. */
final class FirePlumes {
    private static final ResourceLocation THERMAL=ResourceLocation.fromNamespaceAndPath(ArenaMaps.ID,"textures/block/thermal.png");
    private static void corner(VertexConsumer out,PoseStack.Pose pose,float x,float y,int color,float u,float v){
        out.addVertex(pose,x,y,0).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,0,1);
    }
    static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();var level=mc.level;
        if(level==null||ArenaMaps.current(level)!=Site.BURN)return;
        var camera=event.getCamera();var p=camera.getPosition();
        var pose=event.getPoseStack();var buffers=mc.renderBuffers().bufferSource();
        var layer=RenderType.entityTranslucentEmissive(THERMAL,false);var out=buffers.getBuffer(layer);
        double now=(level.getGameTime()%96000)+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(int i=0;i<FieldPlan.FIRES.length;i++){
            var fire=FieldPlan.FIRES[i];var station=FieldPlan.STATIONS[i%3];
            var center=new BlockPos(fire[0],81,fire[1]);
            if(!level.hasChunkAt(center)||level.getBlockState(new BlockPos(station[0],Site.FLOOR+FieldPlan.STATE_Y,station[1])).is(Blocks.WAXED_OXIDIZED_CUT_COPPER))continue;
            double x=center.getX()+.5-p.x,z=center.getZ()+.5-p.z;
            boolean major=i==1||i==6||i==8||i==10;
            double height=major?26:10+i%4;
            int count=major?68:36;
            // Distinct rising eddies. Depth testing keeps the back side of a block screened.
            for(int j=0;j<count;j++){
                double seed=i*31+j*17.937;
                double age=(now/(major?80:48)+j*.6180339+i*.29)%1;
                double arc=age*3.7+seed,spread=(major?2.8:1.6)*(.4+age)*(.85+.15*cos(seed));
                double dx=cos(arc)*spread+age*age*height*.21,dz=sin(arc)*spread;
                if(hypot(x+dx,z+dz)<1.7)continue;
                double y=81+age*height;
                int rgb=age<.15?0xffe377:age<.32?0xff8525:age<.5?0xf44312:age<.65?0x98251b:age<.79?0x592834:0x282231;
                float w=(float)((major?3.3:1.65)*(1.12+.18*sin(seed+age*10)+.48*age));
                float h=w*(age<.55?1.45f:1.1f);
                int rgba=((int)(min(1,(1-age)*4)*(age<.64?238:197))<<24)|rgb;
                pose.pushPose();
                pose.translate(x+dx,y-p.y,z+dz);pose.mulPose(camera.rotation());
                var a=pose.last();
                corner(out,a,-w,-h,rgba,0,1);corner(out,a,w,-h,rgba,1,1);
                corner(out,a,w,h,rgba,1,0);corner(out,a,-w,h,rgba,0,0);
                pose.popPose();
            }
        }
        buffers.endBatch(layer);
    }
}

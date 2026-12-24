package dev.capsulearena.maps;

import dev.capsulearena.arena.client.ArenaRoomClient;
import dev.capsulearena.arena.client.ArenaRoomSetupScreen;
import dev.capsulearena.arena.client.SkyportScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;

/** Optional map selector in the existing pre-room screen. Transport is a normal server command. */
final class MapClient {
    private static final String[] OPTIONS={"ring","port","pass","leave","tokyo","burn","canyon","sky"};
    private record Frame(int x,int y,float scale) {
        static Frame of(Screen s){
            if(s instanceof ArenaRoomSetupScreen setup){
                // Imported room settings: the two rows of buttons stand above the dialog.
                var window=Minecraft.getInstance().getWindow();
                var v=dev.capsulearena.hud.SourceUiPanel.fit(window.getWidth()/window.getGuiScale(),window.getHeight()/window.getGuiScale());
                double top=v.y()+setup.panel().dialog().root().y()*v.scale();
                float f=(float)Math.min(1,Math.min((s.width-8)/412d,(top-34*v.scale())/40));
                return new Frame(Math.round((s.width-412*f)/2),(int)Math.floor(top-4*v.scale()-108*f),f);
            }
            float f=Math.min((s.width-8f)/412,(s.height-8f)/274);
            if(f>=1)f=Math.max(1,(float)Math.floor(f*2)/2);
            return new Frame(Math.round((s.width-412*f)/2),Math.round((s.height-274*f)/2),f);
        }
        int locate(double u,double v){
            double a=(u-x)/scale-12,b=(v-y)/scale;
            if(a<0||a>=388||b<68||b>=108||a%97>=94||b>=87&&b<89)return -1;
            return (int)(a/97)+(b<87?4:0);
        }
    }
    static void register(net.neoforged.bus.api.IEventBus modBus){
        modBus.addListener(MapClient::renderers);
        modBus.addListener(MapClient::colors);
        modBus.addListener(MapClient::skies);
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(MapClient::render);
        bus.addListener(MapClient::click);
        bus.addListener(MapClient::ship);
        bus.addListener(MapClient::missionHud);
        bus.addListener(FirePlumes::render);
        bus.addListener(UrbanHorizon::render);
    }
    private static void colors(RegisterColorHandlersEvent.Block event){
        for(var h:Materials.ROCKS)
            event.register((s,l,p,t)->0xff000000|Materials.COLORS[s.getValue(Materials.TONE)],h.get());
    }
    private static void skies(RegisterDimensionSpecialEffectsEvent event){
        for(var site:Site.values())if(site.rescaled()){
            var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ArenaMaps.ID,site.worldId());
            event.register(id,new net.minecraft.client.renderer.DimensionSpecialEffects(Float.NaN,true,
                    net.minecraft.client.renderer.DimensionSpecialEffects.SkyType.NORMAL,false,false){
                @Override public net.minecraft.world.phys.Vec3 getBrightnessDependentFogColor(net.minecraft.world.phys.Vec3 c,float sun){
                    return site==Site.BURN?new net.minecraft.world.phys.Vec3(.12,.135,.22):
                        site==Site.CANYON?new net.minecraft.world.phys.Vec3(.19,.19,.28):c;
                }
                @Override public boolean isFoggyAt(int x,int z){return false;}
            });
        }
    }
    private static void renderers(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(MissionUnit.TYPE.get(),dev.capsulearena.client.renderer.UnitMeshRenderer::new);
        event.registerEntityRenderer(RaidMob.TYPE.get(),dev.capsulearena.client.renderer.UnitMeshRenderer::new);
        event.registerBlockEntityRenderer(SignalBlock.TYPE.get(),ctx->new SignalRenderer());
    }
    private static boolean menu(Screen s){
        var view=ArenaRoomClient.current();
        return (s instanceof SkyportScreen||s instanceof ArenaRoomSetupScreen)&&view!=null&&view.mode()==0;
    }
    private static void render(ScreenEvent.Render.Post e){
        if(!menu(e.getScreen()))return;
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        var current=ArenaMaps.current(mc.level);
        var f=Frame.of(e.getScreen());
        var g=e.getGuiGraphics();
        int hover=f.locate(e.getMouseX(),e.getMouseY());
        g.pose().pushPose();
        g.pose().translate(f.x(),f.y(),210);g.pose().scale(f.scale(),f.scale(),1);
        for(int i=0;i<OPTIONS.length;i++){
            int x=12+97*(i%4),y=i<4?89:68;
            boolean here=current!=null&&current.id.equals(OPTIONS[i]);
            int tint=i==3?0xffffc165:0xff5debe4;
            g.fill(x,y,x+94,y+19,hover==i?0xff29536a:0xeb152940);
            g.fill(x,y+17,x+94,y+19,hover==i||here?tint:i>=4?0xff2e9ba3:0xff3c5876);
            g.drawCenteredString(mc.font,ArenaMaps.msg(OPTIONS[i]),x+47,y+5,here||hover==i?tint:0xffe2efff);
        }
        g.pose().popPose();
    }
    private static void click(ScreenEvent.MouseButtonPressed.Pre e){
        if(!menu(e.getScreen())||e.getButton()!=0)return;
        var mc=Minecraft.getInstance();
        int item=Frame.of(e.getScreen()).locate(e.getMouseX(),e.getMouseY());
        if(item<0||mc.player==null||ArenaRoomClient.waiting())return;
        e.setCanceled(true);mc.setScreen(null);
        mc.player.connection.sendCommand("arenamap "+OPTIONS[item]);
    }
    private static void missionHud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();
        if(mc.options.hideGui||mc.screen!=null||mc.player==null||!(mc.player.getVehicle() instanceof MissionUnit u))return;
        var g=e.getGuiGraphics();var data=u.getEntityData();int center=g.guiWidth()/2;
        int width=Math.min(256,(int)(g.guiWidth()*.44));
        int left=center-width/2,hp=data.get(MissionUnit.BAR);
        if(hp==0)return;
        int tint=hp<0?0xffff7c56:0xff70e3d8;
        g.pose().pushPose();g.pose().translate(0,0,350);
        g.fill(left-3,6,left+width+3,39,0xde0c1829);
        g.fill(left,21,left+width,23,0xff395064);
        g.fill(left,21,left+width*Math.min(100,Math.abs(hp))/100,23,tint);
        for(int i=0;i<2;i++){
            var line=data.get(i==0?MissionUnit.GOAL:MissionUnit.HINT);
            float scale=Math.min(1f,(float)width/Math.max(1,mc.font.width(line)));
            g.pose().pushPose();g.pose().translate(center,10+17*i,0);g.pose().scale(scale,scale,1);
            g.drawCenteredString(mc.font,line,0,0,i==0?0xffffffff:0xffc2d8ee);
            g.pose().popPose();
        }
        g.pose().popPose();
    }
    static void result(Debrief r){
        var mc=Minecraft.getInstance();
        if(mc.level!=null&&mc.level.dimension().location().toString().equals(r.dimension()))mc.setScreen(new DebriefScreen(r));
    }
    static void part(PoseStack stack,MultiBufferSource buf,Block block,float x,float y,float z,float w,float h,float d){
        stack.pushPose();stack.translate(x,y,z);stack.scale(w,h,d);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),stack,buf,
            LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
    private static void ship(RenderLevelStageEvent e){
        var mc=Minecraft.getInstance();
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||mc.level==null)return;
        var site=ArenaMaps.current(mc.level);
        if(site!=Site.PORT)return;
        var cam=e.getCamera().getPosition();var stack=e.getPoseStack();
        var buf=mc.renderBuffers().bufferSource();
        stack.pushPose();stack.translate(-cam.x,-cam.y,-cam.z);
        double t=(mc.level.getGameTime()%1200+e.getPartialTick().getGameTimeDeltaPartialTick(false))*Math.PI/600;
        stack.translate(Math.cos(t)*46,114+2*Math.sin(3*t),Math.sin(t)*36);
        stack.mulPose(com.mojang.math.Axis.YP.rotation((float)Math.atan2(-46*Math.sin(t),36*Math.cos(t))));
        part(stack,buf,Blocks.POLISHED_BLACKSTONE,-2,0,-7,4,2,14);
        part(stack,buf,Blocks.WHITE_CONCRETE,-2,2,-6,4,2,12);
        part(stack,buf,Blocks.CYAN_CONCRETE,-2,2,6,4,1,2);
        part(stack,buf,Blocks.SEA_LANTERN,-1,2,8,2,.5f,.15f);
        part(stack,buf,Blocks.ORANGE_CONCRETE,-5,1,-5,10,1,6);
        for(int x:new int[]{-5,3}){
            part(stack,buf,Blocks.DEEPSLATE_TILES,x,.5f,-8,2,2,9);
            part(stack,buf,Blocks.SEA_LANTERN,x+.25f,.75f,-8.2f,1.5f,1.5f,.25f);
            part(stack,buf,Blocks.ORANGE_CONCRETE,x,2,-6,2,2,2);
        }
        stack.popPose();buf.endBatch();
    }
}

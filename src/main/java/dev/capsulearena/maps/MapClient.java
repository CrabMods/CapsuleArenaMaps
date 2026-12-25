package dev.capsulearena.maps;

import dev.capsulearena.arena.client.RoomMenuTab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;

/** The map page of the room window, the mission display and the map visuals. */
final class MapClient {
    private static final java.util.Map<String,Block> OPTIONS=new java.util.LinkedHashMap<>();
    static {
        OPTIONS.put("tokyo",Blocks.SEA_LANTERN);OPTIONS.put("canyon",Blocks.RED_SANDSTONE);
        OPTIONS.put("burn",Blocks.MAGMA_BLOCK);OPTIONS.put("sky",Blocks.IRON_BLOCK);
        OPTIONS.put("ring",Blocks.HONEYCOMB_BLOCK);OPTIONS.put("port",Blocks.PRISMARINE_BRICKS);
        OPTIONS.put("pass",Blocks.IRON_BARS);OPTIONS.put("leave",Blocks.GRASS_BLOCK);
    }
    static void register(net.neoforged.bus.api.IEventBus modBus){
        modBus.addListener(MapClient::renderers);
        modBus.addListener(MapClient::colors);
        modBus.addListener(MapClient::skies);
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e)->e.enqueueWork(()->RoomMenuTab.register(
                new RoomMenuTab(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FILLED_MAP),ArenaMaps.msg("tab"),MapClient::choices))));
        var bus=NeoForge.EVENT_BUS;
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
            var id=ResourceLocation.fromNamespaceAndPath(ArenaMaps.ID,site.worldId());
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
    /** Going to a map is a normal server command. */
    private static java.util.List<RoomMenuTab.Choice> choices(){
        var mc=Minecraft.getInstance();
        var current=mc.level==null?null:ArenaMaps.current(mc.level);
        return OPTIONS.entrySet().stream().map(e->new RoomMenuTab.Choice("map-"+e.getKey(),new net.minecraft.world.item.ItemStack(e.getValue()),
                ArenaMaps.msg(e.getKey()),ArenaMaps.msg("about."+e.getKey()),ArenaMaps.msg(e.getKey().equals("leave")?"leave":"go"),
                current!=null&&current.id.equals(e.getKey()),()->{
                    mc.setScreen(null);
                    if(mc.player!=null)mc.player.connection.sendCommand("arenamap "+e.getKey());
                })).toList();
    }
    private static final int BAR_WIDTH=182;
    private static void missionHud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();
        if(mc.options.hideGui||mc.screen!=null||mc.player==null||!(mc.player.getVehicle() instanceof MissionUnit u))return;
        var g=e.getGuiGraphics();var data=u.getEntityData();int hp=data.get(MissionUnit.BAR);
        if(hp==0)return;
        int center=g.guiWidth()/2,left=center-BAR_WIDTH/2;
        String color=hp<0?"red":"blue";
        g.pose().pushPose();g.pose().translate(0,0,350);
        line(g,data.get(MissionUnit.GOAL),center,3,0xffffff);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.blitSprite(ResourceLocation.withDefaultNamespace("boss_bar/"+color+"_background"),left,13,BAR_WIDTH,5);
        int filled=BAR_WIDTH*Math.min(100,Math.abs(hp))/100;
        if(filled>0)g.blitSprite(ResourceLocation.withDefaultNamespace("boss_bar/"+color+"_progress"),BAR_WIDTH,5,0,0,left,13,filled,5);
        line(g,data.get(MissionUnit.HINT),center,21,0xe0e0e0);
        g.pose().popPose();
    }
    private static void line(net.minecraft.client.gui.GuiGraphics g,net.minecraft.network.chat.Component text,int center,int y,int color){
        var font=Minecraft.getInstance().font;
        float scale=Math.min(1f,(g.guiWidth()-8f)/Math.max(1,font.width(text)));
        g.pose().pushPose();g.pose().translate(center,y,0);g.pose().scale(scale,scale,1);
        g.drawCenteredString(font,text,0,0,color);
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

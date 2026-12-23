package dev.capsulearena.maps;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class DebriefScreen extends Screen {
    public final Debrief result;
    public DebriefScreen(Debrief r){
        super(ArenaMaps.msg("outcome."+r.outcome()));
        result=r;
    }
    private void leave(String key){
        if(minecraft.player!=null)minecraft.player.connection.sendCommand("arenamap "+key);
        onClose();
    }
    @Override protected void init(){
        int x=width/2,y=height/2;
        addRenderableWidget(Button.builder(ArenaMaps.msg("retry"),b->leave(result.title().isEmpty()?Site.valueOf(result.id().toUpperCase(java.util.Locale.ROOT)).id:"play "+net.minecraft.resources.ResourceLocation.parse(result.id()))).bounds(x-125,y+63,120,21).build());
        addRenderableWidget(Button.builder(ArenaMaps.msg("leave"),b->leave("leave")).bounds(x+5,y+63,120,21).build());
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        int x=width/2,y=height/2;
        int accent=result.outcome()==0?0xff68f1d6:0xffff9769;
        g.fill(0,0,width,height,0x77061120);g.fill(x-142,y-93,x+142,y+95,0xf0112033);
        g.fill(x-142,y-93,x+142,y-90,accent);
        g.drawCenteredString(font,result.title().isEmpty()?ArenaMaps.msg(result.id()):Component.literal(result.title()),x,y-79,0xffdcf0ff);
        g.pose().pushPose();g.pose().translate(x,y-61,0);g.pose().scale(2,2,1);
        g.drawCenteredString(font,title,0,0,accent);g.pose().popPose();
        String time=String.format(java.util.Locale.ROOT,"%02d:%02d",result.ticks()/1200,result.ticks()/20%60);
        Object[] cells={time,result.goals()+" / "+result.required(),result.kills(),result.damage(),result.lost()};
        for(int i=0;i<cells.length;i++){
            int line=y-30+i*17;
            Component v=Component.literal(String.valueOf(cells[i]));
            g.fill(x-125,line-3,x+125,line+11,(i%2==0)?0x5549637a:0x33365475);
            g.drawString(font,ArenaMaps.msg("row."+i),x-115,line,0xffb5cee5);
            g.drawString(font,v,x+115-font.width(v),line,0xfff0f8ff);
        }
        super.render(g,mx,my,partial);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){}
}

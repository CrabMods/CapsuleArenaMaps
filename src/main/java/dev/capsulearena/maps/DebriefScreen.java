package dev.capsulearena.maps;

import dev.capsulearena.arena.client.RoomWindow;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** How a mission ended, with the choice to repeat it or to go back. */
public final class DebriefScreen extends RoomWindow {
    private static final int ROW=14;
    public final Debrief result;
    public DebriefScreen(Debrief r){
        super(ArenaMaps.msg("outcome."+r.outcome()));
        result=r;
    }
    private void leave(String key){
        if(minecraft.player!=null)minecraft.player.connection.sendCommand("arenamap "+key);
        onClose();
    }
    @Override protected void layout(){
        place(240,158,0);
        String again=result.title().isEmpty()?Site.valueOf(result.id().toUpperCase(java.util.Locale.ROOT)).id:"play "+ResourceLocation.parse(result.id());
        button("retry",left+8,top+panelHeight-28,110,ArenaMaps.msg("retry"),()->leave(again));
        button("leave",left+122,top+panelHeight-28,110,ArenaMaps.msg("leave"),()->leave("leave"));
    }
    @Override protected void drawContents(GuiGraphics g,int mx,int my,float partial){
        int x=left+panelWidth/2;
        centered(g,(result.title().isEmpty()?ArenaMaps.msg(result.id()):Component.literal(result.title())).getString(),x,top+7,panelWidth-16,0x404040,false);
        String shout=title.getString();
        float scale=Math.min(2,(panelWidth-16f)/font.width(shout));
        g.pose().pushPose();g.pose().translate(x,top+20,0);g.pose().scale(scale,scale,1);
        g.drawCenteredString(font,shout,0,0,result.outcome()==0?0xffd860:0xff8a7a);
        g.pose().popPose();
        String time=String.format(java.util.Locale.ROOT,"%02d:%02d",result.ticks()/1200,result.ticks()/20%60);
        Object[] cells={time,result.goals()+" / "+result.required(),result.kills(),result.damage(),result.lost()};
        int y=top+44;
        inset(g,left+8,y,panelWidth-16,cells.length*ROW+4);
        for(int i=0;i<cells.length;i++){
            String value=String.valueOf(cells[i]);
            int line=y+5+i*ROW;
            g.drawString(font,ArenaMaps.msg("row."+i),left+14,line,0xffffff);
            g.drawString(font,value,left+panelWidth-14-font.width(value),line,0xffffff);
        }
    }
}

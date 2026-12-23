package dev.capsulearena.maps;

import dev.capsulearena.entity.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import java.util.*;
import static dev.capsulearena.maps.Site.FLOOR;

final class Mechanisms {
    private static final BlockState AIR=Blocks.AIR.defaultBlockState();
    private static final BlockState PANEL=Blocks.ORANGE_STAINED_GLASS.defaultBlockState();
    private static final BlockState FULL=Blocks.WAXED_CUT_COPPER.defaultBlockState();
    private static final BlockState HALF=Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState();
    private static final AABB DOOR=new AABB(-5,FLOOR,0,6,FLOOR+10,1);
    private final Site site;
    private Relay relay=new Relay();
    private int step;
    private int clock;
    private boolean open;
    private final FieldObjective objective;
    Mechanisms(Site site,ServerLevel l){
        this.site=site;
        objective=site==Site.BURN||site==Site.SKY?new FieldObjective(site):null;
        if(site==Site.PORT){
            // A raised lift has a solid column. Resume from its highest layer.
            for(int i=15;i>=0;i--)if(l.getBlockState(lift(0,i,10))==material(i)){step=i;break;}
            clock=step==0?0:40+step*5;
        }
        if(site==Site.PASS)open=l.isEmptyBlock(new BlockPos(0,FLOOR,0));
    }
    private static BlockState material(int n){return (n&1)==0?HALF:FULL;}
    private static BlockPos lift(int x,int n,int z){return new BlockPos(x,FLOOR+n/2,z);}
    private static void place(ServerLevel l,BlockPos pos,BlockState state){l.setBlock(pos,state,2|16);}
    private static boolean moves(Entity e){return e.isAlive()&&!e.isSpectator()&&!e.isPassenger()&&(e instanceof Player||e instanceof UnitEntity);}
    private void move(ServerLevel l){
        int next=Site.liftStep(clock+1);
        if(next==step){clock=(clock+1)%240;return;}
        if(!l.hasChunksAt(new BlockPos(-5,80,5),new BlockPos(5,92,15)))return;
        // Only change an intact lift. Never erase a player's obstructing block.
        for(int x=-3;x<=3;x++)for(int z=7;z<=13;z++){
            if(l.getBlockState(lift(x,step,z))!=material(step))return;
            if(next/2>step/2&&!l.isEmptyBlock(lift(x,next,z)))return;
            if(next/2<step/2&&l.getBlockState(lift(x,next,z))!=FULL)return;
        }
        double y=FLOOR+(step+1)*.5, dy=(next-step)*.5;
        var volume=new AABB(-3,y,7,4,y+.1,14);
        var riders=new ArrayList<Entity>();
        for(var e:l.getEntities((Entity)null,volume.inflate(0,.08,0),Mechanisms::moves)){
            if(Math.abs(e.getBoundingBox().minY-y)>.13 || e.getDeltaMovement().y>.12)continue;
            if(dy>0&&!l.noCollision(e,e.getBoundingBox().move(0,dy,0)))return;
            riders.add(e);
        }
        // A player arriving between network updates must always have solid support.
        // Never create a gap or replace an unrelated block below the moving deck.
        for(int x=-3;x<=3;x++)for(int z=7;z<=13;z++){
            if(next/2<step/2)place(l,lift(x,step,z),AIR);
            else place(l,lift(x,next,z),material(next));
        }
        for(var e:riders){
            e.teleportTo(e.getX(),e.getY()+dy,e.getZ());e.fallDistance=0;
        }
        step=next;clock=(clock+1)%240;
    }
    private boolean door(ServerLevel l,boolean desired){
        if(open==desired)return true;
        if(!desired&&!l.getEntities((Entity)null,DOOR,e->!e.isSpectator()).isEmpty())return false;
        var range=BlockPos.betweenClosed(-5,FLOOR,0,5,FLOOR+9,0);
        for(var p:range)if(l.getBlockState(p)!=PANEL&&!l.isEmptyBlock(p))return false;
        for(var p:range)place(l,p,desired?AIR:PANEL);
        open=desired;return true;
    }
    private static boolean on(ServerLevel l,int x,int z){
        return l.players().stream().anyMatch(p->!p.isSpectator()&&p.isAlive()&&
            Math.abs(p.getX()-x-.5)<4.5&&Math.abs(p.getZ()-z-.5)<4.5&&
            Math.abs(p.getRootVehicle().getY()-FLOOR)<3);
    }
    private void mission(ServerLevel l){
        if(relay.finished()){
            if(!door(l,false))return;
            relay=new Relay();
        }
        if(relay.phase==Relay.Phase.CHARGE&&!door(l,false))return;
        relay.update(on(l,-21,19),on(l,21,19),on(l,0,-30));
        if(relay.phase==Relay.Phase.CROSS&&!door(l,true)){relay.remaining=900;return;}
        if(l.getGameTime()%10!=0)return;
        var msg=switch(relay.phase){
            case CHARGE -> ArenaMaps.msg("charge",relay.left*5/2,relay.right*5/2);
            case CROSS -> ArenaMaps.msg("cross",(relay.remaining+19)/20);
            case SUCCESS -> ArenaMaps.msg("success");
            case EXPIRED -> ArenaMaps.msg("expired");
        };
        for(var p:l.players())p.displayClientMessage(msg,true);
    }
    void join(ServerPlayer p){if(objective!=null)objective.join(p);}
    void tick(ServerLevel l){
        if(site==Site.SKY)for(var p:l.players()){
            var vehicle=p.getRootVehicle();
            if(p.isSpectator()||vehicle.getY()<=FLOOR+Ravine.CEILING)continue;
            var velocity=vehicle.getDeltaMovement();
            vehicle.teleportTo(vehicle.getX(),FLOOR+Ravine.CEILING,vehicle.getZ());
            vehicle.setDeltaMovement(velocity.x,Math.min(0,velocity.y),velocity.z);
            vehicle.fallDistance=0;
        }
        if(site==Site.PORT)move(l);
        if(site==Site.PASS)mission(l);
        if(objective!=null)objective.tick(l);
        for(var p:l.players())if(p.getY()<FLOOR-14&&!p.isPassenger()&&!p.isSpectator()){
            p.teleportTo(site.x+.5,FLOOR,site.z+.5);p.fallDistance=0;
        }
    }
    void close(ServerLevel l){
        if(objective!=null)objective.reset(l);
        if(site==Site.PASS)door(l,false);
    }
}

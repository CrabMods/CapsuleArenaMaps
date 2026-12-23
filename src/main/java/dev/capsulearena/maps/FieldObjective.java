package dev.capsulearena.maps;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import static dev.capsulearena.maps.Site.FLOOR;
import static dev.capsulearena.maps.FieldPlan.*;

import java.util.*;

import dev.capsulearena.entity.UnitEntity;
import dev.capsulearena.maps.api.MissionSpec;
import dev.capsulearena.data.UnitRegistry;
import dev.capsulearena.arena.battle.SourceRoomService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import static dev.capsulearena.maps.MissionPlan.Role;
import static java.lang.Math.*;

/** Lives, clock, spawners and victory are authoritative for one cooperative dimension. */
final class FieldObjective {
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    private static final class Pilot {
        final ServerPlayer player;
        final String selected;
        final Vec3 start;
        MissionUnit unit;
        int deaths,respawn,damage;
        Pilot(ServerPlayer p,boolean custom){
            player=p;start=new Vec3(p.getX(),custom?p.getY():FLOOR,p.getZ());
            String held=p.getMainHandItem().getItem() instanceof dev.capsulearena.item.MechSpawnItem item?item.unitId():"90001";
            selected=UnitRegistry.getUnit(held)!=null?held:UnitRegistry.effectiveDefaultUnitId();
        }
        void release(){
            if(unit!=null){
                unit.ejectPassengers();
                unit.discard();
                unit=null;
            }
        }
    }
    final Site site;
    final MissionSpec custom;
    FieldObjective(MissionSpec s){custom=s;site=null;sky=false;points=new int[0][];}
    private String id(){return custom==null?site.id:custom.id();}
    final boolean sky;
    final int[][] points;
    MissionPlan plan;
    private final Map<UUID,Pilot> pilots=new LinkedHashMap<>();
    private final Map<Integer,RaidMob> mobs=new LinkedHashMap<>();
    private final Map<Integer,Float> savedHp=new HashMap<>();
    private final ServerBossEvent bar=new ServerBossEvent(Component.empty(),BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.PROGRESS);

    private int gate,ready;
    private boolean started;
    FieldObjective(Site s){
        custom=null;site=s;sky=s==Site.SKY;points=sky?SWITCHES:STATIONS;
    }
    private static boolean barrier(ServerLevel l,int gate,boolean close){
        int cross=Ravine.NET_Z[gate];
        if(close)for(int z=cross-19;z<=cross+19;z++){
            if(!Ravine.alongGate(gate,z))continue;
            int x=Ravine.gateX(gate,z);
            var box=new AABB(x,FLOOR,z,x+1,FLOOR+Ravine.GATE_HEIGHT,z+1);
            if(!l.getEntities((net.minecraft.world.entity.Entity)null,box,e->!e.isSpectator()).isEmpty())return false;
        }
        for(int z=cross-19;z<=cross+19;z++){
            if(!Ravine.alongGate(gate,z))continue;
            int x=Ravine.gateX(gate,z);
            for(int y=0;y<Ravine.GATE_HEIGHT;y++){
                var p=new BlockPos(x,FLOOR+y,z);
                var expected=Fixtures.block(mesh(z,y));
                var state=l.getBlockState(p);
                if(close&&state.isAir())l.setBlock(p,expected.defaultBlockState(),2|16);
                if(!close&&state.is(expected))l.setBlock(p,Blocks.AIR.defaultBlockState(),2|16);
            }
        }
        return true;
    }
    private void mark(ServerLevel l,int index,boolean lit){
        if(custom!=null)return;
        var p=new BlockPos(points[index][0],FLOOR+STATE_Y,points[index][1]);
        var state=l.getBlockState(p);
        if(state.is(Blocks.WAXED_CUT_COPPER)||state.is(Blocks.WAXED_OXIDIZED_CUT_COPPER))
            l.setBlock(p,(lit?Blocks.WAXED_OXIDIZED_CUT_COPPER:Blocks.WAXED_CUT_COPPER).defaultBlockState(),2);
    }
    boolean occupied(Vec3 at,ServerPlayer entering){
        // Newly teleported players may not be in the chunk's entity index yet.
        return pilots.values().stream().anyMatch(a->a.player!=entering&&a.start.distanceToSqr(at)<9);
    }
    void join(ServerPlayer p){
        if(plan==null){
            plan=custom==null?new MissionPlan(sky,MissionRuntime.casting()):new MissionPlan(custom,MissionRuntime.casting());
            ready=custom!=null?custom.readyTicks():sky?7*20:5*20;
            started=false;
        }
        pilots.putIfAbsent(p.getUUID(),new Pilot(p,custom!=null));
        bar.addPlayer(p);
    }
    private void cleanup(){
        bar.removeAllPlayers();
        pilots.values().forEach(Pilot::release);pilots.clear();
        mobs.values().forEach(RaidMob::discard);mobs.clear();
        savedHp.clear();plan=null;started=false;
    }
    void reset(ServerLevel l){
        cleanup();
        if(sky)for(int g=0;g<2;g++)barrier(l,g,true);
        for(int i=0;i<3;i++)mark(l,i,false);
        gate=0;
    }
    boolean pilot(UnitEntity u){return u.isAlive()&&pilots.values().stream().anyMatch(p->p.unit==u);}
    static boolean available(ServerPlayer p,MissionPlan plan){
        Set<String> absent=new LinkedHashSet<>();
        for(var order:plan.orders){
            String id=order.unit(x->UnitRegistry.getUnit(x)!=null);
            if(UnitRegistry.getUnit(id)==null)absent.add(id);
        }
        if(absent.isEmpty())return true;
        p.sendSystemMessage(ArenaMaps.msg("missing_units",String.join(", ",absent)));
        return false;
    }
    void contact(UnitEntity u,float hp){
        for(var pilot:pilots.values())if(pilot.unit==u)
            pilot.damage+=round(hp/dev.capsulearena.data.ArenaStatAdapter.SOURCE_HP_DAMAGE_TO_MC);
    }
    private void mount(ServerLevel l,Pilot a){
        var p=a.player;
        if(a.unit!=null||p.isPassenger()||SourceRoomService.isMember(p)||!p.onGround()&&a.deaths==0)return;
        var loc=a.deaths==0?p.position():a.start;
        if(a.deaths>0&&sky){
            if(gate==1)loc=new Vec3(-4.5,FLOOR,40.5);
            if(gate==2)loc=new Vec3(-39.5,FLOOR,-66.5);
        }
        var u=new MissionUnit(MissionUnit.TYPE.get(),l);
        u.setUnitId(a.selected);
        float yaw=custom!=null?180:sky?(gate==1?-90:180):90;
        u.moveTo(loc.x,loc.y,loc.z,yaw,0);
        if(!l.noCollision(u,u.getBoundingBox())||!l.addFreshEntity(u)){u.discard();return;}
        p.setYRot(yaw);p.setXRot(0);
        if(!p.startRiding(u,true)){u.discard();return;}
        a.unit=u;
    }
    private void finish(ServerLevel l,int outcome){
        LOG.info("[Expedition] {} outcome={} ticks={} kills={} objectives={} pilots={}",id(),outcome,plan.elapsed,plan.kills,plan.goals(),pilots.size());
        for(var a:pilots.values()){
            a.release();
            var p=a.player;
            p.fallDistance=0;
            PacketDistributor.sendToPlayer(p,new Debrief(id(),l.dimension().location().toString(),custom==null?"":custom.title(),plan.goalCount,outcome,plan.elapsed,plan.kills,plan.goals(),a.deaths,a.damage));
        }
        cleanup();
    }
    void tick(ServerLevel l){
        if(plan==null)return;
        for(var it=pilots.values().iterator();it.hasNext();){
            var a=it.next();
            var p=a.player;
            if(custom!=null&&!id().equals(p.getPersistentData().getString(MissionRuntime.TAG))||!l.players().contains(p)||p.isSpectator()||!p.isCreative()||!p.isAlive()||SourceRoomService.isMember(p)){
                bar.removePlayer(p);a.release();it.remove();continue;
            }
            if(a.unit!=null&&!a.unit.isAlive()){
                a.deaths++;a.release();a.respawn=80;
            }
            if(a.unit!=null&&p.getVehicle()!=a.unit){
                bar.removePlayer(p);a.release();it.remove();continue;
            }
            if(a.respawn>0)a.respawn--;
            else if(a.deaths<plan.lives)mount(l,a);
        }
        if(pilots.isEmpty()){reset(l);return;}
        if(!started){
            if(sky)for(int g=0;g<2;g++)if(!barrier(l,g,true))return;
            for(int i=0;i<3;i++)mark(l,i,false);
            gate=0;started=true;
            LOG.info("[Expedition] {} ready",id());
        }
        if(ready>0){
            bar.setName(custom!=null?Component.literal(custom.title()+" · "+((ready+19)/20)):ArenaMaps.msg("brief."+site.id,(ready+19)/20));bar.setProgress(1);
            for(var a:pilots.values())if(a.unit!=null)a.unit.display(bar.getName(),custom==null?ArenaMaps.msg(site.id+".hint"):ArenaMaps.msg("custom_ready",plan.goalCount),100);
            ready--;return;
        }
        if(pilots.values().stream().allMatch(a->a.deaths>=plan.lives)){finish(l,2);return;}
        for(var it=mobs.entrySet().iterator();it.hasNext();){
            var row=it.next();var m=row.getValue();int index=row.getKey();
            if(m.isDeadOrDying()){
                if(plan.destroyed(index)){
                    var order=plan.orders.get(index);
                    LOG.info("[Expedition] {} defeated {} at {} kills={} goals={}",id(),order.role(),plan.elapsed,plan.kills,plan.goals());
                    if(custom==null&&order.role().boss())mark(l,sky?2:order.lane(),true);
                }
                it.remove();
            }else if(m.isRemoved()){
                savedHp.put(index,max(1,m.getHealth()));it.remove();
            }else savedHp.put(index,m.getHealth());
        }
        if(sky&&gate<plan.gate()){
            barrier(l,gate,false);mark(l,gate,true);gate++;
            LOG.info("[Expedition] {} gate={} open at {}",id(),gate,plan.elapsed);
        }
        if(plan.victory()){finish(l,0);return;}
        if(plan.elapsed>=plan.limit){finish(l,1);return;}
        deploy(l);
        for(var m:mobs.values())act(l,m);

        if(plan.elapsed%5==0)status();
        plan.elapsed++;
    }
    private static final int[][] VANGUARD={{-74,88},{-71,78},{-66,68},{-60,59},{-51,54},{-48,48},{-42,52},{-37,49},{-30,42},{-24,46}};
    private static final int[][] RIDGE={{17,36},{38,27},{56,20},{71,0},{73,-20},{58,-40},{38,-45},{16,-49},{-5,-55}};
    private static final int[][] REAR={{-43,-145},{-15,-149},{-26,-164},{-32,-174}};
    private static final int[][] CITY={{31,3},{19,-3},{-19,3},{-32,-3},{0,16},{0,-16},{40,17},{40,-19},{-40,18},{-40,-17},{-55,3},{54,-3}};
    private static final int[][] GIANTS={{-55,0},{0,-13},{40,19}};
    private Vec3 spawn(MissionPlan.Order o){
        if(o.spec()!=null){var p=o.spec().position();return new Vec3(p.x(),p.y(),p.z());}
        int[][] strip=sky?(o.section()==0?VANGUARD:o.section()==1?RIDGE:REAR):o.role().boss()?GIANTS:CITY;
        int[] pos=strip[o.lane()%strip.length];
        double h=o.role()==Role.CARRIER?16:o.role()==Role.REPAIR?12:o.role()==Role.SNIPER?6:o.role().heavy()?3:0;
        return new Vec3(pos[0]+.5,FLOOR+h,pos[1]+.5);
    }
    private void deploy(ServerLevel l){
        if(custom==null&&plan.elapsed%5!=0)return;
        int count=(int)mobs.values().stream().filter(m->custom!=null||!m.role().boss()).count();
        for(int i=0;i<plan.orders.size();i++){
            if(!plan.eligible(i)||mobs.containsKey(i))continue;
            var o=plan.orders.get(i);var role=o.role();
            if(count>=plan.cap){
                if(custom!=null)break;
                if(!role.boss())continue;
            }
            var pos=spawn(o);
            if(!l.hasChunkAt(BlockPos.containing(pos)))continue;
            if(sky&&pilots.values().stream().noneMatch(a->a.player.distanceToSqr(pos)<105*105))continue;
            var m=new RaidMob(RaidMob.TYPE.get(),l);
            String selected=o.unit(x->UnitRegistry.getUnit(x)!=null);
            m.init(this,i,selected,pos,savedHp.get(i));
            boolean found=false;
            for(int shift=0;shift<(custom==null?5:1);shift++){
                m.home=pos.add(0,shift,0);m.setPos(m.home);
                var box=m.getBoundingBox();
                if(l.noCollision(m,box)&&l.getEntities(m,box,e->e instanceof UnitEntity).isEmpty()){found=true;break;}
            }
            if(!found||!l.addFreshEntity(m)){m.discard();continue;}
            mobs.put(i,m);if(custom!=null||!role.boss())count++;
            LOG.info("[Expedition] {} deploy {} id={} tick={} scheduled={} requested={} unit={} hp={} atk={} def={} weapon={}",id(),role,i,plan.elapsed,o.at(),o.requested(),m.getUnitId(),m.missionHp(),m.getUnitAttack(),m.getUnitDefense(),m.getAttackFSM().getWeaponSlot(1).getSourceWeaponId());
        }
    }
    private static boolean visible(ServerLevel l,RaidMob m,Vec3 from,Vec3 to){
        return l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,m)).getType()==HitResult.Type.MISS;
    }
    private static Vec3 mid(net.minecraft.world.entity.Entity e){return e.getBoundingBox().getCenter();}
    private void act(ServerLevel l,RaidMob m){
        var r=m.role();
        if(!m.isAlive())return;
        var near=pilots.values().stream().map(a->a.unit).filter(u->u!=null&&u.isAlive())
            .min(Comparator.comparingDouble(u->u.distanceToSqr(m))).orElse(null);
        if(near==null)return;
        Vec3 delta=mid(near).subtract(m.getEyePosition());
        double distance=delta.length();
        if(r==Role.REPAIR){
            var carrier=mobs.values().stream().filter(a->a.role()==Role.CARRIER&&a.isAlive()).findFirst().orElse(null);
            var cast=plan.casting.playing(r,m.getUnitId());
            if(carrier!=null&&carrier.getHealth()<carrier.getMaxHealth()&&cast!=null&&cast.repairs()){
                m.pilot(carrier,cast.weapon()<0?2:cast.weapon(),plan.elapsed);return;
            }
        }
        if(r==Role.CARRIER){
            double t=plan.elapsed*.018;
            m.setNoGravity(true);
            m.setPos(m.home.add(sin(t)*3,sin(t*1.7)*1.1,cos(t)*2));
        }else if(distance<68||sky&&gate<2){
            double reach=r.close()?3:r.heavy()?24:r.boss()?18:13;
            boolean clear=visible(l,m,mid(m),mid(near));
            if(distance>reach||!clear){
                var aim=delta;
                if(sky&&gate<2&&(!clear||distance>32)){
                    var turn=CanyonPursuit.towards(gate,m.getX(),m.getZ(),near.getX(),near.getZ());
                    aim=new Vec3(turn.x()-m.getX(),0,turn.z()-m.getZ());
                }
                if(site==Site.BURN&&!clear){
                    // Reach the main boulevard via a cross street, preserving solid cover.
                    double road=round((m.getX()-.5)/40.0)*40+.5;
                    if(abs(m.getZ()-.5)>2&&abs(m.getX()-road)<4)aim=new Vec3(road-m.getX(),0,.5-m.getZ());
                    else if(abs(m.getZ()-.5)<=2)aim=new Vec3(near.getX()-m.getX(),0,.5-m.getZ());
                }
                var v=new Vec3(aim.x,0,aim.z).normalize().scale(sky&&gate<2&&distance>32?.215:r.close()?.17:r.boss()?.067:.094);
                if(l.noCollision(m,m.getBoundingBox().move(v)))m.setPos(m.position().add(v));
                else{
                    v=new Vec3(-v.z,0,v.x).scale((m.order&1)==0?1:-1);
                    if(l.noCollision(m,m.getBoundingBox().move(v)))m.setPos(m.position().add(v));
                }
            }
        }
        var cast=plan.casting.playing(r,m.getUnitId());
        int preferred=r.close()?0:cast!=null&&cast.weapon()>=0&&!cast.repairs()?cast.weapon():
            m.getUnitId().equals("90004")&&(r==Role.RIFLE||r==Role.VETERAN||r==Role.LANCER)?2:1;
        if(r.boss()&&m.getSourceSp()>=dev.capsulearena.combat.SourceSpSystem.SPECIAL_REQUIRED_SP)preferred=3;
        m.pilot(near,preferred,plan.elapsed);
    }
    private void status(){
        RaidMob target=mobs.values().stream().filter(m->m.role().boss()).findFirst().orElse(null);
        Component goal=custom!=null&&target==null?ArenaMaps.msg("custom_progress",plan.goals(),plan.goalCount):target==null?ArenaMaps.msg(sky&&gate<2?"wave":"reinforce",
            sky?gate+1:plan.goals(),sky?plan.left[gate]:plan.goalCount):ArenaMaps.msg("target",ArenaMaps.msg(target.role().key()),(int)ceil(target.getHealth()*100/target.getMaxHealth()));
        bar.setColor(target==null?BossEvent.BossBarColor.YELLOW:BossEvent.BossBarColor.RED);
        bar.setName(ArenaMaps.msg("clock",plan.secondsLeft(),goal));
        bar.setProgress(target==null?(plan.limit-plan.elapsed)/(float)plan.limit:target.getHealth()/target.getMaxHealth());
        for(var a:pilots.values()){
            var p=a.player;
            if(a.deaths>=plan.lives){p.displayClientMessage(ArenaMaps.msg("down"),true);continue;}
            if(a.respawn>0){p.displayClientMessage(ArenaMaps.msg("respawn",(a.respawn+19)/20),true);continue;}
            var nearest=mobs.values().stream().min(Comparator.comparingDouble(m->p.distanceToSqr(m))).orElse(null);
            var x=target==null?nearest:target;
            Component hint;
            if(x!=null){
                double dx=x.getX()-p.getX(),dz=x.getZ()-p.getZ();
                double angle=atan2(-dx,dz)-toRadians(p.getYRot());
                String arrow=new String[]{"↑","↗","→","↘","↓","↙","←","↖"}[floorMod((int)round(angle*4/PI),8)];
                hint=Component.literal(arrow+" ").append(ArenaMaps.msg(x.role().key())).append("  "+(int)ceil(hypot(dx,dz))+" m");
            }else hint=ArenaMaps.msg(sky?"advance":"sweep");
            if(a.unit!=null)a.unit.display(bar.getName(),ArenaMaps.msg("info",plan.lives-a.deaths,plan.kills,hint),
                (target==null?1:-1)*max(1,round(bar.getProgress()*100)));
        }
    }
}

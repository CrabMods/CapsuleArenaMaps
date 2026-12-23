package dev.capsulearena.maps;

import dev.capsulearena.arena.battle.SourceRoomService;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@Mod(ArenaMaps.ID)
public final class ArenaMaps {
    public static final String ID="capsulearena_maps";
    static final String HOME=ID+".home";
    private static final BlockPos STAMP=new BlockPos(0,60,0);
    private static final Map<ServerLevel,Mechanisms> instances=new IdentityHashMap<>();
    public ArenaMaps(net.neoforged.bus.api.IEventBus modBus){
        SignalBlock.register(modBus);
        StreetKit.register(modBus);
        Materials.register(modBus);
        Fixtures.register(modBus);
        RaidMob.register(modBus);
        MissionUnit.register(modBus);
        modBus.addListener(Debrief::register);
        modBus.addListener(RosterCheck::register);
        modBus.addListener(RosterCheck::tasks);
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(ArenaMaps::commands);
        bus.addListener(MissionRuntime::reload);bus.addListener(MissionRuntime::stopped);
        bus.addListener(ArenaMaps::tick);
        bus.addListener(ArenaMaps::unload);
        if(FMLEnvironment.dist==Dist.CLIENT)MapClient.register(modBus);
    }
    static Component msg(String key,Object...args){return Component.translatable("arena.maps."+key,args);}
    static ResourceKey<Level> dimension(Site s){
        return ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath(ID,s.worldId()));
    }
    static boolean onMap(Level l){
        var id=l.dimension().location();
        return current(l)!=null||ID.equals(id.getNamespace())&&Arrays.stream(Site.values()).anyMatch(s->
                s.id.equals(id.getPath())||s.rescaled()&&
                    ((s.id+"_v2").equals(id.getPath())||(s.id+"_v3").equals(id.getPath())));
    }
    static Site current(Level l){
        for(var s:Site.values())if(l.dimension().equals(dimension(s)))return s;
        return null;
    }
    private static void commands(RegisterCommandsEvent event){
        var cmd=Commands.literal("arenamap");
        for(var s:Site.values())cmd.then(Commands.literal(s.id).executes(c->enter(c.getSource().getPlayerOrException(),s)));
        cmd.then(Commands.literal("leave").executes(c->leave(c.getSource().getPlayerOrException())));
        cmd.then(Commands.literal("play").then(Commands.argument("mission",net.minecraft.commands.arguments.ResourceLocationArgument.id())
            .suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggestResource(
                MissionRuntime.available(c.getSource().getServer()).keySet().stream().map(ResourceLocation::parse),b))
            .executes(c->MissionRuntime.start(c.getSource().getPlayerOrException(),
                net.minecraft.commands.arguments.ResourceLocationArgument.getId(c,"mission").toString())?1:0)));
        cmd.then(Commands.literal("list").executes(c->{
            var entries=MissionRuntime.available(c.getSource().getServer());
            var p=c.getSource().getPlayerOrException();
            if(entries.isEmpty())p.sendSystemMessage(msg("no_missions"));
            entries.forEach((name,m)->p.sendSystemMessage(Component.literal(m.title()+" · /arenamap play "+name)
                .withStyle(style->style.withColor(0x61d8cb).withClickEvent(new net.minecraft.network.chat.ClickEvent(
                    net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,"/arenamap play "+name)))));
            return entries.size();
        }));
        event.getDispatcher().register(cmd);
    }
    private static int fail(ServerPlayer p,String key){p.sendSystemMessage(msg(key));return 0;}
    static boolean busy(ServerPlayer p){return !p.isAlive()||p.isPassenger()||p.isVehicle()||SourceRoomService.isMember(p);}
    static CompoundTag origin(ServerPlayer p){
        CompoundTag before=new CompoundTag();
        before.putString("world",p.level().dimension().location().toString());
        before.putDouble("x",p.getX());before.putDouble("y",p.getY());before.putDouble("z",p.getZ());
        before.putFloat("yaw",p.getYRot());before.putFloat("pitch",p.getXRot());
        return before;
    }
    private static int enter(ServerPlayer p,Site s){
        if(!p.isCreative()||busy(p))return fail(p,"busy");
        if((s==Site.BURN||s==Site.SKY)&&!FieldObjective.available(p,new MissionPlan(s==Site.SKY,MissionRuntime.casting())))return 0;
        var level=p.server.getLevel(dimension(s));
        if(level==null)return fail(p,"missing");
        if(!level.getBlockState(STAMP).is(Blocks.REINFORCED_DEEPSLATE)){
            p.sendSystemMessage(msg("building",msg(s.id)));
            if(!prepare(level,s))return fail(p,"occupied");
        }
        instances.computeIfAbsent(level,l->new Mechanisms(s,l));
        Vec3 pos=null;
        // Rotate validated entry pairs per visit. Preserve alternating sides, team
        // spacing, the vertical drop and all room-owned respawn/return rules.
        boolean paired=s==Site.TOKYO||s==Site.CANYON;
        int startPair=paired?level.random.nextInt(6):0;
        Approach approach=null;
        int balance=paired?level.players().stream().filter(q->q!=p&&!q.isSpectator())
            .mapToInt(q->q.getZ()>0?1:-1).sum():0;
        for(int candidate=0;candidate<12;candidate++){
            int i=paired?((candidate%6+startPair)%6)*2+((candidate/6)^(balance>0?1:0)):candidate;
            int side=i%2==0?1:-1;
            int lane=switch(i/2%3){case 1->7;case 2->-7;default->0;};
            double x=s.x+.5+lane;
            double z=s.z+.5+side*(s==Site.PASS?3+i/6*7:7+i/6*12);
            if(s==Site.PORT){x=side*(i/6==0?7.5:17.5);z=.5+lane;}
            if(s==Site.SKY){
                x=s.x+.5+(i%3-1)*4;
                z=s.z+.5+side*(i/6==0?4:10);
                if(i==0){x=s.x+.5;z=s.z+.5;}
            }
            if(paired){
                approach=Approach.at(s,i);
                x=approach.x()+.5;z=approach.z()+.5;
            }
            if(s==Site.BURN){x=s.x+.5-i/3*4;z=.5+(i%3-1)*6;}
            var test=new Vec3(x,Site.FLOOR,z);
            var bounds=p.getBoundingBox().move(test.subtract(p.position())).inflate(1.25,0,1.25)
                .expandTowards(0,s==Site.SKY?Ravine.ENTRY_HEIGHT+4:4,0);
            if(level.noCollision(p,bounds)&&level.getEntities(p,bounds).isEmpty()&&
                    !level.getBlockState(BlockPos.containing(test).below()).getCollisionShape(level,BlockPos.containing(test).below()).isEmpty()){
                pos=test;break;
            }
        }
        if(pos==null)return fail(p,"full");
        var before=origin(p);
        boolean fromOutside=!onMap(p.level())&&!MissionRuntime.away(p);
        float facing=approach!=null?approach.yaw():s==Site.PORT?(pos.x>0?90:-90):s==Site.BURN?90:
            s==Site.PASS||s==Site.SKY||pos.z>s.z?180:0;
        if(s==Site.SKY)pos=pos.add(0,Ravine.ENTRY_HEIGHT,0);
        if(!p.teleportTo(level,pos.x,pos.y,pos.z,Set.of(),facing,0))return fail(p,"missing");
        if(fromOutside)p.getPersistentData().put(HOME,before);
        p.getPersistentData().remove(MissionRuntime.TAG);
        p.fallDistance=0;
        instances.get(level).join(p);
        p.sendSystemMessage(msg(s.id+".hint"));
        return 1;
    }
    static int leave(ServerPlayer p){
        if(p.getVehicle() instanceof MissionUnit&&(current(p.level())!=null||MissionRuntime.away(p)))p.stopRiding();
        if(busy(p))return fail(p,"busy");
        if(!onMap(p.level())&&!MissionRuntime.away(p))return fail(p,"outside");
        var home=p.getPersistentData().getCompound(HOME);
        var id=ResourceLocation.tryParse(home.getString("world"));
        if(id==null)return fail(p,"missing");
        var l=p.server.getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if(l==null)return fail(p,"missing");
        var pos=new Vec3(home.getDouble("x"),home.getDouble("y"),home.getDouble("z"));
        l.getChunkAt(BlockPos.containing(pos));
        if(!l.noCollision(p,p.getBoundingBox().move(pos.subtract(p.position())))||
           !p.teleportTo(l,pos.x,pos.y,pos.z,Set.of(),home.getFloat("yaw"),home.getFloat("pitch")))return fail(p,"blocked");
        p.fallDistance=0;p.getPersistentData().remove(HOME);p.getPersistentData().remove(MissionRuntime.TAG);return 1;
    }
    private static boolean prepare(ServerLevel level,Site site){
        if(level.dimension()!=dimension(site)||!level.isEmptyBlock(STAMP))return false;
        var plan=new Blueprint(site);
        var blocks=new HashMap<String,BlockState>();
        for(var e:plan.cells.entrySet()){
            var c=e.getKey();
            var pos=new BlockPos(c.x(),Site.FLOOR+c.y(),c.z());
            var desired=blocks.computeIfAbsent(e.getValue(),k->BuiltInRegistries.BLOCK
                .getOptional(ResourceLocation.parse(k)).orElseThrow().defaultBlockState());
            desired=Materials.finish(plan,c,desired);
            var state=level.getBlockState(pos);
            if(!state.isAir()&&state!=desired)return false;
        }
        for(var e:plan.cells.entrySet()){
            var c=e.getKey();var pos=new BlockPos(c.x(),Site.FLOOR+c.y(),c.z());
            var state=Materials.finish(plan,c,blocks.get(e.getValue()));
            if(!level.setBlock(pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE)&&level.getBlockState(pos)!=state)return false;
        }
        return level.setBlock(STAMP,Blocks.REINFORCED_DEEPSLATE.defaultBlockState(),2);
    }
    private static void unload(LevelEvent.Unload event){
        if(event.getLevel() instanceof ServerLevel l){instances.remove(l);MissionRuntime.unload(l);}
    }
    private static void tick(LevelTickEvent.Post event){
        if(!(event.getLevel() instanceof ServerLevel level))return;
        Site s=current(level);if(s==null){MissionRuntime.tick(level);return;}
        if(level.players().isEmpty()){
            var m=instances.remove(level);if(m!=null)m.close(level);
            return;
        }
        if(!instances.containsKey(level)&&!level.getBlockState(STAMP).is(Blocks.REINFORCED_DEEPSLATE))return;
        instances.computeIfAbsent(level,l->new Mechanisms(s,l)).tick(level);
    }
}

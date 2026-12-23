package dev.capsulearena.maps;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import dev.capsulearena.maps.api.MissionSpec;
import java.io.Reader;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.resources.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Internal storage shared by the commands and public API. No world edits on imported maps. */
public final class MissionRuntime {
    private static final org.slf4j.Logger LOG=LogUtils.getLogger();
    private static final Gson GSON=new Gson();
    private static final Map<String,MissionSpec> JAVA=new TreeMap<>();
    private static volatile Map<String,MissionSpec> packs=Map.of();
    private static volatile Casting casting=Casting.NONE;
    static Casting casting(){return casting;}
    private static final Map<ServerLevel,FieldObjective> active=new IdentityHashMap<>();
    static final String TAG=ArenaMaps.ID+".customMission";
    static final String ROOT="capsulearena_maps/missions";
    private MissionRuntime(){}
    public static synchronized void register(MissionSpec spec){
        if(packs.containsKey(spec.id())||JAVA.putIfAbsent(spec.id(),spec)!=null)throw new IllegalArgumentException("duplicate mission "+spec.id());
    }
    static MissionSpec parse(ResourceLocation file,Reader reader){
        var doc=JsonParser.parseReader(reader).getAsJsonObject();
        var path=file.getPath();
        String id=file.getNamespace()+":"+path.substring(ROOT.length()+1,path.length()-5);
        if(doc.has("id")&&!id.equals(doc.get("id").getAsString()))throw new IllegalArgumentException("id differs from file path");
        doc.addProperty("id",id);
        checkPoint(doc.getAsJsonObject("entry"));
        for(var row:doc.getAsJsonArray("spawns")){
            var obj=row.getAsJsonObject();
            checkPoint(obj.getAsJsonObject("position"));
            for(var field:obj.keySet())if(!Set.of("key","atTick","position","role","unit","hp","required","after").contains(field))
                throw new IllegalArgumentException("unsupported spawn property "+field);
            if(!obj.has("atTick")||!obj.has("required"))throw new IllegalArgumentException("missing atTick or required");
        }
        return GSON.fromJson(doc,MissionSpec.class);
    }
    private static void checkPoint(JsonObject p){
        for(String k:List.of("x","y","z"))if(p==null||!p.has(k)||!p.getAsJsonPrimitive(k).isNumber())
            throw new IllegalArgumentException("missing coordinate "+k);
    }
    static void reload(AddReloadListenerEvent e){
        e.addListener((ResourceManagerReloadListener)manager->{
            var fresh=new TreeMap<String,MissionSpec>();
            for(var ent:manager.listResources(ROOT,k->k.getPath().endsWith(".json")).entrySet()){
                try(var r=ent.getValue().openAsReader()){
                    var spec=parse(ent.getKey(),r);
                    synchronized(MissionRuntime.class){
                        if(JAVA.containsKey(spec.id()))throw new IllegalArgumentException("id already owned by Java API");
                    }
                    fresh.put(spec.id(),spec);
                }catch(Exception err){LOG.error("Rejected mission {} from {}: {}",ent.getKey(),ent.getValue().sourcePackId(),err.toString());}
            }
            packs=Collections.unmodifiableMap(fresh);
            LOG.info("[Maps API] loaded {}",fresh.keySet());
            var roles=Casting.NONE;
            for(var ent:new TreeMap<>(manager.listResources(Casting.ROOT,k->k.getPath().endsWith(".json"))).entrySet()){
                try(var r=ent.getValue().openAsReader()){roles=roles.with(Casting.parse(r));}
                catch(Exception err){LOG.error("Rejected casting {} from {}: {}",ent.getKey(),ent.getValue().sourcePackId(),err.toString());}
            }
            casting=roles;
            LOG.info("[Maps API] cast {} roles",roles.entries().size());
        });
    }
    public static synchronized Map<String,MissionSpec> available(MinecraftServer server){
        Objects.requireNonNull(server);
        var result=new TreeMap<>(packs);result.putAll(JAVA);return Collections.unmodifiableMap(result);
    }
    static boolean away(ServerPlayer p){return p.getPersistentData().contains(TAG);}
    private static boolean reject(ServerPlayer p,String why){p.sendSystemMessage(ArenaMaps.msg(why));return false;}
    public static boolean start(ServerPlayer p,String key){
        if(!p.server.isSameThread())throw new IllegalStateException("run on server thread");
        if(!p.isCreative()||ArenaMaps.busy(p))return reject(p,"busy");
        var spec=available(p.server).get(key);
        if(spec==null)return reject(p,"unknown_mission");
        if(!FieldObjective.available(p,new MissionPlan(spec,casting)))return false;
        var dim=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(spec.dimension()));
        var l=p.server.getLevel(dim);
        if(l==null||ArenaMaps.current(l)!=null)return reject(p,"map_unavailable");
        var room=active.get(l);
        if(room!=null&&room.plan!=null&&!spec.equals(room.custom))return reject(p,"map_in_use");
        var entry=spec.entry();
        Vec3 destination=null;
        for(int d:new int[]{0,4,-4,8,-8,12,-12}){
            var v=new Vec3(entry.x()+d,entry.y(),entry.z());
            if(room!=null&&room.occupied(v,p))continue;
            var here=BlockPos.containing(v);
            if(!l.getWorldBorder().isWithinBounds(here)||l.isOutsideBuildHeight(here))continue;
            l.getChunkAt(here);
            var box=new AABB(v.x-1,v.y,v.z-1,v.x+1,v.y+3.5,v.z+1);
            if(l.noCollision(p,box)&&l.getEntities(p,box).isEmpty()&&!l.getBlockState(here.below()).getCollisionShape(l,here.below()).isEmpty()){
                destination=v;break;
            }
        }
        if(destination==null)return reject(p,"full");
        var before=ArenaMaps.origin(p);
        boolean remember=!away(p)&&!ArenaMaps.onMap(p.level());
        if(!p.teleportTo(l,destination.x,destination.y,destination.z,Set.of(),180,0))return reject(p,"missing");
        if(remember)p.getPersistentData().put(ArenaMaps.HOME,before);
        p.getPersistentData().putString(TAG,key);p.fallDistance=0;
        if(room==null||room.plan==null){
            room=new FieldObjective(spec);active.put(l,room);
        }
        room.join(p);
        LOG.info("[Maps API] start {} in {}",key,spec.dimension());
        return true;
    }
    public static boolean leave(ServerPlayer p){
        if(!p.server.isSameThread())throw new IllegalStateException("run on server thread");
        return ArenaMaps.leave(p)>0;
    }
    static void tick(ServerLevel l){
        var room=active.get(l);if(room==null)return;
        room.tick(l);
        if(room.plan==null)active.remove(l);
    }
    static void unload(ServerLevel l){var room=active.remove(l);if(room!=null)room.reset(l);}
    static void stopped(ServerStoppedEvent e){active.clear();packs=Map.of();casting=Casting.NONE;}
}

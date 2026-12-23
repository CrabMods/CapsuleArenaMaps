package dev.capsulearena.maps;

import dev.capsulearena.content.ContentPacks;
import dev.capsulearena.data.UnitRegistry;
import io.netty.util.AttributeKey;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.ConfigurationTask;
import net.neoforged.neoforge.network.configuration.ICustomConfigurationTask;
import net.neoforged.neoforge.network.event.*;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Mandatory for every connection, including a standalone installation.
 * The framework's manifest and collectible checks continue to run independently. */
final class RosterCheck {
    private static final ConfigurationTask.Type TASK=new ConfigurationTask.Type(id("unit_roster"));
    private static final AttributeKey<RosterDigest> EXPECTED=AttributeKey.valueOf("capsulearena_maps.serverRoster");
    private static RosterDigest cached;
    private static long generation=-1;
    private static ResourceLocation id(String name){return ResourceLocation.fromNamespaceAndPath(ArenaMaps.ID,name);}
    private static synchronized RosterDigest current(){
        var ids=UnitRegistry.getUnitIds();long gen=UnitRegistry.contentGeneration();
        if(cached!=null&&gen==generation)return cached;
        var packs=ContentPacks.get();
        cached=RosterDigest.compute(ids,packs==null?"":packs.manifestFingerprint(),key->{
            var u=UnitRegistry.getUnit(key);
            var signature=new StringBuilder(u.getModelId()).append('/').append(u.getHp()).append('/').append(u.getAttack()).append('/').append(u.getDefense());
            for(int i=0;i<4;i++){
                var w=u.getCombatWeapon(i);
                signature.append('/').append(w==null?"-":String.valueOf(w.getSourceWeaponId()));
            }
            return signature.toString();
        },packs==null?Map.of():packs.units());
        generation=gen;
        return cached;
    }
    static void tasks(RegisterConfigurationTasksEvent event){
        var listener=event.getListener();
        var expected=current();
        event.register(new ICustomConfigurationTask(){
            @Override public ConfigurationTask.Type type(){return TASK;}
            @Override public void run(Consumer<CustomPacketPayload> sender){
                listener.getConnection().channel().attr(EXPECTED).set(expected);
                sender.accept(Query.INSTANCE);
            }
        });
    }
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("3").configurationToClient(Query.TYPE,Query.CODEC,(q,ctx)->{
            var p=current();ctx.reply(new Answer(p.count(),p.hash()));
        }).configurationToServer(Answer.TYPE,Answer.CODEC,RosterCheck::answer);
    }
    private static void answer(Answer a,IPayloadContext ctx){
        var p=ctx.connection().channel().attr(EXPECTED).getAndSet(null);
        if(p==null||!p.accepts(a.count,a.hash)){
            ctx.disconnect(Component.literal("机体清单不一致，请同步完整内容包并重启。 Unit roster mismatch. Server "+
                (p==null?0:p.count())+", client "+a.count));return;
        }
        com.mojang.logging.LogUtils.getLogger().info("[Maps] roster accepted count={} digest={}",p.count(),p.hash());
        ctx.finishCurrentTask(TASK);
    }
    private enum Query implements CustomPacketPayload {
        INSTANCE;
        static final Type<Query> TYPE=new Type<>(id("roster_request"));
        static final StreamCodec<FriendlyByteBuf,Query> CODEC=StreamCodec.unit(INSTANCE);
        public Type<Query> type(){return TYPE;}
    }
    private record Answer(int count,String hash) implements CustomPacketPayload{
        static final Type<Answer> TYPE=new Type<>(id("roster_response"));
        static final StreamCodec<FriendlyByteBuf,Answer> CODEC=StreamCodec.of(
            (b,v)->{b.writeVarInt(v.count);b.writeUtf(v.hash,64);},b->new Answer(b.readVarInt(),b.readUtf(64)));
        public Type<Answer> type(){return TYPE;}
    }
}

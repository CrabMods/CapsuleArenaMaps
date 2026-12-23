package dev.capsulearena.maps;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record Debrief(String id,String dimension,String title,int required,int outcome,int ticks,int kills,int goals,int lost,int damage) implements CustomPacketPayload {
    static final Type<Debrief> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(ArenaMaps.ID,"mission_result"));
    static final StreamCodec<RegistryFriendlyByteBuf,Debrief> CODEC=StreamCodec.of(
        (b,v)->{b.writeUtf(v.id,120);b.writeUtf(v.dimension,256);b.writeUtf(v.title,64);b.writeVarInt(v.required);b.writeVarInt(v.outcome);b.writeVarInt(v.ticks);b.writeVarInt(v.kills);
            b.writeVarInt(v.goals);b.writeVarInt(v.lost);b.writeVarInt(v.damage);},
        b->new Debrief(b.readUtf(120),b.readUtf(256),b.readUtf(64),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt()));
    public Type<Debrief> type(){return TYPE;}
    static void register(RegisterPayloadHandlersEvent e){
        e.registrar("3").playToClient(TYPE,CODEC,(r,ctx)->ctx.enqueueWork(()->MapClient.result(r)));
    }
}

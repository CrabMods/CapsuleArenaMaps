package dev.capsulearena.maps;

import net.minecraft.gametest.framework.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ArenaMaps.ID)
@PrefixGameTestTemplate(false)
public final class MapsGameTests {
    @GameTest(templateNamespace=ArenaMaps.ID,template="empty",timeoutTicks=80)
    public static void external_mission_registry(GameTestHelper h){
        var pt=new dev.capsulearena.maps.api.MissionSpec.Point(0,64,1);
        var enemy=new dev.capsulearena.maps.api.MissionSpec.Spawn("solo",23,pt,"gun","90004",4000,true,java.util.List.of());
        var spec=new dev.capsulearena.maps.api.MissionSpec(1,"range:test","Test","range:plot",pt,600,0,2,1,java.util.List.of(enemy));
        dev.capsulearena.maps.api.MissionApi.register(spec);
        h.assertTrue(dev.capsulearena.maps.api.MissionApi.missions(h.getLevel().getServer()).get("range:test").equals(spec),"API discovery");
        var state=new MissionPlan(spec,Casting.NONE);state.elapsed=23;
        h.assertTrue(state.destroyed(0)&&state.victory(),"explicit required target");
        h.succeed();
    }
    @GameTest(templateNamespace=ArenaMaps.ID,template="empty",timeoutTicks=80)
    public static void facade_breach_and_restore(GameTestHelper h){
        var l=h.getLevel();
        var p=h.absolutePos(new BlockPos(1,1,1));
        var q=p.above();var r=q.above();
        var a=l.getBlockState(p);var b=l.getBlockState(q);var c=l.getBlockState(r);
        var panel=(StreetKit.Facade)BuiltInRegistries.BLOCK.get(ResourceLocation.parse("capsulearena_maps:facade"));
        try{
            l.setBlock(p,panel.defaultBlockState(),2);l.setBlock(q,panel.defaultBlockState(),2);l.setBlock(r,Blocks.STONE.defaultBlockState(),2);
            var arrow=net.minecraft.world.entity.EntityType.ARROW.create(l);
            var hit=new net.minecraft.world.phys.BlockHitResult(p.getCenter(),net.minecraft.core.Direction.UP,p,false);
            l.getBlockState(p).onProjectileHit(l,l.getBlockState(p),hit,arrow);
            h.assertTrue(l.getBlockState(p).getCollisionShape(l,p).isEmpty()&&l.getBlockState(q).getCollisionShape(l,q).isEmpty(),"breach");
            h.assertTrue(l.getBlockState(r).is(Blocks.STONE)&&l.getBlockTicks().hasScheduledTick(p,panel),"scope or repair timer");
            panel.tick(l.getBlockState(p),l,p,l.random);
            h.assertTrue(!l.getBlockState(p).getCollisionShape(l,p).isEmpty(),"collision after repair");
        }finally{l.setBlock(p,a,2);l.setBlock(q,b,2);l.setBlock(r,c,2);}
        h.succeed();
    }
    @GameTest(templateNamespace=ArenaMaps.ID,template="empty",timeoutTicks=200)
    public static void lift_support_reload_and_obstruction(GameTestHelper h){
        var l=h.getLevel();
        var volume=BlockPos.betweenClosed(-3,80,7,3,87,13);
        for(var p:BlockPos.betweenClosed(-5,80,5,5,80,15))l.getChunkAt(p);
        for(var p:volume)h.assertTrue(l.isEmptyBlock(p),"test area already occupied");
        try {
            for(var p:BlockPos.betweenClosed(-3,80,7,3,80,13))
                l.setBlock(p,Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState(),2);
            var m=new Mechanisms(Site.PORT,l);
            var obstacle=new BlockPos(1,81,9);
            l.setBlock(obstacle,Blocks.STONE.defaultBlockState(),2);
            for(int i=0;i<120;i++)m.tick(l);
            h.assertTrue(l.getBlockState(obstacle).is(Blocks.STONE)&&l.isEmptyBlock(obstacle.east()),"lift crossed obstruction");
            l.setBlock(obstacle,Blocks.AIR.defaultBlockState(),2);
            for(int i=0;i<70;i++)m.tick(l);
            for(var p:volume)h.assertTrue(l.getBlockState(p).is(Blocks.WAXED_CUT_COPPER),"gap at "+p);
            m=new Mechanisms(Site.PORT,l);
            for(int i=0;i<100;i++)m.tick(l);
            for(var p:volume)h.assertTrue(p.getY()==80?l.getBlockState(p).is(Blocks.WAXED_CUT_COPPER_SLAB):l.isEmptyBlock(p),"return: "+p);
        }finally{for(var p:volume)l.setBlock(p,Blocks.AIR.defaultBlockState(),2);}
        for(var p:volume)h.assertTrue(l.isEmptyBlock(p),"fixture cleanup");
        h.succeed();
    }
    @GameTest(templateNamespace=ArenaMaps.ID,template="empty",timeoutTicks=80)
    public static void arena_dimension_codecs_and_palette(GameTestHelper h) throws java.io.IOException {
        // GameTestServer constructs its own test world. Use the game's registry-aware
        // codec here and verify actual server dimensions in the multiplayer session.
        var server=h.getLevel().getServer();
        var ops=server.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        for(var site:Site.values()){
            var file=ArenaMaps.dimension(site).location().withPath("dimension/"+site.worldId()+".json");
            try(var reader=server.getResourceManager().openAsReader(file)){
                var stem=net.minecraft.world.level.dimension.LevelStem.CODEC
                    .parse(ops,com.google.gson.JsonParser.parseReader(reader)).getOrThrow();
                h.assertTrue(stem.generator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource,"non-flat site");
                var flat=(net.minecraft.world.level.levelgen.FlatLevelSource)stem.generator();
                h.assertTrue(flat.settings().getLayers().size()==1&&flat.settings().getLayers().getFirst().is(Blocks.BEDROCK),"unexpected floor");
            }
            var blocks=new java.util.HashSet<>(new Blueprint(site).cells.values());
            for(String key:blocks){
                var b=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(key));
                h.assertTrue(b.isPresent()&&b.get()!=Blocks.AIR,"unresolved "+key);
                if(b.get() instanceof Materials.Sandstone)
                    h.assertTrue(b.get().defaultBlockState().getMapColor(h.getLevel(),BlockPos.ZERO)
                        !=net.minecraft.world.level.material.MapColor.NONE,"invisible minimap: "+key);
            }
        }
        h.succeed();
    }
    @GameTest(templateNamespace=ArenaMaps.ID,template="empty",timeoutTicks=80)
    public static void signal_physical_block(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(1,1,1));
        var l=h.getLevel();
        var original=l.getBlockState(pos);
        var b=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("capsulearena_maps:signal"));
        var s=b.defaultBlockState();
        try {
            l.setBlockAndUpdate(pos,s);
            h.assertTrue(l.getBlockEntity(pos) instanceof SignalBlock.Lamp,"missing emitter");
            h.assertTrue(s.getValue(BlockStateProperties.LIT)&&s.getLightEmission(l,pos)==15,"default light");
            l.setBlockAndUpdate(pos,s.cycle(BlockStateProperties.LIT));
            h.assertTrue(l.getBlockState(pos).getLightEmission(l,pos)==0,"could not power down");
        } finally {l.setBlockAndUpdate(pos,original);}
        h.assertTrue(l.getBlockState(pos)==original,"cleanup");
        h.succeed();
    }
}

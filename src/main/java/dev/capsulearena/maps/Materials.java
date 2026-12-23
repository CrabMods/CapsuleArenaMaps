package dev.capsulearena.maps;

import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.*;

/** A material's light band and tile phase are part of the world, not individual block entities. */
final class Materials {
    static final IntegerProperty TONE=IntegerProperty.create("tone",0,7);
    static final IntegerProperty TILE=IntegerProperty.create("tile",0,63);
    static final int[] COLORS={0x7a605b,0x907365,0xa78573,0xbb9d82,0xceb599,0xe2c9ab,0xf2dfca,0xffffff};
    static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ArenaMaps.ID);
    static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ArenaMaps.ID);
    static final List<DeferredBlock<? extends Block>> ROCKS=new ArrayList<>();
    static void register(IEventBus bus){
        for(String key:List.of("strata","chalk","dune","grit","clay","ivory","rock","street","asphalt","smoke_glass","lit_office","day_glass","silver_glass","tuff","center_x","center_z","dash_x","dash_z","zebra_x","zebra_z","hatch","quay","pier","drain","seam","fan","shop","road_crack","silt","scrub")){
            boolean wall=key.equals("strata")||key.equals("chalk");
            boolean tinted=wall||Set.of("dune","grit","clay","ivory","rock").contains(key);
            var mat=BLOCKS.register(key,()->{
                if(wall)return new Cliff();
                if(tinted)return new Sandstone();
                return new Block(BlockBehaviour.Properties.of().strength(1.8f).mapColor(MapColor.STONE)
                    .lightLevel(s->key.equals("lit_office")?9:0));
            });
            if(tinted)ROCKS.add(mat);
            ITEMS.registerSimpleBlockItem(mat);
        }
        BLOCKS.register(bus);ITEMS.register(bus);
        bus.addListener(Materials::creative);
    }
    private static void creative(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.BUILDING_BLOCKS)ITEMS.getEntries().forEach(i->e.accept(i.get()));
    }
    static class Sandstone extends Block {
        Sandstone(){
            super(BlockBehaviour.Properties.of().strength(1.8f).mapColor(MapColor.SAND).sound(SoundType.STONE));
            registerDefaultState(defaultBlockState().setValue(TONE,7));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(TONE);}
    }
    static final class Cliff extends Sandstone {
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(TONE,TILE);}
    }
    static BlockState finish(Blueprint plan,Blueprint.Cell p,BlockState s){
        if(!s.hasProperty(TONE))return StreetKit.orient(s,plan.bearings.get(p));
        int tint=plan.light.getOrDefault(p,7);
        s=s.setValue(TONE,tint);
        if(s.hasProperty(TILE))s=s.setValue(TILE,Math.floorMod(p.x()+p.z(),8)+8*Math.floorMod(7-p.y(),8));
        return s;
    }
}

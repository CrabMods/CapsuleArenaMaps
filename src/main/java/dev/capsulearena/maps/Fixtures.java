package dev.capsulearena.maps;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.*;

final class Fixtures {
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ArenaMaps.ID);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ArenaMaps.ID);
    private static final Map<String,DeferredBlock<Detail>> BY_NAME=new HashMap<>();
    static void register(IEventBus bus){
        for(String key:List.of("net","net_splice","awning","compressor","meter","pipe","rail","bollard","lamppost",
                              "lantern","roof_lip","planter","scree","weeds","verge","balcony","canopy","tree_trunk",
                              "mast","wreckage","vending","locker")){
            var holder=BLOCKS.register(key,()->new Detail(key));
            BY_NAME.put(ArenaMaps.ID+":"+key,holder);
            if(!key.equals("net_splice"))ITEMS.registerSimpleBlockItem(holder);
        }
        BLOCKS.register(bus);ITEMS.register(bus);bus.addListener(Fixtures::tab);
    }
    static Block block(String id){return Objects.requireNonNull(BY_NAME.get(id),id).get();}
    private static void tab(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS)ITEMS.getEntries().forEach(x->e.accept(x.get()));
    }
    static final class Detail extends Block {
        private final String kind;
        Detail(String key){
            super(BlockBehaviour.Properties.of().strength(1.6f).noOcclusion()
                .mapColor(key.startsWith("net")||key.equals("weeds")?MapColor.NONE:MapColor.STONE)
                .sound(SoundType.METAL).lightLevel(s->key.equals("lantern")?12:key.equals("vending")?6:key.equals("mast")?3:0));
            kind=key;
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            b.add(BlockStateProperties.HORIZONTAL_FACING);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c){
            var dir=c.getClickedFace();
            if(!dir.getAxis().isHorizontal())dir=c.getHorizontalDirection().getOpposite();
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,dir);
        }
        @Override protected BlockState rotate(BlockState s,Rotation r){
            return s.setValue(BlockStateProperties.HORIZONTAL_FACING,r.rotate(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }
        @Override protected BlockState mirror(BlockState s,Mirror m){
            return rotate(s,m.getRotation(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }
        static VoxelShape oriented(Direction d,int x,int y,int z,int X,int Y,int Z){
            return switch(d){
                case EAST->box(16-Z,y,x,16-z,Y,X);
                case WEST->box(z,y,16-X,Z,Y,16-x);
                case SOUTH->box(16-X,y,16-Z,16-x,Y,16-z);
                default->box(x,y,z,X,Y,Z);
            };
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){
            var d=s.getValue(BlockStateProperties.HORIZONTAL_FACING);
            return switch(kind){
                case "net","net_splice"->oriented(d,7,0,0,9,16,16);
                case "compressor"->box(1,0,1,15,11,15);
                case "meter","pipe"->oriented(d,4,0,11,12,16,16);
                case "rail"->oriented(d,0,0,6,16,13,10);
                case "roof_lip"->oriented(d,0,0,0,16,4,4);
                case "awning"->oriented(d,0,5,3,16,15,16);
                case "balcony"->oriented(d,0,0,3,16,12,16);
                case "bollard"->box(5,0,5,11,11,11);
                case "lamppost","tree_trunk"->box(6,0,6,10,16,10);
                case "mast"->box(5,0,5,11,13,11);
                case "vending","locker"->oriented(d,2,0,5,14,16,16);
                case "wreckage"->box(1,0,1,15,9,15);
                case "lantern"->box(1,5,1,15,13,15);
                case "planter"->box(0,0,0,16,9,16);
                case "scree","weeds","verge"->box(0,0,0,16,5,16);
                default->Shapes.block();
            };
        }
        @Override protected VoxelShape getCollisionShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){
            return switch(kind){
                case "net","net_splice"->Shapes.block();
                case "scree","weeds","verge","canopy","pipe","meter","roof_lip"->Shapes.empty();
                default->getShape(s,l,p,ctx);
            };
        }
    }
}

package dev.capsulearena.maps;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.*;

final class StreetKit {
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ArenaMaps.ID);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ArenaMaps.ID);
    private static final Direction[] SIDES={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    static void register(IEventBus bus){
        for(String id:List.of("night_sign","metro_sign","exit_sign","viaduct_rail","viaduct_girder","facade")){
            var block=BLOCKS.register(id,()->id.equals("facade")?new Facade():new Fitting(id));
            ITEMS.registerSimpleBlockItem(block);
        }
        BLOCKS.register(bus);ITEMS.register(bus);bus.addListener(StreetKit::tab);
    }
    private static void tab(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS)
            ITEMS.getEntries().forEach(it->e.accept(it.get()));
    }
    static BlockState orient(BlockState state,Integer bearing){
        return bearing==null?state:state.setValue(BlockStateProperties.HORIZONTAL_FACING,SIDES[bearing]);
    }
    static final class Fitting extends Block {
        final boolean panel,rail;
        Fitting(String id){
            super(BlockBehaviour.Properties.of().noOcclusion().strength(2).sound(SoundType.METAL)
                .lightLevel(s->id.endsWith("sign")?12:0));
            panel=id.endsWith("sign");rail=id.endsWith("rail");
            registerDefaultState(orient(defaultBlockState(),0));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            b.add(BlockStateProperties.HORIZONTAL_FACING);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
            Direction dir=ctx.getClickedFace();
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                panel&&dir.getAxis().isHorizontal()?dir:ctx.getHorizontalDirection().getOpposite());
        }
        @Override protected BlockState rotate(BlockState s,Rotation r){
            return s.setValue(BlockStateProperties.HORIZONTAL_FACING,r.rotate(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }
        @Override protected BlockState mirror(BlockState s,Mirror m){
            return rotate(s,m.getRotation(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){
            Direction d=s.getValue(BlockStateProperties.HORIZONTAL_FACING);
            if(panel)return switch(d){
                case SOUTH -> box(0,0,0,16,16,4);case EAST -> box(0,0,0,4,16,16);
                case WEST -> box(12,0,0,16,16,16);default -> box(0,0,12,16,16,16);
            };
            boolean x=d.getAxis()==Direction.Axis.Z;
            if(rail)return x?box(0,0,6,16,15,10):box(6,0,0,10,15,16);
            return x?box(0,0,3,16,16,13):box(3,0,0,13,16,16);
        }
    }
    /** A breach is a scheduled state on an authored panel. Replacing a panel cancels its repair. */
    static final class Facade extends Block {
        Facade(){
            super(BlockBehaviour.Properties.of().strength(1.2f).sound(SoundType.GLASS).noOcclusion()
                .isSuffocating((s,l,p)->false).isViewBlocking((s,l,p)->false));
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.OPEN,false));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(BlockStateProperties.OPEN);}
        @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){
            return s.getValue(BlockStateProperties.OPEN)?Shapes.empty():Shapes.block();
        }
        @Override protected RenderShape getRenderShape(BlockState state){
            return state.getValue(BlockStateProperties.OPEN)?RenderShape.INVISIBLE:RenderShape.MODEL;
        }
        @Override protected void onProjectileHit(Level level,BlockState s,BlockHitResult hit,Projectile shot){
            if(level instanceof ServerLevel l&&!s.getValue(BlockStateProperties.OPEN))breach(l,hit.getBlockPos());
        }
        void breach(ServerLevel l,BlockPos center){
            // Bounded flood through adjacent panels. An unrelated wall across the road stays intact.
            var queue=new ArrayDeque<BlockPos>();queue.add(center.immutable());
            int removed=0;
            while(!queue.isEmpty()&&removed<300){
                BlockPos p=queue.remove();
                if(!l.hasChunkAt(p)||p.distManhattan(center)>11)continue;
                BlockState state=l.getBlockState(p);
                if(!state.is(this)||state.getValue(BlockStateProperties.OPEN))continue;
                l.setBlock(p,state.setValue(BlockStateProperties.OPEN,true),2);
                l.scheduleTick(p,this,400);removed++;
                for(Direction d:Direction.values())queue.add(p.relative(d));
            }
            if(removed>0)l.playSound(null,center,net.minecraft.sounds.SoundEvents.GLASS_BREAK,net.minecraft.sounds.SoundSource.BLOCKS,.85f,1f);
        }
        @Override protected void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){
            if(!s.getValue(BlockStateProperties.OPEN))return;
            if(!l.getEntities((net.minecraft.world.entity.Entity)null,new AABB(p).inflate(.04),e->e.isAlive()&&!e.isSpectator()).isEmpty()){
                l.scheduleTick(p,this,20);return;
            }
            l.setBlock(p,defaultBlockState(),2);
        }
    }
}

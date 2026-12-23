package dev.capsulearena.maps;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.*;

public final class SignalBlock extends Block implements EntityBlock {
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ArenaMaps.ID);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ArenaMaps.ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES=
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ArenaMaps.ID);
    private static final DeferredBlock<SignalBlock> SIGNAL=BLOCKS.register("signal",SignalBlock::new);
    private static final DeferredItem<net.minecraft.world.item.BlockItem> ITEM=ITEMS.registerSimpleBlockItem(SIGNAL);
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<Lamp>> TYPE=ENTITIES.register("signal",
        ()->BlockEntityType.Builder.of(Lamp::new,SIGNAL.get()).build(null));
    static void register(IEventBus bus){
        BLOCKS.register(bus);ITEMS.register(bus);ENTITIES.register(bus);
        bus.addListener(SignalBlock::creative);
    }
    private static void creative(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS)event.accept(ITEM.get());
    }
    private SignalBlock(){
        super(BlockBehaviour.Properties.of().strength(2).sound(SoundType.COPPER)
            .lightLevel(s->s.getValue(BlockStateProperties.LIT)?15:0));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT,true));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        b.add(BlockStateProperties.LIT);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(!player.mayBuild())return InteractionResult.PASS;
        if(!level.isClientSide)level.setBlockAndUpdate(pos,state.cycle(BlockStateProperties.LIT));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Lamp(pos,state);}
    public static final class Lamp extends BlockEntity {
        public Lamp(BlockPos pos,BlockState state){super(TYPE.get(),pos,state);}
    }
}

package dev.capsulearena.maps;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

final class SignalRenderer implements BlockEntityRenderer<SignalBlock.Lamp> {
    private static final int LIMIT=24;
    private static final ResourceLocation BEAM=ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png");
    @Override public AABB getRenderBoundingBox(SignalBlock.Lamp lamp){
        return new AABB(lamp.getBlockPos()).expandTowards(0,LIMIT,0);
    }
    @Override public void render(SignalBlock.Lamp lamp,float time,PoseStack pose,MultiBufferSource buffer,int light,int overlay){
        var level=lamp.getLevel();
        if(level==null||!lamp.getBlockState().getValue(BlockStateProperties.LIT))return;
        int height=0;
        var cursor=lamp.getBlockPos().mutable();
        while(height<LIMIT&&cursor.getY()+1<level.getMaxBuildHeight()){
            cursor.move(0,1,0);
            if(!level.getBlockState(cursor).getCollisionShape(level,cursor).isEmpty())break;
            height++;
        }
        if(height>0)BeaconRenderer.renderBeaconBeam(pose,buffer,BEAM,time,1,level.getGameTime(),1,height,0xff42f5de,.11f,.24f);
    }
}

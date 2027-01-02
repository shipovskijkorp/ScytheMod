package com.shipovskijkorp.scythes.mod.mixin;

import com.shipovskijkorp.scythes.mod.util.LightBeamMarker;
import net.minecraft.client.render.entity.DisplayEntityRenderer;
import net.minecraft.client.render.block.entity.BeaconBlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.11 {
import net.minecraft.client.render.entity.state.BlockDisplayEntityRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
//? } else {
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
//? }

@Mixin(DisplayEntityRenderer.BlockDisplayEntityRenderer.class)
public abstract class LightBeamRendererMixin {
    //? if >=1.21.1 {
    private static final Identifier SCYTHES_BEAM_TEXTURE=Identifier.ofVanilla("textures/entity/beacon_beam.png");
    //? } else {
    private static final Identifier SCYTHES_BEAM_TEXTURE=new Identifier("minecraft","textures/entity/beacon_beam.png");
    //? }

    //? if >=1.21.11 {
    @Inject(method="updateRenderState(Lnet/minecraft/entity/decoration/DisplayEntity$BlockDisplayEntity;Lnet/minecraft/client/render/entity/state/BlockDisplayEntityRenderState;F)V",at=@At("TAIL"))
    private void scythes$beamState(DisplayEntity.BlockDisplayEntity entity,BlockDisplayEntityRenderState state,float partial,CallbackInfo ci){
        boolean beam=entity.getCustomName()!=null && LightBeamMarker.NAME.equals(entity.getCustomName().getString());
        ((LightBeamMarker)state).scythes$setLightBeam(beam);
        if(beam)state.displayName=null;
    }

    @Inject(method="render(Lnet/minecraft/client/render/entity/state/BlockDisplayEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;IF)V",at=@At("HEAD"),cancellable=true)
    private void scythes$renderBeacon(BlockDisplayEntityRenderState state,MatrixStack pose,OrderedRenderCommandQueue queue,int light,float progress,CallbackInfo ci){
        if(!((LightBeamMarker)state).scythes$isLightBeam())return;
        ci.cancel();
        if(state.displayRenderState==null)return;
        float length=state.displayRenderState.transformation().interpolate(progress).getScale().y();
        if(length<=0)return;
        int height=Math.max(1,(int)Math.ceil(length));
        pose.push();
        pose.scale(1,1f/height,1);
        pose.translate(-.5,0,-.5);
        BeaconBlockEntityRenderer.renderBeam(pose,queue,SCYTHES_BEAM_TEXTURE,length/height,state.age,0,height,0xFFFFE9A0,.085f,.135f);
        pose.pop();
    }
    //? } else {
    @Inject(method="render(Lnet/minecraft/entity/decoration/DisplayEntity$BlockDisplayEntity;Lnet/minecraft/entity/decoration/DisplayEntity$BlockDisplayEntity$Data;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IF)V",at=@At("HEAD"),cancellable=true)
    private void scythes$renderBeacon(DisplayEntity.BlockDisplayEntity entity,DisplayEntity.BlockDisplayEntity.Data state,MatrixStack pose,VertexConsumerProvider vertices,int light,float progress,CallbackInfo ci){
        if(entity.getCustomName()==null||!LightBeamMarker.NAME.equals(entity.getCustomName().getString()))return;
        ci.cancel();
        if(entity.getRenderState()==null)return;
        float length=entity.getRenderState().transformation().interpolate(progress).getScale().y();
        if(length<=0)return;
        int height=Math.max(1,(int)Math.ceil(length));
        pose.push();
        pose.scale(1,1f/height,1);
        pose.translate(-.5,0,-.5);
        //? if >=1.21.1 {
        BeaconBlockEntityRenderer.renderBeam(pose,vertices,SCYTHES_BEAM_TEXTURE,MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false),length/height,entity.age,0,height,0xFFFFE9A0,.085f,.135f);
        //? } else {
        BeaconBlockEntityRenderer.renderBeam(pose,vertices,SCYTHES_BEAM_TEXTURE,MinecraftClient.getInstance().getTickDelta(),length/height,entity.age,0,height,new float[]{1f,.91f,.63f},.085f,.135f);
        //? }
        pose.pop();
    }
    //? }
}

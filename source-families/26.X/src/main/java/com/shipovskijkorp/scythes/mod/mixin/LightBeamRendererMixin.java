package com.shipovskijkorp.scythes.mod.mixin;

import com.shipovskijkorp.scythes.mod.util.LightBeamMarker;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.BlockDisplayEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DisplayRenderer.BlockDisplayRenderer.class)
public abstract class LightBeamRendererMixin {
    private static final Identifier SCYTHES_BEAM_TEXTURE=Identifier.withDefaultNamespace("textures/entity/beacon_beam.png");

    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/Display$BlockDisplay;Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;F)V",at=@At("TAIL"))
    private void scythes$beamState(Display.BlockDisplay entity,BlockDisplayEntityRenderState state,float partial,CallbackInfo ci){
        boolean beam=entity.getCustomName()!=null && LightBeamMarker.NAME.equals(entity.getCustomName().getString());
        ((LightBeamMarker)state).scythes$setLightBeam(beam);
        if(beam)state.nameTag=null;
    }

    @Inject(method="submitInner(Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IF)V",at=@At("HEAD"),cancellable=true)
    private void scythes$renderBeacon(BlockDisplayEntityRenderState state,PoseStack pose,SubmitNodeCollector collector,int light,float progress,CallbackInfo ci){
        if(!((LightBeamMarker)state).scythes$isLightBeam())return;
        ci.cancel();
        if(state.renderState==null)return;
        float length=state.renderState.transformation().get(progress).scale().y();
        if(length<=0)return;
        int height=Math.max(1,(int)Math.ceil(length));
        pose.pushPose();
        pose.scale(1,1f/height,1);
        pose.translate(-.5,0,-.5);
        BeaconRenderer.submitBeaconBeam(pose,collector,SCYTHES_BEAM_TEXTURE,length/height,state.ageInTicks,0,height,0xFFFFE9A0,.085f,.135f);
        pose.popPose();
    }
}

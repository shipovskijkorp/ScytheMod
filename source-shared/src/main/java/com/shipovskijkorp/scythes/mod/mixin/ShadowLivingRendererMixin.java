package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.util.ShadowFlags;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
//? if >=1.21.11 {
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.CameraRenderState;
//? } else {
import net.minecraft.client.render.VertexConsumerProvider;
//? }
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LivingEntityRenderer.class)
public class ShadowLivingRendererMixin {
//? if >=1.21.11 {
    @Inject(method="updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V",at=@At("TAIL"))
    private void scythes$shadowState(LivingEntity entity,LivingEntityRenderState state,float partial,CallbackInfo ci){((ShadowFlags)state).scythes$setShadowFlags(entity instanceof ShadowFlags flags?flags.scythes$shadowFlags():0);}
    @Inject(method="render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",at=@At("HEAD"),cancellable=true)
    private void scythes$hideShadowForm(LivingEntityRenderState state,MatrixStack pose,OrderedRenderCommandQueue collector,CameraRenderState camera,CallbackInfo ci){if(((ShadowFlags)state).scythes$shadowStep())ci.cancel();}
//? } else {
    @Inject(method="render(Lnet/minecraft/entity/LivingEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",at=@At("HEAD"),cancellable=true)
    private void scythes$hideShadowForm(LivingEntity entity,float yaw,float tick,MatrixStack pose,VertexConsumerProvider vertices,int light,CallbackInfo ci){if(entity instanceof ShadowFlags flags && flags.scythes$shadowStep())ci.cancel();}
//? }
}

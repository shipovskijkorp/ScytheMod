package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.util.ShadowFlags;
import net.minecraft.entity.*;
//? if >=1.21.11 {
import net.minecraft.entity.PlayerLikeEntity;
//? } else {
import net.minecraft.entity.player.PlayerEntity;
//? }
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//? if >=1.21.11 {
@Mixin(PlayerLikeEntity.class)
//? } else {
@Mixin(PlayerEntity.class)
//? }
public abstract class ShadowDimensionsMixin {
//? if >=1.21.1 {
    @Inject(method="getBaseDimensions",at=@At("HEAD"),cancellable=true)
    private void scythes$shadowSize(EntityPose pose,CallbackInfoReturnable<EntityDimensions> cir){
        if((Object)this instanceof ShadowFlags flags && flags.scythes$shadowStep())cir.setReturnValue(EntityDimensions.fixed(.45f,.45f).withEyeHeight(.38f));
    }
//? } else {
    @Inject(method="getDimensions",at=@At("HEAD"),cancellable=true)
    private void scythes$shadowSize(EntityPose pose,CallbackInfoReturnable<EntityDimensions> cir){
        if((Object)this instanceof ShadowFlags flags && flags.scythes$shadowStep())cir.setReturnValue(EntityDimensions.fixed(.45f,.45f));
    }
    @Inject(method="getActiveEyeHeight",at=@At("HEAD"),cancellable=true)
    private void scythes$shadowEye(EntityPose pose,EntityDimensions dims,CallbackInfoReturnable<Float> cir){
        if((Object)this instanceof ShadowFlags flags && flags.scythes$shadowStep())cir.setReturnValue(.38f);
    }
//? }
}

package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.util.ShadowFlags;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Avatar.class)
public abstract class ShadowDimensionsMixin {
    @Inject(method="getDefaultDimensions",at=@At("HEAD"),cancellable=true)
    private void scythes$shadowSize(Pose pose,CallbackInfoReturnable<EntityDimensions> cir){
        if((Object)this instanceof ShadowFlags flags && flags.scythes$shadowStep())cir.setReturnValue(EntityDimensions.fixed(.45f,.45f).withEyeHeight(.38f));
    }
}

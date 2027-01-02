package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.util.ShadowFlags;
import net.minecraft.entity.data.*;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(PlayerEntity.class)
public abstract class ShadowPlayerStateMixin implements ShadowFlags {
    @Unique private static final TrackedData<Integer> SCYTHES_SHADOW_FLAGS=DataTracker.registerData(PlayerEntity.class,TrackedDataHandlerRegistry.INTEGER);
    @Unique private boolean scythes$lastStep;
//? if >=1.21.1 {
    @Inject(method="initDataTracker",at=@At("TAIL"))
    private void scythes$defineShadow(DataTracker.Builder builder,CallbackInfo ci){builder.add(SCYTHES_SHADOW_FLAGS,0);}
//? } else {
    @Inject(method="initDataTracker",at=@At("TAIL"))
    private void scythes$defineShadow(CallbackInfo ci){((LivingEntity)(Object)this).getDataTracker().startTracking(SCYTHES_SHADOW_FLAGS,0);}
//? }
    @Override public int scythes$shadowFlags(){return ((LivingEntity)(Object)this).getDataTracker().get(SCYTHES_SHADOW_FLAGS);}
    @Override public void scythes$setShadowFlags(int flags){((LivingEntity)(Object)this).getDataTracker().set(SCYTHES_SHADOW_FLAGS,flags);}
    @Inject(method="tick",at=@At("TAIL"))
    private void scythes$refreshShadowSize(CallbackInfo ci){
        LivingEntity self=(LivingEntity)(Object)this;
        if(self instanceof PlayerEntity && scythes$lastStep!=scythes$shadowStep()){
            scythes$lastStep=scythes$shadowStep();self.calculateDimensions();
        }
    }
}

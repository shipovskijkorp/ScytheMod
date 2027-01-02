package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.util.ShadowFlags;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Player.class)
public abstract class ShadowPlayerStateMixin implements ShadowFlags {
    @Unique private static final EntityDataAccessor<Integer> SCYTHES_SHADOW_FLAGS = SynchedEntityData.defineId(Player.class, EntityDataSerializers.INT);
    @Unique private boolean scythes$lastStep;
    @Inject(method="defineSynchedData",at=@At("TAIL"))
    private void scythes$defineShadow(SynchedEntityData.Builder builder, CallbackInfo ci){builder.define(SCYTHES_SHADOW_FLAGS,0);}
    @Override public int scythes$shadowFlags(){return ((LivingEntity)(Object)this).getEntityData().get(SCYTHES_SHADOW_FLAGS);}
    @Override public void scythes$setShadowFlags(int flags){((LivingEntity)(Object)this).getEntityData().set(SCYTHES_SHADOW_FLAGS,flags);}
    @Inject(method="tick",at=@At("TAIL"))
    private void scythes$refreshShadowSize(CallbackInfo ci){
        LivingEntity self=(LivingEntity)(Object)this;
        if(self instanceof Player && scythes$lastStep!=scythes$shadowStep()){
            scythes$lastStep=scythes$shadowStep();self.refreshDimensions();
        }
    }
}

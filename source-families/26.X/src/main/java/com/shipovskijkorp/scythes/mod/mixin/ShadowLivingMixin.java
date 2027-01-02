package com.shipovskijkorp.scythes.mod.mixin;

import com.shipovskijkorp.scythes.mod.ability.ShadowAbilities;
import com.shipovskijkorp.scythes.mod.ability.LightAbilities;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import com.shipovskijkorp.scythes.mod.util.ShadowDamage;
import com.shipovskijkorp.scythes.mod.util.ShadowFlags;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(LivingEntity.class)
public abstract class ShadowLivingMixin {
    @Inject(method="hurtServer",at=@At("HEAD"),cancellable=true)
    private void scythes$protectShadow(ServerLevel world,DamageSource source,float amount,CallbackInfoReturnable<Boolean> cir){
        LivingEntity self=(LivingEntity)(Object)this;
        if(self instanceof ServerPlayer player && source.is(DamageTypes.FELL_OUT_OF_WORLD) && ShadowAbilities.rescueVoid(player)){cir.setReturnValue(false);return;}
        if(self instanceof Player && ShadowAbilities.stepping(self) && !source.is(ShadowDamage.LIGHT) && source.getEntity()!=null){cir.setReturnValue(false);return;}
        if(self instanceof ShadowEntity shadow && shadow.getOwnerPlayer()!=null && source.getEntity() instanceof LivingEntity attacker &&
                (attacker==shadow.getOwnerPlayer() || attacker.isAlliedTo(shadow.getOwnerPlayer()))){cir.setReturnValue(false);}
    }
    @Inject(method="checkTotemDeathProtection",at=@At("HEAD"),cancellable=true)
    private void scythes$lightRescue(DamageSource source,CallbackInfoReturnable<Boolean> cir){
        if((Object)this instanceof ServerPlayer player && !source.is(DamageTypes.FELL_OUT_OF_WORLD) && LightAbilities.rescue(player))cir.setReturnValue(true);
    }
    @ModifyVariable(method="hurtServer",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float scythes$elementalDamage(float amount,ServerLevel world,DamageSource source,float original){return ShadowDamage.modify((LivingEntity)(Object)this,source,amount);}
    @ModifyArgs(method="getDamageAfterArmorAbsorb",at=@At(value="INVOKE",target="Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/damagesource/DamageSource;FF)F"))
    private void scythes$elementalArmor(Args args){if(ShadowDamage.isElemental(args.get(2))) args.set(3,(float)args.get(3)*.75f);}
}

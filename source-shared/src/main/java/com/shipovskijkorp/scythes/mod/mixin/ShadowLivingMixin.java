package com.shipovskijkorp.scythes.mod.mixin;

import com.shipovskijkorp.scythes.mod.ability.ShadowAbilities;
import com.shipovskijkorp.scythes.mod.ability.LightAbilities;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import com.shipovskijkorp.scythes.mod.util.ShadowDamage;
import com.shipovskijkorp.scythes.mod.util.ShadowFlags;
import net.minecraft.entity.data.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.damage.*;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(LivingEntity.class)
public abstract class ShadowLivingMixin {
//? if >=1.21.11 {
    @Inject(method="damage(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/damage/DamageSource;F)Z",at=@At("HEAD"),cancellable=true)
    private void scythes$protectShadow(ServerWorld world,DamageSource source,float amount,CallbackInfoReturnable<Boolean> cir){if(scythes$blocked(source))cir.setReturnValue(false);}
    @ModifyVariable(method="damage(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/damage/DamageSource;F)Z",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float scythes$elementalDamage(float amount,ServerWorld world,DamageSource source,float original){return ShadowDamage.modify((LivingEntity)(Object)this,source,amount);}
    @Inject(method="tryUseDeathProtector",at=@At("HEAD"),cancellable=true)
//? } else {
    @Inject(method="damage",at=@At("HEAD"),cancellable=true)
    private void scythes$protectShadow(DamageSource source,float amount,CallbackInfoReturnable<Boolean> cir){if(scythes$blocked(source))cir.setReturnValue(false);}
    @ModifyVariable(method="damage",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float scythes$elementalDamage(float amount,DamageSource source,float original){return ShadowDamage.modify((LivingEntity)(Object)this,source,amount);}
    @Inject(method="tryUseTotem",at=@At("HEAD"),cancellable=true)
//? }
    private void scythes$lightRescue(DamageSource source,CallbackInfoReturnable<Boolean> cir){
        if((Object)this instanceof ServerPlayerEntity player && !source.isOf(DamageTypes.OUT_OF_WORLD) && LightAbilities.rescue(player))cir.setReturnValue(true);
    }
    @Unique private boolean scythes$blocked(DamageSource source){
        LivingEntity self=(LivingEntity)(Object)this;
        if(self instanceof ServerPlayerEntity p && source.isOf(DamageTypes.OUT_OF_WORLD)&&ShadowAbilities.rescueVoid(p))return true;
        if(self instanceof PlayerEntity && ShadowAbilities.stepping(self) && !source.isOf(ShadowDamage.LIGHT) && source.getAttacker()!=null)return true;
        return self instanceof ShadowEntity shadow && shadow.getOwnerPlayer()!=null && source.getAttacker() instanceof LivingEntity attacker &&
                (attacker==shadow.getOwnerPlayer()||attacker.isTeammate(shadow.getOwnerPlayer()));
    }
//? if >=1.21.1 {
    @ModifyArgs(method="applyArmorToDamage",at=@At(value="INVOKE",target="Lnet/minecraft/entity/DamageUtil;getDamageLeft(Lnet/minecraft/entity/LivingEntity;FLnet/minecraft/entity/damage/DamageSource;FF)F"))
    private void scythes$elementalArmor(Args args){if(ShadowDamage.isElemental(args.get(2)))args.set(3,(float)args.get(3)*.75f);}
//? } else {
    @Redirect(method="applyArmorToDamage",at=@At(value="INVOKE",target="Lnet/minecraft/entity/DamageUtil;getDamageLeft(FFF)F"))
    private float scythes$elementalArmor(float damage,float armor,float toughness,DamageSource source,float original){
        return DamageUtil.getDamageLeft(damage,ShadowDamage.isElemental(source)?armor*.75f:armor,toughness);
    }
//? }
}

package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.ability.*;
import com.shipovskijkorp.scythes.mod.item.ShadowScytheItem;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import java.util.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerEntity.class)
public abstract class ShadowPlayerDeathMixin {
    @Unique private final Map<Integer,ItemStack> scythes$retainedShadows = new HashMap<>();
    @Inject(method="onDeath",at=@At("HEAD"))
    private void scythes$saveShadowItems(DamageSource source, CallbackInfo ci){
        ServerPlayerEntity self=(ServerPlayerEntity)(Object)this;
        ShadowAbilities.clear(self);LightAbilities.clear(self);
        scythes$retainedShadows.clear();
        for(int i=0;i<self.getInventory().size();i++){
            ItemStack stack=self.getInventory().getStack(i);
            if(!(stack.getItem() instanceof ShadowScytheItem))continue;
            stack.setDamage(stack.getDamage()+ShadowRules.deathLoss(stack.getMaxDamage()-stack.getDamage()));
            scythes$retainedShadows.put(i,stack);self.getInventory().setStack(i,ItemStack.EMPTY);
        }
    }
    @Inject(method="onDeath",at=@At("RETURN"))
    private void scythes$restoreShadowItems(DamageSource source, CallbackInfo ci){
        ServerPlayerEntity self=(ServerPlayerEntity)(Object)this;
        scythes$retainedShadows.forEach((slot,stack)->self.getInventory().setStack(slot,stack));
        scythes$retainedShadows.clear();
    }
    @Inject(method="copyFrom",at=@At("TAIL"))
    private void scythes$copyShadowItems(ServerPlayerEntity old,boolean alive,CallbackInfo ci){
        if(alive)return;
        ServerPlayerEntity self=(ServerPlayerEntity)(Object)this;
        for(int i=0;i<old.getInventory().size();i++){
            ItemStack stack=old.getInventory().getStack(i);
            if(!(stack.getItem() instanceof ShadowScytheItem))continue;
            ItemStack current=self.getInventory().getStack(i);
            if(current.getItem() instanceof ShadowScytheItem)continue;
            if(current.isEmpty())self.getInventory().setStack(i,stack.copy());else self.getInventory().insertStack(stack.copy());
        }
    }
}

package com.shipovskijkorp.scythes.mod.mixin;
import com.shipovskijkorp.scythes.mod.ability.*;
import com.shipovskijkorp.scythes.mod.item.ShadowScytheItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ShadowPlayerDeathMixin {
    @Unique private final Map<Integer,ItemStack> scythes$retainedShadows = new HashMap<>();
    @Inject(method="die",at=@At("HEAD"))
    private void scythes$saveShadowItems(DamageSource source, CallbackInfo ci){
        ServerPlayer self=(ServerPlayer)(Object)this;
        ShadowAbilities.clear(self);LightAbilities.clear(self);
        scythes$retainedShadows.clear();
        for(int i=0;i<self.getInventory().getContainerSize();i++){
            ItemStack stack=self.getInventory().getItem(i);
            if(!(stack.getItem() instanceof ShadowScytheItem))continue;
            stack.setDamageValue(stack.getDamageValue()+ShadowRules.deathLoss(stack.getMaxDamage()-stack.getDamageValue()));
            scythes$retainedShadows.put(i,stack);self.getInventory().setItem(i,ItemStack.EMPTY);
        }
    }
    @Inject(method="die",at=@At("RETURN"))
    private void scythes$restoreShadowItems(DamageSource source, CallbackInfo ci){
        ServerPlayer self=(ServerPlayer)(Object)this;
        scythes$retainedShadows.forEach((slot,stack)->self.getInventory().setItem(slot,stack));
        scythes$retainedShadows.clear();
    }
    @Inject(method="restoreFrom",at=@At("TAIL"))
    private void scythes$copyShadowItems(ServerPlayer old,boolean alive,CallbackInfo ci){
        if(alive)return;
        ServerPlayer self=(ServerPlayer)(Object)this;
        for(int i=0;i<old.getInventory().getContainerSize();i++){
            ItemStack stack=old.getInventory().getItem(i);
            if(!(stack.getItem() instanceof ShadowScytheItem))continue;
            ItemStack current=self.getInventory().getItem(i);
            if(current.getItem() instanceof ShadowScytheItem)continue;
            if(current.isEmpty())self.getInventory().setItem(i,stack.copy());else self.getInventory().add(stack.copy());
        }
    }
}

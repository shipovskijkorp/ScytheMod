package com.shipovskijkorp.scythes.mod.item;

import com.shipovskijkorp.scythes.mod.ability.ShadowAbilities;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
//? if >=1.21.11 {
import net.minecraft.item.consume.UseAction;
//? } else {
import net.minecraft.util.UseAction;
import net.minecraft.util.TypedActionResult;
//? }
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public final class ShadowScytheItem extends ScytheSwordItem {
//? if >=1.21.11 {
    public ShadowScytheItem(Settings settings){
        super(settings.component(net.minecraft.component.DataComponentTypes.USE_EFFECTS,
            new net.minecraft.component.type.UseEffectsComponent(true, true, 1.0f)));
    }
//? } else {
    public ShadowScytheItem(Settings settings){super(settings);}
//? }
//? if >=1.21.1 {
    @Override public int getMaxUseTime(ItemStack stack,LivingEntity user){return 72000;}
//? } else {
    @Override public int getMaxUseTime(ItemStack stack){return 72000;}
//? }
    @Override public UseAction getUseAction(ItemStack stack){return UseAction.NONE;}
//? if >=1.21.11 {
    @Override public ActionResult use(World world,PlayerEntity user,Hand hand){
        if(user instanceof ServerPlayerEntity player && !ShadowAbilities.beginUse(player,hand))return ActionResult.FAIL;
        user.setCurrentHand(hand);return ActionResult.CONSUME;
    }
    @Override public boolean onStoppedUsing(ItemStack stack,World world,LivingEntity user,int remaining){
        if(user instanceof ServerPlayerEntity player)ShadowAbilities.release(player,stack);
        return true;
    }
    @Override public void postHit(ItemStack stack,LivingEntity target,LivingEntity attacker){
        super.postHit(stack,target,attacker);
        if(attacker instanceof ServerPlayerEntity player)ShadowAbilities.onHit(player,target);
    }
//? } else {
    @Override public TypedActionResult<ItemStack> use(World world,PlayerEntity user,Hand hand){
        ItemStack stack=user.getStackInHand(hand);
        if(user instanceof ServerPlayerEntity player && !ShadowAbilities.beginUse(player,hand))return TypedActionResult.fail(stack);
        user.setCurrentHand(hand);return TypedActionResult.consume(stack);
    }
    @Override public void onStoppedUsing(ItemStack stack,World world,LivingEntity user,int remaining){
        if(user instanceof ServerPlayerEntity player)ShadowAbilities.release(player,stack);
    }
    @Override public boolean postHit(ItemStack stack,LivingEntity target,LivingEntity attacker){
        if(attacker instanceof ServerPlayerEntity player)ShadowAbilities.onHit(player,target);
        return super.postHit(stack,target,attacker);
    }
//? }
}

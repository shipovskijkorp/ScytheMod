package com.shipovskijkorp.scythes.mod.item;

import com.shipovskijkorp.scythes.mod.ability.ShadowAbilities;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

public final class ShadowScytheItem extends ScytheSwordItem {
    public ShadowScytheItem(Properties settings) {
        super(settings.component(net.minecraft.core.component.DataComponents.USE_EFFECTS,
            new net.minecraft.world.item.component.UseEffects(true, true, 1.0f)));
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.NONE; }

    @Override public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (user instanceof ServerPlayer player && !ShadowAbilities.beginUse(player, hand)) return InteractionResult.FAIL;
        user.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTime) {
        if (user instanceof ServerPlayer player) ShadowAbilities.release(player, stack);
        return true;
    }

    @Override public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        if (attacker instanceof ServerPlayer player) ShadowAbilities.onHit(player, target);
    }
}

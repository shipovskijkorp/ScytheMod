package com.shipovskijkorp.scythes.mod.util;

import com.shipovskijkorp.scythes.mod.ScytheMod;
import com.shipovskijkorp.scythes.mod.ability.ShadowAbilities;
import com.shipovskijkorp.scythes.mod.ability.LightAbilities;
import com.shipovskijkorp.scythes.mod.ability.ShadowRules;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;

public final class ShadowDamage {
    private ShadowDamage() {}
    public static final ResourceKey<DamageType> DARKNESS = ResourceKey.create(Registries.DAMAGE_TYPE, ScytheMod.id("darkness"));
    public static final ResourceKey<DamageType> LIGHT = ResourceKey.create(Registries.DAMAGE_TYPE, ScytheMod.id("light"));
    public static boolean isElemental(DamageSource source) { return source.is(DARKNESS) || source.is(LIGHT); }
    public static boolean isUndead(LivingEntity entity) { return entity.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD); }
    public static DamageSource source(ServerLevel world, Entity attacker, ResourceKey<DamageType> type) {
//? if >=26.4.1 {
        return new DamageSource(world.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), attacker, attacker);
//? } else {
        return world.damageSources().source(type, attacker, attacker);
//? }
    }
    public static boolean darkHit(LivingEntity target, LivingEntity attacker, float amount) {
        return elementalHit(target,attacker,amount,false);
    }
    public static boolean elementalHit(LivingEntity target, LivingEntity attacker,float amount,boolean light) {
        if (!(target.level() instanceof ServerLevel world) || !target.isAlive()) return false;
        return target.hurtServer(world,source(world,attacker,light?LIGHT:DARKNESS),amount);
    }
    public static float modify(LivingEntity target, DamageSource source, float amount) {
        if (!isElemental(source)) return amount;
        boolean light = source.is(LIGHT);
        float multiplier = target instanceof ShadowEntity guardian && guardian.isLight() ? (light?.3f:3f) : ShadowRules.elementalMultiplier(light, isUndead(target), target instanceof Mob, target instanceof ShadowEntity);
        if (!light) {
            if (source.getEntity() instanceof LivingEntity attacker && ShadowAbilities.isAuraSource(attacker)) multiplier *= 1.2f;
            if (ShadowAbilities.isVulnerable(target)) multiplier *= 1.25f;
            if (LightAbilities.isAuraSource(target)) multiplier *= .75f;
        } else {
            if (source.getEntity() instanceof LivingEntity attacker && LightAbilities.isAuraSource(attacker)) multiplier*=1.2f;
            if(LightAbilities.isVulnerable(target))multiplier*=1.25f;
        }
        return amount * multiplier;
    }
}

package com.shipovskijkorp.scythes.mod.util;

import com.shipovskijkorp.scythes.mod.ScytheMod;
import com.shipovskijkorp.scythes.mod.ability.ShadowAbilities;
import com.shipovskijkorp.scythes.mod.ability.LightAbilities;
import com.shipovskijkorp.scythes.mod.ability.ShadowRules;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
//? if >=1.21.1 {
import net.minecraft.registry.tag.EntityTypeTags;
//? }
import net.minecraft.entity.damage.*;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.MobEntity;

public final class ShadowDamage {
    private ShadowDamage() {}
    private static Identifier id(String path){
//? if >=1.21.1 {
        return ScytheMod.id(path);
//? } else {
        return new Identifier(ScytheMod.MOD_ID,path);
//? }
    }
    public static final RegistryKey<DamageType> DARKNESS = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, id("darkness"));
    public static final RegistryKey<DamageType> LIGHT = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, id("light"));
    public static boolean isElemental(DamageSource source) { return source.isOf(DARKNESS) || source.isOf(LIGHT); }
    public static boolean isUndead(LivingEntity entity) {
//? if >=1.21.1 {
        return entity.getType().isIn(EntityTypeTags.UNDEAD);
//? } else {
        return entity.isUndead();
//? }
    }
    public static DamageSource source(ServerWorld world, Entity attacker, RegistryKey<DamageType> type) {
        //? if >=1.21.11 {
        return new DamageSource(world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(type),attacker,attacker);
//? } else {
        return new DamageSource(world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(type),attacker,attacker);
//? }
    }
    public static boolean darkHit(LivingEntity target, LivingEntity attacker, float amount) {
        return elementalHit(target,attacker,amount,false);
    }
    public static boolean elementalHit(LivingEntity target, LivingEntity attacker,float amount,boolean light) {
        if (!(target.getEntityWorld() instanceof ServerWorld world) || !target.isAlive()) return false;
        //? if >=1.21.11 {
        return target.damage(world,source(world,attacker,light?LIGHT:DARKNESS),amount);
//? } else {
        return target.damage(source(world,attacker,light?LIGHT:DARKNESS),amount);
//? }
    }
    public static float modify(LivingEntity target, DamageSource source, float amount) {
        if (!isElemental(source)) return amount;
        boolean light = source.isOf(LIGHT);
        float multiplier = target instanceof ShadowEntity guardian && guardian.isLight() ? (light?.3f:3f) : ShadowRules.elementalMultiplier(light, isUndead(target), target instanceof MobEntity, target instanceof ShadowEntity);
        if (!light) {
            if (source.getAttacker() instanceof LivingEntity attacker && ShadowAbilities.isAuraSource(attacker)) multiplier *= 1.2f;
            if (ShadowAbilities.isVulnerable(target)) multiplier *= 1.25f;
            if (LightAbilities.isAuraSource(target)) multiplier *= .75f;
        } else {
            if (source.getAttacker() instanceof LivingEntity attacker && LightAbilities.isAuraSource(attacker)) multiplier*=1.2f;
            if(LightAbilities.isVulnerable(target))multiplier*=1.25f;
        }
        return amount * multiplier;
    }
}

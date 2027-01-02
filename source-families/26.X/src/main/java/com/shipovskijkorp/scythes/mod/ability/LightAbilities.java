package com.shipovskijkorp.scythes.mod.ability;

import com.shipovskijkorp.scythes.mod.ScytheMod;
import com.shipovskijkorp.scythes.mod.item.LightScytheItem;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import com.shipovskijkorp.scythes.mod.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.*;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;

public final class LightAbilities {
    private LightAbilities() {}
    private static final Map<ServerPlayer,Use> USES=new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> AURAS=new WeakHashMap<>();
    private static final Map<LivingEntity,Mark> MARKS=new WeakHashMap<>();
    private static final Identifier SPEED=ScytheMod.id("light_attack_speed"), DAMAGE=ScytheMod.id("light_attack_damage");
    private static final DustParticleOptions WHITE=new DustParticleOptions(0xFFFFFF,.75f), GOLD=new DustParticleOptions(0xFBD655,.7f);
    private static final class Use {
        final InteractionHand hand;final ItemStack stack;final ServerLevel world;
        int held,ticks;boolean beam, exhausted;
        Use(ServerPlayer p,InteractionHand h){hand=h;stack=p.getItemInHand(h);world=(ServerLevel)p.level();}
    }
    private static final class Mark {int hits,marks;long vulnerableUntil;}
    public static boolean aura(LivingEntity entity){return entity instanceof ShadowFlags flags && flags.scythes$lightAura();}
    public static boolean isAuraSource(LivingEntity entity){return aura(entity)||entity instanceof ShadowEntity shadow && shadow.isLight() && shadow.getOwnerPlayer()!=null && aura(shadow.getOwnerPlayer());}
    public static boolean isVulnerable(LivingEntity target){Mark mark=MARKS.get(target);return mark!=null&&target.level().getGameTime()<mark.vulnerableUntil;}
    private static ItemStack held(ServerPlayer p){
        if(p.getMainHandItem().getItem() instanceof LightScytheItem)return p.getMainHandItem();
        if(p.getOffhandItem().getItem() instanceof LightScytheItem)return p.getOffhandItem();
        return ItemStack.EMPTY;
    }
    private static boolean canSpend(ServerPlayer p,ItemStack s,int n){return s.getItem() instanceof LightScytheItem && (p.isCreative()||s.getMaxDamage()-s.getDamageValue()>=n);}
    private static boolean spend(ServerPlayer p,ItemStack s,int n){
        if(!canSpend(p,s,n))return false;
        if(!p.isCreative()){s.setDamageValue(s.getDamageValue()+n); if(s.getDamageValue()>=s.getMaxDamage())s.shrink(1);}
        return true;
    }
    public static boolean rescue(ServerPlayer p){
        ItemStack stack=held(p);
        if(stack.isEmpty()||ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_RESCUE)>0)return false;
        if(!spend(p,stack,ShadowRules.deathLoss(stack.getMaxDamage()-stack.getDamageValue())))return false;
        p.setHealth(Math.min(4,p.getMaxHealth()));
        for(MobEffectInstance effect:new ArrayList<>(p.getActiveEffects()))if(effect.getEffect().value().getCategory()==MobEffectCategory.HARMFUL)p.removeEffect(effect.getEffect());
        ScytheCooldowns.start(p,ScytheCooldowns.Skill.LIGHT_RESCUE,2400);
        if(p.level() instanceof ServerLevel world)world.sendParticles(GOLD,p.getX(),p.getY()+.8,p.getZ(),80,.5,.5,.5,.03);
        return true;
    }
    public static boolean beginUse(ServerPlayer p,InteractionHand hand){
        if(!p.isAlive()||p.isSpectator())return false;
        int beam=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_BEAM), flash=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_FLASH);
        if(beam>0&&flash>0){ShadowAbilities.notifyCooldown(p,Math.min(beam,flash));return false;}
        finish(p,USES.remove(p));USES.put(p,new Use(p,hand));return true;
    }
    public static void release(ServerPlayer p,ItemStack stack){
        Use use=USES.remove(p);if(use==null)return;
        if(use.beam){finish(p,use);return;}
        if(use.held<5 && stack==use.stack && p.level()==use.world && p.isAlive())flash(p,stack);
    }
    private static void flash(ServerPlayer p,ItemStack stack){
        int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_FLASH);
        if(cd>0){ShadowAbilities.notifyCooldown(p,cd);return;}
        if(!spend(p,stack,20))return;
        ScytheCooldowns.start(p,ScytheCooldowns.Skill.LIGHT_FLASH,160);
        ServerLevel world=(ServerLevel)p.level();
        for(LivingEntity target:world.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(5),t->t.distanceToSqr(p)<=25)){
            if(target==p||p.isAlliedTo(target)||target instanceof ShadowEntity shadow && shadow.getOwnerPlayer()==p){
                target.removeEffect(MobEffects.BLINDNESS);target.removeEffect(MobEffects.DARKNESS);continue;
            }
            if(!ShadowAbilities.valid(p,target))continue;
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,40));target.addEffect(new MobEffectInstance(MobEffects.GLOWING,100));
            if(target instanceof ShadowEntity shadow && !shadow.isLight()){
                Vec3 push=target.position().subtract(p.position()).normalize().scale(1.7);
                target.push(push.x,.35,push.z);
            }
            ShadowDamage.elementalHit(target,p,5,true);
        }
        p.removeEffect(MobEffects.BLINDNESS);p.removeEffect(MobEffects.DARKNESS);
        world.sendParticles(WHITE,p.getX(),p.getY()+.8,p.getZ(),100,2,.4,2,0);
    }
    public static void onHit(ServerPlayer p,LivingEntity target){
        if(!ShadowAbilities.valid(p,target))return;
        if(ShadowAbilities.light(p.level(),p.blockPosition())>=9)ShadowDamage.elementalHit(target,p,1,true);
        if(!target.isAlive())return;
        Mark mark=MARKS.computeIfAbsent(target,t->new Mark());
        if(++mark.hits<2)return;mark.hits=0;
        if(target.level() instanceof ServerLevel world)world.sendParticles(GOLD,target.getX(),target.getY()+target.getBbHeight()/2,target.getZ(),6,.2,.3,.2,0);
        if(++mark.marks>=5){
            mark.marks=0;ShadowDamage.elementalHit(target,p,1,true);mark.vulnerableUntil=target.level().getGameTime()+80;
            target.removeEffect(MobEffects.INVISIBILITY);target.setInvisible(false);
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING,80));
        }
    }
    public static void activate(ServerPlayer p){
        ItemStack stack=held(p);int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_DAWN);
        if(cd>0){ShadowAbilities.notifyCooldown(p,cd);return;}
        if(!canSpend(p,stack,100))return;
        ServerLevel world=(ServerLevel)p.level();List<ShadowEntity> spawned=new ArrayList<>();
        for(int i=0;i<2;i++){
            ShadowEntity guardian=new ShadowEntity(ScytheMod.LIGHT_GUARDIAN,world);
            BlockPos pos=ShadowAbilities.findNear(world,p.blockPosition().offset(i==0?1:-1,0,0),3,4);
            if(pos==null){spawned.forEach(Entity::discard);return;}
            guardian.snapTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,p.getYRot(),0);guardian.initializeForOwner(p);
            if(!world.addFreshEntity(guardian)){spawned.forEach(Entity::discard);return;}
            spawned.add(guardian);
        }
        spend(p,stack,100);AURAS.put(p,world.getGameTime()+400);
        ShadowAbilities.flag(p,ShadowFlags.LIGHT_AURA,true);
        ScytheCooldowns.start(p,ScytheCooldowns.Skill.LIGHT_DAWN,600);
    }
    public static void tick(ServerPlayer p){
        if(!(p.level() instanceof ServerLevel world))return;
        if(!p.isAlive()){clear(p);return;}
        Long end=AURAS.get(p);
        if(end!=null && world.getGameTime()>=end){AURAS.remove(p);ShadowAbilities.flag(p,ShadowFlags.LIGHT_AURA,false);}
        Use use=USES.get(p);
        if(use!=null){
            if(use.world!=world||!p.isUsingItem()||p.getUseItem()!=use.stack||p.getItemInHand(use.hand)!=use.stack||use.stack.isEmpty()){
                USES.remove(p);finish(p,use);
            }else if(!use.exhausted){
                if(!use.beam&&++use.held>=5){
                    int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_BEAM);
                    if(cd>0||!canSpend(p,use.stack,1)){use.exhausted=true;if(cd>0)ShadowAbilities.notifyCooldown(p,cd);}
                    else use.beam=true;
                }
                if(use.beam){
                    use.ticks++;
                    if(use.ticks%4==0&&!spend(p,use.stack,1))use.exhausted=true;
                    if(!use.exhausted)beam(p,world,use.ticks%10==1);
                    if(use.ticks>=160||use.exhausted||use.stack.isEmpty()){finish(p,use);use.exhausted=true;p.stopUsingItem();USES.remove(p);}
                }
            }
        }
        if(aura(p))world.sendParticles(GOLD,p.getX(),p.getY()+.5,p.getZ(),8,3,.2,3,0);
        int brightness=ShadowAbilities.light(world,p.blockPosition());boolean heldMain=p.getMainHandItem().getItem() instanceof LightScytheItem;
        ShadowAbilities.attribute(p,Attributes.ATTACK_SPEED,SPEED,heldMain?Math.max(0,brightness-8)*.05:0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        ShadowAbilities.attribute(p,Attributes.ATTACK_DAMAGE,DAMAGE,heldMain&&brightness>=9?2:0,AttributeModifier.Operation.ADD_VALUE);
    }
    private static void beam(ServerPlayer p,ServerLevel world,boolean damage){
        Vec3 start=p.getEyePosition(),dir=p.getLookAngle(),end=start.add(dir.scale(20));
        BlockHitResult block=world.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(block.getType()!=HitResult.Type.MISS)end=block.getLocation();
        Vec3 finalEnd=end;
        AABB box=new AABB(start,end).inflate(.3);
        if(damage){
            for(LivingEntity target:world.getEntitiesOfClass(LivingEntity.class,box,t->ShadowAbilities.valid(p,t)&&(t.getBoundingBox().inflate(.2).contains(start)||t.getBoundingBox().inflate(.2).clip(start,finalEnd).isPresent()))){
                ShadowDamage.elementalHit(target,p,5,true);
            }
        }
        for(double dist=.5;dist<=start.distanceTo(end);dist+=.65){
            Vec3 pos=start.add(dir.scale(dist));world.sendParticles(WHITE,pos.x,pos.y,pos.z,1,.03,.03,.03,0);
            if(((int)(dist*10))%2==0)world.sendParticles(GOLD,pos.x,pos.y,pos.z,1,.08,.08,.08,0);
        }
    }
    private static void finish(ServerPlayer p,Use use){
        if(use!=null&&use.beam){
            use.beam=false;
            // Each partial quarter is rounded up on release so cancelling cannot provide a free pulse.
            if(use.ticks%4!=0)spend(p,use.stack,1);
            ScytheCooldowns.start(p,ScytheCooldowns.Skill.LIGHT_BEAM,120+use.ticks);
        }
    }
    public static void clear(ServerPlayer p){
        finish(p,USES.remove(p));AURAS.remove(p);ShadowAbilities.flag(p,ShadowFlags.LIGHT_AURA,false);
        ShadowAbilities.attribute(p,Attributes.ATTACK_SPEED,SPEED,0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        ShadowAbilities.attribute(p,Attributes.ATTACK_DAMAGE,DAMAGE,0,AttributeModifier.Operation.ADD_VALUE);
    }
}

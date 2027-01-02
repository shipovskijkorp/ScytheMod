package com.shipovskijkorp.scythes.mod.ability;

import com.shipovskijkorp.scythes.mod.ScytheMod;
import com.shipovskijkorp.scythes.mod.item.LightScytheItem;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import com.shipovskijkorp.scythes.mod.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.Hand;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.*;
import net.minecraft.item.ItemStack;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.math.*;
import net.minecraft.util.hit.*;
import java.util.*;

public final class LightAbilities {
    private LightAbilities() {}
    private static final Map<ServerPlayerEntity,Use> USES=new WeakHashMap<>();
    private static final Map<ServerPlayerEntity,Long> AURAS=new WeakHashMap<>();
    private static final Map<LivingEntity,Mark> MARKS=new WeakHashMap<>();
    //? if >=1.21.1 {
    private static final Identifier SPEED=ScytheMod.id("light_attack_speed"), DAMAGE=ScytheMod.id("light_attack_damage");
//? } else {
    private static final UUID SPEED=UUID.fromString("71b192aa-294d-4c25-84f3-f962180ae932"), DAMAGE=UUID.fromString("660b9d1c-6e8f-4f76-8a55-61228c5649f3");
//? }
    //? if >=1.21.11 {
    private static final DustParticleEffect WHITE=new DustParticleEffect(0xFFFFFF,.75f), GOLD=new DustParticleEffect(0xFBD655,.7f);
//? } else {
    private static final DustParticleEffect WHITE=new DustParticleEffect(new org.joml.Vector3f(1,1,1),.75f), GOLD=new DustParticleEffect(new org.joml.Vector3f(.98f,.84f,.33f),.7f);
//? }
    private static final class Use {
        final Hand hand;final ItemStack stack;final ServerWorld world;
        int held,ticks;boolean beam, exhausted;
        Use(ServerPlayerEntity p,Hand h){hand=h;stack=p.getStackInHand(h);world=(ServerWorld)p.getEntityWorld();}
    }
    private static final class Mark {int hits,marks;long vulnerableUntil;}
    public static boolean aura(LivingEntity entity){return entity instanceof ShadowFlags flags && flags.scythes$lightAura();}
    public static boolean isAuraSource(LivingEntity entity){return aura(entity)||entity instanceof ShadowEntity shadow && shadow.isLight() && shadow.getOwnerPlayer()!=null && aura(shadow.getOwnerPlayer());}
    public static boolean isVulnerable(LivingEntity target){Mark mark=MARKS.get(target);return mark!=null&&target.getEntityWorld().getTime()<mark.vulnerableUntil;}
    private static ItemStack held(ServerPlayerEntity p){
        if(p.getMainHandStack().getItem() instanceof LightScytheItem)return p.getMainHandStack();
        if(p.getOffHandStack().getItem() instanceof LightScytheItem)return p.getOffHandStack();
        return ItemStack.EMPTY;
    }
    private static boolean canSpend(ServerPlayerEntity p,ItemStack s,int n){return s.getItem() instanceof LightScytheItem && (p.isCreative()||s.getMaxDamage()-s.getDamage()>=n);}
    private static boolean spend(ServerPlayerEntity p,ItemStack s,int n){
        if(!canSpend(p,s,n))return false;
        if(!p.isCreative()){s.setDamage(s.getDamage()+n); if(s.getDamage()>=s.getMaxDamage())s.decrement(1);}
        return true;
    }
    public static boolean rescue(ServerPlayerEntity p){
        ItemStack stack=held(p);
        if(stack.isEmpty()||ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_RESCUE)>0)return false;
        if(!spend(p,stack,ShadowRules.deathLoss(stack.getMaxDamage()-stack.getDamage())))return false;
        p.setHealth(Math.min(4,p.getMaxHealth()));
//? if >=1.21.1 {
        for(StatusEffectInstance effect:new ArrayList<>(p.getStatusEffects()))if(effect.getEffectType().value().getCategory()==StatusEffectCategory.HARMFUL)p.removeStatusEffect(effect.getEffectType());
//? } else {
        for(StatusEffectInstance effect:new ArrayList<>(p.getStatusEffects()))if(effect.getEffectType().getCategory()==StatusEffectCategory.HARMFUL)p.removeStatusEffect(effect.getEffectType());
//? }
        ScytheCooldowns.start(p,ScytheCooldowns.Skill.LIGHT_RESCUE,2400);
        if(p.getEntityWorld() instanceof ServerWorld world)world.spawnParticles(GOLD,p.getX(),p.getY()+.8,p.getZ(),80,.5,.5,.5,.03);
        return true;
    }
    public static boolean beginUse(ServerPlayerEntity p,Hand hand){
        if(!p.isAlive()||p.isSpectator())return false;
        int beam=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_BEAM), flash=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_FLASH);
        if(beam>0&&flash>0){ShadowAbilities.notifyCooldown(p,Math.min(beam,flash));return false;}
        finish(p,USES.remove(p));USES.put(p,new Use(p,hand));return true;
    }
    public static void release(ServerPlayerEntity p,ItemStack stack){
        Use use=USES.remove(p);if(use==null)return;
        if(use.beam){finish(p,use);return;}
        if(use.held<5 && stack==use.stack && p.getEntityWorld()==use.world && p.isAlive())flash(p,stack);
    }
    private static void flash(ServerPlayerEntity p,ItemStack stack){
        int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_FLASH);
        if(cd>0){ShadowAbilities.notifyCooldown(p,cd);return;}
        if(!spend(p,stack,20))return;
        ScytheCooldowns.start(p,ScytheCooldowns.Skill.LIGHT_FLASH,160);
        ServerWorld world=(ServerWorld)p.getEntityWorld();
        for(LivingEntity target:world.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(5),t->t.squaredDistanceTo(p)<=25)){
            if(target==p||p.isTeammate(target)||target instanceof ShadowEntity shadow && shadow.getOwnerPlayer()==p){
                target.removeStatusEffect(StatusEffects.BLINDNESS);target.removeStatusEffect(StatusEffects.DARKNESS);continue;
            }
            if(!ShadowAbilities.valid(p,target))continue;
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,40));target.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING,100));
            if(target instanceof ShadowEntity shadow && !shadow.isLight()){
                Vec3d push=ShadowAbilities.pos(target).subtract(ShadowAbilities.pos(p)).normalize().multiply(1.7);
                target.addVelocity(push.x,.35,push.z);
            }
            ShadowDamage.elementalHit(target,p,5,true);
        }
        p.removeStatusEffect(StatusEffects.BLINDNESS);p.removeStatusEffect(StatusEffects.DARKNESS);
        world.spawnParticles(WHITE,p.getX(),p.getY()+.8,p.getZ(),100,2,.4,2,0);
    }
    public static void onHit(ServerPlayerEntity p,LivingEntity target){
        if(!ShadowAbilities.valid(p,target))return;
        if(ShadowAbilities.light(p.getEntityWorld(),p.getBlockPos())>=9)ShadowDamage.elementalHit(target,p,1,true);
        if(!target.isAlive())return;
        Mark mark=MARKS.computeIfAbsent(target,t->new Mark());
        if(++mark.hits<2)return;mark.hits=0;
        if(target.getEntityWorld() instanceof ServerWorld world)world.spawnParticles(GOLD,target.getX(),target.getY()+target.getHeight()/2,target.getZ(),6,.2,.3,.2,0);
        if(++mark.marks>=5){
            mark.marks=0;ShadowDamage.elementalHit(target,p,1,true);mark.vulnerableUntil=target.getEntityWorld().getTime()+80;
            target.removeStatusEffect(StatusEffects.INVISIBILITY);target.setInvisible(false);
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING,80));
        }
    }
    public static void activate(ServerPlayerEntity p){
        ItemStack stack=held(p);int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.LIGHT_DAWN);
        if(cd>0){ShadowAbilities.notifyCooldown(p,cd);return;}
        if(!canSpend(p,stack,100))return;
        ServerWorld world=(ServerWorld)p.getEntityWorld();List<ShadowEntity> spawned=new ArrayList<>();
        for(int i=0;i<2;i++){
            ShadowEntity guardian=new ShadowEntity(ScytheMod.LIGHT_GUARDIAN,world);
            BlockPos pos=ShadowAbilities.findNear(world,p.getBlockPos().add(i==0?1:-1,0,0),3,4);
            if(pos==null){spawned.forEach(Entity::discard);return;}
            guardian.refreshPositionAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,p.getYaw(),0);guardian.initializeForOwner(p);
            if(!world.spawnEntity(guardian)){spawned.forEach(Entity::discard);return;}
            spawned.add(guardian);
        }
        spend(p,stack,100);AURAS.put(p,world.getTime()+400);
        ShadowAbilities.flag(p,ShadowFlags.LIGHT_AURA,true);
        ScytheCooldowns.start(p,ScytheCooldowns.Skill.LIGHT_DAWN,600);
    }
    public static void tick(ServerPlayerEntity p){
        if(!(p.getEntityWorld() instanceof ServerWorld world))return;
        if(!p.isAlive()){clear(p);return;}
        Long end=AURAS.get(p);
        if(end!=null && world.getTime()>=end){AURAS.remove(p);ShadowAbilities.flag(p,ShadowFlags.LIGHT_AURA,false);}
        Use use=USES.get(p);
        if(use!=null){
            if(use.world!=world||!p.isUsingItem()||p.getActiveItem()!=use.stack||p.getStackInHand(use.hand)!=use.stack||use.stack.isEmpty()){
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
                    if(use.ticks>=160||use.exhausted||use.stack.isEmpty()){finish(p,use);use.exhausted=true;p.clearActiveItem();USES.remove(p);}
                }
            }
        }
        if(aura(p))world.spawnParticles(GOLD,p.getX(),p.getY()+.5,p.getZ(),8,3,.2,3,0);
        int brightness=ShadowAbilities.light(world,p.getBlockPos());boolean heldMain=p.getMainHandStack().getItem() instanceof LightScytheItem;
        ShadowAbilities.attribute(p,ShadowAbilities.ATTACK_SPEED,SPEED,heldMain?Math.max(0,brightness-8)*.05:0,true);
        ShadowAbilities.attribute(p,ShadowAbilities.ATTACK_DAMAGE,DAMAGE,heldMain&&brightness>=9?2:0,false);
    }
    private static void beam(ServerPlayerEntity p,ServerWorld world,boolean damage){
        Vec3d start=p.getEyePos(),dir=p.getRotationVec(1f),end=start.add(dir.multiply(20));
        BlockHitResult block=world.raycast(new RaycastContext(start,end,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));
        if(block.getType()!=HitResult.Type.MISS)end=block.getPos();
        Vec3d finalEnd=end;
        Box box=new Box(start,end).expand(.3);
        if(damage){
            for(LivingEntity target:world.getEntitiesByClass(LivingEntity.class,box,t->ShadowAbilities.valid(p,t)&&(t.getBoundingBox().expand(.2).contains(start)||t.getBoundingBox().expand(.2).raycast(start,finalEnd).isPresent()))){
                ShadowDamage.elementalHit(target,p,5,true);
            }
        }
        for(double dist=.5;dist<=start.distanceTo(end);dist+=.65){
            Vec3d pos=start.add(dir.multiply(dist));world.spawnParticles(WHITE,pos.x,pos.y,pos.z,1,.03,.03,.03,0);
            if(((int)(dist*10))%2==0)world.spawnParticles(GOLD,pos.x,pos.y,pos.z,1,.08,.08,.08,0);
        }
    }
    private static void finish(ServerPlayerEntity p,Use use){
        if(use!=null&&use.beam){
            use.beam=false;
            // Each partial quarter is rounded up on release so cancelling cannot provide a free pulse.
            if(use.ticks%4!=0)spend(p,use.stack,1);
            ScytheCooldowns.start(p,ScytheCooldowns.Skill.LIGHT_BEAM,120+use.ticks);
        }
    }
    public static void clear(ServerPlayerEntity p){
        finish(p,USES.remove(p));AURAS.remove(p);ShadowAbilities.flag(p,ShadowFlags.LIGHT_AURA,false);
        ShadowAbilities.attribute(p,ShadowAbilities.ATTACK_SPEED,SPEED,0,true);
        ShadowAbilities.attribute(p,ShadowAbilities.ATTACK_DAMAGE,DAMAGE,0,false);
    }
}

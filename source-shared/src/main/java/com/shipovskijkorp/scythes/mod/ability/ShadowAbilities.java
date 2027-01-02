package com.shipovskijkorp.scythes.mod.ability;

import com.shipovskijkorp.scythes.mod.ScytheMod;
import com.shipovskijkorp.scythes.mod.item.ShadowScytheItem;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import com.shipovskijkorp.scythes.mod.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.LightType;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;

public final class ShadowAbilities {
    private ShadowAbilities() {}
    private static final Map<ServerPlayerEntity, Use> USES = new WeakHashMap<>();
    private static final Map<ServerPlayerEntity, Long> AURAS = new WeakHashMap<>();
    private static final Map<LivingEntity, Mark> MARKS = new WeakHashMap<>();
    private static final Map<ServerPlayerEntity, SafeSpot> SAFE = new WeakHashMap<>();
    //? if >=1.21.1 {
    private static final Identifier SPEED=ScytheMod.id("shadow_speed"), DAMAGE=ScytheMod.id("shadow_damage");
//? } else {
    private static final UUID SPEED=UUID.fromString("181d416a-f2bb-4a80-a793-1c3e42cb863f"), DAMAGE=UUID.fromString("0c3f1ea4-19fc-4a31-af43-4af4f48aedd8");
//? }
    //? if >=1.21.11 {
    private static final DustParticleEffect DUST = new DustParticleEffect(0x101018,0.9f);
//? } else {
    private static final DustParticleEffect DUST = new DustParticleEffect(new org.joml.Vector3f(.0627f,.0627f,.094f),.9f);
//? }
    private static final class Use {
        final Hand hand; final ItemStack stack; final ServerWorld world;
        int ticks, moving, held; boolean step, exhausted;
        Vec3d last, fullSizePosition;
        Use(ServerPlayerEntity p, Hand h) { hand=h; stack=p.getStackInHand(h); world=(ServerWorld)p.getEntityWorld(); last=pos(p); }
    }
    private static final class Mark { int hits, marks; long vulnerableUntil; }
    private record SafeSpot(ServerWorld world, BlockPos pos) {}

    static Vec3d pos(Entity entity){return new Vec3d(entity.getX(),entity.getY(),entity.getZ());}
//? if >=1.21.11 {
    static final RegistryEntry<EntityAttribute> MOVEMENT_SPEED=EntityAttributes.MOVEMENT_SPEED, ATTACK_DAMAGE=EntityAttributes.ATTACK_DAMAGE, ATTACK_SPEED=EntityAttributes.ATTACK_SPEED;
//? } else if >=1.21.1 {
    static final RegistryEntry<EntityAttribute> MOVEMENT_SPEED=EntityAttributes.GENERIC_MOVEMENT_SPEED, ATTACK_DAMAGE=EntityAttributes.GENERIC_ATTACK_DAMAGE, ATTACK_SPEED=EntityAttributes.GENERIC_ATTACK_SPEED;
//? } else {
    static final EntityAttribute MOVEMENT_SPEED=EntityAttributes.GENERIC_MOVEMENT_SPEED, ATTACK_DAMAGE=EntityAttributes.GENERIC_ATTACK_DAMAGE, ATTACK_SPEED=EntityAttributes.GENERIC_ATTACK_SPEED;
//? }
    public static boolean stepping(LivingEntity entity) { return entity instanceof ShadowFlags flags && flags.scythes$shadowStep(); }
    public static boolean aura(LivingEntity entity) { return entity instanceof ShadowFlags flags && flags.scythes$shadowAura(); }
    public static boolean isAuraSource(LivingEntity entity) {
        return aura(entity) || entity instanceof ShadowEntity shadow && !shadow.isLight() && shadow.getOwnerPlayer() != null && aura(shadow.getOwnerPlayer());
    }
    static void flag(LivingEntity entity, int flag, boolean value) {
        ShadowFlags state = (ShadowFlags)entity;
        int previous=state.scythes$shadowFlags(), next=value? previous|flag : previous&~flag;
        if(previous!=next) state.scythes$setShadowFlags(next);
    }
    public static boolean isVulnerable(LivingEntity target) {
        Mark mark=MARKS.get(target);
        return mark!=null && target.getEntityWorld().getTime()<mark.vulnerableUntil;
    }
    public static int lightDelta(World world, BlockPos pos) {
        boolean dark=false, light=false;
        for (PlayerEntity player: world.getPlayers()) {
            if(player.squaredDistanceTo(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5)>100)continue;
            dark |= aura(player); light |= LightAbilities.aura(player);
        }
        return (light?2:0)-(dark?2:0);
    }
    public static int modifyLight(World world,BlockPos pos,int value) {
        return Math.max(0,Math.min(15,value+lightDelta(world,pos)));
    }
    public static int light(World world, BlockPos pos) {
        return modifyLight(world,pos,world.getLightingProvider().getLight(pos,world.getAmbientDarkness()));
    }
    public static boolean fatalLight(World world, BlockPos pos) {
        return light(world,pos)>=ShadowRules.SHADOW_FATAL_LIGHT;
    }
    private static ItemStack held(ServerPlayerEntity p) {
        if(p.getMainHandStack().getItem() instanceof ShadowScytheItem) return p.getMainHandStack();
        if(p.getOffHandStack().getItem() instanceof ShadowScytheItem) return p.getOffHandStack();
        return ItemStack.EMPTY;
    }
    private static boolean owns(ServerPlayerEntity p) {
        for(int i=0;i<p.getInventory().size();i++) if(p.getInventory().getStack(i).getItem() instanceof ShadowScytheItem) return true;
        return false;
    }
    private static boolean canSpend(ServerPlayerEntity p, ItemStack s, int n) {
        return s.getItem() instanceof ShadowScytheItem && (p.isCreative() || s.getMaxDamage()-s.getDamage()>=n);
    }
    private static boolean spend(ServerPlayerEntity p, ItemStack s, int n) {
        if(!canSpend(p,s,n)) return false;
        if(!p.isCreative()){
            s.setDamage(s.getDamage()+n);
            if(s.getDamage()>=s.getMaxDamage()) s.decrement(1);
        }
        return true;
    }
    static void notifyCooldown(ServerPlayerEntity p, int ticks) {
        p.sendMessage(Text.translatable("message.scythes.shadow.cooldown", (ticks+19)/20),true);
    }
    public static boolean beginUse(ServerPlayerEntity p, Hand hand) {
        if(!p.isAlive() || p.isSpectator() || p.hasVehicle()) return false;
        int step=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.SHADOW_STEP), strike=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.SHADOW_STRIKE);
        if(step>0 && strike>0){notifyCooldown(p,Math.min(step,strike));return false;}
        if(!canSpend(p,p.getStackInHand(hand),20)){p.sendMessage(Text.translatable("message.scythes.scythe_ability.no_durability"),true);return false;}
        finishStep(p,USES.remove(p));USES.put(p,new Use(p,hand)); return true;
    }
    public static void release(ServerPlayerEntity p, ItemStack stack) {
        Use use=USES.remove(p);
        if(use==null) return;
        if(use.step){finishStep(p,use);return;}
        if(use.held<ShadowRules.STEP_HOLD_TICKS && use.stack==stack && use.world==p.getEntityWorld() && p.isAlive()) strike(p,stack);
    }
    private static void strike(ServerPlayerEntity p, ItemStack stack) {
        int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.SHADOW_STRIKE);
        if(cd>0){notifyCooldown(p,cd); return;}
        if(!spend(p,stack,ShadowRules.STRIKE_COST))return;
        ScytheCooldowns.start(p,ScytheCooldowns.Skill.SHADOW_STRIKE,ShadowRules.STRIKE_COOLDOWN_TICKS);
        ServerWorld world=(ServerWorld)p.getEntityWorld();
        for(LivingEntity target:world.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(5), t->valid(p,t) && t.squaredDistanceTo(p)<=25)){
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,60));
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS,60));
            ShadowDamage.darkHit(target,p,5);
        }
        world.spawnParticles(DUST,p.getX(),p.getY()+0.8,p.getZ(),100,2,0.5,2,0);
    }
    public static void onHit(ServerPlayerEntity p, LivingEntity target) {
        if(!valid(p,target)) return;
        if(light(p.getEntityWorld(),p.getBlockPos())<=ShadowRules.DARK_THRESHOLD) ShadowDamage.darkHit(target,p,1);
        if(!target.isAlive() || ShadowDamage.isUndead(target)) return;
        Mark mark=MARKS.computeIfAbsent(target,t->new Mark());
        if(++mark.hits<2)return; mark.hits=0;
        if(target.getEntityWorld() instanceof ServerWorld world)world.spawnParticles(DUST,target.getX(),target.getY()+target.getHeight()/2,target.getZ(),6,.2,.3,.2,0);
        if(++mark.marks>=5){mark.marks=0;ShadowDamage.darkHit(target,p,1);mark.vulnerableUntil=target.getEntityWorld().getTime()+80;}
    }
    public static boolean valid(ServerPlayerEntity p, LivingEntity t) {
        if(t instanceof ShadowEntity shadow && shadow.getOwnerPlayer()==p)return false;
        if(t instanceof ServerPlayerEntity other && (other.isCreative() || !p.shouldDamagePlayer(other))) return false;
        return !ScytheCombatUtil.isInvalidHostileTarget(p,t);
    }
    public static void activate(ServerPlayerEntity p) {
        ItemStack stack=held(p);
        int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.SHADOW_AURA);
        if(cd>0){notifyCooldown(p,cd);return;}
        if(!canSpend(p,stack,100)){p.sendMessage(Text.translatable("message.scythes.scythe_ability.no_durability"),true);return;}
        ServerWorld world=(ServerWorld)p.getEntityWorld();
        List<ShadowEntity> spawned=new ArrayList<>();
        for(int i=0;i<2;i++){
            ShadowEntity shadow=new ShadowEntity(ScytheMod.SHADOW,world);
            BlockPos pos=findNear(world,p.getBlockPos().add(i==0?1:-1,0,0),3,4);
            if(pos==null){spawned.forEach(Entity::discard);return;}
            shadow.refreshPositionAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,p.getYaw(),0);
            shadow.initializeForOwner(p);
            if(!world.spawnEntity(shadow)){spawned.forEach(Entity::discard);return;}
            spawned.add(shadow);
        }
        spend(p,stack,100);
        AURAS.put(p,world.getTime()+400);
        flag(p,ShadowFlags.AURA,true);
        ScytheCooldowns.start(p,ScytheCooldowns.Skill.SHADOW_AURA,600);
    }
    public static void tick(ServerPlayerEntity p) {
        if(!(p.getEntityWorld() instanceof ServerWorld world)) return;
        if(!p.isAlive()){clear(p);return;}
        Long auraEnd=AURAS.get(p);
        if(auraEnd!=null && world.getTime()>=auraEnd){AURAS.remove(p);flag(p,ShadowFlags.AURA,false);}
        Use use=USES.get(p);
        if(use!=null){
            if(use.world!=world || !p.isUsingItem() || p.getActiveItem()!=use.stack || p.getStackInHand(use.hand)!=use.stack || use.stack.isEmpty()){
                USES.remove(p);finishStep(p,use);
            }else if(!use.exhausted){
                if(!use.step && ++use.held>=ShadowRules.STEP_HOLD_TICKS){
                    int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.SHADOW_STEP);
                    if(cd>0 || !spend(p,use.stack,ShadowRules.STEP_ENTRY_COST)){use.exhausted=true;if(cd>0)notifyCooldown(p,cd);}
                    else {use.step=true;use.last=pos(p);use.fullSizePosition=use.last;flag(p,ShadowFlags.STEP,true);p.calculateDimensions();}
                }
                if(use.step){
                    use.ticks++;
                    if(pos(p).squaredDistanceTo(use.last)>0.00001){
                        if(++use.moving>=ShadowRules.MOVE_TICKS_PER_DURABILITY){use.moving=0;if(!spend(p,use.stack,1))use.exhausted=true;}
                    }
                    use.last=pos(p);
                    if(fullSizeFits(p,world,use.last))use.fullSizePosition=use.last;
                    world.spawnParticles(DUST,p.getX(),p.getY()+.25,p.getZ(),18,.15,.15,.15,0);
                    if(use.ticks>=ShadowRules.STEP_MAX_TICKS || use.exhausted || use.stack.isEmpty()){finishStep(p,use);use.exhausted=true;p.clearActiveItem();USES.remove(p);}
                }
            }
        }
        if(aura(p)) world.spawnParticles(DUST,p.getX(),p.getY()+.4,p.getZ(),8,3,.2,3,0);
        int brightness=light(world,p.getBlockPos());
        double speed=ShadowRules.movementBonus(brightness,!held(p).isEmpty(),stepping(p));
        attribute(p,MOVEMENT_SPEED,SPEED,speed,true);
        attribute(p,ATTACK_DAMAGE,DAMAGE,p.getMainHandStack().getItem() instanceof ShadowScytheItem && brightness<=8?2:0,false);
        if(p.age%10==0 && p.isOnGround() && owns(p) && safe(world,p.getBlockPos())) SAFE.put(p,new SafeSpot(world,p.getBlockPos()));
    }
//? if >=1.21.1 {
    static void attribute(ServerPlayerEntity p,RegistryEntry<EntityAttribute> type,Identifier id,double value,boolean multiply){
        EntityAttributeInstance inst=p.getAttributeInstance(type);if(inst==null)return;
        EntityAttributeModifier current=inst.getModifier(id);
        if(current!=null && Double.compare(current.value(),value)==0)return;
        inst.removeModifier(id);if(value!=0)inst.addTemporaryModifier(new EntityAttributeModifier(id,value,multiply?EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL:EntityAttributeModifier.Operation.ADD_VALUE));
    }
//? } else {
    static void attribute(ServerPlayerEntity p,EntityAttribute type,UUID id,double value,boolean multiply){
        EntityAttributeInstance inst=p.getAttributeInstance(type);if(inst==null)return;
        EntityAttributeModifier current=inst.getModifier(id);
        if(current!=null && Double.compare(current.getValue(),value)==0)return;
        inst.removeModifier(id);if(value!=0)inst.addTemporaryModifier(new EntityAttributeModifier(id,"Scythe elemental modifier",value,multiply?EntityAttributeModifier.Operation.MULTIPLY_TOTAL:EntityAttributeModifier.Operation.ADDITION));
    }
//? }
    private static boolean fullSizeFits(ServerPlayerEntity p,ServerWorld world,Vec3d pos){
        return world.isSpaceEmpty(p,new Box(pos.x-.3,pos.y,pos.z-.3,pos.x+.3,pos.y+1.8,pos.z+.3));
    }
    private static void finishStep(ServerPlayerEntity p,Use use){
        if(use!=null && use.step){
            use.step=false; flag(p,ShadowFlags.STEP,false);
            p.calculateDimensions();
            if(p.isAlive() && p.getEntityWorld()==use.world && use.fullSizePosition!=null && !fullSizeFits(p,use.world,pos(p)) && fullSizeFits(p,use.world,use.fullSizePosition)){
                p.requestTeleport(use.fullSizePosition.x,use.fullSizePosition.y,use.fullSizePosition.z);
            }
            ScytheCooldowns.start(p,ScytheCooldowns.Skill.SHADOW_STEP,ShadowRules.stepCooldown(use.ticks));
        }
    }
    public static void clear(ServerPlayerEntity p){
        finishStep(p,USES.remove(p)); AURAS.remove(p);flag(p,ShadowFlags.AURA,false);
        attribute(p,MOVEMENT_SPEED,SPEED,0,true);
        attribute(p,ATTACK_DAMAGE,DAMAGE,0,false);
        SAFE.remove(p);
    }
    static boolean safe(ServerWorld world, BlockPos pos){
        if(!world.isInBuildLimit(pos) || !world.isChunkLoaded(pos))return false;
        BlockPos ground=pos.down();
        if(!world.getBlockState(ground).isSideSolidFullSquare(world,ground,Direction.UP))return false;
        if(world.getBlockState(ground).isOf(Blocks.MAGMA_BLOCK)||world.getBlockState(ground).isOf(Blocks.CACTUS)||world.getBlockState(ground).isOf(Blocks.CAMPFIRE)||world.getBlockState(ground).isOf(Blocks.SOUL_CAMPFIRE))return false;
        if(!world.getFluidState(pos).isEmpty()||!world.getFluidState(pos.up()).isEmpty()||world.getBlockState(pos).isOf(Blocks.FIRE)||world.getBlockState(pos).isOf(Blocks.SOUL_FIRE)||world.getBlockState(pos).isOf(Blocks.POWDER_SNOW))return false;
        return world.isSpaceEmpty(new Box(pos.getX()+.2,pos.getY(),pos.getZ()+.2,pos.getX()+.8,pos.getY()+1.8,pos.getZ()+.8));
    }
    static BlockPos findNear(ServerWorld world,BlockPos start,int radius,int vertical){
        BlockPos best=null;double dist=Double.MAX_VALUE;
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++)for(int dy=-vertical;dy<=vertical;dy++){
            BlockPos pos=start.add(dx,dy,dz);double d=dx*dx+dy*dy+dz*dz;
            if(d<dist && safe(world,pos)){best=pos;dist=d;}
        }
        return best;
    }
    private static double distance(BlockPos a,BlockPos b){double x=a.getX()-b.getX(),y=a.getY()-b.getY(),z=a.getZ()-b.getZ();return x*x+y*y+z*z;}
    public static boolean rescueVoid(ServerPlayerEntity p){
        if(!owns(p) || !(p.getEntityWorld() instanceof ServerWorld world))return false;
        BlockPos start=p.getBlockPos();BlockPos best=null;double dist=Double.MAX_VALUE;
        SafeSpot fallback=SAFE.get(p);
        if(fallback!=null && fallback.world==world) world.getChunk(fallback.pos.getX()>>4,fallback.pos.getZ()>>4);
        if(fallback!=null && fallback.world==world && safe(world,fallback.pos)){best=fallback.pos;dist=distance(best,start);}
        int min=world.getBottomY()+1;
//? if >=1.21.11 {
        int max=world.getTopYInclusive()-1;
//? } else {
        int max=world.getTopY()-1;
//? }
        for(int dx=-16;dx<=16;dx++)for(int dz=-16;dz<=16;dz++){
            BlockPos col=new BlockPos(start.getX()+dx,min,start.getZ()+dz);
            if(!world.isChunkLoaded(col))continue;
            for(int y=Math.max(min,start.getY());y<=max;y++){
                BlockPos pos=new BlockPos(col.getX(),y,col.getZ());double d=distance(pos,start);
                if(d>=dist)break;
                if(safe(world,pos)){best=pos;dist=d;break;}
            }
        }
        if(best==null)return false;
        p.requestTeleport(best.getX()+.5,best.getY(),best.getZ()+.5);
        p.setVelocity(Vec3d.ZERO);p.fallDistance=0;return true;
    }
}

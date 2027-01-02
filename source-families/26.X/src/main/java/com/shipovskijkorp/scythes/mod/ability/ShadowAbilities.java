package com.shipovskijkorp.scythes.mod.ability;

import com.shipovskijkorp.scythes.mod.ScytheMod;
import com.shipovskijkorp.scythes.mod.item.ShadowScytheItem;
import com.shipovskijkorp.scythes.mod.entity.ShadowEntity;
import com.shipovskijkorp.scythes.mod.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class ShadowAbilities {
    private ShadowAbilities() {}
    private static final Map<ServerPlayer, Use> USES = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> AURAS = new WeakHashMap<>();
    private static final Map<LivingEntity, Mark> MARKS = new WeakHashMap<>();
    private static final Map<ServerPlayer, SafeSpot> SAFE = new WeakHashMap<>();
    private static final Identifier SPEED = ScytheMod.id("shadow_speed"), DAMAGE = ScytheMod.id("shadow_damage");
    private static final DustParticleOptions DUST = new DustParticleOptions(0x101018, 0.9f);
    private static final class Use {
        final InteractionHand hand; final ItemStack stack; final ServerLevel world;
        int ticks, moving, held; boolean step, exhausted;
        Vec3 last, fullSizePosition;
        Use(ServerPlayer p, InteractionHand h) { hand=h; stack=p.getItemInHand(h); world=(ServerLevel)p.level(); last=p.position(); }
    }
    private static final class Mark { int hits, marks; long vulnerableUntil; }
    private record SafeSpot(ServerLevel world, BlockPos pos) {}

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
        return mark!=null && target.level().getGameTime()<mark.vulnerableUntil;
    }
    public static int lightDelta(Level world, BlockPos pos) {
        boolean dark=false, light=false;
        for (Player player: world.players()) {
            if(player.distanceToSqr(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5)>100)continue;
            dark |= aura(player); light |= LightAbilities.aura(player);
        }
        return (light?2:0)-(dark?2:0);
    }
    public static int modifyLight(Level world,BlockPos pos,int value) {
        return Math.max(0,Math.min(15,value+lightDelta(world,pos)));
    }
    public static int light(Level world, BlockPos pos) {
        return modifyLight(world,pos,world.getLightEngine().getRawBrightness(pos,world.getSkyDarken()));
    }
    public static boolean fatalLight(Level world, BlockPos pos) {
        return light(world,pos)>=ShadowRules.SHADOW_FATAL_LIGHT;
    }
    private static ItemStack held(ServerPlayer p) {
        if(p.getMainHandItem().getItem() instanceof ShadowScytheItem) return p.getMainHandItem();
        if(p.getOffhandItem().getItem() instanceof ShadowScytheItem) return p.getOffhandItem();
        return ItemStack.EMPTY;
    }
    private static boolean owns(ServerPlayer p) {
        for(int i=0;i<p.getInventory().getContainerSize();i++) if(p.getInventory().getItem(i).getItem() instanceof ShadowScytheItem) return true;
        return false;
    }
    private static boolean canSpend(ServerPlayer p, ItemStack s, int n) {
        return s.getItem() instanceof ShadowScytheItem && (p.isCreative() || s.getMaxDamage()-s.getDamageValue()>=n);
    }
    private static boolean spend(ServerPlayer p, ItemStack s, int n) {
        if(!canSpend(p,s,n)) return false;
        if(!p.isCreative()){
            s.setDamageValue(s.getDamageValue()+n);
            if(s.getDamageValue()>=s.getMaxDamage()) s.shrink(1);
        }
        return true;
    }
    static void notifyCooldown(ServerPlayer p, int ticks) {
        p.sendOverlayMessage(Component.translatable("message.scythes.shadow.cooldown", (ticks+19)/20));
    }
    public static boolean beginUse(ServerPlayer p, InteractionHand hand) {
        if(!p.isAlive() || p.isSpectator() || p.isPassenger()) return false;
        int step=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.SHADOW_STEP), strike=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.SHADOW_STRIKE);
        if(step>0 && strike>0){notifyCooldown(p,Math.min(step,strike));return false;}
        if(!canSpend(p,p.getItemInHand(hand),20)){p.sendOverlayMessage(Component.translatable("message.scythes.scythe_ability.no_durability"));return false;}
        finishStep(p,USES.remove(p));USES.put(p,new Use(p,hand)); return true;
    }
    public static void release(ServerPlayer p, ItemStack stack) {
        Use use=USES.remove(p);
        if(use==null) return;
        if(use.step){finishStep(p,use);return;}
        if(use.held<ShadowRules.STEP_HOLD_TICKS && use.stack==stack && use.world==p.level() && p.isAlive()) strike(p,stack);
    }
    private static void strike(ServerPlayer p, ItemStack stack) {
        int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.SHADOW_STRIKE);
        if(cd>0){notifyCooldown(p,cd); return;}
        if(!spend(p,stack,ShadowRules.STRIKE_COST))return;
        ScytheCooldowns.start(p,ScytheCooldowns.Skill.SHADOW_STRIKE,ShadowRules.STRIKE_COOLDOWN_TICKS);
        ServerLevel world=(ServerLevel)p.level();
        for(LivingEntity target:world.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(5), t->valid(p,t) && t.distanceToSqr(p)<=25)){
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,60));
            target.addEffect(new MobEffectInstance(MobEffects.DARKNESS,60));
            ShadowDamage.darkHit(target,p,5);
        }
        world.sendParticles(DUST,p.getX(),p.getY()+0.8,p.getZ(),100,2,0.5,2,0);
    }
    public static void onHit(ServerPlayer p, LivingEntity target) {
        if(!valid(p,target)) return;
        if(light(p.level(),p.blockPosition())<=ShadowRules.DARK_THRESHOLD) ShadowDamage.darkHit(target,p,1);
        if(!target.isAlive() || ShadowDamage.isUndead(target)) return;
        Mark mark=MARKS.computeIfAbsent(target,t->new Mark());
        if(++mark.hits<2)return; mark.hits=0;
        if(target.level() instanceof ServerLevel world)world.sendParticles(DUST,target.getX(),target.getY()+target.getBbHeight()/2,target.getZ(),6,.2,.3,.2,0);
        if(++mark.marks>=5){mark.marks=0;ShadowDamage.darkHit(target,p,1);mark.vulnerableUntil=target.level().getGameTime()+80;}
    }
    public static boolean valid(ServerPlayer p, LivingEntity t) {
        if(t instanceof ShadowEntity shadow && shadow.getOwnerPlayer()==p)return false;
        if(t instanceof ServerPlayer other && (other.isCreative() || !p.canHarmPlayer(other))) return false;
        return !ScytheCombatUtil.isInvalidHostileTarget(p,t);
    }
    public static void activate(ServerPlayer p) {
        ItemStack stack=held(p);
        int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.SHADOW_AURA);
        if(cd>0){notifyCooldown(p,cd);return;}
        if(!canSpend(p,stack,100)){p.sendOverlayMessage(Component.translatable("message.scythes.scythe_ability.no_durability"));return;}
        ServerLevel world=(ServerLevel)p.level();
        List<ShadowEntity> spawned=new ArrayList<>();
        for(int i=0;i<2;i++){
            ShadowEntity shadow=new ShadowEntity(ScytheMod.SHADOW,world);
            BlockPos pos=findNear(world,p.blockPosition().offset(i==0?1:-1,0,0),3,4);
            if(pos==null){spawned.forEach(Entity::discard);return;}
            shadow.snapTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,p.getYRot(),0);
            shadow.initializeForOwner(p);
            if(!world.addFreshEntity(shadow)){spawned.forEach(Entity::discard);return;}
            spawned.add(shadow);
        }
        spend(p,stack,100);
        AURAS.put(p,world.getGameTime()+400);
        flag(p,ShadowFlags.AURA,true);
        ScytheCooldowns.start(p,ScytheCooldowns.Skill.SHADOW_AURA,600);
    }
    public static void tick(ServerPlayer p) {
        if(!(p.level() instanceof ServerLevel world)) return;
        if(!p.isAlive()){clear(p);return;}
        Long auraEnd=AURAS.get(p);
        if(auraEnd!=null && world.getGameTime()>=auraEnd){AURAS.remove(p);flag(p,ShadowFlags.AURA,false);}
        Use use=USES.get(p);
        if(use!=null){
            if(use.world!=world || !p.isUsingItem() || p.getUseItem()!=use.stack || p.getItemInHand(use.hand)!=use.stack || use.stack.isEmpty()){
                USES.remove(p);finishStep(p,use);
            }else if(!use.exhausted){
                if(!use.step && ++use.held>=ShadowRules.STEP_HOLD_TICKS){
                    int cd=ScytheCooldowns.remaining(p,ScytheCooldowns.Skill.SHADOW_STEP);
                    if(cd>0 || !spend(p,use.stack,ShadowRules.STEP_ENTRY_COST)){use.exhausted=true;if(cd>0)notifyCooldown(p,cd);}
                    else {use.step=true;use.last=p.position();use.fullSizePosition=use.last;flag(p,ShadowFlags.STEP,true);p.refreshDimensions();}
                }
                if(use.step){
                    use.ticks++;
                    if(p.position().distanceToSqr(use.last)>0.00001){
                        if(++use.moving>=ShadowRules.MOVE_TICKS_PER_DURABILITY){use.moving=0;if(!spend(p,use.stack,1))use.exhausted=true;}
                    }
                    use.last=p.position();
                    if(fullSizeFits(p,world,use.last))use.fullSizePosition=use.last;
                    world.sendParticles(DUST,p.getX(),p.getY()+.25,p.getZ(),18,.15,.15,.15,0);
                    if(use.ticks>=ShadowRules.STEP_MAX_TICKS || use.exhausted || use.stack.isEmpty()){finishStep(p,use);use.exhausted=true;p.stopUsingItem();USES.remove(p);}
                }
            }
        }
        if(aura(p)) world.sendParticles(DUST,p.getX(),p.getY()+.4,p.getZ(),8,3,.2,3,0);
        int brightness=light(world,p.blockPosition());
        double speed=ShadowRules.movementBonus(brightness,!held(p).isEmpty(),stepping(p));
        attribute(p,Attributes.MOVEMENT_SPEED,SPEED,speed,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        attribute(p,Attributes.ATTACK_DAMAGE,DAMAGE,p.getMainHandItem().getItem() instanceof ShadowScytheItem && brightness<=8?2:0,AttributeModifier.Operation.ADD_VALUE);
        if(p.tickCount%10==0 && p.onGround() && owns(p) && safe(world,p.blockPosition())) SAFE.put(p,new SafeSpot(world,p.blockPosition()));
    }
    static void attribute(ServerPlayer p,net.minecraft.core.Holder<Attribute> type,Identifier id,double value,AttributeModifier.Operation op){
        AttributeInstance inst=p.getAttribute(type);if(inst==null)return;
        AttributeModifier current=inst.getModifier(id);
        if(current!=null && Double.compare(current.amount(),value)==0)return;
        inst.removeModifier(id);if(value!=0)inst.addTransientModifier(new AttributeModifier(id,value,op));
    }
    private static boolean fullSizeFits(ServerPlayer p,ServerLevel world,Vec3 pos){
        return world.noCollision(p,new AABB(pos.x-.3,pos.y,pos.z-.3,pos.x+.3,pos.y+1.8,pos.z+.3));
    }
    private static void finishStep(ServerPlayer p,Use use){
        if(use!=null && use.step){
            use.step=false; flag(p,ShadowFlags.STEP,false);
            p.refreshDimensions();
            if(p.isAlive() && p.level()==use.world && use.fullSizePosition!=null && !fullSizeFits(p,use.world,p.position()) && fullSizeFits(p,use.world,use.fullSizePosition)){
                p.teleportTo(use.world,use.fullSizePosition.x,use.fullSizePosition.y,use.fullSizePosition.z,Set.of(),p.getYRot(),p.getXRot(),true);
            }
            ScytheCooldowns.start(p,ScytheCooldowns.Skill.SHADOW_STEP,ShadowRules.stepCooldown(use.ticks));
        }
    }
    public static void clear(ServerPlayer p){
        finishStep(p,USES.remove(p)); AURAS.remove(p);flag(p,ShadowFlags.AURA,false);
        attribute(p,Attributes.MOVEMENT_SPEED,SPEED,0,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        attribute(p,Attributes.ATTACK_DAMAGE,DAMAGE,0,AttributeModifier.Operation.ADD_VALUE);
        SAFE.remove(p);
    }
    static boolean safe(ServerLevel world, BlockPos pos){
        if(!world.isInWorldBounds(pos) || !world.hasChunkAt(pos))return false;
        BlockPos ground=pos.below();
        if(!world.getBlockState(ground).isFaceSturdy(world,ground,Direction.UP))return false;
        if(world.getBlockState(ground).is(Blocks.MAGMA_BLOCK)||world.getBlockState(ground).is(Blocks.CACTUS)||world.getBlockState(ground).is(Blocks.CAMPFIRE)||world.getBlockState(ground).is(Blocks.SOUL_CAMPFIRE))return false;
        if(!world.getFluidState(pos).isEmpty()||!world.getFluidState(pos.above()).isEmpty()||world.getBlockState(pos).is(Blocks.FIRE)||world.getBlockState(pos).is(Blocks.SOUL_FIRE)||world.getBlockState(pos).is(Blocks.POWDER_SNOW))return false;
        return world.noCollision(new AABB(pos.getX()+.2,pos.getY(),pos.getZ()+.2,pos.getX()+.8,pos.getY()+1.8,pos.getZ()+.8));
    }
    static BlockPos findNear(ServerLevel world,BlockPos start,int radius,int vertical){
        BlockPos best=null;double dist=Double.MAX_VALUE;
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++)for(int dy=-vertical;dy<=vertical;dy++){
            BlockPos pos=start.offset(dx,dy,dz);double d=dx*dx+dy*dy+dz*dz;
            if(d<dist && safe(world,pos)){best=pos;dist=d;}
        }
        return best;
    }
    public static boolean rescueVoid(ServerPlayer p){
        if(!owns(p) || !(p.level() instanceof ServerLevel world))return false;
        BlockPos start=p.blockPosition();BlockPos best=null;double dist=Double.MAX_VALUE;
        SafeSpot fallback=SAFE.get(p);
        if(fallback!=null && fallback.world==world) world.getChunk(fallback.pos.getX()>>4,fallback.pos.getZ()>>4);
        if(fallback!=null && fallback.world==world && safe(world,fallback.pos)){best=fallback.pos;dist=best.distSqr(start);}
        int min=world.getMinY()+1,max=world.getMaxY()-1;
        for(int dx=-16;dx<=16;dx++)for(int dz=-16;dz<=16;dz++){
            BlockPos col=new BlockPos(start.getX()+dx,min,start.getZ()+dz);
            if(!world.hasChunkAt(col))continue;
            for(int y=Math.max(min,start.getY());y<=max;y++){
                BlockPos pos=new BlockPos(col.getX(),y,col.getZ());double d=pos.distSqr(start);
                if(d>=dist)break;
                if(safe(world,pos)){best=pos;dist=d;break;}
            }
        }
        if(best==null)return false;
        p.teleportTo(world,best.getX()+.5,best.getY(),best.getZ()+.5,Set.of(),p.getYRot(),p.getXRot(),true);
        p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();return true;
    }
}

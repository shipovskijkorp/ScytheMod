package com.shipovskijkorp.scythes.mod.entity;

import com.shipovskijkorp.scythes.mod.ability.ShadowAbilities;
import com.shipovskijkorp.scythes.mod.ability.LightAbilities;
import com.shipovskijkorp.scythes.mod.ability.ShadowRules;
import com.shipovskijkorp.scythes.mod.util.ShadowDamage;
import com.shipovskijkorp.scythes.mod.ScytheMod;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.PathAwareEntity;
import com.shipovskijkorp.scythes.mod.balance.ScytheBalance;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class ShadowEntity extends PathAwareEntity {
    private static final DustParticleEffect GUARDIAN_DUST = new DustParticleEffect(new org.joml.Vector3f(1f, 230f / 255f, 165f / 255f), .62f);


    @Nullable
    private UUID ownerUuid;
    @Nullable
    private LivingEntity ownerDefenseTarget;
    private boolean targetStateInitialized;
    private boolean visualStarted;
    private boolean visualEnded;
    private int observedOwnerHurtTimestamp;
    @Nullable
    private UUID observedOwnerAttackerUuid;
    private int observedSelfHurtTimestamp;
    @Nullable
    private UUID observedSelfAttackerUuid;
    private int observedOwnerAttackTimestamp;
    @Nullable
    private UUID observedOwnerAttackTargetUuid;

    public ShadowEntity(EntityType<? extends ShadowEntity> entityType, World world) {
        super(entityType, world);
        this.experiencePoints = 0;
        this.setCanPickUpLoot(false);
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, ShadowRules.SHADOW_HEALTH)
                .add(EntityAttributes.GENERIC_ARMOR, 0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, ScytheBalance.Minion.MOVEMENT_SPEED)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, ShadowRules.SHADOW_MELEE)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, ScytheBalance.Minion.FOLLOW_RANGE);
    }

    @Override
    public boolean isPushedByFluids() {
        return false;
    }

    @Override
    public boolean canBreatheInWater() {
        return true;
    }

    @Override
    protected void initGoals() {
        // Keep the minion a land mob. AquaticMoveControl/AmphibiousSwimNavigation are
        // designed around swimming creatures and make a tall humanoid repeatedly
        // correct its yaw/pitch on land, which looks like spinning in place.
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(2, new MeleeAttackGoal(this, ScytheBalance.Minion.MELEE_SPEED, true) { @Override protected int getMaxCooldown() { return 13; } });
        this.goalSelector.add(3, new FollowOwnerLikeWolfGoal(this, ScytheBalance.Minion.FOLLOW_SPEED, ScytheBalance.Minion.FOLLOW_START_DISTANCE, ScytheBalance.Minion.FOLLOW_STOP_DISTANCE));
        // Do not randomly wander away from the owner when idle. Summoned minions are
        // bodyguards: if there is no fight and the owner is close, standing watch is
        // more predictable than starting an unrelated random path.
        this.goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, ScytheBalance.Minion.LOOK_DISTANCE));
        this.goalSelector.add(8, new LookAroundGoal(this));
    }

    public void initializeForOwner(ServerPlayerEntity owner) {
        this.ownerUuid = owner.getUuid();
        primeTargetState(owner);
        this.setCustomNameVisible(false);
        this.setPersistent();
        this.setHealth(ShadowRules.SHADOW_HEALTH);
        setAttributeBase(EntityAttributes.GENERIC_MAX_HEALTH, ShadowRules.SHADOW_HEALTH);
        setAttributeBase(EntityAttributes.GENERIC_ARMOR, 0);
        this.setHealth(ShadowRules.SHADOW_HEALTH);

    }

    private void setAttributeBase(net.minecraft.entity.attribute.EntityAttribute attribute, double value) {
        EntityAttributeInstance instance = this.getAttributeInstance(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    public boolean isLight(){return getType()==ScytheMod.LIGHT_GUARDIAN;}
    @Override public void tick(){
        super.tick();
        if (!(getEntityWorld() instanceof ServerWorld world)) return;
        if (!isAlive()) { fadeVisuals(world); return; }
        ServerPlayerEntity owner = getOwnerPlayer();
        if (owner == null || !owner.isAlive() || owner.getEntityWorld() != getEntityWorld()) {
            fadeVisuals(world); discard(); return;
        }
        if (isLight()) {
            if (!LightAbilities.aura(owner) && ShadowAbilities.light(world, getBlockPos()) <= 6) {
                fadeVisuals(world); discard(); return;
            }
        } else if (!ShadowAbilities.aura(owner) && ShadowAbilities.fatalLight(world, getBlockPos())) {
            fadeVisuals(world); discard(); return;
        }
        showPresence(world);
        if(!targetStateInitialized)primeTargetState(owner);
        updateDogLikeTarget(owner);
        if(isLight() && (getTarget()==null || !ShadowDamage.isUndead(getTarget()) && !(getTarget() instanceof ShadowEntity shadow && !shadow.isLight()))) {
            LivingEntity priority=null;double nearest=Double.MAX_VALUE;
            for(LivingEntity nearby:world.getEntitiesByClass(LivingEntity.class,getBoundingBox().expand(16), t->isAllowedTarget(owner,t) && (ShadowDamage.isUndead(t) || t instanceof ShadowEntity sh && !sh.isLight()))){
                double d=squaredDistanceTo(nearby);if(d<nearest){nearest=d;priority=nearby;}
            }
            if(priority!=null)setTarget(priority);
        }
        if(shouldTeleportToOwner(owner))tryTeleportNearOwner(owner);
    }
    @Override public boolean tryAttack(Entity victim){
        boolean hit=super.tryAttack(victim);
        if(hit && victim instanceof LivingEntity living && living.isAlive())ShadowDamage.elementalHit(living,this,2,isLight());
        if (hit && getEntityWorld() instanceof ServerWorld world) showStrike(world, victim);
        return hit;
    }

    // Visuals only: vanilla particles need no custom network payload or renderer.
    // Small batches and staggered ticks keep crowds of summoned minions inexpensive.
    private void showPresence(ServerWorld world) {
        if (!visualStarted) showArrival(world);
        int phase = age + getId();
        if (phase % 5 == 0) {
            double angle = phase * .32;
            double x = getX() + Math.cos(angle) * .43;
            double z = getZ() + Math.sin(angle) * .43;
            double y = getY() + .95 + Math.sin(angle * .5) * .58;
            world.spawnParticles(isLight() ? GUARDIAN_DUST : ParticleTypes.SQUID_INK,
                    x, y, z, isLight() ? 1 : 2, .08, .10, .08, .015);
        }
        if (!isLight() && phase % 10 == 0) {
            world.spawnParticles(ParticleTypes.SMOKE,
                    getX(), getY() + .32, getZ(), 2, .22, .12, .22, .015);
        }
    }

    private void showArrival(ServerWorld world) {
        visualStarted = true;
        showBurst(world);
    }

    private void showBurst(ServerWorld world) {
        if (isLight()) {
            world.spawnParticles(GUARDIAN_DUST,
                    getX(), getY() + .95, getZ(), 18, .32, .56, .32, .025);
        } else {
            world.spawnParticles(ParticleTypes.SQUID_INK,
                    getX(), getY() + .95, getZ(), 10, .30, .65, .30, .04);
            world.spawnParticles(ParticleTypes.LARGE_SMOKE,
                    getX(), getY() + .62, getZ(), 6, .28, .38, .28, .025);
        }
    }

    private void showTeleport(ServerWorld world, double fromX, double fromY, double fromZ) {
        showArrival(world);
        // A brief departure cloud and a fading dotted trace communicate the jump.
        // Never emit more than twelve trail packets, even over long distances.
        world.spawnParticles(isLight() ? GUARDIAN_DUST : ParticleTypes.SQUID_INK,
                fromX, fromY + .95, fromZ, 8, .26, .48, .26, .025);
        double dx = getX() - fromX, dy = getY() - fromY, dz = getZ() - fromZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int points = Math.min(12, Math.max(2, (int) Math.ceil(distance * 2)));
        for (int i = 1; i <= points; i++) {
            double t = i / (double) (points + 1);
            // On very long jumps, keep the visible trail near both endpoints
            // rather than drawing a gigantic line across the world.
            if (distance > 32) {
                t = t < .5 ? t * 32 / distance : 1 - (1 - t) * 32 / distance;
            }
            world.spawnParticles(isLight() ? GUARDIAN_DUST : ParticleTypes.SQUID_INK,
                    fromX + dx * t, fromY + dy * t + .95, fromZ + dz * t,
                    1, .05, .06, .05, .01);
        }
    }

    private void fadeVisuals(ServerWorld world) {
        if (!visualStarted || visualEnded) return;
        visualEnded = true;
        showBurst(world);
    }

    private void showStrike(ServerWorld world, Entity victim) {
        world.spawnParticles(isLight() ? GUARDIAN_DUST : ParticleTypes.SQUID_INK,
                victim.getX(), victim.getY() + .75, victim.getZ(), 5, .22, .24, .22, .035);
    }

    private void primeTargetState(ServerPlayerEntity owner) {
        targetStateInitialized = true;
        observedOwnerHurtTimestamp = owner.getLastAttackedTime();
        LivingEntity ownerAttacker = owner.getAttacker();
        observedOwnerAttackerUuid = ownerAttacker == null ? null : ownerAttacker.getUuid();
        observedSelfHurtTimestamp = getLastAttackedTime();
        LivingEntity selfAttacker = getAttacker();
        observedSelfAttackerUuid = selfAttacker == null ? null : selfAttacker.getUuid();
        observedOwnerAttackTimestamp = owner.getLastAttackTime();
        LivingEntity ownerTarget = owner.getAttacking();
        observedOwnerAttackTargetUuid = ownerTarget == null ? null : ownerTarget.getUuid();
        ownerDefenseTarget = null;
    }

    private void updateDogLikeTarget(ServerPlayerEntity owner) {
        int ownerHurtTimestamp = owner.getLastAttackedTime();
        LivingEntity ownerAttacker = owner.getAttacker();
        UUID ownerAttackerUuid = ownerAttacker == null ? null : ownerAttacker.getUuid();
        boolean newOwnerHit = ownerHurtTimestamp != observedOwnerHurtTimestamp
                || ownerAttackerUuid != null && !ownerAttackerUuid.equals(observedOwnerAttackerUuid);
        if (newOwnerHit) {
            observedOwnerHurtTimestamp = ownerHurtTimestamp;
            if (ownerAttackerUuid != null) {
                observedOwnerAttackerUuid = ownerAttackerUuid;
            }
            if (isAllowedTarget(owner, ownerAttacker)) {
                ownerDefenseTarget = ownerAttacker;
                setTarget(ownerDefenseTarget);
                return;
            }
            ownerDefenseTarget = null;
        }

        // The newest entity that actually hurt the owner remains the top-priority
        // threat until it dies/becomes invalid or the minion has to regroup.
        if (isAllowedTarget(owner, ownerDefenseTarget)) {
            if (getTarget() != ownerDefenseTarget) {
                setTarget(ownerDefenseTarget);
            }
            return;
        }
        ownerDefenseTarget = null;

        // Do not rescan and switch between several angry mobs every tick. If the
        // current target is actively targeting this minion, keep it; otherwise pick
        // the nearest mob that has already decided to attack us, before it lands a hit.
        LivingEntity current = getTarget();
        if (isAllowedTarget(owner, current) && current instanceof MobEntity mob && mob.getTarget() == this) {
            return;
        }
        LivingEntity incomingAggressor = findMobTargetingMe(owner);
        if (incomingAggressor != null) {
            setTarget(incomingAggressor);
            return;
        }

        int selfHurtTimestamp = getLastAttackedTime();
        LivingEntity selfAttacker = getAttacker();
        UUID selfAttackerUuid = selfAttacker == null ? null : selfAttacker.getUuid();
        boolean newSelfHit = selfHurtTimestamp != observedSelfHurtTimestamp
                || selfAttackerUuid != null && !selfAttackerUuid.equals(observedSelfAttackerUuid);
        if (newSelfHit) {
            observedSelfHurtTimestamp = selfHurtTimestamp;
            if (selfAttackerUuid != null) {
                observedSelfAttackerUuid = selfAttackerUuid;
            }
            if (isAllowedTarget(owner, selfAttacker)) {
                setTarget(selfAttacker);
                return;
            }
        }

        current = getTarget();
        if (isAllowedTarget(owner, current)) {
            return;
        }

        int ownerAttackTimestamp = owner.getLastAttackTime();
        LivingEntity ownerTarget = owner.getAttacking();
        UUID ownerTargetUuid = ownerTarget == null ? null : ownerTarget.getUuid();
        boolean newOwnerAttack = ownerAttackTimestamp != observedOwnerAttackTimestamp
                || ownerTargetUuid != null && !ownerTargetUuid.equals(observedOwnerAttackTargetUuid);
        if (newOwnerAttack) {
            observedOwnerAttackTimestamp = ownerAttackTimestamp;
            if (ownerTargetUuid != null) {
                observedOwnerAttackTargetUuid = ownerTargetUuid;
            }
            if (isAllowedTarget(owner, ownerTarget)) {
                setTarget(ownerTarget);
                return;
            }
        }

        setTarget(null);
    }

    @Nullable
    private LivingEntity findMobTargetingMe(ServerPlayerEntity owner) {
        Box searchBox = getBoundingBox().expand(ScytheBalance.Minion.FOLLOW_RANGE);
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (MobEntity mob : getWorld().getEntitiesByClass(
                MobEntity.class,
                searchBox,
                mob -> mob != this && mob.getTarget() == this && isAllowedTarget(owner, mob)
        )) {
            double distance = squaredDistanceTo(mob);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = mob;
            }
        }

        return nearest;
    }

    private boolean isAllowedTarget(ServerPlayerEntity owner, @Nullable LivingEntity target) {
        if (target == null) return false;
        if (target instanceof ShadowEntity minion && minion.isOwner(owner)) return false;
        if (target instanceof WitheringMinionEntity minion && minion.isOwner(owner)) return false;
        if (target instanceof ServerPlayerEntity other && (other.isCreative() || !owner.shouldDamagePlayer(other))) return false;
        return !com.shipovskijkorp.scythes.mod.util.ScytheCombatUtil.isInvalidHostileTarget(owner, target);
    }

    @Nullable
    public ServerPlayerEntity getOwnerPlayer() {
        if (ownerUuid == null || getWorld().getServer() == null) {
            return null;
        }
        return getWorld().getServer().getPlayerManager().getPlayer(ownerUuid);
    }

    public boolean isOwner(ServerPlayerEntity player) {
        return ownerUuid != null && ownerUuid.equals(player.getUuid());
    }

    @Nullable
    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    private boolean shouldTeleportToOwner(ServerPlayerEntity owner) {
        return this.squaredDistanceTo(owner) >= ScytheBalance.Minion.OWNER_TELEPORT_DISTANCE_SQUARED;
    }

    private boolean tryTeleportNearOwner(ServerPlayerEntity owner) {
        int ownerX = MathHelper.floor(owner.getX());
        int ownerY = MathHelper.floor(owner.getY());
        int ownerZ = MathHelper.floor(owner.getZ());

        for (int i = 0; i < ScytheBalance.Minion.CLASSIC_TELEPORT_ATTEMPTS; i++) {
            int dx = this.getRandom().nextInt(2 * ScytheBalance.Minion.CLASSIC_TELEPORT_RADIUS + 1) - ScytheBalance.Minion.CLASSIC_TELEPORT_RADIUS;
            int dy = this.getRandom().nextInt(2 * ScytheBalance.Minion.CLASSIC_TELEPORT_VERTICAL_RADIUS + 1) - ScytheBalance.Minion.CLASSIC_TELEPORT_VERTICAL_RADIUS;
            int dz = this.getRandom().nextInt(2 * ScytheBalance.Minion.CLASSIC_TELEPORT_RADIUS + 1) - ScytheBalance.Minion.CLASSIC_TELEPORT_RADIUS;

            if (Math.abs(dx) < ScytheBalance.Minion.TELEPORT_MIN_OFFSET && Math.abs(dz) < ScytheBalance.Minion.TELEPORT_MIN_OFFSET) {
                continue;
            }

            if (tryTeleportTo(ownerX + dx, ownerY + dy, ownerZ + dz)) {
                return true;
            }
        }

        return false;
    }

    private boolean tryTeleportTo(int x, int y, int z) {
        BlockPos targetPos = new BlockPos(x, y, z);
        BlockPos groundPos = targetPos.down();

        if (!getWorld().getBlockState(groundPos).isSideSolidFullSquare(getWorld(), groundPos, Direction.UP)) {
            return false;
        }
        if (!getWorld().getBlockState(targetPos).isAir() || !getWorld().getBlockState(targetPos.up()).isAir()) {
            return false;
        }
        if (!getWorld().getFluidState(targetPos).isEmpty() || !getWorld().getFluidState(targetPos.up()).isEmpty()) {
            return false;
        }

        double targetX = x + 0.5D;
        double targetY = y;
        double targetZ = z + 0.5D;
        Box targetBox = this.getBoundingBox().offset(targetX - getX(), targetY - getY(), targetZ - getZ());
        if (!getWorld().isSpaceEmpty(this, targetBox)) {
            return false;
        }

        double fromX = getX(), fromY = getY(), fromZ = getZ();
        this.refreshPositionAndAngles(targetX, targetY, targetZ, getYaw(), getPitch());
        this.getNavigation().stop();
        this.ownerDefenseTarget = null;
        this.setTarget(null);
        // Play the same arrival cloud only after a safe teleport has succeeded.
        if (getEntityWorld() instanceof ServerWorld world) showTeleport(world, fromX, fromY, fromZ);
        return true;
    }

    @Override
    public boolean canImmediatelyDespawn(double distanceSquared) {
        return false;
    }

    private static final class FollowOwnerLikeWolfGoal extends Goal {
        private final ShadowEntity minion;
        private final double speed;
        private final float startDistance;
        private final float stopDistance;
        @Nullable
        private ServerPlayerEntity owner;
        private int updateCountdownTicks;

        private FollowOwnerLikeWolfGoal(ShadowEntity minion, double speed, float startDistance, float stopDistance) {
            this.minion = minion;
            this.speed = speed;
            this.startDistance = startDistance;
            this.stopDistance = stopDistance;
            this.setControls(EnumSet.of(Control.MOVE));
        }

        @Override
        public boolean canStart() {
            ServerPlayerEntity ownerPlayer = minion.getOwnerPlayer();
            if (ownerPlayer == null || ownerPlayer.isSpectator()) return false;
            if (minion.squaredDistanceTo(ownerPlayer) < startDistance * startDistance) return false;
            owner = ownerPlayer;
            return true;
        }

        @Override
        public boolean shouldContinue() {
            return owner != null
                    && owner.isAlive()
                    && !owner.isSpectator()
                    && minion.squaredDistanceTo(owner) > stopDistance * stopDistance;
        }

        @Override
        public void start() {
            updateCountdownTicks = 0;
        }

        @Override
        public void stop() {
            owner = null;
            minion.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (owner == null) return;
            if (minion.shouldTeleportToOwner(owner) && minion.tryTeleportNearOwner(owner)) {
                updateCountdownTicks = ScytheBalance.Minion.AI_UPDATE_INTERVAL_TICKS;
                return;
            }

            if (minion.getNavigation().isIdle() || --updateCountdownTicks <= 0) {
                updateCountdownTicks = ScytheBalance.Minion.AI_UPDATE_INTERVAL_TICKS;
                minion.getNavigation().startMovingTo(owner, speed);
            }
        }
    }
}

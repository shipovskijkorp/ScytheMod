package com.shipovskijkorp.scythes.mod.entity;

import com.shipovskijkorp.scythes.mod.ability.ShadowAbilities;
import com.shipovskijkorp.scythes.mod.ability.LightAbilities;
import com.shipovskijkorp.scythes.mod.ScytheMod;
import com.shipovskijkorp.scythes.mod.ability.ShadowRules;
import com.shipovskijkorp.scythes.mod.util.ShadowDamage;
import com.shipovskijkorp.scythes.mod.balance.ScytheBalance;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
//? if >=26.4.1 {
import org.jspecify.annotations.Nullable;
//? } else {
import org.jetbrains.annotations.Nullable;
//? }

public class ShadowEntity extends PathfinderMob {
    private static final DustParticleOptions GUARDIAN_DUST = new DustParticleOptions(0xFFE6A5, .62f);

    private static final String OWNER_KEY = "Owner";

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

    public ShadowEntity(EntityType<? extends ShadowEntity> entityType, Level world) {
        super(entityType, world);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, ShadowRules.SHADOW_HEALTH)
                .add(Attributes.ARMOR, 0)
                .add(Attributes.MOVEMENT_SPEED, ScytheBalance.Minion.MOVEMENT_SPEED)
                .add(Attributes.ATTACK_DAMAGE, ShadowRules.SHADOW_MELEE)
                .add(Attributes.FOLLOW_RANGE, ScytheBalance.Minion.FOLLOW_RANGE);
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected void registerGoals() {
        // Keep the summoned wither skeleton on vanilla ground navigation so normal
        // one-block path nodes use JumpControl instead of swimming movement logic.
        // FloatGoal is enough to keep it from simply sinking when it enters water.
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, ScytheBalance.Minion.MELEE_SPEED, true) { @Override protected int getAttackInterval() { return 13; } });
        this.goalSelector.addGoal(3, new FollowOwnerLikeWolfGoal(this, ScytheBalance.Minion.FOLLOW_SPEED, ScytheBalance.Minion.FOLLOW_START_DISTANCE, ScytheBalance.Minion.FOLLOW_STOP_DISTANCE));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, ScytheBalance.Minion.LOOK_DISTANCE));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    public void initializeForOwner(ServerPlayer owner) {
        this.ownerUuid = owner.getUUID();
        primeTargetState(owner);
        this.setCustomNameVisible(false);
        this.setPersistenceRequired();
        setAttributeBase(Attributes.MAX_HEALTH, ShadowRules.SHADOW_HEALTH);
        setAttributeBase(Attributes.ARMOR, 0);
        this.setHealth(ShadowRules.SHADOW_HEALTH);

    }

    private void setAttributeBase(Holder<Attribute> attribute, double value) {
        AttributeInstance instance = this.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    public boolean isLight() { return getType()==ScytheMod.LIGHT_GUARDIAN; }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        if (!isAlive()) { fadeVisuals(world); return; }
        ServerPlayer owner = getOwnerPlayer();
        if (owner == null || !owner.isAlive() || owner.level() != level()) {
            fadeVisuals(world); discard(); return;
        }
        if (isLight()) {
            if (!LightAbilities.aura(owner) && ShadowAbilities.light(world, blockPosition()) <= 6) {
                fadeVisuals(world); discard(); return;
            }
        } else if (!ShadowAbilities.aura(owner) && ShadowAbilities.fatalLight(world, blockPosition())) {
            fadeVisuals(world); discard(); return;
        }
        showPresence(world);
        if (!targetStateInitialized) primeTargetState(owner);
        updateDogLikeTarget(owner);
        if(isLight() && (getTarget()==null || !ShadowDamage.isUndead(getTarget()) && !(getTarget() instanceof ShadowEntity shadow && !shadow.isLight()))) {
            LivingEntity priority=null;double best=Double.MAX_VALUE;
            for(LivingEntity nearby:world.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(16), t->isAllowedTarget(owner,t) && (ShadowDamage.isUndead(t) || t instanceof ShadowEntity sh && !sh.isLight()))){
                double d=distanceToSqr(nearby);if(d<best){best=d;priority=nearby;}
            }
            if(priority!=null)setTarget(priority);
        }
        if (shouldTeleportToOwner(owner)) tryTeleportNearOwner(owner);
    }

    @Override public boolean doHurtTarget(ServerLevel world, net.minecraft.world.entity.Entity victim) {
        boolean hit = super.doHurtTarget(world, victim);
        if (hit && victim instanceof LivingEntity living && living.isAlive()) ShadowDamage.elementalHit(living,this,2,isLight());
        if (hit) showStrike(world, victim);
        return hit;
    }

    // Visuals only: vanilla particles need no custom network payload or renderer.
    // Small batches and staggered ticks keep crowds of summoned minions inexpensive.
    private void showPresence(ServerLevel world) {
        if (!visualStarted) showArrival(world);
        int phase = tickCount + getId();
        if (phase % 5 == 0) {
            double angle = phase * .32;
            double x = getX() + Math.cos(angle) * .43;
            double z = getZ() + Math.sin(angle) * .43;
            double y = getY() + .95 + Math.sin(angle * .5) * .58;
            world.sendParticles(isLight() ? GUARDIAN_DUST : ParticleTypes.SQUID_INK,
                    x, y, z, isLight() ? 1 : 2, .08, .10, .08, .015);
        }
        if (!isLight() && phase % 10 == 0) {
            world.sendParticles(ParticleTypes.SMOKE,
                    getX(), getY() + .32, getZ(), 2, .22, .12, .22, .015);
        }
    }

    private void showArrival(ServerLevel world) {
        visualStarted = true;
        showBurst(world);
    }

    private void showBurst(ServerLevel world) {
        if (isLight()) {
            world.sendParticles(GUARDIAN_DUST,
                    getX(), getY() + .95, getZ(), 18, .32, .56, .32, .025);
        } else {
            world.sendParticles(ParticleTypes.SQUID_INK,
                    getX(), getY() + .95, getZ(), 10, .30, .65, .30, .04);
            world.sendParticles(ParticleTypes.LARGE_SMOKE,
                    getX(), getY() + .62, getZ(), 6, .28, .38, .28, .025);
        }
    }

    private void showTeleport(ServerLevel world, double fromX, double fromY, double fromZ) {
        showArrival(world);
        // A brief departure cloud and a fading dotted trace communicate the jump.
        // Never emit more than twelve trail packets, even over long distances.
        world.sendParticles(isLight() ? GUARDIAN_DUST : ParticleTypes.SQUID_INK,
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
            world.sendParticles(isLight() ? GUARDIAN_DUST : ParticleTypes.SQUID_INK,
                    fromX + dx * t, fromY + dy * t + .95, fromZ + dz * t,
                    1, .05, .06, .05, .01);
        }
    }

    private void fadeVisuals(ServerLevel world) {
        if (!visualStarted || visualEnded) return;
        visualEnded = true;
        showBurst(world);
    }

    private void showStrike(ServerLevel world, net.minecraft.world.entity.Entity victim) {
        world.sendParticles(isLight() ? GUARDIAN_DUST : ParticleTypes.SQUID_INK,
                victim.getX(), victim.getY() + .75, victim.getZ(), 5, .22, .24, .22, .035);
    }

    private void primeTargetState(ServerPlayer owner) {
        targetStateInitialized = true;
        observedOwnerHurtTimestamp = owner.getLastHurtByMobTimestamp();
        LivingEntity ownerAttacker = owner.getLastHurtByMob();
        observedOwnerAttackerUuid = ownerAttacker == null ? null : ownerAttacker.getUUID();
        observedSelfHurtTimestamp = getLastHurtByMobTimestamp();
        LivingEntity selfAttacker = getLastHurtByMob();
        observedSelfAttackerUuid = selfAttacker == null ? null : selfAttacker.getUUID();
        observedOwnerAttackTimestamp = owner.getLastHurtMobTimestamp();
        LivingEntity ownerTarget = owner.getLastHurtMob();
        observedOwnerAttackTargetUuid = ownerTarget == null ? null : ownerTarget.getUUID();
        ownerDefenseTarget = null;
    }

    private void updateDogLikeTarget(ServerPlayer owner) {
        int ownerHurtTimestamp = owner.getLastHurtByMobTimestamp();
        LivingEntity ownerAttacker = owner.getLastHurtByMob();
        UUID ownerAttackerUuid = ownerAttacker == null ? null : ownerAttacker.getUUID();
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

        // Keep an active aggressor instead of bouncing between every nearby mob that
        // happens to target this minion. New aggressors are picked before they hit.
        LivingEntity current = getTarget();
        if (isAllowedTarget(owner, current) && current instanceof Mob mob && mob.getTarget() == this) {
            return;
        }
        LivingEntity incomingAggressor = findMobTargetingMe(owner);
        if (incomingAggressor != null) {
            setTarget(incomingAggressor);
            return;
        }

        int selfHurtTimestamp = getLastHurtByMobTimestamp();
        LivingEntity selfAttacker = getLastHurtByMob();
        UUID selfAttackerUuid = selfAttacker == null ? null : selfAttacker.getUUID();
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

        int ownerAttackTimestamp = owner.getLastHurtMobTimestamp();
        LivingEntity ownerTarget = owner.getLastHurtMob();
        UUID ownerTargetUuid = ownerTarget == null ? null : ownerTarget.getUUID();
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
    private LivingEntity findMobTargetingMe(ServerPlayer owner) {
        AABB searchBox = getBoundingBox().inflate(ScytheBalance.Minion.FOLLOW_RANGE);
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (Mob mob : level().getEntitiesOfClass(
                Mob.class,
                searchBox,
                mob -> mob != this && mob.getTarget() == this && isAllowedTarget(owner, mob)
        )) {
            double distance = distanceToSqr(mob);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = mob;
            }
        }

        return nearest;
    }

    private boolean isAllowedTarget(ServerPlayer owner, @Nullable LivingEntity target) {
        if (target == null) return false;
        if (target instanceof ShadowEntity minion && minion.isOwner(owner)) return false;
        if (target instanceof WitheringMinionEntity minion && minion.isOwner(owner)) return false;
        if (target instanceof net.minecraft.server.level.ServerPlayer other && (other.isCreative() || !owner.canHarmPlayer(other))) return false;
        return !com.shipovskijkorp.scythes.mod.util.ScytheCombatUtil.isInvalidHostileTarget(owner, target);
    }

    @Nullable
    public ServerPlayer getOwnerPlayer() {
        if (ownerUuid == null || !(this.level() instanceof ServerLevel serverWorld)) {
            return null;
        }
        return serverWorld.getServer().getPlayerList().getPlayer(ownerUuid);
    }

    public boolean isOwner(ServerPlayer player) {
        return ownerUuid != null && ownerUuid.equals(player.getUUID());
    }

    @Nullable
    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    private boolean shouldTeleportToOwner(ServerPlayer owner) {
        return this.distanceToSqr(owner) >= ScytheBalance.Minion.OWNER_TELEPORT_DISTANCE_SQUARED;
    }

    private boolean tryTeleportNearOwner(ServerPlayer owner) {
        int ownerX = Mth.floor(owner.getX());
        int ownerY = Mth.floor(owner.getY());
        int ownerZ = Mth.floor(owner.getZ());

        for (int i = 0; i < ScytheBalance.Minion.TELEPORT_ATTEMPTS; i++) {
            int dx = this.getRandom().nextInt(2 * ScytheBalance.Minion.TELEPORT_RADIUS + 1) - ScytheBalance.Minion.TELEPORT_RADIUS;
            int dz = this.getRandom().nextInt(2 * ScytheBalance.Minion.TELEPORT_RADIUS + 1) - ScytheBalance.Minion.TELEPORT_RADIUS;

            if (Math.abs(dx) < ScytheBalance.Minion.TELEPORT_MIN_OFFSET && Math.abs(dz) < ScytheBalance.Minion.TELEPORT_MIN_OFFSET) {
                continue;
            }

            if (tryTeleportTo(ownerX + dx, ownerY, ownerZ + dz)) {
                return true;
            }
        }

        // Last resort: stand on the owner if every side spot is blocked. The safe-Y
        // scan below still prevents teleporting into solid blocks or liquids.
        return tryTeleportTo(ownerX, ownerY, ownerZ);
    }

    private boolean tryTeleportTo(int x, int ownerY, int z) {
        for (int dy = ScytheBalance.Minion.TELEPORT_SCAN_UP; dy >= -ScytheBalance.Minion.TELEPORT_SCAN_DOWN; dy--) {
            if (tryTeleportToExactY(x, ownerY + dy, z)) {
                return true;
            }
        }
        return false;
    }

    private boolean tryTeleportToExactY(int x, int y, int z) {
        BlockPos targetPos = new BlockPos(x, y, z);
        BlockPos groundPos = targetPos.below();

        if (!this.level().getBlockState(groundPos).isFaceSturdy(this.level(), groundPos, Direction.UP)) {
            return false;
        }
        if (!this.level().getBlockState(targetPos).getCollisionShape(this.level(), targetPos).isEmpty()
                || !this.level().getBlockState(targetPos.above()).getCollisionShape(this.level(), targetPos.above()).isEmpty()) {
            return false;
        }
        if (!this.level().getFluidState(targetPos).isEmpty() || !this.level().getFluidState(targetPos.above()).isEmpty()) {
            return false;
        }

        double targetX = x + 0.5D;
        double targetY = y;
        double targetZ = z + 0.5D;
        AABB targetBox = this.getBoundingBox().move(targetX - getX(), targetY - getY(), targetZ - getZ());
        if (!this.level().noCollision(this, targetBox)) {
            return false;
        }

        double fromX = getX(), fromY = getY(), fromZ = getZ();
        this.teleportTo(targetX, targetY, targetZ);
        this.setDeltaMovement(0.0D, 0.0D, 0.0D);
        this.getNavigation().stop();
        this.ownerDefenseTarget = null;
        this.setTarget(null);
        // Play the same arrival cloud only after a safe teleport has succeeded.
        if (level() instanceof ServerLevel world) showTeleport(world, fromX, fromY, fromZ);
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (ownerUuid != null) {
            output.putString(OWNER_KEY, ownerUuid.toString());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        String owner = input.getStringOr(OWNER_KEY, "");
        if (!owner.isEmpty()) {
            try {
                ownerUuid = UUID.fromString(owner);
            } catch (IllegalArgumentException ignored) {
                ownerUuid = null;
            }
        } else {
            ownerUuid = null;
        }
    }

    private static final class FollowOwnerLikeWolfGoal extends Goal {
        private final ShadowEntity minion;
        private final double speed;
        private final float startDistance;
        private final float stopDistance;
        @Nullable
        private ServerPlayer owner;
        private int updateCountdownTicks;

        private FollowOwnerLikeWolfGoal(ShadowEntity minion, double speed, float startDistance, float stopDistance) {
            this.minion = minion;
            this.speed = speed;
            this.startDistance = startDistance;
            this.stopDistance = stopDistance;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            ServerPlayer ownerPlayer = minion.getOwnerPlayer();
            if (ownerPlayer == null || ownerPlayer.isSpectator()) return false;
            if (minion.distanceToSqr(ownerPlayer) < startDistance * startDistance) return false;
            owner = ownerPlayer;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return owner != null
                    && owner.isAlive()
                    && !owner.isSpectator()
                    && minion.distanceToSqr(owner) > stopDistance * stopDistance;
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

            if (minion.getNavigation().isDone() || --updateCountdownTicks <= 0) {
                updateCountdownTicks = ScytheBalance.Minion.AI_UPDATE_INTERVAL_TICKS;
                minion.getNavigation().moveTo(owner, speed);
            }
        }
    }
}

package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.entity.ai.goal.AerialPatrolGoal;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.EnumSet;

public final class WthrEntity extends CyberspaceBossEntity {

    private static final String LASER_SUPPRESSED_UNTIL = "CreateCyberneticsLaserSuppressedUntil";
    private static final EntityDataAccessor<Long> WARM_UP_END = SynchedEntityData.defineId(
            WthrEntity.class, EntityDataSerializers.LONG);
    private static final int WARM_UP_TICKS = 10 * 20;
    private static final int CHARGE_QUIET_TICKS = 2 * 20;
    private static final int WARM_UP_CLIP_MILLIS = 1584;
    private static final int FIREBALL_BURST_INTERVAL = 2 * 20;
    private static final int FIREBALLS_PER_BURST = 3;
    private static final int FIREBALL_SHOT_INTERVAL = 4;
    private static final int FIRST_LASER_DELAY = 6 * 20;
    private static final int LASER_INTERVAL = 8 * 20;
    private static final double COMBAT_FLIGHT_SPEED = 1.25;
    private static final float AIR_ACCELERATION_FACTOR = 0.16F;
    private static final double CHARGE_CLIMB_SPEED = 0.26;
    private static final double MIN_COMBAT_DISTANCE = 5.0;
    private static final double STRAFE_DISTANCE = 6.5;
    private static final double PURSUE_DISTANCE = 8.0;
    private static final int LASER_DURATION = 5 * 20;
    private static final int LASER_DAMAGE_INTERVAL = 10;
    private static final double LASER_RANGE = 40.0;
    public static final float LASER_RADIUS = 0.66F;
    private static final double LASER_TRACK_SPEED = 0.23;
    private static final float LASER_MAX_TURN_DEGREES = 5.25F;
    private static final DustParticleOptions LASER_DUST = new DustParticleOptions(new Vector3f(1.0F, 0.05F, 0.05F), 1.0F);
    private static final DustParticleOptions CHARGE_DUST = new DustParticleOptions(new Vector3f(1.0F, 0.05F, 0.05F), 0.7F);

    public WthrEntity(EntityType<? extends WthrEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE, true);
        this.goalSelector.addGoal(1, new WthrAttackGoal());
        this.goalSelector.addGoal(2, new AerialPatrolGoal(this, 0.2));

        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public static AttributeSupplier.Builder createAttributes() {

        return bossAttributes(
                1500.0,
                12.0,
                6.0,
                0.42)
                .add(Attributes.FOLLOW_RANGE, 30.0D);
    }

    public void suppressLaser(int durationTicks) {
        getPersistentData().putLong(LASER_SUPPRESSED_UNTIL, level().getGameTime() + durationTicks);
    }

    @Override
    protected float getFlyingSpeed() {
        double baseMovementSpeed = getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        double movementMultiplier = baseMovementSpeed > 0.0
                ? getAttributeValue(Attributes.MOVEMENT_SPEED) / baseMovementSpeed : 0.0;
        return (float) (getSpeed() * AIR_ACCELERATION_FACTOR * movementMultiplier);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WARM_UP_END, 0L);
    }

    public long warmUpMillis(float partialTick) {
        long end = entityData.get(WARM_UP_END);
        if (end == 0) {
            return -1;
        }
        float progress = (level().getGameTime() - (end - WARM_UP_TICKS) + partialTick) / WARM_UP_TICKS;
        return Math.round(Mth.clamp(progress, 0.0F, 1.0F) * WARM_UP_CLIP_MILLIS);
    }

    public Vec3 chestCenter(float partialTick) {
        float torsoYaw = Mth.rotLerp(partialTick, yBodyRotO, yBodyRot);
        return getPosition(partialTick).add(0.0, 4.877, 0.0)
                .add(Vec3.directionFromRotation(0.0F, torsoYaw).scale(2.0 / 16.0));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            addChargeParticles();
        }
    }

    private void addChargeParticles() {
        long remaining = entityData.get(WARM_UP_END) - level().getGameTime();
        if (remaining <= CHARGE_QUIET_TICKS || remaining > WARM_UP_TICKS || tickCount % 2 != 0) return;

        double progress = (WARM_UP_TICKS - remaining) / (double) (WARM_UP_TICKS - CHARGE_QUIET_TICKS);
        int count = 2 + Mth.floor(8.0 * progress);
        double radius = Mth.lerp(progress, 3.4, 0.9);
        Vec3 heart = chestCenter(1.0F);
        for (int i = 0; i < count; i++) {
            Vec3 offset = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian())
                    .normalize().scale(radius * (0.45 + 0.55 * random.nextDouble()));
            Vec3 particle = heart.add(offset);
            Vec3 inward = offset.normalize().scale(-1.0 - progress);
            level().addParticle(CHARGE_DUST, particle.x, particle.y, particle.z, inward.x, inward.y, inward.z);
        }
    }

    private final class WthrAttackGoal extends Goal {
        private long nextFireball;
        private long nextFireballBurst;
        private int fireballsRemaining;
        private long nextLaser;
        private long nextLaserDamage;
        private int strafeDirection;
        private GuardianBeamEntity laser;
        private float laserYaw;
        private float laserPitch;
        private float laserYawVelocity;
        private float laserPitchVelocity;

        private WthrAttackGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() instanceof Player player && player.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            long now = level().getGameTime();
            nextFireballBurst = now + FIREBALL_BURST_INTERVAL;
            fireballsRemaining = 0;
            nextLaser = now + FIRST_LASER_DELAY;
            strafeDirection = random.nextBoolean() ? 1 : -1;
        }

        @Override
        public void tick() {
            if (!(getTarget() instanceof Player target)) return;
            long now = level().getGameTime();
            getLookControl().setLookAt(target, 30.0F, 30.0F);
            boolean visible = hasLineOfSight(target);
            long end = entityData.get(WARM_UP_END);
            boolean laserSuppressed = now < getPersistentData().getLong(LASER_SUPPRESSED_UNTIL);
            if (laserSuppressed && end != 0) {
                endLaser();
                end = 0;
            }
            if (end != 0) {
                navigation.stop();
                if (now < end) {
                    trackChargeHeight(target);
                    faceTarget(target, 12.0F);
                } else if (now < end + LASER_DURATION) {
                    setDeltaMovement(getDeltaMovement().scale(0.65));
                    fireLaser(target, now);
                } else {
                    endLaser();
                    nextFireballBurst = now + FIREBALL_BURST_INTERVAL;
                    nextLaser = now + LASER_INTERVAL;
                }
                return;
            }

            if (!laserSuppressed && visible && now >= nextLaser && fireballsRemaining == 0) {
                entityData.set(WARM_UP_END, now + WARM_UP_TICKS);
                navigation.stop();
                faceTarget(target, 12.0F);
                return;
            }

            if (now % 4 == 0) {
                repositionForFireballs(target, visible);
            }
            tickFireballBurst(target, visible, now);
        }

        private void trackChargeHeight(Player target) {
            Vec3 movement = getDeltaMovement();
            double heightError = target.getY() + 1.0 - getY();
            double verticalSpeed = Mth.clamp(heightError * 0.14, -CHARGE_CLIMB_SPEED, CHARGE_CLIMB_SPEED);
            setDeltaMovement(movement.x * 0.65, Mth.lerp(0.3, movement.y, verticalSpeed), movement.z * 0.65);
        }

        private void tickFireballBurst(Player target, boolean visible, long now) {
            if (!visible) {
                fireballsRemaining = 0;
                return;
            }
            if (fireballsRemaining == 0 && now >= nextFireballBurst) {
                if (!fireFromHead(target)) return;
                fireballsRemaining = FIREBALLS_PER_BURST - 1;
                nextFireballBurst = now + FIREBALL_BURST_INTERVAL;
                nextFireball = now + FIREBALL_SHOT_INTERVAL;
            } else if (fireballsRemaining > 0 && now >= nextFireball) {
                if (fireFromHead(target)) {
                    fireballsRemaining--;
                    nextFireball = now + FIREBALL_SHOT_INTERVAL;
                } else {
                    fireballsRemaining = 0;
                }
            }
        }

        private void repositionForFireballs(Player target, boolean visible) {
            Vec3 offset = position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
            double distance = offset.length();
            Vec3 outward = distance < 1.0E-6
                    ? Vec3.directionFromRotation(0.0F, getYRot()).reverse() : offset.normalize();

            if (distance < MIN_COMBAT_DISTANCE && moveAroundTarget(target, outward)) return;
            if (distance > PURSUE_DISTANCE) {
                if (!moveAroundTarget(target, outward) && !visible) {
                    navigation.moveTo(target, COMBAT_FLIGHT_SPEED);
                }
                return;
            }

            if (strafe(target, outward)) return;

            strafeDirection = -strafeDirection;
            if (!strafe(target, outward) && distance < MIN_COMBAT_DISTANCE) {
                navigation.stop();
            }
        }

        private boolean strafe(Player target, Vec3 outward) {
            return moveAroundTarget(target, outward.yRot(strafeDirection * 0.65F));
        }

        private boolean moveAroundTarget(Player target, Vec3 outward) {
            Vec3 destination = target.position().add(outward.scale(STRAFE_DISTANCE)).add(0.0, 1.0, 0.0);
            return navigation.moveTo(destination.x, destination.y, destination.z, COMBAT_FLIGHT_SPEED);
        }

        @Override
        public void stop() {
            endLaser();
            navigation.stop();
        }

        private void endLaser() {
            entityData.set(WARM_UP_END, 0L);
            if (laser != null) {
                laser.discard();
                laser = null;
            }
        }

        private void faceTarget(Player target, float maxTurn) {
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            if (dx * dx + dz * dz < 1.0E-6) return;
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float facing = getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - getYRot()), -maxTurn, maxTurn);
            setYRot(facing);
            setYBodyRot(facing);
        }

        private boolean fireFromHead(Player target) {
            Vec3 head = getEyePosition();
            Vec3 direction = target.getEyePosition().subtract(head).normalize();
            Vec3 muzzle = head.add(direction.scale(1.5));
            if (firstBlockHit(head, muzzle).getType() != HitResult.Type.MISS) return false;

            SmallFireball fireball = new SmallFireball(level(), WthrEntity.this, direction);
            fireball.setPos(muzzle.x, muzzle.y, muzzle.z);
            level().addFreshEntity(fireball);
            return true;
        }

        private void fireLaser(Player target, long now) {
            if (!(level() instanceof ServerLevel serverLevel)) return;

            Vec3 horizontal = target.position().subtract(position());
            if (laser == null) {
                laserYaw = yBodyRot;
                laserYawVelocity = 0.0F;
                laserPitchVelocity = 0.0F;
            }
            float targetYaw = horizontal.horizontalDistanceSqr() < 1.0E-6 ? laserYaw
                    : (float) Math.toDegrees(Math.atan2(-horizontal.x, horizontal.z));
            laserYawVelocity = sweepVelocity(laserYawVelocity, Mth.wrapDegrees(targetYaw - laserYaw),
                    laserTurnRate(horizontal.horizontalDistance()));
            laserYaw += laserYawVelocity;
            setYRot(laserYaw);
            setYBodyRot(laserYaw);

            Vec3 start = chestCenter(1.0F);
            Vec3 aim = target.getBoundingBox().getCenter().subtract(start);
            float pitch = (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance()));
            if (laser == null) {
                laserPitch = pitch;
            }
            laserPitchVelocity = sweepVelocity(laserPitchVelocity, pitch - laserPitch, laserTurnRate(aim.length()));
            laserPitch = Mth.clamp(laserPitch + laserPitchVelocity, -90.0F, 90.0F);
            Vec3 maxEnd = start.add(Vec3.directionFromRotation(laserPitch, laserYaw).scale(LASER_RANGE));
            HitResult blockImpact = firstBlockHit(start, maxEnd);
            Vec3 end = blockImpact.getLocation();
            LivingEntity impact = null;
            for (LivingEntity living : serverLevel.getEntitiesOfClass(LivingEntity.class,
                    new AABB(start, end).inflate(LASER_RADIUS))) {
                if (living == WthrEntity.this || !living.isAlive() || !living.isPickable() || living.isSpectator()) {
                    continue;
                }
                var bounds = living.getBoundingBox().inflate(LASER_RADIUS);
                Vec3 hit = bounds.contains(start) ? start : bounds.clip(start, end).orElse(null);
                if (hit == null) continue;
                // Shorten the remaining segment to keep only the closest impact.
                end = hit;
                impact = living;
            }
            if (impact != null) {
                if (now >= nextLaserDamage) {
                    impact.hurt(damageSources().indirectMagic(WthrEntity.this, WthrEntity.this),
                            (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
                    nextLaserDamage = now + LASER_DAMAGE_INTERVAL;
                }
            }
            if ((impact != null || blockImpact.getType() != HitResult.Type.MISS) && now % 2 == 0) {
                serverLevel.sendParticles(LASER_DUST, end.x, end.y, end.z, 6, 0.24, 0.24, 0.24, 0.0);
            }

            if (laser == null) {
                laser = ModEntities.GUARDIAN_BEAM.get().create(serverLevel);
                if (laser == null) return;
                laser.setPos(start.x, start.y, start.z);
                laser.setShooterId(getId());
                laser.setRedBeacon();
                laser.setLife(LASER_DURATION + 2);
                laser.setStart(start);
                laser.setEnd(end);
                serverLevel.addFreshEntity(laser);
                burstAlongLaser(serverLevel, start, end);
            } else {
                laser.setStart(start);
                laser.setEnd(end);
            }
        }

        private void burstAlongLaser(ServerLevel level, Vec3 start, Vec3 end) {
            Vec3 ray = end.subtract(start);
            double length = ray.length();
            if (length < 1.0E-6) return;

            Vec3 direction = ray.scale(1.0 / length);
            for (int i = 0; i < 24; i++) {
                Vec3 origin = start.add(direction.scale(Math.min(length, 2.5) * random.nextDouble()));
                Vec3 velocity = direction.scale(1.8 + random.nextDouble() * 2.0)
                        .add(random.nextGaussian() * 0.35, random.nextGaussian() * 0.35, random.nextGaussian() * 0.35);
                level.sendParticles(LASER_DUST, origin.x, origin.y, origin.z, 0, velocity.x, velocity.y, velocity.z, 1.0);
            }
        }

        private float laserTurnRate(double distance) {
            return Math.min(LASER_MAX_TURN_DEGREES, (float) Math.toDegrees(Math.atan2(LASER_TRACK_SPEED, distance)));
        }

        private float sweepVelocity(float velocity, float angleError, float maxTurn) {
            float desired = Mth.clamp(angleError * 0.4F, -maxTurn, maxTurn);
            return Mth.clamp(Mth.lerp(0.35F, velocity, desired), -maxTurn, maxTurn);
        }

        private HitResult firstBlockHit(Vec3 start, Vec3 end) {
            return level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    WthrEntity.this));
        }
    }
}

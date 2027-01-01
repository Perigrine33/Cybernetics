package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.entity.ai.goal.AerialPatrolGoal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.EnumSet;

public final class DragonEntity extends Monster {

    public static final int SEGMENTS = 10;
    private static final double RANGE = 9;
    private static final double CONE_RADIUS = Math.tan(Math.toRadians(22));
    private static final EntityDataAccessor<Boolean> BREATHING =
            SynchedEntityData.defineId(DragonEntity.class, EntityDataSerializers.BOOLEAN);
    private final ArrayDeque<Vec3> trail = new ArrayDeque<>();
    private Vec3 heading;

    public DragonEntity(EntityType<? extends DragonEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.FOLLOW_RANGE, 28.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BREATHING, false);
    }

    public boolean breathing() {
        return entityData.get(BREATHING);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FlightGoal());
        this.goalSelector.addGoal(2, new AerialPatrolGoal(this,
                point -> steer(point.subtract(position()), 0.22, 0.36)));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        if (level().isClientSide()) {
            Vec3 center = getBoundingBox().getCenter();
            if (!trail.isEmpty() && trail.getFirst().distanceToSqr(center) > 64) {
                trail.clear();
            }
            // Before the first climb, extend the unrecorded tail horizontally along the floor.
            if (trail.isEmpty()) {
                trail.addFirst(center.subtract(Vec3.directionFromRotation(0, getYRot())));
            }
            if (trail.getFirst().distanceToSqr(center) >= 0.0025) {
                trail.addFirst(center);
                if (trail.size() > 160) {
                    trail.removeLast();
                }
            }
        }
        super.tick();
    }

    public Vec3[] sampleBody(float partialTick) {
        Vec3 center = getPosition(partialTick).add(0, getBbHeight() / 2, 0);
        return WyrmEntity.sampleTrail(center, getViewVector(partialTick).scale(-1), trail, 0.5 * getScale(), SEGMENTS);
    }

    private void steer(Vec3 direction, double turn, double speed) {
        if (direction.lengthSqr() < 1.0E-6) return;
        Vec3 desired = direction.normalize();
        heading = heading == null ? desired : WyrmEntity.turnToward(heading, desired, turn);
        // The snout extends beyond the head hitbox. Pull up before a dive drives it into the floor.
        if (heading.y < 0 && !level().noCollision(this, getBoundingBox()
                .expandTowards(heading.scale(speed + 0.9)).expandTowards(0, -0.25, 0))) {
            Vec3 forward = new Vec3(heading.x, 0, heading.z).normalize();
            if (forward.lengthSqr() < 0.01) {
                forward = Vec3.directionFromRotation(0, getYRot());
            }
            heading = forward.add(0, 0.18, 0).normalize();
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-heading.x, heading.z));
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        setXRot((float) Math.toDegrees(-Math.atan2(heading.y, heading.horizontalDistance())));
        setDeltaMovement(heading.scale(speed));
    }

    static boolean insideCone(Vec3 offset, Vec3 forward) {
        double depth = offset.dot(forward);
        return depth > 0 && depth <= RANGE
                && offset.lengthSqr() <= depth * depth * (1 + CONE_RADIUS * CONE_RADIUS);
    }

    private Vec3 clip(Vec3 from, Vec3 to) {
        var hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
    }

    private void breathe(ServerLevel server, boolean pulse) {
        Vec3 center = getBoundingBox().getCenter();
        Vec3 mouth = center.add(heading.scale(0.9));
        if (clip(center, mouth).distanceToSqr(mouth) > 0.001) return;
        Vec3 right = new Vec3(-heading.z, 0, heading.x).normalize();
        if (right.lengthSqr() < 0.01) {
            right = new Vec3(1, 0, 0);
        }
        Vec3 up = right.cross(heading);
        // Sample the same widening cross section used for damage, stopping each ray at cover.
        for (int i = 0; i < 6; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = Math.sqrt(random.nextDouble()) * CONE_RADIUS;
            Vec3 ray = heading.add(right.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
            Vec3 end = clip(mouth, mouth.add(ray.scale(RANGE)));
            double length = mouth.distanceTo(end);
            Vec3 direction = ray.normalize();
            for (double d = random.nextDouble(); d < length; d += 1.25) {
                Vec3 point = mouth.add(direction.scale(d));
                server.sendParticles(ParticleTypes.FLAME, point.x, point.y, point.z, 1, 0.04, 0.04, 0.04, 0.015);
            }
        }
        if (!pulse) return;
        for (Player player : server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(RANGE + 2), this::canAttack)) {
            Vec3 point = player.getBoundingBox().getCenter();
            if (insideCone(point.subtract(mouth), heading) && clip(mouth, point).distanceToSqr(point) < 0.001) {
                player.hurt(damageSources().inFire(), 3);
            }
        }
    }

    private final class FlightGoal extends Goal {
        private int phaseEnd;
        private int breathTicks;
        private boolean bite;
        private double angle;
        private double turn;

        FlightGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() instanceof Player player && canAttack(player);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            angle = random.nextDouble() * Math.PI * 2;
            bite = random.nextBoolean();
            circle(25);
        }

        private void circle(int ticks) {
            entityData.set(BREATHING, false);
            phaseEnd = tickCount + ticks;
            turn = random.nextBoolean() ? 0.075 : -0.075;
        }

        @Override
        public void tick() {
            if (!(getTarget() instanceof Player player)) return;
            Vec3 center = getBoundingBox().getCenter();
            Vec3 aim = player.getBoundingBox().getCenter().subtract(center);
            if (breathTicks > 0) {
                steer(aim, 0.035, 0.04);
                breathe((ServerLevel) level(), breathTicks % 10 == 0);
                if (--breathTicks == 0) {
                    bite = true;
                    circle(50);
                }
                return;
            }
            if (tickCount < phaseEnd || !hasLineOfSight(player)) {
                angle += turn;
                Vec3 point = player.position().add(6 * Math.cos(angle), 3.5 + Math.sin(2 * angle), 6 * Math.sin(angle));
                steer(point.subtract(center), 0.18, 0.48);
                return;
            }
            double distance = aim.length();
            if (bite || distance < 2.5) {
                steer(aim, 0.45, distance < 4 ? 0.48 : 0.72);
                if (distance < 1.8) {
                    swing(InteractionHand.MAIN_HAND);
                    doHurtTarget(player);
                    bite = false;
                    circle(55);
                }
            } else {
                steer(aim, 0.24, distance > 8 ? 0.48 : 0.08);
                if (distance <= 8 && heading.dot(aim.normalize()) > 0.98) {
                    breathTicks = 30;
                    entityData.set(BREATHING, true);
                    playSound(SoundEvents.BLAZE_SHOOT, 0.8F, 0.75F);
                }
            }
        }

        @Override
        public void stop() {
            entityData.set(BREATHING, false);
            breathTicks = 0;
            setDeltaMovement(Vec3.ZERO);
        }
    }
}

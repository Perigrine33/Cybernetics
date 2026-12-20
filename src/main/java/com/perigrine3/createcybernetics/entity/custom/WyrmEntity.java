package com.perigrine3.createcybernetics.entity.custom;

import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import com.perigrine3.createcybernetics.common.cyberspace.IceDetectionManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;

public final class WyrmEntity extends Monster {
    public static final String BOSS_BAR_NAME = "boss.createcybernetics.wyrm";
    public static final int BODY_SEGMENTS = 39;
    public static final float DEFAULT_SCALE = 3.0F;
    private static final double HISTORY_LENGTH = BODY_SEGMENTS + 2.0;
    private static final double TELEPORT_DISTANCE_SQUARED = 64.0;
    private static final double CRUISE_SPEED = 0.45;
    private static final double BASE_MOVEMENT_SPEED = 0.27;
    private static final double BURROW_SPEED = 0.62;
    private static final double MIN_PATROL_RADIUS = 8.0;
    private static final double MAX_PATROL_RADIUS = 30.0;
    private static final double PATROL_RADIUS_PERIOD = 240.0;
    private static final double PATROL_LOOKAHEAD = 0.85;
    private static final double PATROL_DEPTH_PERIOD = 140.0;
    private static final double LUNGE_SPEED = 0.95;
    private static final double TURN_RATE = Math.toRadians(9);
    private static final int BURROW_TICKS = 45;
    private static final int MIN_AMBUSH_DELAY_TICKS = 10 * 20;
    private static final int MAX_AMBUSH_DELAY_TICKS = 25 * 20;
    private static final int LUNGE_TICKS = 36;
    private static final int EMERGENCE_TICKS = 60;

    private enum FlightPhase { CRUISE, PATROL, APPROACH, LUNGE }

    private final Deque<Vec3> trail = new ArrayDeque<>();
    private final ServerBossEvent bossBar = new ServerBossEvent(Component.empty(),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
    private double trailLength;
    private Vec3 previousHead;
    private Vec3 previousRenderHeading;
    private Vec3 renderHeading;

    private FlightPhase phase = FlightPhase.CRUISE;
    private Vec3 heading;
    private Vec3 waypoint;
    private Vec3 plannedTarget;
    private Player pursuedPlayer;
    private double speed;
    private int lungeTicks;
    private int burrowTicks;
    private long ambushReadyAt;
    private long patrolStartedAt;
    private int patrolDirection;
    private boolean emerged;

    public WyrmEntity(EntityType<? extends WyrmEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 750.0)
                .add(Attributes.SCALE, DEFAULT_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.FOLLOW_RANGE, 50.0)
                .add(Attributes.MOVEMENT_SPEED, BASE_MOVEMENT_SPEED)
                .add(Attributes.FLYING_SPEED, 0.27);
    }

    @Override
    public void travel(Vec3 input) {
        // Flight is integrated once per server tick by steerFlight.
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 5, false, false, null));
    }

    @Override
    public boolean isInWall() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float damageMultiplier, DamageSource source) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        updateBossBar();
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    private void updateBossBar() {
        bossBar.setName(Component.translatable(BOSS_BAR_NAME, getDisplayName()));
        bossBar.setProgress(getHealth() / getMaxHealth());
    }

    private Vec3 headCenter() {
        return position().add(0.0, getBbHeight() * 0.5, 0.0);
    }

    @Override
    public void tick() {
        Vec3 before = headCenter();
        super.tick();
        if (!level().isClientSide()) {
            updateBossBar();
            if (isAlive() && getTarget() instanceof ServerPlayer target) IceDetectionManager.addDetection(target, 100);
            if (isAlive() && !isNoAi()) steerFlight();
            return;
        }
        Vec3 after = headCenter();

        Vec3 latest = trail.peekFirst();
        if (before.distanceToSqr(after) > TELEPORT_DISTANCE_SQUARED
                || (latest != null && latest.distanceToSqr(before) > TELEPORT_DISTANCE_SQUARED)) {
            trail.clear();
            trailLength = 0.0;
            previousHead = after;
            previousRenderHeading = null;
            renderHeading = null;
            return;
        }

        previousHead = before;
        previousRenderHeading = renderHeading;
        Vec3 movement = after.subtract(before);
        if (movement.lengthSqr() > 1.0E-6) {
            Vec3 direction = movement.normalize();
            renderHeading = renderHeading == null ? direction : turnToward(renderHeading, direction, TURN_RATE * 1.5);
        }
        if (latest == null || latest.distanceToSqr(before) > 1.0E-8) {
            if (latest != null) trailLength += latest.distanceTo(before);
            trail.addFirst(before);
            while (trail.size() > 2 && (trailLength > HISTORY_LENGTH * getScale() + 8.0 || trail.size() > 4096)) {
                trailLength -= trail.removeLast().distanceTo(trail.getLast());
            }
        }
    }

    private void steerFlight() {
        Vec3 center = headCenter();
        if (heading == null) heading = getViewVector(1.0F).normalize();
        Player target = getTarget() instanceof Player player && player.isAlive() ? player : null;
        if (pursuedPlayer != target) {
            pursuedPlayer = target;
            waypoint = null;
            phase = FlightPhase.CRUISE;
        }

        if (target == null) {
            cruise(center);
            return;
        }

        Vec3 strikePoint = target.position().add(0, target.getBbHeight() * 0.55, 0);
        Vec3 exitPoint = target.position().add(0, getBbHeight() * 0.5 + 0.15, 0);
        if (phase == FlightPhase.CRUISE) beginBurrow(target);
        if (phase == FlightPhase.PATROL) {
            if (level().getGameTime() < ambushReadyAt) {
                patrol(center, target);
                return;
            }
            planBurrow(target);
            burrowTicks = BURROW_TICKS;
            phase = FlightPhase.APPROACH;
        }

        if (phase == FlightPhase.APPROACH) {
            if (plannedTarget.distanceToSqr(target.position()) > 49.0) planBurrow(target);
            double distance = center.distanceTo(waypoint);
            if (distance <= 2.5 || --burrowTicks <= 0) {
                phase = FlightPhase.LUNGE;
                lungeTicks = EMERGENCE_TICKS;
                emerged = false;
            } else {
                flyToward(center, waypoint, Mth.clamp(distance * 0.09, 0.36, BURROW_SPEED), true);
                return;
            }
        }

        // A cavity behind a wall is still part of the approach. Switch collisions back on once the exit is clear.
        if (!emerged && !insideTerrain() && hasClearRoute(center, strikePoint)) {
            emerged = true;
            lungeTicks = LUNGE_TICKS;
        }
        Vec3 destination = emerged ? strikePoint : exitPoint;
        double lungeSpeed = emerged ? LUNGE_SPEED : Mth.clamp(center.distanceTo(destination) * 0.15, 0.15, LUNGE_SPEED);
        flyToward(center, destination, lungeSpeed, !emerged);

        double reach = getBbWidth() * 0.5 + 1.3;
        if (emerged && headCenter().distanceToSqr(strikePoint) < reach * reach && hasLineOfSight(target)) {
            doHurtTarget(target);
            beginBurrow(target);
        } else if (--lungeTicks <= 0 || (emerged && (horizontalCollision || verticalCollision))) {
            beginBurrow(target);
        }
    }

    private void cruise(Vec3 center) {
        if (plannedTarget != null && center.y < plannedTarget.y + getBbHeight() * 0.5 && noPhysics) {
            Vec3 exit = plannedTarget.add(0.0, getBbHeight() * 0.5 + 0.5, 0.0);
            flyToward(center, exit, Mth.clamp(center.distanceTo(exit) * 0.15, 0.15, CRUISE_SPEED), true);
            return;
        }
        boolean burrowing = insideTerrain();
        if (burrowing) {
            int surface = level().getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
            waypoint = new Vec3(center.x, Math.max(center.y + 4, surface + 1.5), center.z);
        } else if (waypoint == null || center.distanceToSqr(waypoint) < 16.0 || horizontalCollision || verticalCollision) {
            double yaw = Math.atan2(heading.z, heading.x) + 1.1;
            waypoint = center.add(Math.cos(yaw) * 13.0, 0.0, Math.sin(yaw) * 13.0);
        }
        flyToward(center, waypoint, CRUISE_SPEED, burrowing);
    }

    private boolean insideTerrain() {
        return level().getBlockCollisions(this, getBoundingBox()).iterator().hasNext();
    }

    private void beginBurrow(Player target) {
        plannedTarget = target.position();
        Vec3 offset = headCenter().subtract(plannedTarget);
        patrolDirection = offset.x * heading.z - offset.z * heading.x < 0.0 ? -1 : 1;
        patrolStartedAt = level().getGameTime();
        ambushReadyAt = patrolStartedAt + Mth.nextInt(random, MIN_AMBUSH_DELAY_TICKS, MAX_AMBUSH_DELAY_TICKS);
        phase = FlightPhase.PATROL;
    }

    private void patrol(Vec3 center, Player target) {
        plannedTarget = target.position();
        Vec3 offset = center.subtract(plannedTarget);
        // Aim ahead of the current radial angle so the patrol advances continuously around a moving player.
        double angle = offset.horizontalDistanceSqr() > 1.0E-6
                ? Math.atan2(offset.z, offset.x) : Math.atan2(heading.z, heading.x);
        angle += PATROL_LOOKAHEAD * patrolDirection;
        double elapsed = level().getGameTime() - patrolStartedAt;
        double radiusProgress = (1.0 - Math.cos(elapsed * (2.0 * Math.PI / PATROL_RADIUS_PERIOD))) * 0.5;
        double radius = Mth.lerp(radiusProgress, MIN_PATROL_RADIUS, MAX_PATROL_RADIUS);
        double height = -5.0 * Math.sin(elapsed * (2.0 * Math.PI / PATROL_DEPTH_PERIOD));
        Vec3 destination = plannedTarget.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
        flyToward(center, destination, BURROW_SPEED, true);
    }

    private void planBurrow(Player target) {
        plannedTarget = target.position();
        Vec3 look = target.getViewVector(1.0F);
        Vec3 forward = new Vec3(look.x, 0, look.z).normalize();
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        Vec3 behind = plannedTarget.subtract(forward.scale(7));
        Vec3 left = behind.add(side.scale(5));
        Vec3 right = behind.subtract(side.scale(5));

        // Prefer an approach concealed by terrain. When both are concealed, take the nearer flank.
        Vec3 leftBurrow = below(left);
        Vec3 rightBurrow = below(right);
        boolean leftCovered = !hasClearRoute(target.getEyePosition(), leftBurrow);
        boolean rightCovered = !hasClearRoute(target.getEyePosition(), rightBurrow);
        if (leftCovered != rightCovered) {
            waypoint = leftCovered ? leftBurrow : rightBurrow;
        } else {
            waypoint = distanceToSqr(leftBurrow) <= distanceToSqr(rightBurrow) ? leftBurrow : rightBurrow;
        }
    }

    private Vec3 below(Vec3 point) {
        Vec3 from = point.add(0.0, 1.0, 0.0);
        var floor = level().clip(new ClipContext(from, point.subtract(0.0, 5.0, 0.0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (floor.getType() == HitResult.Type.MISS) {
            return point.add(0.0, getBbHeight() * 0.5 + 0.15, 0.0);
        }
        return new Vec3(point.x, Math.max(level().getMinBuildHeight() + getBbHeight() * 0.5,
                floor.getLocation().y - 2.5), point.z);
    }

    private boolean hasClearRoute(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() == HitResult.Type.MISS;
    }

    private void flyToward(Vec3 center, Vec3 destination, double desiredSpeed, boolean burrowing) {
        Vec3 desired = destination.subtract(center).normalize();
        if (desired.lengthSqr() > 0.0) heading = turnToward(heading, desired, TURN_RATE);
        double speedMultiplier = getAttributeValue(Attributes.MOVEMENT_SPEED) / BASE_MOVEMENT_SPEED;
        speed = Mth.lerp(0.2, speed, desiredSpeed * speedMultiplier);
        noPhysics = burrowing;
        Vec3 motion = heading.scale(speed);
        if (burrowing) {
            double floor = level().getMinBuildHeight() + 0.25;
            motion = new Vec3(motion.x, Math.max(motion.y, Math.min(0.0, floor - getY())), motion.z);
        }
        setDeltaMovement(motion);
        move(MoverType.SELF, motion);

        float yaw = (float) Math.toDegrees(Math.atan2(-heading.x, heading.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(heading.y, heading.horizontalDistance()));
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
        setXRot(pitch);
    }

    static Vec3 turnToward(Vec3 from, Vec3 to, double maximumAngle) {
        double dot = Mth.clamp(from.dot(to), -1.0, 1.0);
        if (dot >= Math.cos(maximumAngle)) return to;

        Vec3 tangent = to.subtract(from.scale(dot));
        if (tangent.lengthSqr() < 1.0E-8) {
            Vec3 axis = Math.abs(from.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
            tangent = axis.subtract(from.scale(from.dot(axis)));
        }
        return from.scale(Math.cos(maximumAngle)).add(tangent.normalize().scale(Math.sin(maximumAngle))).normalize();
    }

    public Vec3 flightDirection(float partialTick) {
        if (renderHeading == null) return getViewVector(partialTick);
        return previousRenderHeading == null ? renderHeading : previousRenderHeading.lerp(renderHeading, partialTick).normalize();
    }

    public Vec3[] sampleBody(float partialTick) {
        Vec3 current = headCenter();
        Vec3 head = previousHead == null ? current : previousHead.lerp(current, partialTick);
        return sampleTrail(head, flightDirection(partialTick).scale(-1.0), trail, getScale());
    }

    static Vec3[] sampleTrail(Vec3 head, Vec3 backward, Iterable<Vec3> trail, double spacing) {
        return sampleTrail(head, backward, trail, spacing, BODY_SEGMENTS);
    }

    static Vec3[] sampleTrail(Vec3 head, Vec3 backward, Iterable<Vec3> trail, double spacing, int segments) {
        Vec3[] centers = new Vec3[segments + 2];
        centers[0] = head;

        Vec3 from = head;
        int segment = 1;
        double distance = 0.0;
        for (Vec3 point : trail) {
            Vec3 step = point.subtract(from);
            double length = step.length();
            if (length < 1.0E-6) continue;

            backward = step.scale(1.0 / length);
            while (segment < centers.length && segment * spacing <= distance + length) {
                centers[segment] = from.add(backward.scale(segment * spacing - distance));
                segment++;
            }
            if (segment == centers.length) return centers;
            distance += length;
            from = point;
        }

        // Extend the oldest heading until there is enough recorded travel to fill the tail.
        for (; segment < centers.length; segment++) {
            centers[segment] = from.add(backward.scale(segment * spacing - distance));
        }
        return centers;
    }
}

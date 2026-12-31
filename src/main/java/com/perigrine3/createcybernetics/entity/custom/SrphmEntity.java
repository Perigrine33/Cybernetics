package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.entity.ai.goal.AerialPatrolGoal;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

public final class SrphmEntity extends CyberspaceBossEntity {

    private static final int DETECTION_INTERVAL = 5;
    private static final int GAZE_DAMAGE_INTERVAL = 3 * 20;
    private static final int GAZE_RECOVERY_TICKS = 3 * 20;
    private static final double GAZE_ALIGNMENT = Math.cos(Math.toRadians(8.0));
    private static final double VIEW_ALIGNMENT = Math.cos(Math.toRadians(20.0));
    private static final double STANDOFF_DISTANCE = 5.0;
    private static final double REPOSITION_SPEED = 1.45;
    private static final double RETREAT_SPEED = 1.25;
    private static final double RETREAT_CLEARANCE = 6.0;
    private static final double RETREAT_SEPARATION = 18.0;
    private static final int RETREAT_TICKS = 60;
    private static final int REPOSITION_INTERVAL = 8;
    private static final double[] VIEW_ANGLES = {0, -15, 15, -35, 35, -60, 60};
    private static final double[] VIEW_DISTANCES = {STANDOFF_DISTANCE, 8.0, 12.0};
    private static final double[] EYE_OFFSETS = {0.0, 2.0, -2.0};
    private static final double[] RETREAT_ANGLES = {0, -25, 25, -55, 55, -85, 85};
    private static final double[] RETREAT_DISTANCES = {10.0, 7.0, 4.0};

    private ServerPlayer gazeTarget;
    private int gazeTicks;
    private int gazeReadyAt;
    private int retreatUntil;
    private Entity retreatThreat;
    private Vec3 escapeDestination;
    private boolean passingPlayer;

    public SrphmEntity(EntityType<? extends SrphmEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, true);
        this.goalSelector.addGoal(0, new RetreatGoal());
        this.goalSelector.addGoal(1, new EnterPlayerViewGoal());
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false) {
            @Override
            public boolean canUse() {
                return gazeTarget == null && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return gazeTarget == null && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(3, new AerialPatrolGoal(this, 0.24) {
            @Override
            public boolean canUse() {
                return gazeTarget == null && !isRetreating() && super.canUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 500.0D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D)
                .add(Attributes.ARMOR, 3.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.95D)
                .add(Attributes.FLYING_SPEED, 0.95D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected Player findLookPlayer() {
        return gazeTarget != null ? gazeTarget : super.findLookPlayer();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if (!isAlive() || isNoAi()) {
            releaseGaze();
            return;
        }

        double range = getAttributeValue(Attributes.FOLLOW_RANGE);
        if (tickCount % DETECTION_INTERVAL == 0) {
            for (ServerPlayer player : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(range))) {
                if (player != gazeTarget && canDetect(player, range)) {
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 2 * DETECTION_INTERVAL, 1), this);
                }
            }
        }

        if (gazeTarget != null && !canHoldGaze(gazeTarget)) {
            releaseGaze();
        }

        if (gazeTarget == null && !isRetreating() && tickCount % DETECTION_INTERVAL == 0
                && getTarget() instanceof ServerPlayer player && canDetect(player, RETREAT_CLEARANCE)
                && !hasEscapeLane(position(), player.position())) {
            beginRetreat(player);
        }

        Vec3 eye = getEyePosition();
        if (gazeTarget == null && tickCount >= gazeReadyAt && !isRetreating() && getTarget() instanceof ServerPlayer player
                && canDetect(player, range)
                && player.getLookAngle().dot(eye.subtract(player.getEyePosition()).normalize()) >= GAZE_ALIGNMENT
                && hasEscapeLane(position(), player.position())) {
            gazeTarget = player;
            getNavigation().stop();
        }

        if (gazeTarget != null) {
            gazeTarget.lookAt(EntityAnchorArgument.Anchor.EYES, eye);
            gazeTarget.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 4), this);
            if (++gazeTicks >= GAZE_DAMAGE_INTERVAL) {
                gazeTicks = 0;
                gazeTarget.hurt(damageSources().indirectMagic(this, this), 5.0F);
            }
        }
    }

    private boolean canDetect(ServerPlayer player, double range) {
        return canHoldGaze(player) && distanceToSqr(player) <= range * range && hasLineOfSight(player);
    }

    private boolean canHoldGaze(ServerPlayer player) {
        return player.level() == level() && player.isAlive() && !player.isSpectator() && !player.isCreative()
                && canAttack(player);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float healthBefore = getHealth();
        boolean hurt = super.hurt(source, amount);
        if (hurt && isAlive() && getHealth() < healthBefore) {
            releaseGaze();
            var threat = source.getEntity() != null ? source.getEntity() : getTarget();
            if (threat != null) {
                beginRetreat(threat);
            }
        }
        return hurt;
    }

    private void releaseGaze() {
        if (gazeTarget == null) return;
        gazeTarget = null;
        gazeTicks = 0;
        gazeReadyAt = tickCount + GAZE_RECOVERY_TICKS;
    }

    private record ViewPosition(BlockPos position, double score) {
    }

    private void beginRetreat(Entity threat) {
        retreatThreat = threat;
        retreatUntil = tickCount + RETREAT_TICKS;
    }

    private boolean isRetreating() {
        return tickCount < retreatUntil && retreatThreat != null && retreatThreat.isAlive()
                && retreatThreat.level() == level();
    }

    @Override
    public void travel(Vec3 input) {
        if (level().isClientSide() || escapeDestination == null || !isRetreating()) {
            super.travel(input);
            return;
        }

        Vec3 start = position();
        Vec3 remaining = escapeDestination.subtract(start);
        Vec3 motion = remaining.normalize().scale(Math.min(remaining.length(), RETREAT_SPEED));
        setDeltaMovement(motion);
        move(MoverType.SELF, motion);
        if (position().distanceToSqr(escapeDestination) < 0.25
                || position().subtract(start).dot(motion) < motion.lengthSqr() * 0.25) {
            stopEscapeFlight();
        }
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return !(passingPlayer && other instanceof Player) && super.canCollideWith(other);
    }

    @Override
    public boolean isPushable() {
        return !passingPlayer && super.isPushable();
    }

    @Override
    protected void doPush(Entity other) {
        if (!passingPlayer || !(other instanceof Player)) {
            super.doPush(other);
        }
    }

    private void stopEscapeFlight() {
        if (escapeDestination != null) {
            setDeltaMovement(Vec3.ZERO);
        }
        escapeDestination = null;
        passingPlayer = false;
    }

    private boolean hasEscapeLane(Vec3 from, Vec3 threat) {
        Vec3 away = awayFrom(from, threat);
        return canFlyStraight(from, from.add(away.scale(RETREAT_CLEARANCE)))
                || canFlyStraight(from, from.add(away.yRot(0.55F).scale(RETREAT_CLEARANCE)))
                || canFlyStraight(from, from.add(away.yRot(-0.55F).scale(RETREAT_CLEARANCE)));
    }

    private Vec3 awayFrom(Vec3 from, Vec3 threat) {
        Vec3 away = from.subtract(threat).multiply(1.0, 0.0, 1.0).normalize();
        return away.lengthSqr() > 0 ? away : Vec3.directionFromRotation(0.0F, getYRot() + 180.0F);
    }

    private boolean canFlyStraight(Vec3 from, Vec3 to) {
        Vec3 offset = to.subtract(from);
        int steps = Math.max(1, Mth.ceil(offset.length()));
        AABB start = getBoundingBox().move(from.subtract(position()));
        for (int step = 1; step <= steps; step++) {
            AABB bounds = start.move(offset.scale((double) step / steps));
            if (!level().getWorldBorder().isWithinBounds(bounds) || !level().noBlockCollision(this, bounds)) {
                return false;
            }
        }
        return true;
    }

    private boolean flyTo(BlockPos destination, double speed) {
        var path = getNavigation().createPath(destination, 0);
        return path != null && path.canReach() && getNavigation().moveTo(path, speed);
    }

    private final class RetreatGoal extends Goal {
        private int nextRepathTick;
        private boolean movedAway;

        private RetreatGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return isRetreating();
        }

        @Override
        public void start() {
            nextRepathTick = tickCount;
            movedAway = false;
            getNavigation().stop();
        }

        @Override
        public void stop() {
            stopEscapeFlight();
            retreatThreat = null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (tickCount < nextRepathTick || escapeDestination != null || !isRetreating()) return;
            nextRepathTick = tickCount + 4;
            Vec3 from = position();
            Vec3 threat = retreatThreat.position();
            if (movedAway && from.distanceToSqr(threat) >= RETREAT_SEPARATION * RETREAT_SEPARATION
                    && hasEscapeLane(from, threat)) return;

            Vec3 away = awayFrom(from, threat);
            for (double distance : RETREAT_DISTANCES) {
                for (double angle : RETREAT_ANGLES) {
                    Vec3 escape = from.add(away.yRot((float) Math.toRadians(angle)).scale(distance));
                    for (double offset : EYE_OFFSETS) {
                        Vec3 destination = escape.add(0, offset, 0);
                        if (canFlyStraight(from, destination)) {
                            escapeDestination = destination;
                            movedAway = true;
                            return;
                        }
                    }
                }
            }

            if (retreatThreat instanceof Player && from.distanceToSqr(threat) <= 100.0) {
                for (double clearance = RETREAT_CLEARANCE; clearance >= 2.0; clearance -= 2.0) {
                    Vec3 pastPlayer = threat.subtract(away.scale(clearance));
                    for (double offset : EYE_OFFSETS) {
                        Vec3 destination = new Vec3(pastPlayer.x, from.y + offset, pastPlayer.z);
                        if (canFlyStraight(from, destination)) {
                            escapeDestination = destination;
                            passingPlayer = true;
                            return;
                        }
                    }
                }
            }

            Vec3 above = from.add(0, RETREAT_CLEARANCE, 0);
            if (canFlyStraight(from, above)) {
                escapeDestination = above;
            }
        }
    }

    private final class EnterPlayerViewGoal extends Goal {
        private int nextRepositionTick;

        private EnterPlayerViewGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return gazeTarget == null && !isRetreating() && getTarget() instanceof ServerPlayer player && canHoldGaze(player)
                    && (!isWithinMeleeAttackRange(player) || !hasLineOfSight(player));
        }

        @Override
        public void start() {
            nextRepositionTick = tickCount;
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (tickCount < nextRepositionTick || !(getTarget() instanceof ServerPlayer player)) return;
            nextRepositionTick = tickCount + REPOSITION_INTERVAL;

            Vec3 playerEye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Vec3 toEye = getEyePosition().subtract(playerEye);
            double distance = toEye.length();
            if (Math.abs(distance - STANDOFF_DISTANCE) <= 1.0 && look.dot(toEye.normalize()) >= VIEW_ALIGNMENT
                    && hasLineOfSight(player) && hasEscapeLane(position(), player.position())) {
                getNavigation().stop();
                return;
            }

            int attempts = 0;
            List<ViewPosition> positions = findViewPositions(playerEye, look, player.getYRot());
            for (ViewPosition candidate : positions) {
                if (!hasEscapeLane(Vec3.atBottomCenterOf(candidate.position()), player.position())) continue;
                if (flyTo(candidate.position(), REPOSITION_SPEED)) return;
                if (++attempts >= 4) break;
            }
            if (distance > STANDOFF_DISTANCE + 1.0) {
                getNavigation().moveTo(player, REPOSITION_SPEED);
            } else getNavigation().stop();
        }

        private List<ViewPosition> findViewPositions(Vec3 playerEye, Vec3 look, float yaw) {
            Vec3 forward = Vec3.directionFromRotation(0.0F, yaw);
            double heightOffset = getEyeY() - getY();
            List<ViewPosition> positions = new ArrayList<>();
            for (double angle : VIEW_ANGLES) {
                Vec3 direction = forward.yRot((float) Math.toRadians(angle));
                for (double distance : VIEW_DISTANCES) {
                    double viewHeight = Mth.clamp(look.y * distance, -4.0, 6.0);
                    for (double offset : EYE_OFFSETS) {
                        Vec3 eye = playerEye.add(direction.scale(distance)).add(0, viewHeight + offset, 0);
                        BlockPos destination = BlockPos.containing(eye.subtract(0, heightOffset, 0));
                        Vec3 feet = Vec3.atBottomCenterOf(destination);
                        if (!level().noCollision(SrphmEntity.this, getBoundingBox().move(feet.subtract(position())))) {
                            continue;
                        }
                        Vec3 destinationEye = feet.add(0, heightOffset, 0);
                        if (level().clip(new ClipContext(playerEye, destinationEye, ClipContext.Block.COLLIDER,
                                ClipContext.Fluid.NONE, SrphmEntity.this)).getType() != HitResult.Type.MISS) continue;
                        double alignment = look.dot(destinationEye.subtract(playerEye).normalize());
                        double score = alignment * 12.0 - Math.abs(distance - STANDOFF_DISTANCE)
                                - Math.sqrt(feet.distanceToSqr(position())) * 0.15;
                        positions.add(new ViewPosition(destination, score));
                    }
                }
            }
            positions.sort(Comparator.comparingDouble(ViewPosition::score).reversed());
            return positions;
        }
    }
}

package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.cyberspace.CyberspaceTravelManager;
import com.perigrine3.createcybernetics.entity.ai.goal.GroundPatrolGoal;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public final class ScorpionEntity extends Monster {

    private static final int CYBERSPACE_SLOW_TICKS = 60 * 20;
    private static final int MEATSPACE_SLOW_TICKS = 180 * 20;
    private static final double WATCH_COSINE = Math.cos(Math.toRadians(55));

    public ScorpionEntity(EntityType<? extends ScorpionEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 12.0D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.36D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new StingGoal());
        this.goalSelector.addGoal(2, new GroundPatrolGoal(this, 1));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!super.doHurtTarget(target)) return false;
        if (target instanceof ServerPlayer player) {
            boolean inCyberspace = level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL);
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    inCyberspace ? CYBERSPACE_SLOW_TICKS : MEATSPACE_SLOW_TICKS), this);
            if (inCyberspace) {
                var body = CyberspaceTravelManager.getStandInBody(player);
                if (body != null && body.isAlive()) {
                    body.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, MEATSPACE_SLOW_TICKS));
                }
            }
        }
        return true;
    }

    private boolean watchedBy(Player player) {
        Vec3 toScorpion = getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
        return player.getLookAngle().dot(toScorpion) >= WATCH_COSINE && player.hasLineOfSight(this);
    }

    private final class StingGoal extends Goal {
        private int nextPath;
        private int nextSting;
        private int retreatUntil;
        private int unnoticed;
        private boolean hiding;

        StingGoal() {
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
        public void tick() {
            if (!(getTarget() instanceof Player player)) return;
            if (hiding) {
                // Stay clear even after the cooldown if the player is watching or pursuing us.
                boolean retreating = tickCount < retreatUntil;
                unnoticed = retreating || watchedBy(player) ? 0 : unnoticed + 1;
                if (retreating || (unnoticed < 20 && distanceToSqr(player) < 36)) {
                    if (tickCount >= nextPath && distanceToSqr(player) < 121) {
                        nextPath = tickCount + 6;
                        Vec3 away = DefaultRandomPos.getPosAway(ScorpionEntity.this, 12, 3, player.position());
                        if (away != null && player.distanceToSqr(away) > distanceToSqr(player)) {
                            getNavigation().moveTo(away.x, away.y, away.z, 1.55);
                        }
                    }
                    return;
                }
                getNavigation().stop();
                getLookControl().setLookAt(player, 45, 45);
                if (unnoticed < 20) return;
                hiding = false;
            }

            getLookControl().setLookAt(player, 60, 45);
            if (!isWithinMeleeAttackRange(player) || !hasLineOfSight(player)) {
                if (tickCount >= nextPath) {
                    getNavigation().moveTo(player, 1.2);
                    nextPath = tickCount + 5;
                }
                return;
            }
            if (tickCount < nextSting) return;
            nextSting = tickCount + 12;
            swing(InteractionHand.MAIN_HAND);
            if (!doHurtTarget(player)) return;

            hiding = true;
            retreatUntil = tickCount + 60;
            nextPath = tickCount;
            unnoticed = 0;
            getNavigation().stop();
            Vec3 away = position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(0.65);
            setDeltaMovement(away.x, getDeltaMovement().y, away.z);
            hasImpulse = true;
        }

        @Override
        public void stop() {
            getNavigation().stop();
            unnoticed = 0;
        }
    }
}

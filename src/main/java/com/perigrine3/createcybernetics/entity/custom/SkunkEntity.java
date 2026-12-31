package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.effect.ModEffects;
import com.perigrine3.createcybernetics.entity.ai.goal.GroundPatrolGoal;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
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

public final class SkunkEntity extends Monster {

    private int sprayReady;

    public SkunkEntity(EntityType<? extends SkunkEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 10.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SprayAndFleeGoal());
        this.goalSelector.addGoal(2, new GroundPatrolGoal(this, 1));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private void spray() {
        AreaEffectCloud cloud = new AreaEffectCloud(level(), getX(), getY(), getZ());
        cloud.setOwner(this);
        cloud.setRadius(3.0F);
        cloud.setWaitTime(0);
        cloud.setDuration(120);
        cloud.addEffect(new MobEffectInstance(ModEffects.RAM_DRAIN, 200));
        level().addFreshEntity(cloud);
        sprayReady = tickCount + 160 + random.nextInt(41);
    }

    private final class SprayAndFleeGoal extends Goal {
        private int nextPath;

        SprayAndFleeGoal() {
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
            var target = getTarget();
            if (target == null) return;
            if (tickCount >= sprayReady) {
                getLookControl().setLookAt(target, 45, 45);
                if (distanceToSqr(target) > 4 || Math.abs(target.getY() - getY()) > 0.5 || !hasLineOfSight(target)) {
                    if (tickCount >= nextPath) {
                        getNavigation().moveTo(target, 1.15);
                        nextPath = tickCount + 5;
                    }
                    return;
                }
                spray();
                getNavigation().stop();
                // Start moving immediately, even if the first escape path fails.
                Vec3 escape = position().subtract(target.position()).multiply(1, 0, 1);
                if (escape.lengthSqr() < 0.01) {
                    escape = Vec3.directionFromRotation(0, getYRot() + 180);
                }
                Vec3 burst = escape.normalize().scale(0.65);
                setDeltaMovement(burst.x, getDeltaMovement().y, burst.z);
                hasImpulse = true;
                nextPath = tickCount;
            }

            if (tickCount < nextPath || distanceToSqr(target) >= 144) return;
            nextPath = tickCount + 6;
            Vec3 away = DefaultRandomPos.getPosAway(SkunkEntity.this, 12, 3, target.position());
            if (away != null && target.distanceToSqr(away) > distanceToSqr(target)) {
                getNavigation().moveTo(away.x, away.y, away.z, 1.7);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}

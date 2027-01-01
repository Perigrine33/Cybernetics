package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.entity.ai.goal.GroundPatrolGoal;
import com.perigrine3.createcybernetics.entity.projectile.SpdrWebProjectile;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class SpdrEntity extends CyberspaceBossEntity {

    private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(SpdrEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SURFACE = SynchedEntityData.defineId(SpdrEntity.class, EntityDataSerializers.INT);
    private static final int GRAB_WINDUP_TICKS = 32;
    private static final int GRAB_COOLDOWN_TICKS = 20 * 22;
    private static final int LUNGE_WINDUP_TICKS = 16;
    private static final int LUNGE_COOLDOWN_TICKS = 20 * 12;
    private static final int WEB_COOLDOWN_TICKS = 20 * 8;
    private static final int WEB_WINDUP_TICKS = 12;
    private static final double WEB_RANGE_SQUARED = 18.0 * 18.0;
    private static final float BITE_DAMAGE = 10.0F;
    private static final float LUNGE_DAMAGE = 14.0F;

    public enum Attack {
        IDLE, SWIPE, GRAB_WINDUP, GRABBING, LUNGE_WINDUP, LUNGING, WEB_WINDUP, RECOVERING
    }

    private static final Attack[] ATTACK_STATES = Attack.values();

    private int attackTicks;
    private int grabReadyAt = GRAB_COOLDOWN_TICKS;
    private int lungeReadyAt = LUNGE_COOLDOWN_TICKS;
    private int webReadyAt = 40;
    private LivingEntity attackTarget;

    public SpdrEntity(EntityType<? extends SpdrEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            public boolean canUse() {
                return canNavigate() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return canNavigate() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new GroundPatrolGoal(this, 0.8, this::canNavigate));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 750.0D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ATTACK, Attack.IDLE.ordinal());
        builder.define(SURFACE, Direction.UP.get3DDataValue());
    }

    public Attack getAttack() {
        return ATTACK_STATES[entityData.get(ATTACK)];
    }

    public Direction getSurfaceNormal() {
        return Direction.from3DDataValue(entityData.get(SURFACE));
    }

    private boolean canNavigate() {
        return getSurfaceNormal() == Direction.UP && getAttack() == Attack.IDLE;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (getAttack() != Attack.IDLE) return false;
        tryStartSpecial();
        if (getAttack() != Attack.IDLE || !super.doHurtTarget(target)) return false;
        if (target instanceof LivingEntity living) {
            knockAway(living, 1.05);
        }
        beginAttack(Attack.SWIPE, 8);
        return true;
    }

    @Override
    public void tick() {
        Vec3 before = position();
        super.tick();
        if (level().isClientSide()) return;
        if (!isAlive() || isNoAi()) {
            ejectPassengers();
            setSurface(Direction.UP);
            if (getAttack() != Attack.IDLE) {
                beginAttack(Attack.IDLE, 0);
            }
            return;
        }

        if (getAttack() == Attack.IDLE) {
            updateSurface();
            tryStartSpecial();
        } else {
            tickAttack(before);
        }
    }

    private void tryStartSpecial() {
        LivingEntity target = getTarget();
        if (!validTarget(target) || !hasLineOfSight(target)) return;
        double distance = distanceToSqr(target);
        Direction surface = getSurfaceNormal();
        if (tickCount >= grabReadyAt && surface == Direction.UP && target instanceof Player
                && !target.isPassenger() && distance <= 16.0) {
            attackTarget = target;
            grabReadyAt = tickCount + GRAB_COOLDOWN_TICKS;
            beginAttack(Attack.GRAB_WINDUP, GRAB_WINDUP_TICKS);
        } else if (tickCount >= lungeReadyAt && (onGround() || surface != Direction.UP)
                && (distance >= 16.0 || surface == Direction.DOWN) && distance <= 196.0) {
            attackTarget = target;
            lungeReadyAt = tickCount + LUNGE_COOLDOWN_TICKS;
            beginAttack(Attack.LUNGE_WINDUP, LUNGE_WINDUP_TICKS);
        } else if (tickCount >= webReadyAt && target instanceof Player && distance >= 25.0 && distance <= WEB_RANGE_SQUARED) {
            attackTarget = target;
            webReadyAt = tickCount + WEB_COOLDOWN_TICKS;
            beginAttack(Attack.WEB_WINDUP, WEB_WINDUP_TICKS);
        }
    }

    private void tickAttack(Vec3 before) {
        Attack attack = getAttack();
        if (attack == Attack.GRAB_WINDUP || attack == Attack.LUNGE_WINDUP || attack == Attack.WEB_WINDUP) {
            if (!validTarget(attackTarget)) {
                recover();
                return;
            }
            getLookControl().setLookAt(attackTarget, 45.0F, 45.0F);
        }
        if (attack == Attack.GRABBING && (!validTarget(attackTarget) || attackTarget.getVehicle() != this)) {
            recover();
            return;
        }
        if (attack == Attack.LUNGING && validTarget(attackTarget)
                && getBoundingBox().move(before.subtract(position())).expandTowards(position().subtract(before))
                .inflate(0.25).intersects(attackTarget.getBoundingBox()) && hasLineOfSight(attackTarget)) {
            if (attackTarget.hurt(damageSources().mobAttack(this), LUNGE_DAMAGE)) {
                knockAway(attackTarget, 1.85);
            }
            recover();
            return;
        }

        boolean expired = --attackTicks <= 0;
        switch (attack) {
            case GRAB_WINDUP -> {
                if (expired) {
                    if (distanceToSqr(attackTarget) <= 16.0 && hasLineOfSight(attackTarget)
                            && !attackTarget.isPassenger() && attackTarget.startRiding(this, true)) {
                        beginAttack(Attack.GRABBING, 14);
                    } else recover();
                }
            }
            case GRABBING -> {
                if (expired) {
                    attackTarget.hurt(damageSources().mobAttack(this), BITE_DAMAGE);
                    recover();
                }
            }
            case LUNGE_WINDUP -> {
                if (expired) {
                    launchLunge();
                }
            }
            case LUNGING -> {
                if (expired || horizontalCollision || (attackTicks < 19 && onGround())) {
                    recover();
                }
            }
            case WEB_WINDUP -> {
                if (expired) {
                    if (distanceToSqr(attackTarget) <= WEB_RANGE_SQUARED && hasLineOfSight(attackTarget)) {
                        shootWeb();
                    }
                    recover();
                }
            }
            case SWIPE, RECOVERING -> {
                if (expired) {
                    beginAttack(Attack.IDLE, 0);
                }
            }
            default -> {
            }
        }
    }

    private void shootWeb() {
        Vec3 origin = getEyePosition();
        Vec3 direction = attackTarget.getBoundingBox().getCenter().subtract(origin);
        SpdrWebProjectile web = new SpdrWebProjectile(ModEntities.SPDR_WEB.get(), level());
        web.setOwner(this);
        web.setPos(origin);
        web.shoot(direction.x, direction.y, direction.z, 1.35F, 0.0F);
        level().addFreshEntity(web);
    }

    private void launchLunge() {
        if (!hasLineOfSight(attackTarget) || distanceToSqr(attackTarget) > 256.0) {
            recover();
            return;
        }
        Vec3 toward = attackTarget.position().subtract(position());
        Vec3 horizontal = toward.multiply(1.0, 0.0, 1.0).normalize().scale(1.4);
        double lift = getSurfaceNormal() == Direction.DOWN ? -0.45 : Mth.clamp(0.54 + toward.y * 0.09, -0.25, 1.0);
        setSurface(Direction.UP);
        setDeltaMovement(horizontal.x, lift, horizontal.z);
        hasImpulse = true;
        beginAttack(Attack.LUNGING, 22);
    }

    private void recover() {
        ejectPassengers();
        attackTarget = null;
        beginAttack(Attack.RECOVERING, 16);
    }

    private void beginAttack(Attack attack, int ticks) {
        entityData.set(ATTACK, attack.ordinal());
        attackTicks = ticks;
        if (attack != Attack.IDLE) {
            getNavigation().stop();
        }
    }

    private boolean validTarget(LivingEntity target) {
        return target != null && target.level() == level() && target.isAlive() && canAttack(target)
                && (!(target instanceof Player player) || (!player.isCreative() && !player.isSpectator()));
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return getViewVector(1.0F).multiply(1.0, 0.0, 1.0).normalize().scale(1.25 * scale).add(0, 0.15 * scale, 0);
    }

    private void knockAway(LivingEntity target, double strength) {
        target.knockback(strength, getX() - target.getX(), getZ() - target.getZ());
    }

    private void updateSurface() {
        var target = getTarget();
        if (!validTarget(target)) {
            setSurface(Direction.UP);
            return;
        }
        Direction current = getSurfaceNormal();
        if (current != Direction.UP || horizontalCollision || target.getY() > getY() + 1.5) {
            if (touches(Direction.UP)) {
                if (current == Direction.DOWN && distanceToSqr(target) < 36.0 && tickCount < lungeReadyAt) {
                    setSurface(Direction.UP);
                } else setSurface(Direction.DOWN);
                return;
            }

            if (current.getAxis().isHorizontal() && touches(current.getOpposite())) return;
            for (Direction wall : Direction.Plane.HORIZONTAL) {
                if (touches(wall)) {
                    setSurface(wall.getOpposite());
                    return;
                }
            }
        }
        setSurface(Direction.UP);
    }

    private boolean touches(Direction direction) {
        return !level().noBlockCollision(this, getBoundingBox().move(Vec3.atLowerCornerOf(direction.getNormal()).scale(0.18)));
    }

    private void setSurface(Direction normal) {
        if (normal != getSurfaceNormal()) {
            if (normal != Direction.UP) {
                getNavigation().stop();
            }
            entityData.set(SURFACE, normal.get3DDataValue());
        }
        setNoGravity(normal != Direction.UP);
    }

    @Override
    public void travel(Vec3 input) {
        Direction normal = getSurfaceNormal();
        if (normal == Direction.UP || level().isClientSide()) {
            super.travel(input);
            return;
        }
        Vec3 outward = Vec3.atLowerCornerOf(normal.getNormal());
        Vec3 movement = outward.scale(-0.10);
        if (getAttack() == Attack.IDLE && getTarget() != null) {
            Vec3 toward = getTarget().position().subtract(position());
            if (normal == Direction.DOWN) {
                movement = movement.add(toward.multiply(1.0, 0.0, 1.0).normalize().scale(0.36));
            } else {
                Vec3 horizontal = toward.multiply(1.0, 0.0, 1.0);
                Vec3 sideways = horizontal.subtract(outward.scale(horizontal.dot(outward)));
                movement = movement.add(sideways.normalize().scale(0.17)).add(0, 0.31, 0);
            }
        }
        setDeltaMovement(movement);
        move(MoverType.SELF, movement);
    }
}

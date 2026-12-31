package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.cyberspace.CyberspaceTravelManager;
import com.perigrine3.createcybernetics.entity.ai.goal.GroundPatrolGoal;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;

public final class KrakenEntity extends Monster {

    private static final EntityDataAccessor<Integer> CAPTIVE =
            SynchedEntityData.defineId(KrakenEntity.class, EntityDataSerializers.INT);

    public KrakenEntity(EntityType<? extends KrakenEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.SCALE, 1.4D)
                .add(Attributes.MOVEMENT_SPEED, 0.41D)
                .add(Attributes.FOLLOW_RANGE, 24.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAPTIVE, -1);
    }

    public static boolean isGrappling(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(KrakenEntity.class, player.getBoundingBox().inflate(16),
                kraken -> kraken.isAlive() && kraken.captiveId() == player.getId()).isEmpty();
    }

    public int captiveId() {
        return entityData.get(CAPTIVE);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new GrappleGoal());
        this.goalSelector.addGoal(2, new GroundPatrolGoal(this, 0.8));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 1, true, false, null));
    }

    private final class GrappleGoal extends Goal {
        private ServerPlayer player;
        private int nextLeap;
        private int held;
        private Vec3 offset;

        GrappleGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        private boolean eligible(ServerPlayer target) {
            return target.level() == level() && target.isAlive() && !target.isRemoved()
                    && !target.isPassenger() && !target.isCreative() && !target.isSpectator()
                    && canAttack(target);
        }

        @Override
        public boolean canUse() {
            if (!(getTarget() instanceof ServerPlayer target) || !eligible(target)) return false;
            player = target;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            // Drop stale links after a teleport, never for ordinary movement or loss of sight.
            return eligible(player) && (offset != null ? distanceToSqr(player) < 256 : getTarget() == player);
        }

        @Override
        public void tick() {
            getLookControl().setLookAt(player, 60, 45);
            if (offset != null) {
                restrain();
                return;
            }
            Vec3 delta = player.position().subtract(position()).multiply(1, 0, 1);
            double distance = delta.length();
            boolean visible = Math.abs(player.getY() - getY()) < 2 && hasLineOfSight(player);
            if (visible && distance <= 2.6) {
                getNavigation().stop();
                if (isGrappling(player)) return;
                // Brake the leap on contact and keep the mantle in melee reach.
                setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
                offset = (distance < 0.1 ? Vec3.directionFromRotation(0, getYRot()) : delta.normalize()).scale(1.85);
                entityData.set(CAPTIVE, player.getId());
                CyberspaceTravelManager.cancelJackOut(player);
                restrain();
            } else if (visible && distance <= 10 && onGround() && tickCount >= nextLeap) {
                getNavigation().stop();
                Vec3 launch = delta.normalize().scale(Math.min(1.55, distance * 0.24));
                setDeltaMovement(launch.x, 0.42, launch.z);
                hasImpulse = true;
                nextLeap = tickCount + 18;
            } else if (onGround() && (tickCount % 5 == 0 || getNavigation().isDone())) {
                getNavigation().moveTo(player, 1.25);
            }
        }

        private void restrain() {
            if (held++ % 10 == 0) {
                HellhoundEntity ally = level().getEntitiesOfClass(HellhoundEntity.class, getBoundingBox().inflate(16, 4, 16),
                                hound -> hound.isAlive() && hound.canAttack(player) && hasLineOfSight(hound))
                        .stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
                if (ally != null && ally.getTarget() == null && ally.hasLineOfSight(player)) {
                    ally.setTarget(player);
                }
                if (ally != null && player.distanceToSqr(ally) > 6.25) {
                    getNavigation().moveTo(ally, 0.75);
                } else {
                    getNavigation().stop();
                }
            }
            // Pull with normal collision handling. No teleport, mount or persistent movement modifier.
            Vec3 pull = position().add(offset).subtract(player.position()).multiply(1, 0, 1);
            if (pull.lengthSqr() > 0.25) {
                pull = pull.normalize().scale(0.5);
            }
            player.setDeltaMovement(pull.x * 0.8, Math.min(0, player.getDeltaMovement().y), pull.z * 0.8);
            player.hurtMarked = true;
        }

        @Override
        public void stop() {
            getNavigation().stop();
            entityData.set(CAPTIVE, -1);
            offset = null;
            player = null;
            held = 0;
        }
    }
}

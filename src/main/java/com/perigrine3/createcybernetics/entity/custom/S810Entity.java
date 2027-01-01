package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.entity.ai.goal.GroundPatrolGoal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class S810Entity extends CyberspaceBossEntity {

    public enum Phase {STALK, REACH, PULL, BITE, COIL, LUNGE, IMPACT}

    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(
            S810Entity.class, EntityDataSerializers.INT);
    private static final Phase[] PHASES = Phase.values();
    private int phaseStart;
    private int cooldown = 16;
    private int nextTurn;
    private Player victim;
    private Vec3 launch = Vec3.ZERO;

    public S810Entity(EntityType<? extends S810Entity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED, false);
        setPersistenceRequired();
        xpReward = 100;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return bossAttributes(1024, 18, 14, 0.32)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9D);
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.goalSelector.addGoal(2, new GroundPatrolGoal(this, 0.8, () -> phase() == Phase.STALK));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTION, Phase.STALK.ordinal());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACTION.equals(key)) {
            phaseStart = tickCount;
        }
    }

    public Phase phase() {
        return PHASES[entityData.get(ACTION)];
    }

    public int phaseTicks() {
        return tickCount - phaseStart;
    }

    private void enter(Phase phase) {
        entityData.set(ACTION, phase.ordinal());
        getNavigation().stop();
    }

    private void recover(int delay) {
        victim = null;
        cooldown = delay;
        nextTurn = 0;
        enter(Phase.STALK);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        int time = phaseTicks();
        if (phase() == Phase.LUNGE) {
            if (time >= 2 && (onGround() || horizontalCollision || time >= 16)) {
                slam();
            }
            return;
        }
        if (phase() == Phase.IMPACT || phase() == Phase.BITE) {
            if (time >= 7) {
                recover(random.nextIntBetweenInclusive(10, 26));
            }
            return;
        }

        Player player = victim;
        if (phase() == Phase.STALK && getTarget() instanceof Player target) {
            player = target;
        }
        if (player == null || player.level() != level() || !player.isAlive() || !canAttack(player)) {
            if (phase() != Phase.STALK) {
                recover(12);
            }
            return;
        }
        getLookControl().setLookAt(player, 40, 40);
        if (phase() == Phase.STALK) {
            stalk(player);
            return;
        }
        if (!hasLineOfSight(player) || (phase() != Phase.COIL && distanceToSqr(player) > 25)) {
            recover(14);
            return;
        }
        switch (phase()) {
            case REACH -> {
                if (time >= 6) {
                    enter(Phase.PULL);
                }
            }
            case PULL -> {
                // Pull through normal movement so walls and collisions still stop the victim.
                Vec3 inward = position().subtract(player.position()).multiply(1, 0, 1);
                if (inward.lengthSqr() > 2.56) {
                    player.setDeltaMovement(inward.normalize().scale(0.58).add(0, 0.06, 0));
                    player.hurtMarked = true;
                }
                if (time >= 8) {
                    enter(Phase.BITE);
                    if (distanceToSqr(player) <= 9) {
                        doHurtTarget(player);
                    }
                }
            }
            case COIL -> {
                if (time >= 10) {
                    enter(Phase.LUNGE);
                    setDeltaMovement(launch);
                    hasImpulse = true;
                }
            }
            default -> {
            }
        }
    }

    private void stalk(Player player) {
        double distance = distanceTo(player);
        if (--cooldown <= 0 && onGround() && distance < 12 && hasLineOfSight(player)) {
            victim = player;
            if (distance <= 4.5 && (distance < 2.5 || random.nextFloat() < 0.8F)) {
                enter(Phase.REACH);
            } else {
                // Commit before the windup, leaving time to dodge sideways.
                launch = player.position().subtract(position()).multiply(1, 0, 1).normalize()
                        .scale(Math.min(1.55, distance / 7.5)).add(0, 0.46, 0);
                enter(Phase.COIL);
            }
            return;
        }
        if (--nextTurn > 0 && !getNavigation().isDone()) return;
        nextTurn = random.nextIntBetweenInclusive(5, 16);
        double speed = 0.75 + random.nextDouble() * 0.85;
        if (distance < 14 && random.nextFloat() < 0.55F) {
            Vec3 offset = DefaultRandomPos.getPosTowards(this, 6, 2, player.position(), Math.PI * 0.65);
            if (offset != null && getNavigation().moveTo(offset.x, offset.y, offset.z, speed)) return;
        }
        getNavigation().moveTo(player, speed);
    }

    private void slam() {
        enter(Phase.IMPACT);
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        ServerLevel server = (ServerLevel) level();
        for (int i = 0; i < 32; i++) {
            double angle = i * Math.TAU / 32;
            server.sendParticles(ParticleTypes.POOF, getX() + Math.cos(angle) * 3,
                    getY() + 0.15, getZ() + Math.sin(angle) * 3, 1, 0, 0, 0, 0.06);
        }
        for (Player player : server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(3.5))) {
            if (!canAttack(player) || distanceToSqr(player) > 12.25 || !hasLineOfSight(player)) continue;
            if (player.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.4F)) {
                player.knockback(1.3, getX() - player.getX(), getZ() - player.getZ());
                player.hurtMarked = true;
            }
        }
    }
}

package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramExecutionManager;
import com.perigrine3.createcybernetics.event.custom.RavenDefenseDisruption;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.entity.ai.goal.AerialPatrolGoal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public final class RavenEntity extends Monster {
    public RavenEntity(EntityType<? extends RavenEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 16)
                .add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 28);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new DiveGoal());
        goalSelector.addGoal(2, new AerialPatrolGoal(this, point -> {
            Vec3 delta = point.subtract(position());
            float yaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90;
            setYRot(yaw);
            setYHeadRot(yaw);
            setYBodyRot(yaw);
            flyTo(point, 0.33);
        }));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private void flyTo(Vec3 point, double speed) {
        Vec3 delta = point.subtract(position());
        Vec3 motion = delta.normalize().scale(Math.min(speed, delta.length()));
        setDeltaMovement(getDeltaMovement().lerp(motion, 0.55));
    }

    private enum Phase { CIRCLE, DIVE, PECK }

    private final class DiveGoal extends Goal {
        private Phase phase;
        private int phaseEnd;
        private int nextPeck;
        private int pecks;
        private double angle;
        private double turn;

        DiveGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() instanceof ServerPlayer player && canAttack(player);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            circle(25 + random.nextInt(36));
        }

        private void circle(int ticks) {
            phase = Phase.CIRCLE;
            phaseEnd = tickCount + ticks;
            angle = random.nextDouble() * Math.PI * 2;
            turn = random.nextBoolean() ? 0.07 : -0.07;
        }

        @Override
        public void tick() {
            if (!(getTarget() instanceof ServerPlayer player)) return;
            Vec3 aim = player.position().add(0, player.getBbHeight() * 0.65, 0);
            Vec3 delta = aim.subtract(position());
            float yaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90;
            setYRot(yaw);
            setYHeadRot(yaw);
            setYBodyRot(yaw);
            boolean visible = hasLineOfSight(player);
            if (phase == Phase.CIRCLE) {
                if (tickCount < phaseEnd || !visible) {
                    if (horizontalCollision) turn = -turn;
                    angle += turn;
                    flyTo(player.position().add(5 * Math.cos(angle), 5 + Math.sin(angle * 2),
                            5 * Math.sin(angle)), 0.53);
                    return;
                }
                phase = Phase.DIVE;
                phaseEnd = tickCount + 40;
            }

            if (tickCount >= phaseEnd || !visible) {
                circle(45 + random.nextInt(30));
                return;
            }
            if (phase == Phase.DIVE) {
                flyTo(aim, 1.25);
                if (delta.lengthSqr() > 2.25) return;
                swing(InteractionHand.MAIN_HAND);
                // Lower a raised Firewall before its reflection handler cancels the dive.
                if (player.getUseItem().is(ModItems.MATERIALIZED_FIREWALL.get())) player.stopUsingItem();
                if (!doHurtTarget(player)) {
                    circle(40 + random.nextInt(40));
                    return;
                }
                if (player.isAlive()) {
                    RavenDefenseDisruption.apply(player);
                    MacroprogramExecutionManager.derezzRandomActiveProgram(player);
                    player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            aim.x, aim.y, aim.z, 12, 0.35, 0.35, 0.35, 0.1);
                }
                phase = Phase.PECK;
                phaseEnd = tickCount + 50;
                nextPeck = tickCount + 14;
                pecks = 0;
                setDeltaMovement(Vec3.ZERO);
                return;
            }

            flyTo(aim.add(Math.cos(angle), 0.1, Math.sin(angle)), 0.46);
            if (tickCount >= nextPeck && delta.lengthSqr() <= 2.25) {
                swing(InteractionHand.MAIN_HAND);
                player.hurt(damageSources().mobAttack(RavenEntity.this), 2);
                nextPeck = tickCount + 14;
                if (++pecks == 2) circle(100 + random.nextInt(61));
            }
        }

        @Override
        public void stop() {
            setDeltaMovement(Vec3.ZERO);
        }
    }
}

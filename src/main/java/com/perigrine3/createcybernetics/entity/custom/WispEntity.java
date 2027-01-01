package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramExecutionManager;
import com.perigrine3.createcybernetics.entity.ai.goal.AerialPatrolGoal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public final class WispEntity extends Vex {

    private static final int DISRUPTION_TICKS = 8 * 20;
    private static final double ZAP_RANGE = 5.5;
    private int nextZap;
    private int flashUntil;

    public WispEntity(EntityType<? extends WispEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        nextZap = 12 + random.nextInt(50);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 8.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D)
                .add(Attributes.ATTACK_DAMAGE, 1.0D);
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        // Wisps use the Vex model unarmed.
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        // Vex.tick enables phasing. Keep the Wisp inside the dungeon walls.
        noPhysics = false;
        super.move(type, movement);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new ZapGoal());
        this.goalSelector.addGoal(2, new AerialPatrolGoal(this, 0.29));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private void zap(ServerPlayer player) {
        nextZap = tickCount + 100 + random.nextInt(61);
        flashUntil = tickCount + 6;
        Vec3 start = getEyePosition();
        Vec3 beam = player.getBoundingBox().getCenter().subtract(start);
        ServerLevel server = player.serverLevel();
        for (int i = 0; i <= 16; i++) {
            Vec3 pos = start.add(beam.scale(i / 16.0));
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z,
                    1, 0.04, 0.04, 0.04, 0.01);
        }
        if (player.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE))
                && player.isAlive()) {
            MacroprogramExecutionManager.disruptRandomEquippedProgram(player, DISRUPTION_TICKS);
        }
    }

    private final class ZapGoal extends Goal {
        private int turnAt;
        private int side;
        private double height;

        ZapGoal() {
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
            side = random.nextBoolean() ? 1 : -1;
            turnAt = tickCount;
        }

        @Override
        public void tick() {
            if (!(getTarget() instanceof ServerPlayer player)) return;
            getLookControl().setLookAt(player, 75, 60);
            if (tickCount >= turnAt || horizontalCollision) {
                side = -side;
                height = 1.4 + random.nextDouble() * 1.8;
                turnAt = tickCount + 14 + random.nextInt(28);
            }

            boolean attacking = tickCount >= nextZap;
            if (attacking && distanceToSqr(player) <= ZAP_RANGE * ZAP_RANGE && hasLineOfSight(player)) {
                zap(player);
                attacking = false;
                side = -side;
            }
            setIsCharging(attacking || tickCount < flashUntil);

            // Approach on a shallow arc, then weave around the player at a safer radius.
            Vec3 delta = player.position().subtract(position()).multiply(1, 0, 1);
            double distance = delta.length();
            Vec3 inward = distance < 0.01 ? Vec3.directionFromRotation(0, getYRot()) : delta.normalize();
            double radial = Math.clamp((distance - (attacking ? 3 : 10)) * 0.14, -0.52, 0.45);
            double strafe = side * (attacking ? 0.13 : 0.29);
            double rise = Math.clamp((player.getY() + height - getY()) * 0.2, -0.28, 0.28);
            Vec3 flight = inward.scale(radial).add(-inward.z * strafe, rise, inward.x * strafe);
            setDeltaMovement(getDeltaMovement().lerp(flight, 0.45));
        }

        @Override
        public void stop() {
            setIsCharging(false);
            setDeltaMovement(Vec3.ZERO);
        }
    }
}

package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.entity.ai.goal.GroundPatrolGoal;
import com.perigrine3.createcybernetics.entity.projectile.ZbmbTnt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.Vec3;

public final class ZbmbEntity extends CyberspaceBossEntity {

    private static final EntityDataAccessor<Integer> FUSE = SynchedEntityData.defineId(ZbmbEntity.class, EntityDataSerializers.INT);
    private static final int WINDUP = 30;
    private static final double BURST_RADIUS = 40;
    private static final double FULL_DAMAGE_RADIUS = 2;
    private static final float MAX_BURST_DAMAGE = 13;
    private static final double LAUNCH_SPEED = 3.5;
    private static final double PATROL_SPEED = 2.4;
    private int hailTicks;
    private Vec3 lastPosition;
    private int detourUntil;

    public ZbmbEntity(EntityType<? extends ZbmbEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.GREEN, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return bossAttributes(750, 0, 0, 0.07);
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.goalSelector.addGoal(1, new GroundPatrolGoal(this, PATROL_SPEED));
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        Vec3 point = Vec3.atBottomCenterOf(pos);
        var bounds = getBoundingBox().move(point.subtract(position()));
        if (!level.noCollision(this, bounds)) return Float.NEGATIVE_INFINITY;
        float clearance = level.noCollision(this, bounds.inflate(1.5, 0, 1.5)) ? 20 : 0;
        return clearance + (float) Math.min(10, distanceToSqr(point) / 10);
    }

    private void updateMovement() {
        var navigation = getNavigation();
        if (tickCount % 20 == 0) {
            boolean stuck = lastPosition != null && position().distanceToSqr(lastPosition) < 0.25;
            lastPosition = position();
            if (stuck) {
                navigation.stop();
                Vec3 escape = LandRandomPos.getPos(this, 10, 0);
                if (escape != null && distanceToSqr(escape) > 4) {
                    var path = navigation.createPath(BlockPos.containing(escape), 0);
                    if (path != null && path.canReach() && navigation.moveTo(path, PATROL_SPEED)) {
                        detourUntil = tickCount + 60;
                    }
                }
            }
        }
        if (getTarget() instanceof Player player && player.isAlive()
                && (tickCount >= detourUntil || navigation.isDone())) {
            navigation.moveTo(player, 1);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FUSE, 0);
    }

    public float swelling(float partialTick) {
        int ticks = entityData.get(FUSE);
        return ticks == 0 ? 0 : Mth.clamp((ticks + partialTick) / WINDUP, 0, 1);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.MOVEMENT_SLOWDOWN) && super.canBeAffected(effect);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_EXPLOSION) || !super.hurt(source, amount)) return false;
        if (!level().isClientSide && isAlive() && source.getEntity() != null && entityData.get(FUSE) == 0) {
            entityData.set(FUSE, 1);
            playSound(SoundEvents.CREEPER_PRIMED, 1.5F, 0.6F);
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        if (level() instanceof ServerLevel server) {
            int fuse = entityData.get(FUSE);
            if (fuse >= WINDUP) {
                entityData.set(FUSE, 0);
                burst(server);
            } else if (fuse > 0) {
                entityData.set(FUSE, fuse + 1);
            }

            if (tickCount % 10 == 0 && !isNoAi()) {
                updateMovement();
            }
            if (getTarget() instanceof Player player && player.isAlive()) {
                float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - getZ(), player.getX() - getX())) - 90;
                setYRot(Mth.approachDegrees(yBodyRotO, yaw, 6));
                setYHeadRot(getYRot());
                if (distanceToSqr(player) <= 24 * 24 && hasLineOfSight(player)) {
                    if (hailTicks < 40 && hailTicks % 4 == 0) {
                        double spread = hailTicks % 12 == 0 ? 0 : 3;
                        ZbmbTnt tnt = new ZbmbTnt(ModEntities.ZBMB_TNT.get(), server);
                        tnt.setPos(player.getX() + random.triangle(0, spread), player.getY() + 9,
                                player.getZ() + random.triangle(0, spread));
                        server.addFreshEntity(tnt);
                    }
                    hailTicks = (hailTicks + 1) % 160;
                }
            }
        }
        setYBodyRot(getYRot());
    }

    private void burst(ServerLevel server) {
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(0.45), getZ(), 1, 0, 0, 0, 0);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.7F);
        for (ServerPlayer player : server.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(BURST_RADIUS))) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator()
                    || distanceToSqr(player) > BURST_RADIUS * BURST_RADIUS) continue;
            double distance = distanceTo(player);
            float damage = (float) Mth.clampedMap(distance, FULL_DAMAGE_RADIUS, BURST_RADIUS, MAX_BURST_DAMAGE, 0);
            DamageSource blast = damageSources().explosion(this, this);
            // Player.hurt multiplies difficulty-scaled damage by 1.5 on Hard.
            if (blast.scalesWithDifficulty() && server.getDifficulty() == Difficulty.HARD) {
                damage /= 1.5F;
            }
            if (damage > 0) {
                player.hurt(blast, damage);
            }
            Vec3 away = player.position().subtract(position()).multiply(1, 0, 1).normalize();
            if (away.lengthSqr() == 0) {
                away = Vec3.directionFromRotation(0, getYRot());
            }
            // Replace inward momentum so even a player charging ZBMB launches outward.
            if (player.isPassenger()) {
                player.stopRiding();
            }
            player.setDeltaMovement(away.x * LAUNCH_SPEED, 0.65, away.z * LAUNCH_SPEED);
            player.hasImpulse = true;
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 300, 5), this);
        }
    }
}


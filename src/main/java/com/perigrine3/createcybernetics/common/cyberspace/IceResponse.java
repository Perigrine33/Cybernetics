package com.perigrine3.createcybernetics.common.cyberspace;

import com.perigrine3.createcybernetics.block.entity.DaemonAnchorBlockEntity;
import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramExecutionManager;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData.BossState;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceDungeonSavedData.IceProgram;
import com.perigrine3.createcybernetics.effect.ModEffects;
import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.entity.custom.GuardianBeamEntity;
import com.perigrine3.createcybernetics.entity.projectile.ZbmbTnt;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class IceResponse {
    private long nextAction;
    long fugueUntil;
    private MobEffectInstance fugue;
    private long lockedUntil;
    private Vec3 lockPoint;
    private GuardianBeamEntity laser;
    private Vec3 sweepCenter;
    private Vec3 sweepAxis;
    private long sweepStart;
    private long nextHit;

    void tick(ServerPlayer player, IceProgram ice, BossState boss) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        var random = player.getRandom();
        if (now < lockedUntil && player.distanceToSqr(lockPoint) < 16) {
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
            if (player.distanceToSqr(lockPoint) > 0.001) {
                player.connection.teleport(lockPoint.x, lockPoint.y, lockPoint.z, player.getYRot(), player.getXRot());
            }
        }
        if (laser != null) sweep(level, now);
        if (now < nextAction) return;

        switch (ice) {
            case RED -> {
                MacroprogramExecutionManager.derezzDefenses(player);
                nextAction = Long.MAX_VALUE;
            }
            case ORANGE -> {
                // Keep the summon in the anchor's wave, including when triggered from the lobby.
                if (boss.broken()) return;
                boolean summoned = level.getBlockEntity(boss.anchor()) instanceof DaemonAnchorBlockEntity anchor
                        && anchor.summonWyrm(player);
                nextAction = summoned ? Long.MAX_VALUE : now + 20;
            }
            case YELLOW -> {
                fugueUntil = now + 60;
                if (!player.hasEffect(ModEffects.CYBERPSYCHOSIS_FUGUE)) {
                    fugue = new MobEffectInstance(ModEffects.CYBERPSYCHOSIS_FUGUE, 60, 0, false, false, true);
                    player.addEffect(fugue);
                }
                nextAction = now + 200;
            }
            case GREEN -> {
                Vec3 feet = player.position();
                double ceiling = trace(player, player.getEyePosition(), feet.add(0, 10, 0)).getLocation().y;
                ZbmbTnt bomb = new ZbmbTnt(ModEntities.ZBMB_TNT.get(), level);
                bomb.setPos(feet.x, ceiling - 1, feet.z);
                level.addFreshEntity(bomb);
                nextAction = now + 60;
            }
            case BLUE -> {
                lockPoint = player.position();
                lockedUntil = now + random.nextIntBetweenInclusive(15, 35);
                nextAction = lockedUntil + random.nextIntBetweenInclusive(60, 150);
            }
            case PURPLE -> {
                double angle = random.nextDouble() * Math.PI * 2;
                player.setDeltaMovement(Math.cos(angle) * 1.3, 0.4 + random.nextDouble() * 0.45, Math.sin(angle) * 1.3);
                player.hurtMarked = true;
                nextAction = now + random.nextIntBetweenInclusive(70, 160);
            }
            case BLACK -> {
                startSweep(player, now);
                nextAction = now + (laser == null ? 20 : random.nextIntBetweenInclusive(90, 180));
            }
            default -> {}
        }
    }

    // The first solid face visible along the random ray belongs to the player's current room.
    private void startSweep(ServerPlayer player, long now) {
        var level = player.serverLevel();
        var random = player.getRandom();
        Vec3 center = player.getBoundingBox().getCenter();
        for (int i = 0; i < 8; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            Vec3 ray = new Vec3(Math.cos(angle), random.nextDouble() - 0.35, Math.sin(angle));
            BlockHitResult hit = trace(player, center, center.add(ray.scale(48)));
            if (hit.getType() != HitResult.Type.BLOCK || hit.getLocation().distanceToSqr(center) < 9) continue;
            Vec3 origin = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.08));
            laser = ModEntities.GUARDIAN_BEAM.get().create(level);
            if (laser == null) return;
            sweepCenter = center;
            sweepAxis = new Vec3(-ray.z, 0, ray.x).scale(random.nextBoolean() ? 4 : -4);
            sweepStart = now;
            laser.setPos(origin.x, origin.y, origin.z);
            laser.setShooterId(player.getId());
            laser.setRedBeacon();
            laser.setLife(42);
            laser.setStart(origin);
            sweep(level, now);
            level.addFreshEntity(laser);
            return;
        }
    }

    private void sweep(ServerLevel level, long now) {
        long age = now - sweepStart;
        if (laser.isRemoved() || age >= 40) {
            laser.discard();
            laser = null;
            return;
        }
        Vec3 start = laser.getStart();
        Vec3 aim = sweepCenter.add(sweepAxis.scale(age / 20.0 - 1));
        Vec3 end = trace(laser, start, start.add(aim.subtract(start).normalize().scale(64))).getLocation();
        laser.setEnd(end);
        if (age % 2 == 0) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 3, 0.1, 0.1, 0.1, 0);
        if (now < nextHit) return;
        for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, new AABB(start, end).inflate(0.4))) {
            if (target.isCreative() || target.isSpectator()) continue;
            var bounds = target.getBoundingBox().inflate(0.35);
            if (bounds.contains(start) || bounds.clip(start, end).isPresent()) {
                target.hurt(level.damageSources().magic(), 4);
                nextHit = now + 10;
            }
        }
    }

    private static BlockHitResult trace(net.minecraft.world.entity.Entity entity, Vec3 start, Vec3 end) {
        return entity.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
    }

    void stop(ServerPlayer player) {
        if (laser != null) laser.discard();
        laser = null;
        if (fugue != null && player.getEffect(ModEffects.CYBERPSYCHOSIS_FUGUE) == fugue) {
            player.removeEffect(ModEffects.CYBERPSYCHOSIS_FUGUE);
        }
        fugue = null;
        fugueUntil = lockedUntil = nextAction = nextHit = 0;
    }
}

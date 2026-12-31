package com.perigrine3.createcybernetics.entity.projectile;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class ZbmbTnt extends PrimedTnt {

    public ZbmbTnt(EntityType<? extends ZbmbTnt> type, Level level) {
        super(type, level);
    }

    // Keep the vanilla flashing renderer, but only detonate on landing.
    @Override
    public void tick() {
        baseTick();
        setDeltaMovement(0, Math.max(-1.2, getDeltaMovement().y - 0.05), 0);
        move(MoverType.SELF, getDeltaMovement());
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.SMOKE, getX(), getY(1), getZ(), 0, 0.02, 0);
        } else if (onGround()) {
            ServerLevel server = (ServerLevel) level();
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 1.5F);
            for (Player player : server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(2))) {
                if (player.isCreative() || player.isSpectator() || distanceToSqr(player) > 4) continue;
                player.hurt(damageSources().explosion(this, null), 2);
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 0), this);
            }
            discard();
        } else if (tickCount > 100) {
            discard();
        } else {
            setFuse(40 - tickCount % 30);
        }
    }
}

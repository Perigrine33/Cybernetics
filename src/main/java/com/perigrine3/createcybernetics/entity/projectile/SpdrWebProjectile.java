package com.perigrine3.createcybernetics.entity.projectile;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class SpdrWebProjectile extends ThrowableProjectile {

    private static final EntityDataAccessor<Boolean> ANCHORED =
            SynchedEntityData.defineId(SpdrWebProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final int WEB_LIFETIME = 15 * 20;
    public static final double WEB_RADIUS = 1.6;
    private long expiresAt;

    public SpdrWebProjectile(EntityType<? extends SpdrWebProjectile> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ANCHORED, false);
    }

    public boolean isAnchored() {
        return entityData.get(ANCHORED);
    }

    @Override
    public void tick() {
        if (!level().isClientSide()) {
            long now = level().getGameTime();
            if (expiresAt == 0) {
                expiresAt = now + 60;
            }
            if (now >= expiresAt) {
                discard();
                return;
            }
        }
        if (!isAnchored()) {
            super.tick();
        } else if (!level().isClientSide() && tickCount % 4 == 0) {
            var area = getBoundingBox().inflate(WEB_RADIUS, 0.9, WEB_RADIUS);
            int slowTicks = (int) Math.min(8L, expiresAt - level().getGameTime());
            for (Player player : level().getEntitiesOfClass(Player.class, area,
                    player -> player.isAlive() && !player.isSpectator() && !player.isCreative())) {
                Vec3 nearest = player.getBoundingBox().getCenter();
                if (nearest.subtract(position()).horizontalDistanceSqr() > WEB_RADIUS * WEB_RADIUS) continue;
                if (level().clip(new ClipContext(position(), nearest, ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) continue;
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, 2), this);
            }
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        if (level().isClientSide() || isAnchored()) return;
        Vec3 anchor = hit.getLocation();
        if (hit instanceof BlockHitResult block) {
            anchor = anchor.add(Vec3.atLowerCornerOf(block.getDirection().getNormal()).scale(0.08));
        }
        setPos(anchor);
        setDeltaMovement(Vec3.ZERO);
        entityData.set(ANCHORED, true);
        expiresAt = level().getGameTime() + WEB_LIFETIME;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Anchored", isAnchored());
        tag.putLong("ExpiresAt", expiresAt);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(ANCHORED, tag.getBoolean("Anchored"));
        expiresAt = tag.getLong("ExpiresAt");
    }
}

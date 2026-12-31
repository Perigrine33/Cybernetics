package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.common.cyberspace.IceDetectionManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public abstract class CyberspaceBossEntity extends Monster {

    private static final EntityDataAccessor<Integer> LOOK_PLAYER = SynchedEntityData.defineId(
            CyberspaceBossEntity.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossBar;
    private final boolean usesFlyingNavigation;

    protected CyberspaceBossEntity(EntityType<? extends CyberspaceBossEntity> type, Level level,
                                   BossEvent.BossBarColor barColor, boolean usesFlyingNavigation) {
        super(type, level);
        this.usesFlyingNavigation = usesFlyingNavigation;
        bossBar = new ServerBossEvent(getDisplayName(), barColor, BossEvent.BossBarOverlay.PROGRESS);
        if (usesFlyingNavigation) {
            moveControl = new FlyingMoveControl(this, 15, true);
            navigation = new FlyingPathNavigation(this, level);
            setNoGravity(true);
        }
    }

    protected static AttributeSupplier.Builder bossAttributes(double health, double damage, double armor, double speed) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.FLYING_SPEED, speed)
                .add(Attributes.FOLLOW_RANGE, 40.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK_PLAYER, -1);
    }

    public Player getLookPlayer() {
        return level().getEntity(entityData.get(LOOK_PLAYER)) instanceof Player player && player.isAlive() ? player : null;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float damageMultiplier, DamageSource source) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;

        updateBossBar();
        if (isAlive() && getTarget() instanceof ServerPlayer target) {
            IceDetectionManager.addDetection(target, 100);
        }

        if (usesFlyingNavigation) {
            Player player = findLookPlayer();
            entityData.set(LOOK_PLAYER, player == null || player.isSpectator() ? -1 : player.getId());
        }
    }

    protected Player findLookPlayer() {
        return getTarget() instanceof Player target && target.isAlive()
                ? target : level().getNearestPlayer(this, getAttributeValue(Attributes.FOLLOW_RANGE));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        updateBossBar();
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    protected Component getBossBarName() {
        return getDisplayName();
    }

    private void updateBossBar() {
        bossBar.setName(getBossBarName());
        bossBar.setProgress(getHealth() / getMaxHealth());
    }
}

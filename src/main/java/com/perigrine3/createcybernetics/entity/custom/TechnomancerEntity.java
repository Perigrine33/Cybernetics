package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.common.macroprogram.TechnomancerCombat;
import com.perigrine3.createcybernetics.cyberspace.TechnomancerIncursions;
import com.perigrine3.createcybernetics.entity.ai.goal.GroundPatrolGoal;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

public final class TechnomancerEntity extends Pillager {

    private static final ResourceKey<LootTable> CYBERSPACE_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "entities/technomancer_cyberspace"));
    private static final EntityDataAccessor<Optional<BlockPos>> TOWER = SynchedEntityData.defineId(
            TechnomancerEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private UUID towerId;
    private TechnomancerEntity physicalBody;
    private TechnomancerEntity projection;
    private ServerPlayer quarry;
    private boolean killedThroughProjection;
    private TechnomancerCombat combat;

    public boolean inCyberspace() {
        return level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL);
    }

    public boolean reflecting() {
        return combat != null && combat.reflecting();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TOWER, Optional.empty());
    }

    public Optional<BlockPos> towerAnchor() {
        return entityData.get(TOWER);
    }

    public UUID towerId() {
        return towerId;
    }

    public void jackIn(BlockPos tower, UUID id) {
        entityData.set(TOWER, Optional.of(tower.immutable()));
        towerId = id;
        setNoAi(true);
        setCanJoinRaid(false);
        setPersistenceRequired();
    }

    public void jackOut() {
        if (projection != null) {
            projection.discard();
        }
        projection = null;
        towerId = null;
        entityData.set(TOWER, Optional.empty());
        setNoAi(false);
        setCanJoinRaid(true);
    }

    public boolean hasProjection() {
        return projection != null && !projection.isRemoved();
    }

    public void projectFrom(TechnomancerEntity body, ServerPlayer player) {
        physicalBody = body;
        body.projection = this;
        quarry = player;
        setCanJoinRaid(false);
        setPersistenceRequired();
        setTarget(player);
    }

    public boolean isProjection() {
        return physicalBody != null;
    }

    @Override
    public boolean shouldBeSaved() {
        // The physical entity owns the inventory and recreates its avatar after a reload.
        return !isProjection() && super.shouldBeSaved();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (towerId != null) {
            tag.putUUID("LinkedTower", towerId);
            tag.putLong("LinkedTowerPos", towerAnchor().orElseThrow().asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("LinkedTower")) {
            jackIn(BlockPos.of(tag.getLong("LinkedTowerPos")), tag.getUUID("LinkedTower"));
        }
    }

    @Override
    public boolean isPushable() {
        return towerId == null && super.isPushable();
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return (!isProjection() || target == quarry) && super.canAttack(target);
    }

    public boolean canDropPhysicalItems() {
        return !inCyberspace() && !isProjection() && !killedThroughProjection;
    }

    @Override
    protected ResourceKey<LootTable> getDefaultLootTable() {
        return inCyberspace() ? CYBERSPACE_LOOT : super.getDefaultLootTable();
    }

    @Override
    protected boolean shouldDropLoot() {
        return !killedThroughProjection && (!isProjection() || inCyberspace()) && super.shouldDropLoot();
    }

    @Override
    public boolean shouldDropExperience() {
        return !isProjection() && super.shouldDropExperience();
    }

    @Override
    public void onRemovedFromLevel() {
        if (isProjection() && physicalBody.projection == this) {
            physicalBody.projection = null;
        }
        if (hasProjection()) {
            projection.discard();
        }
        super.onRemovedFromLevel();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!dead || level().isClientSide) return;
        if (isProjection() && physicalBody.isAlive()) {
            physicalBody.projection = null;
            physicalBody.killedThroughProjection = true;
            try {
                physicalBody.kill();
            } finally {
                physicalBody.killedThroughProjection = false;
            }
        }
        if (hasProjection()) {
            projection.discard();
        }
    }

    private static final byte CAST_EVENT = 80;
    public final AnimationState casting = new AnimationState();
    public final AnimationState finishing = new AnimationState();
    private int castTicks;

    public TechnomancerEntity(EntityType<? extends Pillager> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Pillager.createAttributes()
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.MAX_HEALTH, 24.0D);
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
    }

    @Override
    public void applyRaidBuffs(ServerLevel level, int wave, boolean unused) {
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.removeAllGoals(goal -> goal instanceof RangedCrossbowAttackGoal<?> || goal instanceof Raider.HoldGroundAttackGoal);
        this.goalSelector.addGoal(1, new KeepDistanceGoal());
        this.goalSelector.addGoal(2, new GroundPatrolGoal(this, 0.8, this::inCyberspace));
    }

    private final class KeepDistanceGoal extends Goal {
        private Player player;
        private int repath;

        KeepDistanceGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            player = isProjection() ? quarry : level().getNearestPlayer(getX(), getY(), getZ(), 25.0, true);
            return player != null && canAttack(player);
        }

        @Override
        public boolean canContinueToUse() {
            return player.isAlive() && canAttack(player) && (isProjection() || distanceToSqr(player) <= 32 * 32);
        }

        @Override
        public void start() {
            repath = 0;
            setTarget(player);
        }

        @Override
        public void tick() {
            getLookControl().setLookAt(player, 30, 30);
            if (combat != null && combat.committedToMelee()) {
                getNavigation().stop();
                repath = 0;
                return;
            }
            if (--repath > 0) return;
            repath = adjustedTickDelay(8);
            Player nearest = isProjection() ? quarry : level().getNearestPlayer(getX(), getY(), getZ(), 25.0, true);
            if (nearest != null && canAttack(nearest)) {
                player = nearest;
            }
            if (getTarget() != player) {
                setTarget(player);
            }
            double distance = distanceToSqr(player);
            if (distance < 10 * 10) {
                var away = DefaultRandomPos.getPosAway(TechnomancerEntity.this, 10, 4, player.position());
                if (away != null && away.distanceToSqr(player.position()) > distance) {
                    getNavigation().moveTo(away.x, away.y, away.z, 1.1);
                } else {
                    getNavigation().stop();
                    getMoveControl().strafe(-0.8F, 0.3F);
                }
            } else if (distance > 18 * 18 || !getSensing().hasLineOfSight(player)) {
                getNavigation().moveTo(player, 0.9);
            } else if (combat == null || !(player instanceof ServerPlayer target) || !combat.flankIfGuarded(target)) {
                getNavigation().stop();
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            player = null;
        }
    }

    public void showCast() {
        level().broadcastEntityEvent(this, CAST_EVENT);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == CAST_EVENT) {
            finishing.stop();
            casting.start(tickCount);
            castTicks = 20;
        } else super.handleEntityEvent(id);
    }

    @Override
    public void tick() {
        if (!level().isClientSide) {
            if (isProjection() && (!physicalBody.isAlive() || !TechnomancerIncursions.isConnected(quarry, physicalBody.towerId()))) {
                if (physicalBody.isAlive() && physicalBody.projection == this) {
                    physicalBody.jackOut();
                } else discard();
                return;
            }
            if (towerId != null && tickCount % 20 == 0) {
                TechnomancerIncursions.checkTower(this);
            }
        }
        super.tick();
        if (level() instanceof ServerLevel server && isAlive() && inCyberspace() && !isNoAi()) {
            if (combat == null) {
                combat = new TechnomancerCombat(this);
            }
            combat.tick(server);
        }
        if (castTicks > 0 && --castTicks == 5) {
            casting.stop();
            finishing.start(tickCount);
        }
        if (castTicks == 0) {
            finishing.stop();
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        if (!canDropPhysicalItems()) return;
        super.dropCustomDeathLoot(level, source, recentlyHit);
        var suit = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("styleoversubstance", "netrunning_bodysuit"));
        if (suit.isEmpty()) return;
        ItemStack drop = new ItemStack(suit.get());
        var modules = (DataComponentType<ItemContainerContents>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("styleoversubstance", "garment_modifiers"));
        int count = random.nextInt(5);
        if (modules != null && count > 0) {
            var contents = new ArrayList<ItemStack>(count);
            for (int i = 0; i < count; i++) {
                contents.add(new ItemStack(ModItems.BRAINUPGRADES_RAMDECK.get()));
            }
            drop.set(modules, ItemContainerContents.fromItems(contents));
        }
        spawnAtLocation(drop);
    }
}

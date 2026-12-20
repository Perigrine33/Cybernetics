package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.attributes.ModAttributes;
import com.perigrine3.createcybernetics.common.capabilities.EntityCyberwareData;
import com.perigrine3.createcybernetics.entity.ai.goal.CyberentityFirestarterAttackGoal;
import com.perigrine3.createcybernetics.entity.ai.goal.CyberentityPneumaticCalvesJumpGoal;
import com.perigrine3.createcybernetics.entity.ai.goal.CyberentitySandevistanGoal;
import com.perigrine3.createcybernetics.item.cyberware.arm.MantisBladeItem;
import com.perigrine3.createcybernetics.item.cyberware.arm.RetractableClawsItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.EnumSet;

public class CyberpillagerEntity extends Pillager {
    private static final float CROSSBOW_SPEED = 2.4F;
    private static final double MELEE_ENTER_DISTANCE_SQUARED = 3.0D * 3.0D;
    private static final double MELEE_EXIT_DISTANCE_SQUARED = 4.0D * 4.0D;
    private static final String STOWED_CROSSBOW_TAG = "StowedCrossbow";

    private ItemStack stowedCrossbow = ItemStack.EMPTY;

    public CyberpillagerEntity(EntityType<? extends Pillager> type, Level level) {
        super(type, level);
    }

    public void copyPatrolState(Pillager original, MobSpawnType spawnType) {
        this.setPatrolLeader(original.isPatrolLeader());
        if (original.hasPatrolTarget()) {
            this.setPatrolTarget(original.getPatrolTarget());
        } else {
            this.setPatrolling(original.isPatrolLeader() || spawnType == MobSpawnType.PATROL);
        }
    }

    public void applySpawnLoadout(EntityCyberwareData cyberware) {
        if (!hasMeleeImplant(cyberware, CyberwareSlot.LARM) && !hasMeleeImplant(cyberware, CyberwareSlot.RARM)) return;

        if (getMainHandItem().getItem() instanceof CrossbowItem) {
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (getOffhandItem().getItem() instanceof CrossbowItem) {
            setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
        stowedCrossbow = ItemStack.EMPTY;
    }

    private static boolean hasMeleeImplant(EntityCyberwareData cyberware, CyberwareSlot arm) {
        InstalledCyberware[] implants = cyberware.getAll().get(arm);
        if (implants == null) return false;

        for (InstalledCyberware implant : implants) {
            if (implant == null) continue;

            var item = implant.getItem().getItem();
            if (item instanceof MantisBladeItem || item instanceof RetractableClawsItem) return true;
        }
        return false;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Pillager.createAttributes()
                .add(Attributes.MAX_HEALTH, 70.0D)
                .add(Attributes.ARMOR, 0.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 0.0D)
                .add(Attributes.OXYGEN_BONUS, 0.0D)
                .add(Attributes.JUMP_STRENGTH, 0.42D)
                .add(Attributes.ATTACK_SPEED, 4.0D)
                .add(Attributes.ATTACK_KNOCKBACK, 0.0D)
                .add(Attributes.LUCK, 0.0D)
                .add(Attributes.BLOCK_INTERACTION_RANGE, 4.5D)
                .add(Attributes.ENTITY_INTERACTION_RANGE, 3.0D)
                .add(Attributes.STEP_HEIGHT, 0.6D)
                .add(Attributes.GRAVITY, 0.08D)
                .add(Attributes.SCALE, 1.0D)
                .add(Attributes.FLYING_SPEED, 0.4D)
                .add(Attributes.BLOCK_BREAK_SPEED, 1.0D)
                .add(Attributes.SAFE_FALL_DISTANCE, 3.0D)
                .add(Attributes.BURNING_TIME, 1.0D)
                .add(Attributes.SUBMERGED_MINING_SPEED, 0.2D)
                .add(Attributes.WATER_MOVEMENT_EFFICIENCY, 0.0D)
                .add(Attributes.MINING_EFFICIENCY, 0.0D)
                .add(Attributes.SNEAKING_SPEED, 0.3D)

                .add(NeoForgeMod.SWIM_SPEED, 1.0D)

                .add(ModAttributes.XP_GAIN_MULTIPLIER, 0.0D)
                .add(ModAttributes.ORE_DROP_MULTIPLIER, 0.0D)
                .add(ModAttributes.HAGGLING, 0.0D)
                .add(ModAttributes.ARROW_INACCURACY, 0.0D)
                .add(ModAttributes.BREEDING_MULTIPLIER, 0.0D)
                .add(ModAttributes.CROP_MULTIPLIER, 0.0D)
                .add(ModAttributes.ELYTRA_SPEED, 0.0D)
                .add(ModAttributes.ELYTRA_HANDLING, 0.0D)
                .add(ModAttributes.INSOMNIA, 0.0D)
                .add(ModAttributes.ENDER_PEARL_DAMAGE, 0.0D);
    }

    @Override
    public void performRangedAttack(LivingEntity target, float distanceFactor) {
        var hand = ProjectileUtil.getWeaponHoldingHand(this, item -> item instanceof CrossbowItem);
        ItemStack stack = getItemInHand(hand);
        if (stack.getItem() instanceof CrossbowItem crossbow) {
            // Keep a little difficulty-dependent spread even for trained Cyberpillagers.
            float spread = 2.0F - 0.5F * level().getDifficulty().getId();
            crossbow.performShooting(level(), this, hand, stack, CROSSBOW_SPEED, spread, target);
        }
        onCrossbowAttackPerformed();
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new CyberentitySandevistanGoal(this) {
            private LivingEntity activationTarget;

            @Override
            public boolean canUse() {
                if (!super.canUse()) return false;

                activationTarget = getTarget();
                return true;
            }

            @Override
            public void start() {
                // Interrupting the crossbow goal clears the current target.
                if (getTarget() == null) {
                    setTarget(activationTarget);
                }
                activationTarget = null;
                super.start();
            }
        });
        this.goalSelector.addGoal(2, new PillagerMeleeGoal());

        var pneumaticJump = new CyberentityPneumaticCalvesJumpGoal(this);
        pneumaticJump.setFlags(EnumSet.of(Goal.Flag.JUMP));
        this.goalSelector.addGoal(6, pneumaticJump);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!stowedCrossbow.isEmpty()) {
            tag.put(STOWED_CROSSBOW_TAG, stowedCrossbow.save(registryAccess()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stowedCrossbow = ItemStack.parseOptional(registryAccess(), tag.getCompound(STOWED_CROSSBOW_TAG));
        restoreCrossbow();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        restoreCrossbow();
        super.dropCustomDeathLoot(level, source, recentlyHit);
    }

    private void restoreCrossbow() {
        if (stowedCrossbow.isEmpty()) return;

        if (getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, stowedCrossbow);
        } else if (getOffhandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.OFFHAND, stowedCrossbow);
        } else {
            spawnAtLocation(stowedCrossbow);
        }
        stowedCrossbow = ItemStack.EMPTY;
    }

    private final class PillagerMeleeGoal extends CyberentityFirestarterAttackGoal {
        private LivingEntity meleeTarget;

        private PillagerMeleeGoal() {
            super(CyberpillagerEntity.this, 1.0D, true);
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            if (target == null || !canAttack(target)) return false;
            if (getMainHandItem().getItem() instanceof CrossbowItem
                    && distanceToSqr(target) > MELEE_ENTER_DISTANCE_SQUARED) return false;
            if (getOffhandItem().getItem() instanceof CrossbowItem) return false;
            if (!super.canUse()) return false;

            meleeTarget = target;
            return true;
        }

        @Override
        public void start() {
            // The vanilla crossbow goal clears its target when the melee goal interrupts it.
            if (getTarget() == null) {
                setTarget(meleeTarget);
            }
            meleeTarget = null;

            if (getMainHandItem().getItem() instanceof CrossbowItem) {
                stowedCrossbow = getMainHandItem();
                setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
            super.start();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = getTarget();
            return target != null && canAttack(target)
                    && (stowedCrossbow.isEmpty() || distanceToSqr(target) <= MELEE_EXIT_DISTANCE_SQUARED)
                    && super.canContinueToUse();
        }

        @Override
        public void stop() {
            super.stop();
            restoreCrossbow();
        }
    }

    @Override
    protected ResourceKey<LootTable> getDefaultLootTable() {
        return EntityType.PILLAGER.getDefaultLootTable();
    }
}

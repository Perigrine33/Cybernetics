package com.perigrine3.createcybernetics.entity.custom;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class K1ngMimicEntity extends Monster {

    private K1ngEntity owner;

    public K1ngMimicEntity(EntityType<? extends K1ngMimicEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    void pursue(K1ngEntity owner, LivingEntity target) {
        this.owner = owner;
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(owner.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * 0.5);
        setTarget(target);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel && !isRemoved()) {
            LivingEntity target = getTarget();
            if (owner == null || !owner.isAlive() || owner.level() != level() || owner.isNoAi()
                    || !(owner.getTarget() instanceof Player)
                    || target == null || !target.isAlive() || target.level() != level() || !canAttack(target)) {
                dissolve();
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || amount <= 0 || isInvulnerableTo(source)) return false;
        dissolve();
        return true;
    }

    private void dissolve() {
        K1ngEntity.sparkCloud((ServerLevel) level(), position());
        discard();
    }
}

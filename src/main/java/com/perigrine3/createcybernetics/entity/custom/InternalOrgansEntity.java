package com.perigrine3.createcybernetics.entity.custom;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public final class InternalOrgansEntity extends Entity {
    public enum Focus { BRAIN, EYES, HEART, LUNGS, ORGANS }

    private Focus focus = Focus.BRAIN;

    public InternalOrgansEntity(EntityType<? extends InternalOrgansEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public Focus getFocus() {
        return focus;
    }

    public void setFocus(Focus focus) {
        this.focus = focus;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}

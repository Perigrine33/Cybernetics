package com.perigrine3.createcybernetics.entity.projectile;

import com.perigrine3.createcybernetics.entity.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class MacroprogramArrow extends AbstractArrow {

    private static final EntityDataAccessor<Integer> COLOR =
            SynchedEntityData.defineId(MacroprogramArrow.class, EntityDataSerializers.INT);

    public MacroprogramArrow(EntityType<? extends MacroprogramArrow> type, Level level) {
        super(type, level);
    }

    public MacroprogramArrow(Level level, LivingEntity owner, ItemStack weapon, ItemStack ammo, int color) {
        super(ModEntities.MACROPROGRAM_ARROW.get(), owner, level, ammo, weapon);
        entityData.set(COLOR, color);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COLOR, 0xFFFFFF);
    }

    public int getColor() {
        return entityData.get(COLOR);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Color", getColor());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Color")) {
            entityData.set(COLOR, tag.getInt("Color"));
        }
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!(level() instanceof ServerLevel level)) return;

        int color = getColor();
        Vector3f rgb = new Vector3f((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F);
        DustParticleOptions dust = new DustParticleOptions(rgb, 0.9F);
        Vec3 origin = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.08));
        for (int i = 0; i < 10; i++) {
            double driftX = (random.nextDouble() - 0.5) * 0.4;
            double driftY = 0.45 + random.nextDouble() * 0.25;
            double driftZ = (random.nextDouble() - 0.5) * 0.4;
            level.sendParticles(dust, origin.x, origin.y, origin.z, 0, driftX, driftY, driftZ, 1.0);
        }
        discard();
    }
}

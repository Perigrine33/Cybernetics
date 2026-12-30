package com.perigrine3.createcybernetics.expansion.clone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable snapshot record representing one clone body owned by a player.
 * All mutable {@link CompoundTag} fields are defensively copied on construction and access.
 */
public record CloneBodyRecord(
        UUID bodyId,
        String customName,
        ResourceKey<Level> dimension,
        @Nullable BlockPos capsulePos,
        CompoundTag cyberwareNbt,
        CompoundTag expansionStateNbt,
        float health,
        int foodLevel,
        float saturation,
        CloneBodyStatus status,
        int growthProgress,
        long timestamp
) {

    public static final int MIN_GROWTH = 0;
    public static final int MAX_GROWTH = 100;
    public static final int MAX_FOOD_LEVEL = 20;
    public static final int MAX_NAME_LENGTH = 64;

    private static final String TAG_BODY_ID = "BodyId";
    private static final String TAG_CUSTOM_NAME = "CustomName";
    private static final String TAG_DIMENSION = "Dimension";
    private static final String TAG_CAPSULE_POS = "CapsulePos";
    private static final String TAG_CYBERWARE_NBT = "CyberwareNbt";
    private static final String TAG_EXPANSION_STATE_NBT = "ExpansionStateNbt";
    private static final String TAG_HEALTH = "Health";
    private static final String TAG_FOOD_LEVEL = "FoodLevel";
    private static final String TAG_SATURATION = "Saturation";
    private static final String TAG_STATUS = "Status";
    private static final String TAG_GROWTH_PROGRESS = "GrowthProgress";
    private static final String TAG_TIMESTAMP = "Timestamp";

    public CloneBodyRecord {
        Objects.requireNonNull(bodyId, "bodyId");
        customName = sanitizeName(customName);
        dimension = (dimension == null) ? Level.OVERWORLD : dimension;
        capsulePos = (capsulePos == null) ? null : capsulePos.immutable();
        cyberwareNbt = (cyberwareNbt == null) ? new CompoundTag() : cyberwareNbt.copy();
        expansionStateNbt = (expansionStateNbt == null) ? new CompoundTag() : expansionStateNbt.copy();
        health = Float.isFinite(health) ? Math.max(0.0F, health) : 0.0F;
        foodLevel = Mth.clamp(foodLevel, 0, MAX_FOOD_LEVEL);
        saturation = Float.isFinite(saturation) ? Math.max(0.0F, saturation) : 0.0F;
        status = (status == null) ? CloneBodyStatus.GROWING : status;
        growthProgress = Mth.clamp(growthProgress, MIN_GROWTH, MAX_GROWTH);
    }

    @Override
    public CompoundTag cyberwareNbt() {
        return this.cyberwareNbt.copy();
    }

    @Override
    public CompoundTag expansionStateNbt() {
        return this.expansionStateNbt.copy();
    }

    public boolean hasCapsulePos() {
        return this.capsulePos != null;
    }

    public CloneBodyRecord withStatus(CloneBodyStatus newStatus) {
        return new CloneBodyRecord(
                this.bodyId,
                this.customName,
                this.dimension,
                this.capsulePos,
                this.cyberwareNbt,
                this.expansionStateNbt,
                this.health,
                this.foodLevel,
                this.saturation,
                newStatus,
                this.growthProgress,
                this.timestamp
        );
    }

    public CloneBodyRecord withStatusAndTimestamp(CloneBodyStatus newStatus, long newTimestamp) {
        return new CloneBodyRecord(
                this.bodyId,
                this.customName,
                this.dimension,
                this.capsulePos,
                this.cyberwareNbt,
                this.expansionStateNbt,
                this.health,
                this.foodLevel,
                this.saturation,
                newStatus,
                this.growthProgress,
                newTimestamp
        );
    }

    public CloneBodyRecord withGrowthProgress(int newProgress, boolean markReadyAtHundred) {
        int clamped = Mth.clamp(newProgress, MIN_GROWTH, MAX_GROWTH);
        CloneBodyStatus nextStatus = this.status;
        if (markReadyAtHundred && clamped >= MAX_GROWTH && this.status == CloneBodyStatus.GROWING) {
            nextStatus = CloneBodyStatus.READY;
        }
        return new CloneBodyRecord(
                this.bodyId,
                this.customName,
                this.dimension,
                this.capsulePos,
                this.cyberwareNbt,
                this.expansionStateNbt,
                this.health,
                this.foodLevel,
                this.saturation,
                nextStatus,
                clamped,
                this.timestamp
        );
    }

    public CloneBodyRecord withCustomName(String newName) {
        return new CloneBodyRecord(
                this.bodyId,
                newName,
                this.dimension,
                this.capsulePos,
                this.cyberwareNbt,
                this.expansionStateNbt,
                this.health,
                this.foodLevel,
                this.saturation,
                this.status,
                this.growthProgress,
                this.timestamp
        );
    }

    public CloneBodyRecord withLocation(ResourceKey<Level> newDimension, @Nullable BlockPos newCapsulePos) {
        return new CloneBodyRecord(
                this.bodyId,
                this.customName,
                newDimension,
                newCapsulePos,
                this.cyberwareNbt,
                this.expansionStateNbt,
                this.health,
                this.foodLevel,
                this.saturation,
                this.status,
                this.growthProgress,
                this.timestamp
        );
    }

    public CloneBodyRecord withSnapshot(
            CompoundTag newCyberwareNbt,
            CompoundTag newExpansionStateNbt,
            float newHealth,
            int newFoodLevel,
            float newSaturation,
            long newTimestamp
    ) {
        return new CloneBodyRecord(
                this.bodyId,
                this.customName,
                this.dimension,
                this.capsulePos,
                newCyberwareNbt,
                newExpansionStateNbt,
                newHealth,
                newFoodLevel,
                newSaturation,
                this.status,
                this.growthProgress,
                newTimestamp
        );
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID(TAG_BODY_ID, this.bodyId);
        tag.putString(TAG_CUSTOM_NAME, this.customName);
        tag.putString(TAG_DIMENSION, this.dimension.location().toString());
        if (this.capsulePos != null) {
            tag.putLong(TAG_CAPSULE_POS, this.capsulePos.asLong());
        }
        tag.put(TAG_CYBERWARE_NBT, this.cyberwareNbt.copy());
        tag.put(TAG_EXPANSION_STATE_NBT, this.expansionStateNbt.copy());
        tag.putFloat(TAG_HEALTH, this.health);
        tag.putInt(TAG_FOOD_LEVEL, this.foodLevel);
        tag.putFloat(TAG_SATURATION, this.saturation);
        tag.putString(TAG_STATUS, this.status.serializedName());
        tag.putInt(TAG_GROWTH_PROGRESS, this.growthProgress);
        tag.putLong(TAG_TIMESTAMP, this.timestamp);
        return tag;
    }

    public static @Nullable CloneBodyRecord load(@Nullable CompoundTag tag) {
        if (tag == null || !tag.hasUUID(TAG_BODY_ID)) {
            return null;
        }
        UUID bodyId = tag.getUUID(TAG_BODY_ID);
        String customName = tag.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING) ? tag.getString(TAG_CUSTOM_NAME) : "Clone";

        ResourceKey<Level> dimension = Level.OVERWORLD;
        if (tag.contains(TAG_DIMENSION, Tag.TAG_STRING)) {
            ResourceLocation parsed = ResourceLocation.tryParse(tag.getString(TAG_DIMENSION));
            if (parsed != null) {
                dimension = ResourceKey.create(Registries.DIMENSION, parsed);
            }
        }

        BlockPos capsulePos = tag.contains(TAG_CAPSULE_POS, Tag.TAG_LONG)
                ? BlockPos.of(tag.getLong(TAG_CAPSULE_POS))
                : null;

        CompoundTag cyberwareNbt = tag.contains(TAG_CYBERWARE_NBT, Tag.TAG_COMPOUND)
                ? tag.getCompound(TAG_CYBERWARE_NBT)
                : new CompoundTag();

        CompoundTag expansionStateNbt = tag.contains(TAG_EXPANSION_STATE_NBT, Tag.TAG_COMPOUND)
                ? tag.getCompound(TAG_EXPANSION_STATE_NBT)
                : new CompoundTag();

        float health = tag.contains(TAG_HEALTH, Tag.TAG_FLOAT) ? tag.getFloat(TAG_HEALTH) : 20.0F;
        int foodLevel = tag.contains(TAG_FOOD_LEVEL, Tag.TAG_INT) ? tag.getInt(TAG_FOOD_LEVEL) : MAX_FOOD_LEVEL;
        float saturation = tag.contains(TAG_SATURATION, Tag.TAG_FLOAT) ? tag.getFloat(TAG_SATURATION) : 5.0F;

        CloneBodyStatus status = CloneBodyStatus.fromName(
                tag.contains(TAG_STATUS, Tag.TAG_STRING) ? tag.getString(TAG_STATUS) : null,
                CloneBodyStatus.GROWING
        );

        int growthProgress = tag.contains(TAG_GROWTH_PROGRESS, Tag.TAG_INT)
                ? tag.getInt(TAG_GROWTH_PROGRESS)
                : (status == CloneBodyStatus.READY || status == CloneBodyStatus.ACTIVE ? MAX_GROWTH : MIN_GROWTH);

        long timestamp = tag.contains(TAG_TIMESTAMP, Tag.TAG_LONG) ? tag.getLong(TAG_TIMESTAMP) : 0L;

        return new CloneBodyRecord(
                bodyId,
                customName,
                dimension,
                capsulePos,
                cyberwareNbt,
                expansionStateNbt,
                health,
                foodLevel,
                saturation,
                status,
                growthProgress,
                timestamp
        );
    }

    private static String sanitizeName(@Nullable String name) {
        if (name == null || name.isBlank()) {
            return "Clone";
        }
        String trimmed = name.trim();
        return trimmed.length() > MAX_NAME_LENGTH ? trimmed.substring(0, MAX_NAME_LENGTH) : trimmed;
    }
}

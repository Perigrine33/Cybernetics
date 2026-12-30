package com.perigrine3.createcybernetics.expansion.state;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;

/**
 * Per-player expansion state attached via {@link ExpansionAttachments}.
 * Tracks overheat, lockout state, ability cooldowns, thermal optics toggle, and stored distiller potion.
 */
public class ExpansionPlayerState {

    public static final float MIN_OVERHEAT = 0.0F;
    public static final float MAX_OVERHEAT = 100.0F;

    private static final float DIRTY_EPSILON = 1.0E-4F;

    private static final String NBT_OVERHEAT = "Overheat";
    private static final String NBT_LOCKED_OUT = "OverheatLockedOut";
    private static final String NBT_COOLDOWNS = "Cooldowns";
    private static final String NBT_THERMAL_ACTIVE = "ThermalVisionActive";
    private static final String NBT_STORED_POTION = "StoredPotion";

    private float overheat = MIN_OVERHEAT;
    private boolean overheatLockedOut = false;
    private final EnumMap<ExpansionAbility, Integer> cooldowns = new EnumMap<>(ExpansionAbility.class);
    private boolean thermalVisionActive = false;
    private ItemStack storedPotion = ItemStack.EMPTY;
    private boolean dirty = false;
    private long lastSyncGameTime = Long.MIN_VALUE;

    public float getOverheat() {
        return this.overheat;
    }

    public void setOverheat(float value) {
        float sanitized = Float.isFinite(value) ? value : MIN_OVERHEAT;
        float clamped = Mth.clamp(sanitized, MIN_OVERHEAT, MAX_OVERHEAT);
        if (Math.abs(clamped - this.overheat) > DIRTY_EPSILON) {
            this.overheat = clamped;
            markDirty();
        }
    }

    public void addOverheat(float delta) {
        if (!Float.isFinite(delta) || delta <= 0.0F) {
            return;
        }
        setOverheat(this.overheat + delta);
    }

    public void coolOverheat(float delta) {
        if (!Float.isFinite(delta) || delta <= 0.0F) {
            return;
        }
        setOverheat(this.overheat - delta);
    }

    public boolean isOverheatLockedOut() {
        return this.overheatLockedOut;
    }

    public void setOverheatLockedOut(boolean locked) {
        if (this.overheatLockedOut != locked) {
            this.overheatLockedOut = locked;
            markDirty();
        }
    }

    public int getCooldown(ExpansionAbility ability) {
        if (ability == null) {
            return 0;
        }
        return this.cooldowns.getOrDefault(ability, 0);
    }

    public void setCooldown(ExpansionAbility ability, int ticks) {
        if (ability == null) {
            return;
        }
        int clamped = Math.max(0, ticks);
        int previous = this.cooldowns.getOrDefault(ability, 0);
        if (previous != clamped) {
            if (clamped == 0) {
                this.cooldowns.remove(ability);
            } else {
                this.cooldowns.put(ability, clamped);
            }
            markDirty();
        }
    }

    public boolean isOnCooldown(ExpansionAbility ability) {
        return getCooldown(ability) > 0;
    }

    /**
     * Decrements all active ability cooldowns by one tick.
     *
     * @return {@code true} if any cooldown reached zero on this tick
     */
    public boolean tickCooldowns() {
        boolean reachedZero = false;
        for (ExpansionAbility ability : ExpansionAbility.values()) {
            int current = this.cooldowns.getOrDefault(ability, 0);
            if (current <= 0) {
                continue;
            }
            int next = current - 1;
            if (next <= 0) {
                this.cooldowns.remove(ability);
                markDirty();
                reachedZero = true;
            } else {
                this.cooldowns.put(ability, next);
            }
        }
        return reachedZero;
    }

    public boolean isThermalVisionActive() {
        return this.thermalVisionActive;
    }

    public void setThermalVisionActive(boolean active) {
        if (this.thermalVisionActive != active) {
            this.thermalVisionActive = active;
            markDirty();
        }
    }

    public boolean toggleThermalVision() {
        setThermalVisionActive(!this.thermalVisionActive);
        return this.thermalVisionActive;
    }

    public ItemStack getStoredPotion() {
        return this.storedPotion.isEmpty() ? ItemStack.EMPTY : this.storedPotion.copy();
    }

    public void setStoredPotion(ItemStack stack) {
        ItemStack normalized = (stack == null || stack.isEmpty()) ? ItemStack.EMPTY : stack.copy();
        boolean unchanged = (this.storedPotion.isEmpty() && normalized.isEmpty())
                || (!this.storedPotion.isEmpty() && !normalized.isEmpty() && ItemStack.matches(this.storedPotion, normalized));
        if (!unchanged) {
            this.storedPotion = normalized;
            markDirty();
        }
    }

    public void clearStoredPotion() {
        setStoredPotion(ItemStack.EMPTY);
    }

    public boolean hasStoredPotion() {
        return !this.storedPotion.isEmpty();
    }

    public boolean isDirty() {
        return this.dirty;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public void clearDirty() {
        this.dirty = false;
    }

    public long getLastSyncGameTime() {
        return this.lastSyncGameTime;
    }

    public void markSynced(long gameTime) {
        this.lastSyncGameTime = gameTime;
    }

    /**
     * Clears transient runtime state (overheat, lockout, thermal optics, cooldowns)
     * while preserving {@link #storedPotion}.
     */
    public void resetVolatileState() {
        setOverheat(MIN_OVERHEAT);
        setOverheatLockedOut(false);
        setThermalVisionActive(false);
        if (!this.cooldowns.isEmpty()) {
            this.cooldowns.clear();
            markDirty();
        }
    }

    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat(NBT_OVERHEAT, this.overheat);
        tag.putBoolean(NBT_LOCKED_OUT, this.overheatLockedOut);
        tag.putBoolean(NBT_THERMAL_ACTIVE, this.thermalVisionActive);

        CompoundTag cooldownTag = new CompoundTag();
        for (ExpansionAbility ability : ExpansionAbility.values()) {
            int remaining = this.cooldowns.getOrDefault(ability, 0);
            if (remaining > 0) {
                cooldownTag.putInt(ability.id(), remaining);
            }
        }
        tag.put(NBT_COOLDOWNS, cooldownTag);

        if (!this.storedPotion.isEmpty()) {
            tag.put(NBT_STORED_POTION, this.storedPotion.saveOptional(provider));
        }
        return tag;
    }

    public void deserializeNBT(CompoundTag tag, HolderLookup.Provider provider) {
        if (tag == null) {
            return;
        }
        float rawHeat = tag.getFloat(NBT_OVERHEAT);
        this.overheat = Float.isFinite(rawHeat) ? Mth.clamp(rawHeat, MIN_OVERHEAT, MAX_OVERHEAT) : MIN_OVERHEAT;
        this.overheatLockedOut = tag.getBoolean(NBT_LOCKED_OUT);
        this.thermalVisionActive = tag.getBoolean(NBT_THERMAL_ACTIVE);

        this.cooldowns.clear();
        if (tag.contains(NBT_COOLDOWNS, Tag.TAG_COMPOUND)) {
            CompoundTag cooldownTag = tag.getCompound(NBT_COOLDOWNS);
            for (ExpansionAbility ability : ExpansionAbility.values()) {
                int remaining = Math.max(0, cooldownTag.getInt(ability.id()));
                if (remaining > 0) {
                    this.cooldowns.put(ability, remaining);
                }
            }
        }

        if (tag.contains(NBT_STORED_POTION, Tag.TAG_COMPOUND)) {
            this.storedPotion = ItemStack.parseOptional(provider, tag.getCompound(NBT_STORED_POTION));
        } else {
            this.storedPotion = ItemStack.EMPTY;
        }
        this.dirty = false;
    }

    public void copyFrom(ExpansionPlayerState other, boolean includeVolatile) {
        if (other == null) {
            return;
        }
        this.storedPotion = other.getStoredPotion();
        if (includeVolatile) {
            this.overheat = other.overheat;
            this.overheatLockedOut = other.overheatLockedOut;
            this.thermalVisionActive = other.thermalVisionActive;
            this.cooldowns.clear();
            this.cooldowns.putAll(other.cooldowns);
        } else {
            this.overheat = MIN_OVERHEAT;
            this.overheatLockedOut = false;
            this.thermalVisionActive = false;
            this.cooldowns.clear();
        }
        markDirty();
    }
}

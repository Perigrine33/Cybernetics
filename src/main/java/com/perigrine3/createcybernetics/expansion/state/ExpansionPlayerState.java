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
    private static final String NBT_ADRENALINE_ACTIVE = "AdrenalineActiveTicks";
    private static final String NBT_ADRENALINE_COOLDOWN = "AdrenalineCooldownTicks";
    private static final String NBT_DEFIB_COOLDOWN = "DefibCooldownTicks";
    private static final String NBT_PNEUMATIC_ACTIVE = "PneumaticActiveTicks";
    private static final String NBT_SONAR_ACTIVE = "SonarActiveTicks";

    private float overheat = MIN_OVERHEAT;
    private boolean overheatLockedOut = false;
    private final EnumMap<ExpansionAbility, Integer> cooldowns = new EnumMap<>(ExpansionAbility.class);
    private boolean thermalVisionActive = false;
    private ItemStack storedPotion = ItemStack.EMPTY;
    private int adrenalineActiveTicks = 0;
    private int adrenalineCooldownTicks = 0;
    private int defibCooldownTicks = 0;
    private int pneumaticActiveTicks = 0;
    private int sonarActiveTicks = 0;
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
        if (this.adrenalineActiveTicks > 0 && --this.adrenalineActiveTicks == 0) {
            markDirty();
            reachedZero = true;
        }
        if (this.adrenalineCooldownTicks > 0 && --this.adrenalineCooldownTicks == 0) {
            markDirty();
            reachedZero = true;
        }
        if (this.defibCooldownTicks > 0 && --this.defibCooldownTicks == 0) {
            markDirty();
            reachedZero = true;
        }
        if (this.pneumaticActiveTicks > 0 && --this.pneumaticActiveTicks == 0) {
            markDirty();
            reachedZero = true;
        }
        if (this.sonarActiveTicks > 0 && --this.sonarActiveTicks == 0) {
            markDirty();
            reachedZero = true;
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

    public int getAdrenalineActiveTicks() {
        return this.adrenalineActiveTicks;
    }

    public void setAdrenalineActiveTicks(int ticks) {
        int clamped = Math.max(0, ticks);
        if (this.adrenalineActiveTicks != clamped) {
            this.adrenalineActiveTicks = clamped;
            markDirty();
        }
    }

    public int getAdrenalineCooldownTicks() {
        return this.adrenalineCooldownTicks;
    }

    public void setAdrenalineCooldownTicks(int ticks) {
        int clamped = Math.max(0, ticks);
        if (this.adrenalineCooldownTicks != clamped) {
            this.adrenalineCooldownTicks = clamped;
            markDirty();
        }
    }

    public int getDefibCooldownTicks() {
        return this.defibCooldownTicks;
    }

    public void setDefibCooldownTicks(int ticks) {
        int clamped = Math.max(0, ticks);
        if (this.defibCooldownTicks != clamped) {
            this.defibCooldownTicks = clamped;
            markDirty();
        }
    }

    public int getPneumaticActiveTicks() {
        return this.pneumaticActiveTicks;
    }

    public void setPneumaticActiveTicks(int ticks) {
        int clamped = Math.max(0, ticks);
        if (this.pneumaticActiveTicks != clamped) {
            this.pneumaticActiveTicks = clamped;
            markDirty();
        }
    }

    public int getSonarActiveTicks() {
        return this.sonarActiveTicks;
    }

    public void setSonarActiveTicks(int ticks) {
        int clamped = Math.max(0, ticks);
        if (this.sonarActiveTicks != clamped) {
            this.sonarActiveTicks = clamped;
            markDirty();
        }
    }

    public void resetAllCooldowns() {
        boolean changed = !this.cooldowns.isEmpty()
                || this.adrenalineActiveTicks > 0
                || this.adrenalineCooldownTicks > 0
                || this.defibCooldownTicks > 0
                || this.pneumaticActiveTicks > 0
                || this.sonarActiveTicks > 0;
        this.cooldowns.clear();
        this.adrenalineActiveTicks = 0;
        this.adrenalineCooldownTicks = 0;
        this.defibCooldownTicks = 0;
        this.pneumaticActiveTicks = 0;
        this.sonarActiveTicks = 0;
        if (changed) {
            markDirty();
        }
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
        resetAllCooldowns();
    }

    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat(NBT_OVERHEAT, this.overheat);
        tag.putBoolean(NBT_LOCKED_OUT, this.overheatLockedOut);
        tag.putBoolean(NBT_THERMAL_ACTIVE, this.thermalVisionActive);
        tag.putInt(NBT_ADRENALINE_ACTIVE, this.adrenalineActiveTicks);
        tag.putInt(NBT_ADRENALINE_COOLDOWN, this.adrenalineCooldownTicks);
        tag.putInt(NBT_DEFIB_COOLDOWN, this.defibCooldownTicks);
        tag.putInt(NBT_PNEUMATIC_ACTIVE, this.pneumaticActiveTicks);
        tag.putInt(NBT_SONAR_ACTIVE, this.sonarActiveTicks);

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
        this.adrenalineActiveTicks = Math.max(0, tag.getInt(NBT_ADRENALINE_ACTIVE));
        this.adrenalineCooldownTicks = Math.max(0, tag.getInt(NBT_ADRENALINE_COOLDOWN));
        this.defibCooldownTicks = Math.max(0, tag.getInt(NBT_DEFIB_COOLDOWN));
        this.pneumaticActiveTicks = Math.max(0, tag.getInt(NBT_PNEUMATIC_ACTIVE));
        this.sonarActiveTicks = Math.max(0, tag.getInt(NBT_SONAR_ACTIVE));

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
            this.adrenalineActiveTicks = other.adrenalineActiveTicks;
            this.adrenalineCooldownTicks = other.adrenalineCooldownTicks;
            this.defibCooldownTicks = other.defibCooldownTicks;
            this.pneumaticActiveTicks = other.pneumaticActiveTicks;
            this.sonarActiveTicks = other.sonarActiveTicks;
            this.cooldowns.clear();
            this.cooldowns.putAll(other.cooldowns);
        } else {
            this.overheat = MIN_OVERHEAT;
            this.overheatLockedOut = false;
            this.thermalVisionActive = false;
            this.adrenalineActiveTicks = 0;
            this.adrenalineCooldownTicks = 0;
            this.defibCooldownTicks = 0;
            this.pneumaticActiveTicks = 0;
            this.sonarActiveTicks = 0;
            this.cooldowns.clear();
        }
        markDirty();
    }
}

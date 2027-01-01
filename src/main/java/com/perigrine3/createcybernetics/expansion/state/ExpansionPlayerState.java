package com.perigrine3.createcybernetics.expansion.state;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;

/**
 * Per-player expansion state attached via {@link ExpansionAttachments}.
 * Tracks overheat, lockout state, ability cooldowns, thermal optics toggle, stored distiller potion,
 * Heavy Legs 9-slot cargo compartment, and Heavy Chrome HUD warning flags.
 */
public class ExpansionPlayerState {

    public static final float MIN_OVERHEAT = 0.0F;
    public static final float MAX_OVERHEAT = 100.0F;
    public static final int CARGO_SIZE = 9;

    // Bitmask flags for Heavy Chrome status warnings synced to client HUD.
    public static final int FLAG_BRAIN_FILTER_OFFLINE = 1 << 0;
    public static final int FLAG_HYDRAULIC_OFFLINE = 1 << 1;
    public static final int FLAG_HYDRAULIC_BLOCKED_BY_SKIN = 1 << 2;
    public static final int FLAG_HAS_HEAVY_LEGS = 1 << 3;

    private static final float DIRTY_EPSILON = 1.0E-4F;
    private static final ExpansionAbility[] ALL_ABILITIES = ExpansionAbility.values();

    private static final String NBT_OVERHEAT = "Overheat";
    private static final String NBT_LOCKED_OUT = "OverheatLockedOut";
    private static final String NBT_COOLDOWNS = "Cooldowns";
    private static final String NBT_THERMAL_ACTIVE = "ThermalVisionActive";
    private static final String NBT_STORED_POTION = "StoredPotion";
    private static final String NBT_DEFIB_COOLDOWN = "DefibCooldownTicks";
    private static final String NBT_PNEUMATIC_ACTIVE = "PneumaticActiveTicks";
    private static final String NBT_SONAR_ACTIVE = "SonarActiveTicks";
    private static final String NBT_HEAVY_LEGS_CARGO = "HeavyLegsCargo";
    private static final String NBT_CARGO_SLOT = "Slot";
    private static final String NBT_CARGO_ITEM = "Item";
    private static final String NBT_HEAVY_CHROME_FLAGS = "HeavyChromeFlags";

    private float overheat = MIN_OVERHEAT;
    private boolean overheatLockedOut = false;
    private final EnumMap<ExpansionAbility, Integer> cooldowns = new EnumMap<>(ExpansionAbility.class);
    private boolean thermalVisionActive = false;
    private ItemStack storedPotion = ItemStack.EMPTY;
    private int defibCooldownTicks = 0;
    private int pneumaticActiveTicks = 0;
    private int sonarActiveTicks = 0;
    private final ItemStack[] heavyLegsCargo = createEmptyCargo();
    private int heavyChromeFlags = 0;
    private boolean dirty = false;
    private long lastSyncGameTime = Long.MIN_VALUE;

    private static ItemStack[] createEmptyCargo() {
        ItemStack[] arr = new ItemStack[CARGO_SIZE];
        Arrays.fill(arr, ItemStack.EMPTY);
        return arr;
    }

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
        if (!this.cooldowns.isEmpty()) {
            for (ExpansionAbility ability : ALL_ABILITIES) {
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

    // ---- Heavy Legs 9-slot cargo ----

    public ItemStack getCargoStack(int slot) {
        if (slot < 0 || slot >= CARGO_SIZE) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = this.heavyLegsCargo[slot];
        return (stack == null || stack.isEmpty()) ? ItemStack.EMPTY : stack;
    }

    public void setCargoStack(int slot, ItemStack stack) {
        if (slot < 0 || slot >= CARGO_SIZE) {
            return;
        }
        ItemStack normalized = (stack == null || stack.isEmpty()) ? ItemStack.EMPTY : stack;
        ItemStack prev = this.heavyLegsCargo[slot];
        boolean unchanged = (prev.isEmpty() && normalized.isEmpty())
                || (!prev.isEmpty() && !normalized.isEmpty() && ItemStack.matches(prev, normalized));
        this.heavyLegsCargo[slot] = normalized;
        if (!unchanged) {
            markDirty();
        }
    }

    public boolean hasAnyCargo() {
        for (int i = 0; i < CARGO_SIZE; i++) {
            ItemStack st = this.heavyLegsCargo[i];
            if (st != null && !st.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public List<ItemStack> copyCargoItems() {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < CARGO_SIZE; i++) {
            ItemStack st = this.heavyLegsCargo[i];
            if (st != null && !st.isEmpty()) {
                out.add(st.copy());
            }
        }
        return out;
    }

    public List<ItemStack> drainCargo() {
        List<ItemStack> out = new ArrayList<>();
        boolean changed = false;
        for (int i = 0; i < CARGO_SIZE; i++) {
            ItemStack st = this.heavyLegsCargo[i];
            if (st != null && !st.isEmpty()) {
                out.add(st.copy());
                this.heavyLegsCargo[i] = ItemStack.EMPTY;
                changed = true;
            }
        }
        if (changed) {
            markDirty();
        }
        return out;
    }

    public void clearCargo() {
        boolean changed = false;
        for (int i = 0; i < CARGO_SIZE; i++) {
            if (this.heavyLegsCargo[i] != null && !this.heavyLegsCargo[i].isEmpty()) {
                this.heavyLegsCargo[i] = ItemStack.EMPTY;
                changed = true;
            }
        }
        if (changed) {
            markDirty();
        }
    }

    /**
     * Reads any non-empty Heavy Legs cargo stacks directly from a serialized {@code expansionStateNbt}
     * compound (e.g. when a Cloning Capsule holding an inactive body is destroyed).
     */
    public static List<ItemStack> readCargoFromNbt(CompoundTag tag, HolderLookup.Provider provider) {
        if (tag == null || !tag.contains(NBT_HEAVY_LEGS_CARGO, Tag.TAG_LIST)) {
            return List.of();
        }
        List<ItemStack> result = new ArrayList<>();
        ListTag list = tag.getList(NBT_HEAVY_LEGS_CARGO, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int slot = entry.getInt(NBT_CARGO_SLOT);
            if (slot < 0 || slot >= CARGO_SIZE) {
                continue;
            }
            if (entry.contains(NBT_CARGO_ITEM, Tag.TAG_COMPOUND)) {
                ItemStack parsed = ItemStack.parseOptional(provider, entry.getCompound(NBT_CARGO_ITEM));
                if (!parsed.isEmpty()) {
                    result.add(parsed);
                }
            }
        }
        return result;
    }

    // ---- Heavy Chrome status flags ----

    public int getHeavyChromeFlags() {
        return this.heavyChromeFlags;
    }

    public void setHeavyChromeFlags(int flags) {
        if (this.heavyChromeFlags != flags) {
            this.heavyChromeFlags = flags;
            markDirty();
        }
    }

    public boolean isBrainFilterOffline() {
        return (this.heavyChromeFlags & FLAG_BRAIN_FILTER_OFFLINE) != 0;
    }

    public boolean isHydraulicOffline() {
        return (this.heavyChromeFlags & FLAG_HYDRAULIC_OFFLINE) != 0;
    }

    public boolean isHydraulicBlockedBySkin() {
        return (this.heavyChromeFlags & FLAG_HYDRAULIC_BLOCKED_BY_SKIN) != 0;
    }

    public boolean hasHeavyLegsFlag() {
        return (this.heavyChromeFlags & FLAG_HAS_HEAVY_LEGS) != 0;
    }

    public void resetAllCooldowns() {
        boolean changed = !this.cooldowns.isEmpty()
                || this.defibCooldownTicks > 0
                || this.pneumaticActiveTicks > 0
                || this.sonarActiveTicks > 0;
        this.cooldowns.clear();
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
     * Clears transient runtime state (overheat, lockout, thermal optics, cooldowns, warning flags)
     * while preserving {@link #storedPotion} and {@link #heavyLegsCargo}.
     */
    public void resetVolatileState() {
        setOverheat(MIN_OVERHEAT);
        setOverheatLockedOut(false);
        setThermalVisionActive(false);
        setHeavyChromeFlags(0);
        resetAllCooldowns();
    }

    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat(NBT_OVERHEAT, this.overheat);
        tag.putBoolean(NBT_LOCKED_OUT, this.overheatLockedOut);
        tag.putBoolean(NBT_THERMAL_ACTIVE, this.thermalVisionActive);
        tag.putInt(NBT_DEFIB_COOLDOWN, this.defibCooldownTicks);
        tag.putInt(NBT_PNEUMATIC_ACTIVE, this.pneumaticActiveTicks);
        tag.putInt(NBT_SONAR_ACTIVE, this.sonarActiveTicks);
        tag.putInt(NBT_HEAVY_CHROME_FLAGS, this.heavyChromeFlags);

        CompoundTag cooldownTag = new CompoundTag();
        if (!this.cooldowns.isEmpty()) {
            for (ExpansionAbility ability : ALL_ABILITIES) {
                int remaining = this.cooldowns.getOrDefault(ability, 0);
                if (remaining > 0) {
                    cooldownTag.putInt(ability.id(), remaining);
                }
            }
        }
        tag.put(NBT_COOLDOWNS, cooldownTag);

        if (!this.storedPotion.isEmpty()) {
            tag.put(NBT_STORED_POTION, this.storedPotion.saveOptional(provider));
        }

        ListTag cargoList = new ListTag();
        for (int i = 0; i < CARGO_SIZE; i++) {
            ItemStack st = this.heavyLegsCargo[i];
            if (st != null && !st.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte(NBT_CARGO_SLOT, (byte) i);
                entry.put(NBT_CARGO_ITEM, st.saveOptional(provider));
                cargoList.add(entry);
            }
        }
        if (!cargoList.isEmpty()) {
            tag.put(NBT_HEAVY_LEGS_CARGO, cargoList);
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
        // Legacy AdrenalineActiveTicks / AdrenalineCooldownTicks keys are intentionally ignored for backwards safety.
        this.defibCooldownTicks = Math.max(0, tag.getInt(NBT_DEFIB_COOLDOWN));
        this.pneumaticActiveTicks = Math.max(0, tag.getInt(NBT_PNEUMATIC_ACTIVE));
        this.sonarActiveTicks = Math.max(0, tag.getInt(NBT_SONAR_ACTIVE));
        this.heavyChromeFlags = tag.getInt(NBT_HEAVY_CHROME_FLAGS);

        this.cooldowns.clear();
        if (tag.contains(NBT_COOLDOWNS, Tag.TAG_COMPOUND)) {
            CompoundTag cooldownTag = tag.getCompound(NBT_COOLDOWNS);
            for (ExpansionAbility ability : ALL_ABILITIES) {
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

        Arrays.fill(this.heavyLegsCargo, ItemStack.EMPTY);
        if (tag.contains(NBT_HEAVY_LEGS_CARGO, Tag.TAG_LIST)) {
            ListTag cargoList = tag.getList(NBT_HEAVY_LEGS_CARGO, Tag.TAG_COMPOUND);
            for (int i = 0; i < cargoList.size(); i++) {
                CompoundTag entry = cargoList.getCompound(i);
                int slot = entry.getInt(NBT_CARGO_SLOT);
                if (slot < 0 || slot >= CARGO_SIZE) {
                    continue;
                }
                if (entry.contains(NBT_CARGO_ITEM, Tag.TAG_COMPOUND)) {
                    this.heavyLegsCargo[slot] = ItemStack.parseOptional(provider, entry.getCompound(NBT_CARGO_ITEM));
                }
            }
        }

        this.dirty = false;
    }

    public void copyFrom(ExpansionPlayerState other, boolean includeVolatile) {
        if (other == null) {
            return;
        }
        this.storedPotion = other.getStoredPotion();
        // Always deep-copy cargo slots (death handler clears cargo beforehand when body resets).
        for (int i = 0; i < CARGO_SIZE; i++) {
            ItemStack st = other.heavyLegsCargo[i];
            this.heavyLegsCargo[i] = (st == null || st.isEmpty()) ? ItemStack.EMPTY : st.copy();
        }
        if (includeVolatile) {
            this.overheat = other.overheat;
            this.overheatLockedOut = other.overheatLockedOut;
            this.thermalVisionActive = other.thermalVisionActive;
            this.defibCooldownTicks = other.defibCooldownTicks;
            this.pneumaticActiveTicks = other.pneumaticActiveTicks;
            this.sonarActiveTicks = other.sonarActiveTicks;
            this.heavyChromeFlags = other.heavyChromeFlags;
            this.cooldowns.clear();
            this.cooldowns.putAll(other.cooldowns);
        } else {
            this.overheat = MIN_OVERHEAT;
            this.overheatLockedOut = false;
            this.thermalVisionActive = false;
            this.defibCooldownTicks = 0;
            this.pneumaticActiveTicks = 0;
            this.sonarActiveTicks = 0;
            this.heavyChromeFlags = 0;
            this.cooldowns.clear();
        }
        markDirty();
    }
}

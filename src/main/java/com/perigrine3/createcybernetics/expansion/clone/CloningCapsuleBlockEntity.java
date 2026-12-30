package com.perigrine3.createcybernetics.expansion.clone;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.surgery.DefaultOrgans;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.item.cyberware.CustomCyberwareItem;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Block entity attached to the {@code LOWER} half of a {@link CloningCapsuleBlock}.
 * Manages FE power buffering, optional Create kinetic acceleration, clone body growth,
 * pre-transfer implant editing, and synchronization with {@link CloneRegistrySavedData}.
 */
public class CloningCapsuleBlockEntity extends BlockEntity {

    private static final int DEFAULT_ENERGY_CAPACITY = 100000;
    private static final int DEFAULT_ENERGY_MAX_RECEIVE = 1000;
    private static final int DEFAULT_ENERGY_PER_GROWTH_TICK = 20;
    private static final int DEFAULT_GROWTH_TICKS_BASE = 2400;
    private static final double DEFAULT_KINETIC_SPEED_MULTIPLIER = 2.0D;
    private static final double DEFAULT_KINETIC_ENERGY_EFFICIENCY = 0.5D;
    private static final int DEFAULT_BIOMASS_COST = 4;

    private static final String TAG_OWNER_UUID = "OwnerUuid";
    private static final String TAG_STORED_BODY_ID = "StoredBodyId";
    private static final String TAG_GROWTH_PROGRESS = "GrowthProgress";
    private static final String TAG_GROWTH_TICK_ACCUMULATOR = "GrowthTickAccumulator";
    private static final String TAG_LAST_KINETIC_RPM = "LastKineticRpm";
    private static final String TAG_ENERGY = "Energy";
    private static final String TAG_BODY_CYBERWARE = "BodyCyberware";

    @Nullable
    private UUID ownerUuid;
    @Nullable
    private UUID storedBodyId;
    private int growthProgress = 0;
    private double growthTickAccumulator = 0.0D;
    private float lastKineticRpm = 0.0F;
    private int ticker = 0;
    private final CapsuleEnergyStorage energyStorage;
    @Nullable
    private PlayerCyberwareData bodyCyberware;

    public CloningCapsuleBlockEntity(BlockPos pos, BlockState state) {
        super(CloneBlocks.CLONING_CAPSULE_BE.get(), pos, state);
        this.energyStorage = new CapsuleEnergyStorage(this, getConfiguredEnergyCapacity(), getConfiguredEnergyMaxReceive());
    }

    @Nullable
    public UUID getOwnerUuid() {
        return this.ownerUuid;
    }

    public void setOwnerUuid(@Nullable UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
        setChanged();
        syncToClients();
    }

    @Nullable
    public UUID getStoredBodyId() {
        return this.storedBodyId;
    }

    public int getGrowthProgress() {
        return this.growthProgress;
    }

    public float getLastKineticRpm() {
        return this.lastKineticRpm;
    }

    public IEnergyStorage getEnergyStorage() {
        return this.energyStorage;
    }

    public int getEnergyStored() {
        return this.energyStorage.getEnergyStored();
    }

    public int getEnergyCapacity() {
        return this.energyStorage.getMaxEnergyStored();
    }

    /**
     * Returns the cached cyberware data of the body inside this capsule for client/menu rendering.
     * May be {@code null} when the capsule is empty.
     */
    @Nullable
    public PlayerCyberwareData getBodyCyberwareData() {
        return this.bodyCyberware;
    }

    /**
     * Returns defensive copies of all non-empty, non-default cyberware stacks installed in the stored body.
     */
    public List<ItemStack> getInstalledImplantStacks() {
        if (this.bodyCyberware == null) {
            return List.of();
        }
        List<ItemStack> result = new ArrayList<>();
        for (CyberwareSlot slot : CyberwareSlot.values()) {
            for (int i = 0; i < slot.size; i++) {
                InstalledCyberware installed = this.bodyCyberware.get(slot, i);
                if (installed == null) {
                    continue;
                }
                ItemStack stack = installed.getItem();
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                if (isDefaultOrganAt(stack, slot, i)) {
                    continue;
                }
                result.add(stack.copy());
            }
        }
        return result;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CloningCapsuleBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) {
            return;
        }

        be.ticker++;

        if (be.ticker % 10 == 0) {
            float sampledRpm = CreateKineticCompat.sampleAdjacentKineticRpm(sl, pos);
            if (Float.compare(sampledRpm, be.lastKineticRpm) != 0) {
                be.lastKineticRpm = sampledRpm;
                be.setChanged();
                be.syncToClients();
            }
        }

        if (be.ticker % 20 == 0) {
            be.syncWithRegistry(sl);
            if (be.energyStorage.consumePendingSync()) {
                be.syncToClients();
            }
        }

        if (be.storedBodyId == null || be.ownerUuid == null) {
            return;
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(sl);
        Optional<CloneBodyRecord> recordOpt = registry.getBody(be.ownerUuid, be.storedBodyId);
        if (recordOpt.isEmpty()) {
            return;
        }

        CloneBodyRecord record = recordOpt.get();
        if (record.status() != CloneBodyStatus.GROWING) {
            return;
        }

        boolean kineticActive = be.lastKineticRpm > 0.0F;
        int energyPerTick = getConfiguredEnergyPerGrowthTick();
        double kineticEfficiency = getConfiguredKineticEnergyEfficiency();
        double kineticSpeedMultiplier = getConfiguredKineticGrowthSpeedMultiplier();
        int growthTicksBase = Math.max(1, getConfiguredGrowthTicksBase());

        int feCost = (int) Math.ceil(energyPerTick * (kineticActive ? kineticEfficiency : 1.0D));
        if (feCost > 0 && !be.energyStorage.consumeInternal(feCost)) {
            return;
        }

        be.growthTickAccumulator += kineticActive ? kineticSpeedMultiplier : 1.0D;
        int newProgress = Mth.clamp(
                (int) Math.floor((be.growthTickAccumulator / (double) growthTicksBase) * 100.0D),
                0,
                100
        );

        if (newProgress != be.growthProgress) {
            be.growthProgress = newProgress;
            registry.updateGrowthProgress(be.ownerUuid, be.storedBodyId, newProgress, true);
            be.setChanged();
            be.syncToClients();

            if (newProgress >= 100) {
                sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6F, 1.0F);
            }
        }
    }

    /**
     * Starts growing a new default-organ clone body inside this capsule after consuming the configured biomass cost.
     */
    public boolean startGrowth(ServerPlayer player, @Nullable String customName) {
        if (player == null || !(this.level instanceof ServerLevel sl)) {
            return false;
        }

        if (this.ownerUuid == null) {
            this.ownerUuid = player.getUUID();
        } else if (!this.ownerUuid.equals(player.getUUID())) {
            return false;
        }

        syncWithRegistry(sl);

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(sl);
        if (this.storedBodyId != null) {
            Optional<CloneBodyRecord> existingOpt = registry.getBody(this.ownerUuid, this.storedBodyId);
            if (existingOpt.isPresent() && existingOpt.get().status() != CloneBodyStatus.DESTROYED) {
                return false;
            }
        }

        if (!player.getAbilities().instabuild) {
            int biomassCost = getConfiguredBiomassCostPerGrowth();
            if (biomassCost > 0 && !consumeBiomass(player, biomassCost)) {
                return false;
            }
        }

        this.bodyCyberware = new PlayerCyberwareData();
        this.bodyCyberware.resetToDefaultOrgans();

        String resolvedName = (customName != null && !customName.isBlank())
                ? customName.trim()
                : "Clone #" + (registry.getBodyCount(this.ownerUuid) + 1);

        UUID newBodyId = UUID.randomUUID();
        CloneBodyRecord record = new CloneBodyRecord(
                newBodyId,
                resolvedName,
                sl.dimension(),
                this.worldPosition,
                this.bodyCyberware.serializeNBT(sl.registryAccess()),
                new CompoundTag(),
                20.0F,
                20,
                5.0F,
                CloneBodyStatus.GROWING,
                0,
                System.currentTimeMillis()
        );

        registry.upsertBody(this.ownerUuid, record);
        this.storedBodyId = newBodyId;
        this.growthProgress = 0;
        this.growthTickAccumulator = 0.0D;
        setChanged();
        syncToClients();
        return true;
    }

    /**
     * Installs one cyberware item into the stored clone body's slot after validating requirements,
     * incompatibilities, stack limits, and non-negative resulting humanity.
     */
    public boolean installImplant(ServerPlayer player, ItemStack incoming, CyberwareSlot slot, int index) {
        if (player == null || !(this.level instanceof ServerLevel sl)) {
            return false;
        }
        if (incoming == null || incoming.isEmpty() || slot == null || index < 0 || index >= slot.size) {
            return false;
        }
        if (this.ownerUuid == null || !this.ownerUuid.equals(player.getUUID()) || this.storedBodyId == null) {
            return false;
        }
        if (!(incoming.getItem() instanceof ICyberwareItem cwItem)) {
            return false;
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(sl);
        Optional<CloneBodyRecord> recordOpt = registry.getBody(this.ownerUuid, this.storedBodyId);
        if (recordOpt.isEmpty()) {
            return false;
        }
        CloneBodyRecord record = recordOpt.get();
        if (record.status() != CloneBodyStatus.GROWING && record.status() != CloneBodyStatus.READY) {
            return false;
        }

        ItemStack singleIncoming = incoming.copyWithCount(1);
        if (!cwItem.supportsSlot(singleIncoming, slot)) {
            return false;
        }

        PlayerCyberwareData data = ensureBodyCyberwareLoaded(record, sl.registryAccess());
        if (!cwItem.meetsCyberwareRequirements(data, singleIncoming, slot)) {
            return false;
        }

        // Enforce tag-based organ requirements (e.g., HEART_ITEMS, INTESTINES_ITEMS, LUNGS_ITEMS, EYES_ITEMS).
        Set<TagKey<Item>> requiredTags = cwItem.requiresCyberwareTags(singleIncoming, slot);
        if (requiredTags != null && !requiredTags.isEmpty()) {
            boolean satisfiesAnyTag = false;
            for (int i = 0; i < slot.size && !satisfiesAnyTag; i++) {
                if (i == index) {
                    continue;
                }
                InstalledCyberware installed = data.get(slot, i);
                if (installed == null) {
                    continue;
                }
                ItemStack installedStack = installed.getItem();
                if (installedStack == null || installedStack.isEmpty()) {
                    continue;
                }
                for (TagKey<Item> reqTag : requiredTags) {
                    if (reqTag != null && cwItem.matchesCyberwareTagAsInstalled(installedStack, slot, reqTag)) {
                        satisfiesAnyTag = true;
                        break;
                    }
                }
            }
            if (!satisfiesAnyTag) {
                return false;
            }
        }

        Set<TagKey<Item>> incomingSameSlotBadTags = cwItem.sameSlotIncompatibleCyberwareTags(singleIncoming, slot);
        boolean checkIncomingSameSlotBad = incomingSameSlotBadTags != null && !incomingSameSlotBadTags.isEmpty();

        // Check incompatibility in both directions (including same-slot tag exclusions) against every other installed implant.
        for (CyberwareSlot otherSlot : CyberwareSlot.values()) {
            for (int otherIdx = 0; otherIdx < otherSlot.size; otherIdx++) {
                if (otherSlot == slot && otherIdx == index) {
                    continue;
                }
                InstalledCyberware other = data.get(otherSlot, otherIdx);
                if (other == null) {
                    continue;
                }
                ItemStack otherStack = other.getItem();
                if (otherStack == null || otherStack.isEmpty()) {
                    continue;
                }
                if (cwItem.isIncompatibleWith(singleIncoming, slot, otherStack, otherSlot)) {
                    return false;
                }
                if (otherStack.getItem() instanceof ICyberwareItem otherCw
                        && otherCw.isIncompatibleWith(otherStack, otherSlot, singleIncoming, slot)) {
                    return false;
                }
                if (otherSlot == slot) {
                    if (checkIncomingSameSlotBad
                            && cwItem.matchesAnyCyberwareTagAsInstalled(otherStack, otherSlot, incomingSameSlotBadTags)) {
                        return false;
                    }
                    if (otherStack.getItem() instanceof ICyberwareItem otherCw) {
                        Set<TagKey<Item>> otherSameSlotBadTags = otherCw.sameSlotIncompatibleCyberwareTags(otherStack, otherSlot);
                        if (otherSameSlotBadTags != null && !otherSameSlotBadTags.isEmpty()
                                && otherCw.matchesAnyCyberwareTagAsInstalled(singleIncoming, slot, otherSameSlotBadTags)) {
                            return false;
                        }
                    }
                }
            }
        }

        // Enforce per-slot-type stack limit, excluding the slot being overwritten.
        int maxStacks = Math.max(1, cwItem.maxStacksPerSlotType(singleIncoming, slot));
        int sameCount = 0;
        for (int i = 0; i < slot.size; i++) {
            if (i == index) {
                continue;
            }
            InstalledCyberware existing = data.get(slot, i);
            if (existing == null) {
                continue;
            }
            ItemStack existingStack = existing.getItem();
            if (existingStack != null && !existingStack.isEmpty()
                    && CustomCyberwareItem.isSameImplant(existingStack, singleIncoming)) {
                sameCount++;
            }
        }
        if (sameCount >= maxStacks) {
            return false;
        }

        InstalledCyberware previous = data.get(slot, index);
        ItemStack previousNonDefault = ItemStack.EMPTY;
        if (previous != null) {
            ItemStack prevStack = previous.getItem();
            if (prevStack != null && !prevStack.isEmpty() && !isDefaultOrganAt(prevStack, slot, index)) {
                previousNonDefault = prevStack.copy();
            }
        }

        InstalledCyberware next = new InstalledCyberware(singleIncoming, slot, index, cwItem.getHumanityCost(singleIncoming));
        next.setPowered(true);
        data.set(slot, index, next);
        data.recomputeHumanityBaseFromInstalled();

        if (data.getHumanity() < 0) {
            data.set(slot, index, previous);
            data.recomputeHumanityBaseFromInstalled();
            return false;
        }

        if (!player.getAbilities().instabuild) {
            incoming.shrink(1);
        }

        if (!previousNonDefault.isEmpty()) {
            giveOrDropItem(player, previousNonDefault);
        }
        player.inventoryMenu.broadcastChanges();

        CloneBodyRecord updated = record.withSnapshot(
                data.serializeNBT(sl.registryAccess()),
                record.expansionStateNbt(),
                record.health(),
                record.foodLevel(),
                record.saturation(),
                record.timestamp()
        );
        registry.upsertBody(this.ownerUuid, updated);
        setChanged();
        syncToClients();
        return true;
    }

    /**
     * Removes a non-default implant from the stored clone body, restores the slot's default organ if any,
     * returns the removed implant to the player, and persists the change to {@link CloneRegistrySavedData}.
     */
    public boolean removeImplant(ServerPlayer player, CyberwareSlot slot, int index) {
        if (player == null || !(this.level instanceof ServerLevel sl)) {
            return false;
        }
        if (slot == null || index < 0 || index >= slot.size) {
            return false;
        }
        if (this.ownerUuid == null || !this.ownerUuid.equals(player.getUUID()) || this.storedBodyId == null) {
            return false;
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(sl);
        Optional<CloneBodyRecord> recordOpt = registry.getBody(this.ownerUuid, this.storedBodyId);
        if (recordOpt.isEmpty()) {
            return false;
        }
        CloneBodyRecord record = recordOpt.get();
        if (record.status() != CloneBodyStatus.GROWING && record.status() != CloneBodyStatus.READY) {
            return false;
        }

        PlayerCyberwareData data = ensureBodyCyberwareLoaded(record, sl.registryAccess());
        InstalledCyberware existing = data.get(slot, index);
        if (existing == null || existing.getItem() == null || existing.getItem().isEmpty()) {
            return false;
        }

        ItemStack removedStack = existing.getItem().copy();
        if (isDefaultOrganAt(removedStack, slot, index)) {
            return false;
        }

        data.remove(slot, index);
        ItemStack defaultOrgan = DefaultOrgans.get(slot, index);
        if (defaultOrgan != null && !defaultOrgan.isEmpty()) {
            int defHumanity = (defaultOrgan.getItem() instanceof ICyberwareItem defCw)
                    ? defCw.getHumanityCost(defaultOrgan)
                    : 0;
            InstalledCyberware restored = new InstalledCyberware(defaultOrgan, slot, index, defHumanity);
            restored.setPowered(true);
            data.set(slot, index, restored);
        }

        data.recomputeHumanityBaseFromInstalled();
        giveOrDropItem(player, removedStack);
        player.inventoryMenu.broadcastChanges();

        CloneBodyRecord updated = record.withSnapshot(
                data.serializeNBT(sl.registryAccess()),
                record.expansionStateNbt(),
                record.health(),
                record.foodLevel(),
                record.saturation(),
                record.timestamp()
        );
        registry.upsertBody(this.ownerUuid, updated);
        setChanged();
        syncToClients();
        return true;
    }

    /**
     * Reconciles cached capsule state with {@link CloneRegistrySavedData} in case consciousness transfer
     * moved a body into or out of this capsule.
     */
    public void syncWithRegistry(ServerLevel sl) {
        if (sl == null) {
            return;
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(sl);
        HolderLookup.Provider provider = sl.registryAccess();

        if (this.ownerUuid != null && this.storedBodyId != null) {
            Optional<CloneBodyRecord> boundOpt = registry.getBody(this.ownerUuid, this.storedBodyId);
            if (boundOpt.isPresent()) {
                CloneBodyRecord bound = boundOpt.get();
                if (sl.dimension().equals(bound.dimension())
                        && this.worldPosition.equals(bound.capsulePos())
                        && bound.status() != CloneBodyStatus.DESTROYED) {
                    boolean changed = false;
                    if (this.growthProgress != bound.growthProgress()) {
                        this.growthProgress = bound.growthProgress();
                        this.growthTickAccumulator = (this.growthProgress / 100.0D) * Math.max(1, getConfiguredGrowthTicksBase());
                        changed = true;
                    }
                    if (this.bodyCyberware == null || bound.status() == CloneBodyStatus.ACTIVE) {
                        this.bodyCyberware = loadCyberwareFromRecord(bound, provider);
                    }
                    if (changed) {
                        setChanged();
                        syncToClients();
                    }
                    return;
                }
            }
        }

        Optional<CloneRegistrySavedData.CapsuleBodyMatch> matchOpt =
                registry.findBodyAtCapsule(sl.dimension(), this.worldPosition);
        if (matchOpt.isPresent() && matchOpt.get().body().status() != CloneBodyStatus.DESTROYED) {
            CloneRegistrySavedData.CapsuleBodyMatch match = matchOpt.get();
            CloneBodyRecord record = match.body();
            this.ownerUuid = match.ownerId();
            this.storedBodyId = record.bodyId();
            this.growthProgress = record.growthProgress();
            this.growthTickAccumulator = (this.growthProgress / 100.0D) * Math.max(1, getConfiguredGrowthTicksBase());
            this.bodyCyberware = loadCyberwareFromRecord(record, provider);
            setChanged();
            syncToClients();
        } else if (this.storedBodyId != null || this.bodyCyberware != null) {
            this.storedBodyId = null;
            this.bodyCyberware = null;
            this.growthProgress = 0;
            this.growthTickAccumulator = 0.0D;
            setChanged();
            syncToClients();
        }
    }

    /**
     * Drops all non-default installed implants from the stored body and marks the registry record {@code DESTROYED}.
     */
    public void onCapsuleDestroyed(ServerLevel sl) {
        if (sl == null) {
            return;
        }

        if (this.ownerUuid != null && this.storedBodyId != null) {
            CloneRegistrySavedData registry = CloneRegistrySavedData.get(sl);
            Optional<CloneBodyRecord> recordOpt = registry.getBody(this.ownerUuid, this.storedBodyId);
            if (recordOpt.isPresent()) {
                CloneBodyRecord record = recordOpt.get();
                // Only drop implants and destroy records for inactive bodies stored in the capsule.
                // ACTIVE bodies are currently inhabited by the player; DESTROYED records were already dropped.
                if (record.status() == CloneBodyStatus.GROWING || record.status() == CloneBodyStatus.READY) {
                    PlayerCyberwareData dropSource = (this.bodyCyberware != null)
                            ? this.bodyCyberware
                            : loadCyberwareFromRecord(record, sl.registryAccess());

                    double dropX = this.worldPosition.getX() + 0.5D;
                    double dropY = this.worldPosition.getY() + 0.5D;
                    double dropZ = this.worldPosition.getZ() + 0.5D;

                    for (CyberwareSlot slot : CyberwareSlot.values()) {
                        for (int i = 0; i < slot.size; i++) {
                            InstalledCyberware installed = dropSource.get(slot, i);
                            if (installed == null) {
                                continue;
                            }
                            ItemStack stack = installed.getItem();
                            if (stack == null || stack.isEmpty() || isDefaultOrganAt(stack, slot, i)) {
                                continue;
                            }
                            ItemEntity entity = new ItemEntity(sl, dropX, dropY, dropZ, stack.copy());
                            entity.setDefaultPickUpDelay();
                            sl.addFreshEntity(entity);
                        }
                    }

                    registry.updateStatus(this.ownerUuid, this.storedBodyId, CloneBodyStatus.DESTROYED);
                }
            }
        }

        this.storedBodyId = null;
        this.bodyCyberware = null;
        this.growthProgress = 0;
        this.growthTickAccumulator = 0.0D;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.ownerUuid != null) {
            tag.putUUID(TAG_OWNER_UUID, this.ownerUuid);
        }
        if (this.storedBodyId != null) {
            tag.putUUID(TAG_STORED_BODY_ID, this.storedBodyId);
        }
        tag.putInt(TAG_GROWTH_PROGRESS, this.growthProgress);
        tag.putDouble(TAG_GROWTH_TICK_ACCUMULATOR, this.growthTickAccumulator);
        tag.putFloat(TAG_LAST_KINETIC_RPM, this.lastKineticRpm);
        tag.putInt(TAG_ENERGY, this.energyStorage.getEnergyStored());
        if (this.bodyCyberware != null) {
            tag.put(TAG_BODY_CYBERWARE, this.bodyCyberware.serializeNBT(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.ownerUuid = tag.hasUUID(TAG_OWNER_UUID) ? tag.getUUID(TAG_OWNER_UUID) : null;
        this.storedBodyId = tag.hasUUID(TAG_STORED_BODY_ID) ? tag.getUUID(TAG_STORED_BODY_ID) : null;
        this.growthProgress = tag.contains(TAG_GROWTH_PROGRESS, Tag.TAG_INT)
                ? Mth.clamp(tag.getInt(TAG_GROWTH_PROGRESS), 0, 100)
                : 0;
        this.growthTickAccumulator = tag.contains(TAG_GROWTH_TICK_ACCUMULATOR, Tag.TAG_DOUBLE)
                ? Math.max(0.0D, tag.getDouble(TAG_GROWTH_TICK_ACCUMULATOR))
                : 0.0D;
        this.lastKineticRpm = tag.contains(TAG_LAST_KINETIC_RPM, Tag.TAG_FLOAT)
                ? Math.max(0.0F, tag.getFloat(TAG_LAST_KINETIC_RPM))
                : 0.0F;
        if (tag.contains(TAG_ENERGY, Tag.TAG_INT)) {
            this.energyStorage.setEnergyInternalSilent(tag.getInt(TAG_ENERGY));
        }
        if (tag.contains(TAG_BODY_CYBERWARE, Tag.TAG_COMPOUND)) {
            PlayerCyberwareData loaded = new PlayerCyberwareData();
            loaded.deserializeNBT(tag.getCompound(TAG_BODY_CYBERWARE), registries);
            this.bodyCyberware = loaded;
        } else {
            this.bodyCyberware = null;
        }
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    private void syncToClients() {
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_ALL);
        }
    }

    private PlayerCyberwareData ensureBodyCyberwareLoaded(CloneBodyRecord record, HolderLookup.Provider provider) {
        if (this.bodyCyberware == null) {
            this.bodyCyberware = loadCyberwareFromRecord(record, provider);
        }
        return this.bodyCyberware;
    }

    private static PlayerCyberwareData loadCyberwareFromRecord(CloneBodyRecord record, HolderLookup.Provider provider) {
        PlayerCyberwareData data = new PlayerCyberwareData();
        CompoundTag nbt = record.cyberwareNbt();
        if (nbt.isEmpty()) {
            data.resetToDefaultOrgans();
        } else {
            data.deserializeNBT(nbt, provider);
        }
        return data;
    }

    private static boolean isDefaultOrganAt(ItemStack stack, CyberwareSlot slot, int index) {
        ItemStack def = DefaultOrgans.get(slot, index);
        return def != null && !def.isEmpty() && stack.is(def.getItem());
    }

    private static boolean isBiomassItem(ItemStack stack, ServerPlayer player) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.ROTTEN_FLESH)
                || stack.is(Items.BONE_MEAL)
                || stack.is(Items.WHEAT_SEEDS)
                || stack.is(Items.MELON_SEEDS)
                || stack.is(Items.PUMPKIN_SEEDS)
                || stack.is(Items.BEETROOT_SEEDS)) {
            return true;
        }
        if (stack.is(ItemTags.LEAVES)
                || stack.is(ItemTags.SAPLINGS)
                || stack.is(ModTags.Items.BODYPART_DROPS)
                || stack.is(ModTags.Items.OFFAL)) {
            return true;
        }
        return stack.getFoodProperties(player) != null;
    }

    private static boolean consumeBiomass(ServerPlayer player, int requiredCount) {
        int available = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (isBiomassItem(stack, player)) {
                available += stack.getCount();
                if (available >= requiredCount) {
                    break;
                }
            }
        }
        if (available < requiredCount) {
            for (ItemStack stack : player.getInventory().offhand) {
                if (isBiomassItem(stack, player)) {
                    available += stack.getCount();
                    if (available >= requiredCount) {
                        break;
                    }
                }
            }
        }
        if (available < requiredCount) {
            return false;
        }

        int remaining = requiredCount;
        for (ItemStack stack : player.getInventory().items) {
            if (remaining <= 0) {
                break;
            }
            if (isBiomassItem(stack, player)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (remaining <= 0) {
                break;
            }
            if (isBiomassItem(stack, player)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
        }
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    private static void giveOrDropItem(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static int getConfiguredEnergyCapacity() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.CLONE.energyCapacity.get()
                : DEFAULT_ENERGY_CAPACITY;
    }

    private static int getConfiguredEnergyMaxReceive() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.CLONE.energyMaxReceive.get()
                : DEFAULT_ENERGY_MAX_RECEIVE;
    }

    private static int getConfiguredEnergyPerGrowthTick() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.CLONE.energyPerGrowthTick.get()
                : DEFAULT_ENERGY_PER_GROWTH_TICK;
    }

    private static int getConfiguredGrowthTicksBase() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.CLONE.growthTicksBase.get()
                : DEFAULT_GROWTH_TICKS_BASE;
    }

    private static double getConfiguredKineticGrowthSpeedMultiplier() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.CLONE.kineticGrowthSpeedMultiplier.get()
                : DEFAULT_KINETIC_SPEED_MULTIPLIER;
    }

    private static double getConfiguredKineticEnergyEfficiency() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.CLONE.kineticEnergyEfficiency.get()
                : DEFAULT_KINETIC_ENERGY_EFFICIENCY;
    }

    private static int getConfiguredBiomassCostPerGrowth() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.CLONE.biomassCostPerGrowth.get()
                : DEFAULT_BIOMASS_COST;
    }

    /**
     * FE buffer for a Cloning Capsule that notifies the owning block entity on mutation
     * and enforces external receive limits from {@link ExpansionConfig.CloneConfig}.
     */
    public static final class CapsuleEnergyStorage extends EnergyStorage {

        private static final int SYNC_DELTA_THRESHOLD = 500;

        private final CloningCapsuleBlockEntity owner;
        private int lastSyncedEnergy = 0;
        private boolean pendingSync = false;

        public CapsuleEnergyStorage(CloningCapsuleBlockEntity owner, int capacity, int maxReceive) {
            super(capacity, maxReceive, 0);
            this.owner = owner;
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int received = super.receiveEnergy(maxReceive, simulate);
            if (received > 0 && !simulate) {
                this.owner.setChanged();
                markDirtyOrSyncNow();
            }
            return received;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int extracted = super.extractEnergy(maxExtract, simulate);
            if (extracted > 0 && !simulate) {
                this.owner.setChanged();
                markDirtyOrSyncNow();
            }
            return extracted;
        }

        public void setEnergyInternal(int amount) {
            int clamped = Mth.clamp(amount, 0, this.capacity);
            if (this.energy != clamped) {
                this.energy = clamped;
                this.owner.setChanged();
                this.lastSyncedEnergy = clamped;
                this.pendingSync = false;
                this.owner.syncToClients();
            }
        }

        public boolean consumeInternal(int amount) {
            if (amount <= 0) {
                return true;
            }
            if (this.energy < amount) {
                return false;
            }
            this.energy -= amount;
            this.owner.setChanged();
            if (Math.abs(this.energy - this.lastSyncedEnergy) >= SYNC_DELTA_THRESHOLD || this.energy == 0) {
                this.lastSyncedEnergy = this.energy;
                this.pendingSync = false;
                this.owner.syncToClients();
            } else {
                this.pendingSync = true;
            }
            return true;
        }

        void setEnergyInternalSilent(int amount) {
            this.energy = Mth.clamp(amount, 0, this.capacity);
            this.lastSyncedEnergy = this.energy;
            this.pendingSync = false;
        }

        boolean consumePendingSync() {
            if (!this.pendingSync) {
                return false;
            }
            this.pendingSync = false;
            this.lastSyncedEnergy = this.energy;
            return true;
        }

        private void markDirtyOrSyncNow() {
            boolean hitBoundary = (this.energy == 0 || this.energy == this.capacity) && this.energy != this.lastSyncedEnergy;
            if (hitBoundary || Math.abs(this.energy - this.lastSyncedEnergy) >= SYNC_DELTA_THRESHOLD) {
                this.lastSyncedEnergy = this.energy;
                this.pendingSync = false;
                this.owner.syncToClients();
            } else {
                this.pendingSync = true;
            }
        }
    }
}

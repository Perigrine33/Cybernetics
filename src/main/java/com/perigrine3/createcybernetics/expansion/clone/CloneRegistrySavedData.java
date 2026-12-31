package com.perigrine3.createcybernetics.expansion.clone;

import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Global Overworld-scoped {@link SavedData} storing player clone bodies and active body bindings.
 * All public operations are thread-safe and return immutable copies/records.
 */
public final class CloneRegistrySavedData extends SavedData {

    public static final ResourceLocation DATA_ID = ExpansionIds.of("clone_registry");
    public static final String DATA_NAME = DATA_ID.getNamespace() + "_" + DATA_ID.getPath();

    private static final int SCHEMA_VERSION = 1;

    private static final String TAG_SCHEMA_VERSION = "SchemaVersion";
    private static final String TAG_PLAYERS = "Players";
    private static final String TAG_PLAYER_ID = "PlayerId";
    private static final String TAG_ACTIVE_BODY_ID = "ActiveBodyId";
    private static final String TAG_ACTIVE_BODY_NAME = "ActiveBodyName";
    private static final String TAG_PREFERRED_RESPAWN_BODY_ID = "PreferredRespawnBodyId";
    private static final String TAG_BODIES = "Bodies";

    public static final SavedData.Factory<CloneRegistrySavedData> FACTORY =
            new SavedData.Factory<>(CloneRegistrySavedData::new, CloneRegistrySavedData::load);

    private final Object lock = new Object();
    private final Map<UUID, PlayerCloneEntry> players = new HashMap<>();

    public CloneRegistrySavedData() {
    }

    public static CloneRegistrySavedData get(MinecraftServer server) {
        Objects.requireNonNull(server, "server");
        ServerLevel overworld = server.getLevel(ServerLevel.OVERWORLD);
        if (overworld == null) {
            overworld = server.overworld();
        }
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static CloneRegistrySavedData get(ServerLevel level) {
        Objects.requireNonNull(level, "level");
        return get(level.getServer());
    }

    public static CloneRegistrySavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        CloneRegistrySavedData data = new CloneRegistrySavedData();
        if (tag == null) {
            return data;
        }
        synchronized (data.lock) {
            if (tag.contains(TAG_PLAYERS, Tag.TAG_LIST)) {
                ListTag playerList = tag.getList(TAG_PLAYERS, Tag.TAG_COMPOUND);
                for (int i = 0; i < playerList.size(); i++) {
                    CompoundTag entryTag = playerList.getCompound(i);
                    if (!entryTag.hasUUID(TAG_PLAYER_ID)) {
                        continue;
                    }
                    UUID playerId = entryTag.getUUID(TAG_PLAYER_ID);
                    UUID activeBodyId = entryTag.hasUUID(TAG_ACTIVE_BODY_ID)
                            ? entryTag.getUUID(TAG_ACTIVE_BODY_ID)
                            : null;
                    String activeBodyName = entryTag.contains(TAG_ACTIVE_BODY_NAME, Tag.TAG_STRING)
                            ? entryTag.getString(TAG_ACTIVE_BODY_NAME)
                            : null;
                    UUID preferredRespawnBodyId = entryTag.hasUUID(TAG_PREFERRED_RESPAWN_BODY_ID)
                            ? entryTag.getUUID(TAG_PREFERRED_RESPAWN_BODY_ID)
                            : null;

                    PlayerCloneEntry entry = new PlayerCloneEntry();
                    entry.activeBodyId = activeBodyId;
                    entry.activeBodyName = (activeBodyName != null && !activeBodyName.isBlank()) ? activeBodyName : null;
                    entry.preferredRespawnBodyId = preferredRespawnBodyId;

                    if (entryTag.contains(TAG_BODIES, Tag.TAG_LIST)) {
                        ListTag bodyList = entryTag.getList(TAG_BODIES, Tag.TAG_COMPOUND);
                        for (int j = 0; j < bodyList.size(); j++) {
                            CloneBodyRecord record = CloneBodyRecord.load(bodyList.getCompound(j));
                            // Prune legacy DESTROYED stubs on load so destroyed clones never reappear.
                            if (record != null && record.status() != CloneBodyStatus.DESTROYED) {
                                entry.upsert(record);
                            }
                        }
                    }

                    if (entry.activeBodyId != null && entry.findById(entry.activeBodyId) == null) {
                        entry.activeBodyId = null;
                    }
                    if (entry.preferredRespawnBodyId != null
                            && entry.findById(entry.preferredRespawnBodyId) == null) {
                        entry.preferredRespawnBodyId = null;
                    }
                    data.players.put(playerId, entry);
                }
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        synchronized (this.lock) {
            tag.putInt(TAG_SCHEMA_VERSION, SCHEMA_VERSION);
            ListTag playerList = new ListTag();

            for (Map.Entry<UUID, PlayerCloneEntry> mapEntry : this.players.entrySet()) {
                PlayerCloneEntry entry = mapEntry.getValue();
                if (entry.activeBodyId == null && entry.activeBodyName == null && entry.preferredRespawnBodyId == null && entry.bodies.isEmpty()) {
                    continue;
                }
                CompoundTag entryTag = new CompoundTag();
                entryTag.putUUID(TAG_PLAYER_ID, mapEntry.getKey());
                if (entry.activeBodyId != null) {
                    entryTag.putUUID(TAG_ACTIVE_BODY_ID, entry.activeBodyId);
                }
                if (entry.activeBodyName != null && !entry.activeBodyName.isBlank()) {
                    entryTag.putString(TAG_ACTIVE_BODY_NAME, entry.activeBodyName);
                }
                if (entry.preferredRespawnBodyId != null) {
                    entryTag.putUUID(TAG_PREFERRED_RESPAWN_BODY_ID, entry.preferredRespawnBodyId);
                }

                ListTag bodyList = new ListTag();
                for (CloneBodyRecord record : entry.bodies) {
                    bodyList.add(record.save());
                }
                entryTag.put(TAG_BODIES, bodyList);
                playerList.add(entryTag);
            }

            tag.put(TAG_PLAYERS, playerList);
        }
        return tag;
    }

    public boolean hasPlayerData(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            return entry != null && (!entry.bodies.isEmpty() || entry.activeBodyId != null);
        }
    }

    public int getBodyCount(UUID playerId) {
        if (playerId == null) {
            return 0;
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            return entry == null ? 0 : entry.bodies.size();
        }
    }

    public Optional<UUID> getActiveBodyId(UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            return entry == null ? Optional.empty() : Optional.ofNullable(entry.activeBodyId);
        }
    }

    public Optional<String> getActiveBodyName(UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null || entry.activeBodyName == null || entry.activeBodyName.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(entry.activeBodyName);
        }
    }

    public void setActiveBodyName(UUID playerId, @Nullable String activeBodyName) {
        Objects.requireNonNull(playerId, "playerId");
        synchronized (this.lock) {
            PlayerCloneEntry entry = getOrCreateEntry(playerId);
            String sanitized = (activeBodyName != null && !activeBodyName.isBlank()) ? activeBodyName.trim() : null;
            if (!Objects.equals(entry.activeBodyName, sanitized)) {
                entry.activeBodyName = sanitized;
                setDirty();
            }
        }
    }

    /**
     * Checks whether any live clone record (other than {@code allowedBodyId}) is already bound to {@code (dimension, capsulePos)}.
     */
    public boolean isCapsuleOccupiedByOther(ResourceKey<Level> dimension, BlockPos capsulePos, @Nullable UUID allowedBodyId) {
        if (dimension == null || capsulePos == null) {
            return false;
        }
        synchronized (this.lock) {
            for (PlayerCloneEntry entry : this.players.values()) {
                for (CloneBodyRecord record : entry.bodies) {
                    if (record.status() == CloneBodyStatus.DESTROYED) {
                        continue;
                    }
                    if (record.dimension().equals(dimension) && capsulePos.equals(record.capsulePos())) {
                        if (allowedBodyId == null || !allowedBodyId.equals(record.bodyId())) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }
    }

    public Optional<UUID> getPreferredRespawnBodyId(UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null || entry.preferredRespawnBodyId == null) {
                return Optional.empty();
            }
            CloneBodyRecord record = entry.findById(entry.preferredRespawnBodyId);
            if (record == null || record.status() == CloneBodyStatus.DESTROYED) {
                return Optional.empty();
            }
            return Optional.of(entry.preferredRespawnBodyId);
        }
    }

    public void setPreferredRespawnBodyId(UUID playerId, @Nullable UUID bodyId) {
        Objects.requireNonNull(playerId, "playerId");
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null) {
                return;
            }
            UUID resolved = bodyId;
            if (resolved != null) {
                CloneBodyRecord rec = entry.findById(resolved);
                if (rec == null || rec.status() != CloneBodyStatus.READY) {
                    return;
                }
            }
            if (!Objects.equals(entry.preferredRespawnBodyId, resolved)) {
                entry.preferredRespawnBodyId = resolved;
                setDirty();
            }
        }
    }

    public void setActiveBodyId(UUID playerId, @Nullable UUID activeBodyId) {
        Objects.requireNonNull(playerId, "playerId");
        synchronized (this.lock) {
            PlayerCloneEntry entry = getOrCreateEntry(playerId);
            if (!Objects.equals(entry.activeBodyId, activeBodyId)) {
                entry.activeBodyId = activeBodyId;
                setDirty();
            }
        }
    }

    /**
     * Marks {@code bodyId} as the player's active body and sets its record status to {@link CloneBodyStatus#ACTIVE}.
     */
    public boolean setActiveBody(UUID playerId, UUID bodyId, long timestamp) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(bodyId, "bodyId");
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null) {
                return false;
            }
            int idx = entry.indexOf(bodyId);
            if (idx < 0) {
                return false;
            }
            CloneBodyRecord current = entry.bodies.get(idx);
            entry.bodies.set(idx, current.withStatusAndTimestamp(CloneBodyStatus.ACTIVE, timestamp));
            entry.activeBodyId = bodyId;
            setDirty();
            return true;
        }
    }

    public List<CloneBodyRecord> getBodies(UUID playerId) {
        if (playerId == null) {
            return List.of();
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null || entry.bodies.isEmpty()) {
                return List.of();
            }
            List<CloneBodyRecord> out = new ArrayList<>(entry.bodies.size());
            for (CloneBodyRecord record : entry.bodies) {
                if (record.status() != CloneBodyStatus.DESTROYED) {
                    out.add(record);
                }
            }
            return List.copyOf(out);
        }
    }

    public List<CloneBodyRecord> getBodiesByStatus(UUID playerId, CloneBodyStatus status) {
        if (playerId == null || status == null) {
            return List.of();
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null || entry.bodies.isEmpty()) {
                return List.of();
            }
            List<CloneBodyRecord> out = new ArrayList<>();
            for (CloneBodyRecord record : entry.bodies) {
                if (record.status() == status) {
                    out.add(record);
                }
            }
            return List.copyOf(out);
        }
    }

    /**
     * Returns all {@link CloneBodyStatus#READY} bodies for a player sorted from newest to oldest timestamp.
     */
    public List<CloneBodyRecord> getReadyBodies(UUID playerId) {
        if (playerId == null) {
            return List.of();
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null || entry.bodies.isEmpty()) {
                return List.of();
            }
            List<CloneBodyRecord> out = new ArrayList<>();
            for (CloneBodyRecord record : entry.bodies) {
                if (record.status() == CloneBodyStatus.READY) {
                    out.add(record);
                }
            }
            out.sort(Comparator.comparingLong(CloneBodyRecord::timestamp).reversed());
            return List.copyOf(out);
        }
    }

    public Optional<CloneBodyRecord> getBody(UUID playerId, UUID bodyId) {
        if (playerId == null || bodyId == null) {
            return Optional.empty();
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(entry.findById(bodyId));
        }
    }

    public Optional<CloneBodyRecord> getActiveBody(UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null || entry.activeBodyId == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(entry.findById(entry.activeBodyId));
        }
    }

    public Optional<CloneBodyRecord> findBodyAtCapsule(UUID playerId, ResourceKey<Level> dimension, BlockPos capsulePos) {
        if (playerId == null || dimension == null || capsulePos == null) {
            return Optional.empty();
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null) {
                return Optional.empty();
            }
            for (CloneBodyRecord record : entry.bodies) {
                if (record.dimension().equals(dimension) && capsulePos.equals(record.capsulePos())) {
                    return Optional.of(record);
                }
            }
            return Optional.empty();
        }
    }

    public Optional<CapsuleBodyMatch> findBodyAtCapsule(ResourceKey<Level> dimension, BlockPos capsulePos) {
        if (dimension == null || capsulePos == null) {
            return Optional.empty();
        }
        synchronized (this.lock) {
            for (Map.Entry<UUID, PlayerCloneEntry> mapEntry : this.players.entrySet()) {
                for (CloneBodyRecord record : mapEntry.getValue().bodies) {
                    if (record.dimension().equals(dimension) && capsulePos.equals(record.capsulePos())) {
                        return Optional.of(new CapsuleBodyMatch(mapEntry.getKey(), record));
                    }
                }
            }
            return Optional.empty();
        }
    }

    public void upsertBody(UUID playerId, CloneBodyRecord record) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(record, "record");
        synchronized (this.lock) {
            if (record.status() == CloneBodyStatus.DESTROYED) {
                removeBody(playerId, record.bodyId());
                return;
            }
            // Enforce strict "1 clone = 1 capsule": never allow two distinct live clones at the same (dimension, capsulePos).
            BlockPos pos = record.capsulePos();
            if (pos != null && isCapsuleOccupiedByOther(record.dimension(), pos, record.bodyId())) {
                return;
            }
            PlayerCloneEntry entry = getOrCreateEntry(playerId);
            entry.upsert(record);
            setDirty();
        }
    }

    public boolean removeBody(UUID playerId, UUID bodyId) {
        if (playerId == null || bodyId == null) {
            return false;
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null) {
                return false;
            }
            int idx = entry.indexOf(bodyId);
            if (idx < 0) {
                return false;
            }
            entry.bodies.remove(idx);
            if (bodyId.equals(entry.activeBodyId)) {
                entry.activeBodyId = null;
            }
            if (bodyId.equals(entry.preferredRespawnBodyId)) {
                entry.preferredRespawnBodyId = null;
            }
            setDirty();
            return true;
        }
    }

    public boolean updateStatus(UUID playerId, UUID bodyId, CloneBodyStatus newStatus) {
        if (playerId == null || bodyId == null || newStatus == null) {
            return false;
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null) {
                return false;
            }
            int idx = entry.indexOf(bodyId);
            if (idx < 0) {
                return false;
            }
            CloneBodyRecord current = entry.bodies.get(idx);
            if (current.status() != newStatus) {
                entry.bodies.set(idx, current.withStatus(newStatus));
                if (newStatus == CloneBodyStatus.DESTROYED && bodyId.equals(entry.activeBodyId)) {
                    entry.activeBodyId = null;
                }
                if (newStatus != CloneBodyStatus.READY && bodyId.equals(entry.preferredRespawnBodyId)) {
                    entry.preferredRespawnBodyId = null;
                }
                setDirty();
            }
            return true;
        }
    }

    public boolean updateGrowthProgress(UUID playerId, UUID bodyId, int progress, boolean markReadyAtHundred) {
        if (playerId == null || bodyId == null) {
            return false;
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null) {
                return false;
            }
            int idx = entry.indexOf(bodyId);
            if (idx < 0) {
                return false;
            }
            CloneBodyRecord current = entry.bodies.get(idx);
            CloneBodyRecord updated = current.withGrowthProgress(progress, markReadyAtHundred);
            if (updated.growthProgress() != current.growthProgress() || updated.status() != current.status()) {
                entry.bodies.set(idx, updated);
                setDirty();
            }
            return true;
        }
    }

    public void clearPlayer(UUID playerId) {
        if (playerId == null) {
            return;
        }
        synchronized (this.lock) {
            if (this.players.remove(playerId) != null) {
                setDirty();
            }
        }
    }

    /**
     * Atomically applies a source body snapshot update and activates the target body in a single dirty write.
     */
    public boolean commitBodyTransfer(
            UUID playerId,
            CloneBodyRecord updatedPreviousBody,
            UUID targetBodyId,
            long timestamp
    ) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(updatedPreviousBody, "updatedPreviousBody");
        Objects.requireNonNull(targetBodyId, "targetBodyId");
        if (updatedPreviousBody.bodyId().equals(targetBodyId)) {
            return false;
        }
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null) {
                return false;
            }
            int targetIdx = entry.indexOf(targetBodyId);
            if (targetIdx < 0) {
                return false;
            }
            entry.upsert(updatedPreviousBody);
            int refreshedTargetIdx = entry.indexOf(targetBodyId);
            CloneBodyRecord target = entry.bodies.get(refreshedTargetIdx);
            entry.bodies.set(refreshedTargetIdx, target.withStatusAndTimestamp(CloneBodyStatus.ACTIVE, timestamp));
            entry.activeBodyId = targetBodyId;
            setDirty();
            return true;
        }
    }

    /**
     * Atomically consumes the respawn clone body (removing it from available capsule bodies),
     * clears {@code preferredRespawnBodyId} if it matched, and removes the old active body record.
     */
    public boolean commitEmergencyRespawn(UUID playerId, UUID consumedCloneBodyId) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(consumedCloneBodyId, "consumedCloneBodyId");
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null) {
                return false;
            }
            int idx = entry.indexOf(consumedCloneBodyId);
            if (idx < 0) {
                return false;
            }
            CloneBodyRecord consumed = entry.bodies.remove(idx);
            entry.activeBodyName = (consumed.customName() != null && !consumed.customName().isBlank())
                    ? consumed.customName()
                    : entry.activeBodyName;
            if (entry.activeBodyId != null) {
                int oldIdx = entry.indexOf(entry.activeBodyId);
                if (oldIdx >= 0) {
                    entry.bodies.remove(oldIdx);
                }
                entry.activeBodyId = null;
            }
            if (consumedCloneBodyId.equals(entry.preferredRespawnBodyId)) {
                entry.preferredRespawnBodyId = null;
            }
            setDirty();
            return true;
        }
    }

    /**
     * Atomically removes the consumed target clone from its capsule and stores the player's
     * previous body record as {@link CloneBodyStatus#READY} inside the chosen capsule.
     */
    public boolean commitCapsuleSwap(
            UUID playerId,
            UUID consumedTargetBodyId,
            @Nullable CloneBodyRecord storedPreviousBody
    ) {
        return commitCapsuleSwap(playerId, consumedTargetBodyId, storedPreviousBody, null);
    }

    /**
     * Atomically removes the consumed target clone (preserving its name as {@code activeBodyName})
     * and stores the player's previous body record as {@link CloneBodyStatus#READY} inside the chosen capsule.
     */
    public boolean commitCapsuleSwap(
            UUID playerId,
            UUID consumedTargetBodyId,
            @Nullable CloneBodyRecord storedPreviousBody,
            @Nullable String newActiveBodyName
    ) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(consumedTargetBodyId, "consumedTargetBodyId");
        synchronized (this.lock) {
            PlayerCloneEntry entry = this.players.get(playerId);
            if (entry == null) {
                return false;
            }
            int targetIdx = entry.indexOf(consumedTargetBodyId);
            if (targetIdx < 0) {
                return false;
            }
            CloneBodyRecord consumed = entry.bodies.remove(targetIdx);
            String resolvedNewName = (newActiveBodyName != null && !newActiveBodyName.isBlank())
                    ? newActiveBodyName.trim()
                    : consumed.customName();
            entry.activeBodyName = (resolvedNewName != null && !resolvedNewName.isBlank()) ? resolvedNewName : null;

            if (consumedTargetBodyId.equals(entry.preferredRespawnBodyId)) {
                entry.preferredRespawnBodyId = null;
            }
            if (entry.activeBodyId != null && entry.activeBodyId.equals(consumedTargetBodyId)) {
                entry.activeBodyId = null;
            }
            if (storedPreviousBody != null) {
                // Enforce strict "1 clone = 1 capsule": remove any stale record at the destination pos for this player,
                // and refuse to overwrite a live clone belonging to a different player.
                BlockPos storePos = storedPreviousBody.capsulePos();
                if (storePos != null) {
                    if (isCapsuleOccupiedByOther(storedPreviousBody.dimension(), storePos, storedPreviousBody.bodyId())) {
                        return false;
                    }
                    entry.bodies.removeIf(r -> r.status() == CloneBodyStatus.DESTROYED
                            && r.dimension().equals(storedPreviousBody.dimension())
                            && storePos.equals(r.capsulePos()));
                }
                entry.upsert(storedPreviousBody);
            }
            entry.activeBodyId = null;
            setDirty();
            return true;
        }
    }

    private PlayerCloneEntry getOrCreateEntry(UUID playerId) {
        return this.players.computeIfAbsent(playerId, ignored -> new PlayerCloneEntry());
    }

    public record CapsuleBodyMatch(UUID ownerId, CloneBodyRecord body) {
    }

    private static final class PlayerCloneEntry {
        @Nullable
        UUID activeBodyId;
        @Nullable
        String activeBodyName;
        @Nullable
        UUID preferredRespawnBodyId;
        final List<CloneBodyRecord> bodies = new ArrayList<>();

        int indexOf(UUID bodyId) {
            for (int i = 0; i < this.bodies.size(); i++) {
                if (this.bodies.get(i).bodyId().equals(bodyId)) {
                    return i;
                }
            }
            return -1;
        }

        @Nullable
        CloneBodyRecord findById(UUID bodyId) {
            int idx = indexOf(bodyId);
            return idx >= 0 ? this.bodies.get(idx) : null;
        }

        void upsert(CloneBodyRecord record) {
            int idx = indexOf(record.bodyId());
            if (idx >= 0) {
                this.bodies.set(idx, record);
            } else {
                this.bodies.add(record);
            }
        }
    }
}

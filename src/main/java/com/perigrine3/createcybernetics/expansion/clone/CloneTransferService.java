package com.perigrine3.createcybernetics.expansion.clone;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.CyberwareDurabilityCategory;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.attributes.ModAttributes;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.durability.CyberwareDurabilityManager;
import com.perigrine3.createcybernetics.common.organs.CyberwareDeathReset;
import com.perigrine3.createcybernetics.common.surgery.DefaultOrgans;
import com.perigrine3.createcybernetics.common.surgery.RobosurgeonSlotMap;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import com.perigrine3.createcybernetics.expansion.event.HeartExpansionEvents;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.item.cyberware.arm.ArmCannonItem;
import com.perigrine3.createcybernetics.item.cyberware.bone.SpinalInjectorItem;
import com.perigrine3.createcybernetics.item.generic.XPCapsuleItem;
import com.perigrine3.createcybernetics.util.ModTags;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiPredicate;

/**
 * Server-side singleton orchestrating consciousness transfer between registered clone bodies
 * and emergency death interception when a backup clone capsule is available.
 *
 * <p>Event ordering on {@link LivingDeathEvent}:
 * <ul>
 *   <li>{@link EventPriority#HIGHEST} — Emergency Defibrillator ({@code HeartExpansionEvents})</li>
 *   <li>{@link EventPriority#HIGH} — Emergency clone transfer (this service)</li>
 *   <li>{@link EventPriority#NORMAL} — Standard death handling ({@code CyberwareDeathReset})</li>
 * </ul>
 */
public final class CloneTransferService {

    private static final Logger LOGGER = LoggerFactory.getLogger(CloneTransferService.class);

    public static final ResourceLocation DEFAULT_CAPSULE_BLOCK_ID = ExpansionIds.of("clone_capsule");
    public static final TagKey<Block> CLONE_CAPSULES_TAG = BlockTags.create(ExpansionIds.of("clone_capsules"));

    private static final CloneTransferService INSTANCE = new CloneTransferService();
    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);

    private volatile BiPredicate<ServerLevel, BlockPos> capsuleValidator = CloneTransferService::defaultIsCapsulePresent;

    private CloneTransferService() {
    }

    public static CloneTransferService getInstance() {
        return INSTANCE;
    }

    public static void register() {
        if (REGISTERED.compareAndSet(false, true)) {
            NeoForge.EVENT_BUS.register(INSTANCE);
        }
    }

    /**
     * Allows future clone capsule modules (Stage 4B+) to supply a custom capsule integrity/power validator.
     * Passing {@code null} restores the default block-id / tag check.
     */
    public void setCapsuleValidator(@Nullable BiPredicate<ServerLevel, BlockPos> validator) {
        this.capsuleValidator = (validator != null) ? validator : CloneTransferService::defaultIsCapsulePresent;
    }

    /**
     * Transfers the player's consciousness to the target {@link CloneBodyStatus#READY} body.
     * If the player's current active body is bound to a valid working capsule, it is placed into
     * {@link CloneBodyStatus#READY}; otherwise it is marked {@link CloneBodyStatus#DESTROYED}.
     */
    public CloneTransferResult transferToBody(ServerPlayer player, UUID targetBodyId) {
        return transferToBody(player, targetBodyId, null, null, false);
    }

    /**
     * Transfers the player's consciousness to {@code targetBodyId} with explicit source capsule context.
     *
     * @param player          the player being transferred (server-side)
     * @param targetBodyId    UUID of the destination clone body owned by {@code player}
     * @param sourceDimension optional explicit dimension of the departure capsule
     * @param sourceCapsulePos optional explicit coordinates of the departure capsule
     * @param emergency       when {@code true}, the previous body is unconditionally marked {@link CloneBodyStatus#DESTROYED}
     */
    public CloneTransferResult transferToBody(
            ServerPlayer player,
            UUID targetBodyId,
            @Nullable ResourceKey<Level> sourceDimension,
            @Nullable BlockPos sourceCapsulePos,
            boolean emergency
    ) {
        if (player == null || player.level().isClientSide()) {
            return CloneTransferResult.failure(
                    CloneTransferResult.Status.INVALID_PLAYER,
                    targetBodyId,
                    "Player must be a server-side ServerPlayer"
            );
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return CloneTransferResult.failure(
                    CloneTransferResult.Status.INVALID_PLAYER,
                    targetBodyId,
                    "MinecraftServer is unavailable"
            );
        }
        if (targetBodyId == null) {
            return CloneTransferResult.failure(
                    CloneTransferResult.Status.TARGET_NOT_FOUND,
                    null,
                    "Target body ID is null"
            );
        }

        UUID playerId = player.getUUID();
        CloneRegistrySavedData registry = CloneRegistrySavedData.get(server);

        // 1. Validate target exists, belongs to this player, is not already active, and is READY.
        Optional<UUID> activeBodyIdOpt = registry.getActiveBodyId(playerId);
        if (activeBodyIdOpt.isPresent() && activeBodyIdOpt.get().equals(targetBodyId)) {
            return CloneTransferResult.failure(
                    CloneTransferResult.Status.TARGET_NOT_READY,
                    targetBodyId,
                    "Target clone body is already active"
            );
        }
        Optional<CloneBodyRecord> targetOpt = registry.getBody(playerId, targetBodyId);
        if (targetOpt.isEmpty()) {
            return CloneTransferResult.failure(
                    CloneTransferResult.Status.TARGET_NOT_FOUND,
                    targetBodyId,
                    "Target clone body not found for player " + playerId
            );
        }
        CloneBodyRecord target = targetOpt.get();
        if (target.status() != CloneBodyStatus.READY) {
            return CloneTransferResult.failure(
                    CloneTransferResult.Status.TARGET_NOT_READY,
                    targetBodyId,
                    "Target clone body status is " + target.status() + " (expected READY)"
            );
        }

        // 2. Load destination chunk and verify capsule block is present & working.
        ServerLevel targetLevel = server.getLevel(target.dimension());
        if (targetLevel == null) {
            return CloneTransferResult.failure(
                    CloneTransferResult.Status.DIMENSION_UNAVAILABLE,
                    targetBodyId,
                    "Target dimension is unavailable: " + target.dimension().location()
            );
        }
        BlockPos targetCapsulePos = target.capsulePos();
        if (targetCapsulePos == null || !isCapsuleWorking(targetLevel, targetCapsulePos)) {
            return CloneTransferResult.failure(
                    CloneTransferResult.Status.CAPSULE_MISSING,
                    targetBodyId,
                    "Target clone capsule is missing or invalid at " + targetCapsulePos
            );
        }

        return executeValidatedTransfer(player, server, registry, target, targetLevel, targetCapsulePos, sourceDimension, sourceCapsulePos, emergency);
    }

    /**
     * Intercepts player death when {@link ExpansionConfig#emergencyCloneTransfer} is enabled and
     * at least one {@link CloneBodyStatus#READY} clone body exists inside a working capsule.
     *
     * @return {@code true} if death was intercepted and emergency transfer succeeded
     */
    public boolean handleCloneDeath(LivingDeathEvent event, ServerPlayer player) {
        if (event == null || event.isCanceled() || player == null || player.level().isClientSide()) {
            return false;
        }
        if (!isEmergencyTransferEnabled()) {
            return false;
        }
        // Never intercept deaths inside Cyberspace (handled separately by CyberspaceTravelManager).
        if (player.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) {
            return false;
        }

        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(server);
        UUID playerId = player.getUUID();
        UUID activeBodyId = registry.getActiveBodyId(playerId).orElse(null);

        ResolvedTarget backup = findFirstWorkingBackup(server, registry, playerId, activeBodyId);
        if (backup == null) {
            return false;
        }

        // Capture death context before canceling or mutating player state.
        ServerLevel deathLevel = player.serverLevel();
        Vec3 deathPos = player.position();
        boolean implantCaused = CyberwareDeathReset.isImplantCaused(event.getSource());
        boolean keepImplants = CyberwareDeathReset.shouldKeepCyberware(player, implantCaused);

        // Cancel standard death screen so the player transfers straight into the backup clone.
        event.setCanceled(true);

        // Snapshot current (dying) body BEFORE transfer so the DESTROYED record stays intact.
        CloneBodyRecord destroyedSnapshot = buildCurrentBodySnapshot(
                player,
                server,
                registry,
                deathLevel.dimension(),
                player.blockPosition(),
                CloneBodyStatus.DESTROYED,
                System.currentTimeMillis()
        );

        // Stage death drops in memory first so a failed transfer cannot duplicate drops or wipe XP.
        PlayerCyberwareData oldData = player.getData(ModAttachments.CYBERWARE);
        PendingDeathDrops pendingDrops = PendingDeathDrops.EMPTY;
        if (oldData != null) {
            pendingDrops = keepImplants
                    ? collectBrokenNonDefaultImplants(oldData)
                    : collectOldBodyImplantsOnDeath(player, deathLevel, oldData);
        }

        CloneTransferResult result = applyTransfer(
                player,
                registry,
                destroyedSnapshot,
                backup.body(),
                backup.level(),
                backup.capsulePos(),
                true
        );
        if (!result.isSuccess()) {
            LOGGER.warn("Emergency clone transfer failed for player {} -> {}: {}",
                    playerId, backup.body().bodyId(), result.message());
            event.setCanceled(false);
            return false;
        }

        // Only spawn drops and consume XP after transfer has committed cleanly.
        for (ItemStack drop : pendingDrops.drops()) {
            spawnDropAt(deathLevel, deathPos, drop);
        }
        if (pendingDrops.clearXp()) {
            player.setExperienceLevels(0);
            player.setExperiencePoints(0);
        }
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.isCanceled()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            handleCloneDeath(event, player);
        }
    }

    public boolean isCapsuleWorking(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null || !level.isInWorldBounds(pos)) {
            return false;
        }
        if (!ensureChunkLoaded(level, pos)) {
            return false;
        }
        return this.capsuleValidator.test(level, pos);
    }

    private CloneTransferResult executeValidatedTransfer(
            ServerPlayer player,
            MinecraftServer server,
            CloneRegistrySavedData registry,
            CloneBodyRecord target,
            ServerLevel targetLevel,
            BlockPos targetCapsulePos,
            @Nullable ResourceKey<Level> explicitSourceDimension,
            @Nullable BlockPos explicitSourceCapsulePos,
            boolean emergency
    ) {
        UUID playerId = player.getUUID();
        Optional<CloneBodyRecord> existingActiveOpt = registry.getActiveBody(playerId);

        ResourceKey<Level> sourceDim = explicitSourceDimension != null
                ? explicitSourceDimension
                : existingActiveOpt.map(CloneBodyRecord::dimension).orElse(player.level().dimension());
        BlockPos sourceCapsulePos = explicitSourceCapsulePos != null
                ? explicitSourceCapsulePos
                : existingActiveOpt.map(CloneBodyRecord::capsulePos).orElse(null);

        boolean hasValidSourceCapsule = false;
        if (!emergency && sourceCapsulePos != null) {
            ServerLevel sourceLevel = server.getLevel(sourceDim);
            hasValidSourceCapsule = sourceLevel != null && isCapsuleWorking(sourceLevel, sourceCapsulePos);
        }

        CloneBodyStatus previousStatus = (!emergency && hasValidSourceCapsule)
                ? CloneBodyStatus.READY
                : CloneBodyStatus.DESTROYED;

        CloneBodyRecord previousSnapshot = buildCurrentBodySnapshot(
                player,
                server,
                registry,
                sourceDim,
                sourceCapsulePos,
                previousStatus,
                System.currentTimeMillis()
        );

        return applyTransfer(player, registry, previousSnapshot, target, targetLevel, targetCapsulePos, emergency);
    }

    private CloneTransferResult applyTransfer(
            ServerPlayer player,
            CloneRegistrySavedData registry,
            CloneBodyRecord previousSnapshot,
            CloneBodyRecord target,
            ServerLevel targetLevel,
            BlockPos targetCapsulePos,
            boolean emergency
    ) {
        try {
            UUID playerId = player.getUUID();
            if (previousSnapshot.bodyId().equals(target.bodyId())) {
                return CloneTransferResult.failure(
                        CloneTransferResult.Status.TARGET_NOT_READY,
                        target.bodyId(),
                        "Cannot transfer a clone body into itself"
                );
            }
            Optional<CloneBodyRecord> verifiedTargetOpt = registry.getBody(playerId, target.bodyId());
            if (verifiedTargetOpt.isEmpty() || verifiedTargetOpt.get().status() != CloneBodyStatus.READY) {
                return CloneTransferResult.failure(
                        CloneTransferResult.Status.TARGET_NOT_READY,
                        target.bodyId(),
                        "Target clone body is no longer READY"
                );
            }

            Optional<CloneBodyRecord> previousActiveOpt = registry.getActiveBody(playerId);
            HolderLookup.Provider provider = player.registryAccess();
            PlayerCyberwareData cyberwareData = player.getData(ModAttachments.CYBERWARE);
            ExpansionPlayerState expansionState = ExpansionAttachments.get(player);

            // Remove hooks/modifiers belonging to the old body before replacing cyberware data.
            if (cyberwareData != null) {
                invokeRemovedHooks(player, cyberwareData);
            }
            clearStaleHumanityModifiers(player);

            if (emergency) {
                player.clearFire();
                player.removeAllEffects();
                player.setAirSupply(player.getMaxAirSupply());
            }

            // 4. Load target body's cyberware & expansion state.
            if (cyberwareData != null) {
                // PlayerCyberwareData.clear() omits faceplateMaskInv; clear it explicitly to prevent cross-body leaks/dupes.
                cyberwareData.clearFaceplateMaskInventory();
                CompoundTag targetCyberwareNbt = target.cyberwareNbt();
                if (targetCyberwareNbt.isEmpty()) {
                    cyberwareData.resetToDefaultOrgans();
                } else {
                    cyberwareData.deserializeNBT(targetCyberwareNbt, provider);
                }
                if (cyberwareData.getFaceplateMaskStack().isEmpty()
                        && player.getPersistentData().getBoolean("cc_faceplate_active")) {
                    clearFaceplateAlias(player);
                }
                invokeInstalledHooks(player, cyberwareData);
                cyberwareData.recomputeHumanityBaseFromInstalled(player);
                cyberwareData.setDirty();
            }

            CompoundTag targetExpansionNbt = target.expansionStateNbt();
            expansionState.deserializeNBT(targetExpansionNbt, provider);
            expansionState.markDirty();

            // Restore target body vitals after attributes (including max health) have been recalculated.
            float maxHealth = Math.max(1.0F, player.getMaxHealth());
            float restoredHealth = target.health() > 0.0F
                    ? Mth.clamp(target.health(), 1.0F, maxHealth)
                    : maxHealth;
            player.setHealth(restoredHealth);
            player.getFoodData().setFoodLevel(target.foodLevel());
            player.getFoodData().setSaturation(target.saturation());

            // Commit snapshot of old body + activate target body in global SavedData.
            long now = System.currentTimeMillis();
            boolean committed = registry.commitBodyTransfer(playerId, previousSnapshot, target.bodyId(), now);
            if (!committed) {
                return CloneTransferResult.failure(
                        CloneTransferResult.Status.TRANSFER_FAILED,
                        target.bodyId(),
                        "Failed to commit transfer in CloneRegistrySavedData"
                );
            }

            // Immediately reconcile source & destination capsule block entities to avoid a 20-tick stale cache window.
            MinecraftServer server = targetLevel.getServer();
            previousActiveOpt.ifPresent(prev -> syncCapsuleBlockEntity(server, prev.dimension(), prev.capsulePos()));
            if (previousSnapshot.capsulePos() != null) {
                syncCapsuleBlockEntity(server, previousSnapshot.dimension(), previousSnapshot.capsulePos());
            }
            syncCapsuleBlockEntity(targetLevel, targetCapsulePos);

            // 5. Safely teleport player into/beside the destination capsule.
            ensureChunkLoaded(targetLevel, targetCapsulePos);
            Vec3 dest = findSafeTeleportPos(targetLevel, targetCapsulePos);
            player.teleportTo(targetLevel, dest.x, dest.y, dest.z, player.getYRot(), player.getXRot());
            player.fallDistance = 0.0F;
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
            player.onUpdateAbilities();

            // 6. Clear transient per-player heart caches so old adrenaline/kinetic state cannot leak into the new body.
            HeartExpansionEvents.clearTransientState(playerId);

            // 7. Sync cyberware & expansion state payloads after teleport so cross-dimension respawns receive fresh data.
            ModAttachments.syncCyberware(player);
            ExpansionAttachments.syncNow(player);

            return CloneTransferResult.success(previousSnapshot.bodyId(), target.bodyId());
        } catch (RuntimeException ex) {
            LOGGER.error("Unexpected error transferring player {} to clone body {}",
                    player.getUUID(), target.bodyId(), ex);
            return CloneTransferResult.failure(
                    CloneTransferResult.Status.TRANSFER_FAILED,
                    target.bodyId(),
                    ex.getMessage()
            );
        }
    }

    private CloneBodyRecord buildCurrentBodySnapshot(
            ServerPlayer player,
            MinecraftServer server,
            CloneRegistrySavedData registry,
            ResourceKey<Level> dimension,
            @Nullable BlockPos capsulePos,
            CloneBodyStatus newStatus,
            long timestamp
    ) {
        UUID playerId = player.getUUID();
        HolderLookup.Provider provider = player.registryAccess();

        PlayerCyberwareData currentCyberware = player.getData(ModAttachments.CYBERWARE);
        CompoundTag cyberwareNbt = (currentCyberware != null)
                ? currentCyberware.serializeNBT(provider)
                : new CompoundTag();

        ExpansionPlayerState currentExpansion = ExpansionAttachments.get(player);
        CompoundTag expansionNbt = currentExpansion.serializeNBT(provider);

        Optional<CloneBodyRecord> activeOpt = registry.getActiveBody(playerId);
        UUID bodyId = activeOpt.map(CloneBodyRecord::bodyId)
                .orElseGet(() -> registry.getActiveBodyId(playerId).orElseGet(UUID::randomUUID));
        String customName = activeOpt.map(CloneBodyRecord::customName).orElse("Original");
        int growthProgress = activeOpt.map(CloneBodyRecord::growthProgress).orElse(CloneBodyRecord.MAX_GROWTH);

        return new CloneBodyRecord(
                bodyId,
                customName,
                dimension,
                capsulePos,
                cyberwareNbt,
                expansionNbt,
                player.getHealth(),
                player.getFoodData().getFoodLevel(),
                player.getFoodData().getSaturationLevel(),
                newStatus,
                growthProgress,
                timestamp
        );
    }

    private @Nullable ResolvedTarget findFirstWorkingBackup(
            MinecraftServer server,
            CloneRegistrySavedData registry,
            UUID playerId,
            @Nullable UUID excludeBodyId
    ) {
        List<CloneBodyRecord> readyBodies = registry.getReadyBodies(playerId);
        for (CloneBodyRecord candidate : readyBodies) {
            if (excludeBodyId != null && excludeBodyId.equals(candidate.bodyId())) {
                continue;
            }
            BlockPos capsulePos = candidate.capsulePos();
            if (capsulePos == null) {
                continue;
            }
            ServerLevel level = server.getLevel(candidate.dimension());
            if (level == null) {
                continue;
            }
            if (isCapsuleWorking(level, capsulePos)) {
                return new ResolvedTarget(candidate, level, capsulePos);
            }
        }
        return null;
    }

    private static boolean isEmergencyTransferEnabled() {
        return ExpansionConfig.SPEC.isLoaded() && ExpansionConfig.emergencyCloneTransfer.get();
    }

    private static boolean defaultIsCapsulePresent(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(CLONE_CAPSULES_TAG)) {
            return true;
        }
        ResourceLocation blockKey = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return DEFAULT_CAPSULE_BLOCK_ID.equals(blockKey);
    }

    private static boolean ensureChunkLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, true) != null;
    }

    private static Vec3 findSafeTeleportPos(ServerLevel level, BlockPos capsulePos) {
        // Prefer directly above the capsule if clear.
        BlockPos above = capsulePos.above();
        if (isPassablePair(level, above)) {
            return new Vec3(above.getX() + 0.5D, above.getY(), above.getZ() + 0.5D);
        }
        // Check horizontal neighbors around the capsule base.
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos adjacent = capsulePos.relative(dir);
            if (isPassablePair(level, adjacent)) {
                return new Vec3(adjacent.getX() + 0.5D, adjacent.getY(), adjacent.getZ() + 0.5D);
            }
        }
        // Fallback: capsule center.
        return new Vec3(capsulePos.getX() + 0.5D, capsulePos.getY() + 0.1D, capsulePos.getZ() + 0.5D);
    }

    private static boolean isPassablePair(ServerLevel level, BlockPos feet) {
        BlockState feetState = level.getBlockState(feet);
        BlockState headState = level.getBlockState(feet.above());
        return feetState.getCollisionShape(level, feet).isEmpty()
                && headState.getCollisionShape(level, feet.above()).isEmpty();
    }

    private static void invokeRemovedHooks(ServerPlayer player, PlayerCyberwareData data) {
        for (CyberwareSlot slot : CyberwareSlot.values()) {
            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null) {
                continue;
            }
            for (int i = 0; i < arr.length; i++) {
                InstalledCyberware installed = arr[i];
                if (installed == null || !data.isEnabled(slot, i)) {
                    continue;
                }
                ItemStack stack = installed.getItem();
                if (stack != null && !stack.isEmpty() && stack.getItem() instanceof ICyberwareItem cw) {
                    cw.onRemoved(player, stack);
                }
            }
        }
    }

    private static void invokeInstalledHooks(ServerPlayer player, PlayerCyberwareData data) {
        for (CyberwareSlot slot : CyberwareSlot.values()) {
            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null) {
                continue;
            }
            for (int i = 0; i < arr.length; i++) {
                InstalledCyberware installed = arr[i];
                if (installed == null || !data.isEnabled(slot, i)) {
                    continue;
                }
                ItemStack stack = installed.getItem();
                if (stack != null && !stack.isEmpty() && stack.getItem() instanceof ICyberwareItem cw) {
                    cw.onInstalled(player, stack);
                }
            }
        }
    }

    private static void syncCapsuleBlockEntity(MinecraftServer server, ResourceKey<Level> dimension, @Nullable BlockPos capsulePos) {
        if (server == null || dimension == null || capsulePos == null) {
            return;
        }
        ServerLevel level = server.getLevel(dimension);
        if (level != null && level.isInWorldBounds(capsulePos) && level.isLoaded(capsulePos)) {
            syncCapsuleBlockEntity(level, capsulePos);
        }
    }

    private static void syncCapsuleBlockEntity(ServerLevel level, BlockPos capsulePos) {
        if (level == null || capsulePos == null || !level.isInWorldBounds(capsulePos) || !level.isLoaded(capsulePos)) {
            return;
        }
        if (level.getBlockEntity(capsulePos) instanceof CloningCapsuleBlockEntity be) {
            be.syncWithRegistry(level);
        }
    }

    private static PendingDeathDrops collectBrokenNonDefaultImplants(PlayerCyberwareData data) {
        List<ItemStack> drops = new ArrayList<>();
        data.getAll().forEach((slot, implants) -> {
            if (implants == null) {
                return;
            }
            for (InstalledCyberware installed : implants) {
                if (installed == null || !CyberwareDurabilityManager.isBroken(installed)) {
                    continue;
                }
                ItemStack stack = installed.getItem();
                if (stack == null || stack.isEmpty() || DefaultOrgans.isOrganForSlot(stack, slot)) {
                    continue;
                }
                if (stack.getItem() instanceof ICyberwareItem item
                        && item.getDurabilityCategory(stack, slot) != CyberwareDurabilityCategory.DEFAULT_ORGAN) {
                    drops.add(stack.copy());
                }
            }
        });
        return new PendingDeathDrops(drops, false);
    }

    private static PendingDeathDrops collectOldBodyImplantsOnDeath(
            ServerPlayer player,
            ServerLevel deathLevel,
            PlayerCyberwareData data
    ) {
        HolderLookup.Provider provider = player.registryAccess();
        boolean hadCorticalStack = hasCorticalStackInstalled(data);
        boolean keepInventory = deathLevel.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        int xpPoints = (hadCorticalStack && !keepInventory) ? getTotalXpPoints(player) : 0;
        boolean capsuleDropped = false;
        boolean clearXp = false;
        List<ItemStack> drops = new ArrayList<>();

        for (CyberwareSlot slot : CyberwareSlot.values()) {
            int mappedSize = RobosurgeonSlotMap.mappedSize(slot);
            for (int i = 0; i < mappedSize; i++) {
                InstalledCyberware installed = data.get(slot, i);
                ItemStack installedStack = (installed != null && installed.getItem() != null)
                        ? installed.getItem()
                        : ItemStack.EMPTY;
                ItemStack def = DefaultOrgans.get(slot, i);
                ItemStack effective = !installedStack.isEmpty() ? installedStack : (def == null ? ItemStack.EMPTY : def);
                if (effective.isEmpty()) {
                    continue;
                }

                if (ModItems.BRAINUPGRADES_CORTICALSTACK != null
                        && effective.is(ModItems.BRAINUPGRADES_CORTICALSTACK.get())) {
                    if (hadCorticalStack && !keepInventory && !capsuleDropped) {
                        ItemStack capsule = XPCapsuleItem.makeCapsule(player.getGameProfile().getName(), xpPoints);
                        drops.add(capsule);
                        capsuleDropped = true;
                        clearXp = true;
                    }
                    if (!shouldDropInstalledOnDeath(effective, slot)) {
                        continue;
                    }
                    drops.add(sanitizeStoredInventoryNbt(effective, provider));
                    continue;
                }

                if (shouldDropInstalledOnDeath(effective, slot)) {
                    drops.add(sanitizeStoredInventoryNbt(effective, provider));
                }
            }
        }

        for (int i = 0; i < PlayerCyberwareData.CHIPWARE_SLOT_COUNT; i++) {
            ItemStack st = data.getChipwareStack(i);
            if (st != null && !st.isEmpty() && st.is(ModTags.Items.DATA_SHARDS)) {
                ItemStack copy = st.copy();
                copy.setCount(1);
                drops.add(copy);
            }
        }
        for (int i = 0; i < PlayerCyberwareData.CYBERDECK_SLOT_COUNT; i++) {
            ItemStack st = data.getCyberdeckStack(i);
            if (st != null && !st.isEmpty() && st.is(ModTags.Items.QUICKHACK_SHARDS)) {
                ItemStack copy = st.copy();
                copy.setCount(1);
                drops.add(copy);
            }
        }
        for (int i = 0; i < SpinalInjectorItem.SLOT_COUNT; i++) {
            ItemStack st = data.getSpinalInjectorStack(i);
            if (st != null && !st.isEmpty()) {
                drops.add(st.copy());
            }
        }
        for (int i = 0; i < ArmCannonItem.SLOT_COUNT; i++) {
            ItemStack st = data.getArmCannonStack(i);
            if (st != null && !st.isEmpty()) {
                drops.add(st.copy());
            }
        }
        for (int i = 0; i < PlayerCyberwareData.HEAT_ENGINE_SLOT_COUNT; i++) {
            ItemStack st = data.getHeatEngineStack(i);
            if (st != null && !st.isEmpty()) {
                drops.add(st.copy());
            }
        }
        ItemStack faceplate = data.getFaceplateMaskStack();
        if (faceplate != null && !faceplate.isEmpty()) {
            drops.add(faceplate.copy());
        }

        return new PendingDeathDrops(drops, clearXp);
    }

    private static void clearStaleHumanityModifiers(ServerPlayer player) {
        AttributeInstance instance = player.getAttribute(ModAttributes.HUMANITY);
        if (instance == null) {
            return;
        }
        List<ResourceLocation> toRemove = new ArrayList<>();
        for (AttributeModifier modifier : instance.getModifiers()) {
            ResourceLocation id = modifier.id();
            if (CreateCybernetics.MODID.equals(id.getNamespace())) {
                String path = id.getPath();
                if (path.startsWith("humanity_penalty_")
                        || path.startsWith("humanity_bonus_")
                        || path.startsWith("humanity_cyberware_cost_")
                        || "humanity_mod".equals(path)) {
                    toRemove.add(id);
                }
            }
        }
        for (ResourceLocation id : toRemove) {
            instance.removeModifier(id);
        }
    }

    private static void clearFaceplateAlias(ServerPlayer player) {
        CompoundTag persistent = player.getPersistentData();
        persistent.remove("cc_faceplate_alias");
        persistent.putBoolean("cc_faceplate_active", false);
        player.setCustomName(null);
        player.setCustomNameVisible(false);
        player.refreshDisplayName();
        player.refreshTabListName();
    }

    private static boolean shouldDropInstalledOnDeath(ItemStack stack, CyberwareSlot slot) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof ICyberwareItem cw) {
            return cw.dropsOnDeath(stack, slot);
        }
        return true;
    }

    private static ItemStack sanitizeStoredInventoryNbt(ItemStack stack, HolderLookup.Provider provider) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = stack.copy();
        copy.setCount(1);
        if (ModItems.BONEUPGRADES_SPINALINJECTOR != null && copy.is(ModItems.BONEUPGRADES_SPINALINJECTOR.get())) {
            SimpleContainer empty = new SimpleContainer(SpinalInjectorItem.SLOT_COUNT);
            int[] counts = new int[SpinalInjectorItem.SLOT_COUNT];
            SpinalInjectorItem.saveIntoInstalledStack(copy, provider, empty, counts);
            return copy;
        }
        if (ModItems.ARMUPGRADES_ARMCANNON != null && copy.is(ModItems.ARMUPGRADES_ARMCANNON.get())) {
            SimpleContainer empty = new SimpleContainer(ArmCannonItem.SLOT_COUNT);
            ArmCannonItem.saveIntoInstalledStack(copy, provider, empty);
            return copy;
        }
        return copy;
    }

    private static boolean hasCorticalStackInstalled(PlayerCyberwareData data) {
        if (ModItems.BRAINUPGRADES_CORTICALSTACK == null) {
            return false;
        }
        for (CyberwareSlot slot : CyberwareSlot.values()) {
            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null) {
                continue;
            }
            for (InstalledCyberware installed : arr) {
                if (installed == null) {
                    continue;
                }
                ItemStack st = installed.getItem();
                if (st != null && !st.isEmpty() && st.is(ModItems.BRAINUPGRADES_CORTICALSTACK.get())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int getTotalXpPoints(ServerPlayer player) {
        int level = player.experienceLevel;
        int base;
        if (level <= 16) {
            base = level * level + 6 * level;
        } else if (level <= 31) {
            base = (int) (2.5D * level * level - 40.5D * level + 360.0D);
        } else {
            base = (int) (4.5D * level * level - 162.5D * level + 2220.0D);
        }
        int within = Math.round(player.experienceProgress * (float) player.getXpNeededForNextLevel());
        return Math.max(0, base + within);
    }

    private static void spawnDropAt(ServerLevel level, Vec3 pos, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        ItemEntity drop = new ItemEntity(level, pos.x, pos.y + 0.25D, pos.z, stack);
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
    }

    private record ResolvedTarget(CloneBodyRecord body, ServerLevel level, BlockPos capsulePos) {
    }

    private record PendingDeathDrops(List<ItemStack> drops, boolean clearXp) {
        private static final PendingDeathDrops EMPTY = new PendingDeathDrops(List.of(), false);
    }
}

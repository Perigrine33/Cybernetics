package com.perigrine3.createcybernetics.expansion.clone;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.humanity.DataIntegrityHandler;
import com.perigrine3.createcybernetics.common.humanity.HumanityAttributeModifiers;
import com.perigrine3.createcybernetics.common.surgery.DefaultOrgans;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeHelper;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.item.cyberware.CustomCyberwareItem;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;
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

    private static final int DEFAULT_ENERGY_CAPACITY = 500000;
    private static final int DEFAULT_ENERGY_MAX_RECEIVE = 2000;
    private static final int DEFAULT_ENERGY_PER_GROWTH_TICK = 50;
    private static final int DEFAULT_GROWTH_TICKS_BASE = 6000;
    private static final double DEFAULT_KINETIC_SPEED_MULTIPLIER = 2.0D;
    private static final double DEFAULT_KINETIC_ENERGY_EFFICIENCY = 0.65D;
    private static final int DEFAULT_BIOMASS_COST = 16;
    private static final int DEFAULT_REDSTONE_DUST_ENERGY = 2500;
    private static final int DEFAULT_REDSTONE_BLOCK_ENERGY = 22500;
    private static final int DEFAULT_REDSTONE_SIGNAL_ENERGY_PER_TICK = 5;

    private static final String TAG_OWNER_UUID = "OwnerUuid";
    private static final String TAG_OWNER_NAME = "OwnerName";
    private static final String TAG_STORED_BODY_ID = "StoredBodyId";
    private static final String TAG_GROWTH_PROGRESS = "GrowthProgress";
    private static final String TAG_GROWTH_TICK_ACCUMULATOR = "GrowthTickAccumulator";
    private static final String TAG_LAST_KINETIC_RPM = "LastKineticRpm";
    private static final String TAG_ENERGY = "Energy";
    private static final String TAG_BODY_CYBERWARE = "BodyCyberware";
    private static final String TAG_POWER_SLOT = "PowerSlot";
    private static final String TAG_REDSTONE_POWERED = "RedstonePowered";

    @Nullable
    private UUID ownerUuid;
    @Nullable
    private String ownerName;
    @Nullable
    private UUID storedBodyId;
    private int growthProgress = 0;
    private double growthTickAccumulator = 0.0D;
    private float lastKineticRpm = 0.0F;
    private int ticker = 0;
    private boolean lastRedstonePowered = false;
    @Nullable
    private CloneBodyStatus cachedBodyStatus;
    private final CapsuleEnergyStorage energyStorage;
    private final ItemStackHandler powerSlot;
    @Nullable
    private PlayerCyberwareData bodyCyberware;

    public CloningCapsuleBlockEntity(BlockPos pos, BlockState state) {
        super(CloneBlocks.CLONING_CAPSULE_BE.get(), pos, state);
        this.energyStorage = new CapsuleEnergyStorage(this, getConfiguredEnergyCapacity(), getConfiguredEnergyMaxReceive());
        this.powerSlot = new ItemStackHandler(1) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return isPowerItem(stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                CloningCapsuleBlockEntity.this.setChanged();
            }
        };
    }

    public static boolean isPowerItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.REDSTONE) || stack.is(Items.REDSTONE_BLOCK)) {
            return true;
        }
        IEnergyStorage cap = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return cap != null && cap.canExtract();
    }

    public ItemStackHandler getPowerSlot() {
        return this.powerSlot;
    }

    public boolean isRedstoneSignalPowered() {
        return this.lastRedstonePowered;
    }

    @Nullable
    public UUID getOwnerUuid() {
        return this.ownerUuid;
    }

    @Nullable
    public String getOwnerName() {
        return this.ownerName;
    }

    public void setOwnerUuid(@Nullable UUID ownerUuid) {
        setOwner(ownerUuid, this.ownerName);
    }

    public void setOwner(@Nullable UUID ownerUuid, @Nullable String ownerName) {
        this.ownerUuid = ownerUuid;
        if (ownerName != null && !ownerName.isBlank()) {
            this.ownerName = ownerName;
        } else if (ownerUuid == null) {
            this.ownerName = null;
        }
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

        // Redstone signal trickle power into the capsule base (sampled every 4 ticks to cut neighbor queries by 75%).
        if ((be.ticker % 4) == 0) {
            boolean signalPowered = sl.hasNeighborSignal(pos);
            if (signalPowered != be.lastRedstonePowered) {
                be.lastRedstonePowered = signalPowered;
                be.setChanged();
                be.syncToClients();
            }
            if (signalPowered && be.energyStorage.getEnergyStored() < be.energyStorage.getMaxEnergyStored()) {
                int signalFe = getConfiguredRedstoneSignalEnergyPerTick();
                if (signalFe > 0) {
                    be.energyStorage.receiveInternal(signalFe * 4);
                }
            }
        }

        // Convert items in the redstone/FE power slot into internal capsule charge.
        be.processPowerSlot();

        boolean growing = be.cachedBodyStatus == CloneBodyStatus.GROWING;
        int kineticInterval = growing ? 10 : 40;
        if (be.ticker % kineticInterval == 0) {
            float sampledRpm = CreateKineticCompat.sampleAdjacentKineticRpm(sl, pos);
            if (Float.compare(sampledRpm, be.lastKineticRpm) != 0) {
                be.lastKineticRpm = sampledRpm;
                be.setChanged();
                be.syncToClients();
            }
        }

        // Reconcile with CloneRegistrySavedData lazily when empty (100t) or occupied (40t), or immediately after load.
        int registryInterval = (be.storedBodyId == null) ? 100 : 40;
        if ((be.storedBodyId != null && be.cachedBodyStatus == null) || be.ticker % registryInterval == 0) {
            be.syncWithRegistry(sl);
        }

        if (be.ticker % 40 == 0 && be.energyStorage.consumePendingSync()) {
            be.syncToClients();
        }

        if (be.storedBodyId == null || be.ownerUuid == null || be.cachedBodyStatus != CloneBodyStatus.GROWING) {
            return;
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(sl);
        Optional<CloneBodyRecord> recordOpt = registry.getBody(be.ownerUuid, be.storedBodyId);
        if (recordOpt.isEmpty()) {
            be.cachedBodyStatus = null;
            return;
        }

        CloneBodyRecord record = recordOpt.get();
        if (record.status() != CloneBodyStatus.GROWING) {
            be.cachedBodyStatus = record.status();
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
            if (newProgress >= 100) {
                be.cachedBodyStatus = CloneBodyStatus.READY;
            }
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
            this.ownerName = player.getGameProfile().getName();
        } else if (!this.ownerUuid.equals(player.getUUID())) {
            String displayOwner = (this.ownerName != null && !this.ownerName.isBlank()) ? this.ownerName : "another player";
            player.displayClientMessage(
                    Component.translatable("message.createcybernetics.clone_capsule.not_owner", displayOwner)
                            .withStyle(ChatFormatting.RED),
                    true
            );
            return false;
        } else if (this.ownerName == null || !this.ownerName.equals(player.getGameProfile().getName())) {
            this.ownerName = player.getGameProfile().getName();
        }

        syncWithRegistry(sl);

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(sl);
        if (this.storedBodyId != null) {
            Optional<CloneBodyRecord> existingOpt = registry.getBody(this.ownerUuid, this.storedBodyId);
            if (existingOpt.isPresent() && existingOpt.get().status() != CloneBodyStatus.DESTROYED) {
                return false;
            }
        }
        // Strict "1 clone = 1 capsule": block starting growth if any live clone record is already bound to this position.
        if (registry.isCapsuleOccupiedByOther(sl.dimension(), this.worldPosition, null)) {
            return false;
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
        this.cachedBodyStatus = CloneBodyStatus.GROWING;
        this.growthProgress = 0;
        this.growthTickAccumulator = 0.0D;
        setChanged();
        syncToClients();
        return true;
    }

    private void processPowerSlot() {
        int space = this.energyStorage.getMaxEnergyStored() - this.energyStorage.getEnergyStored();
        if (space <= 0) {
            return;
        }
        ItemStack stack = this.powerSlot.getStackInSlot(0);
        if (stack.isEmpty()) {
            return;
        }
        if (stack.is(Items.REDSTONE)) {
            int energy = getConfiguredRedstoneDustEnergy();
            if (space >= Math.min(energy, 100)) {
                this.powerSlot.extractItem(0, 1, false);
                this.energyStorage.receiveInternal(energy);
            }
            return;
        }
        if (stack.is(Items.REDSTONE_BLOCK)) {
            int energy = getConfiguredRedstoneBlockEnergy();
            if (space >= Math.min(energy, 500)) {
                this.powerSlot.extractItem(0, 1, false);
                this.energyStorage.receiveInternal(energy);
            }
            return;
        }
        IEnergyStorage itemEnergy = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (itemEnergy != null && itemEnergy.canExtract()) {
            int extractable = itemEnergy.extractEnergy(Math.min(space, getConfiguredEnergyMaxReceive()), true);
            if (extractable > 0) {
                int accepted = this.energyStorage.receiveInternal(extractable);
                if (accepted > 0) {
                    itemEnergy.extractEnergy(accepted, false);
                    setChanged();
                }
            }
        }
    }

    /**
     * Clears the stored clone body binding from this capsule (e.g. when a player exits the clone).
     */
    public void clearStoredBody(ServerLevel sl) {
        this.storedBodyId = null;
        this.cachedBodyStatus = null;
        this.bodyCyberware = null;
        this.growthProgress = 0;
        this.growthTickAccumulator = 0.0D;
        setChanged();
        syncToClients();
    }

    /**
     * Binds a {@link CloneBodyRecord} directly into this capsule (e.g. when swapping bodies).
     */
    public void bindStoredBody(ServerLevel sl, CloneBodyRecord record) {
        if (record == null) {
            clearStoredBody(sl);
            return;
        }
        // Enforce strict "1 clone = 1 capsule": refuse to overwrite a different live clone bound here.
        if (this.storedBodyId != null && !this.storedBodyId.equals(record.bodyId())) {
            Optional<CloneBodyRecord> existing = (this.ownerUuid != null)
                    ? CloneRegistrySavedData.get(sl).getBody(this.ownerUuid, this.storedBodyId)
                    : Optional.empty();
            if (existing.isPresent() && existing.get().status() != CloneBodyStatus.DESTROYED) {
                return;
            }
        }
        this.storedBodyId = record.bodyId();
        this.cachedBodyStatus = record.status();
        this.growthProgress = Mth.clamp(record.growthProgress(), 0, 100);
        this.growthTickAccumulator = (this.growthProgress / 100.0D) * Math.max(1, getConfiguredGrowthTicksBase());
        this.bodyCyberware = loadCyberwareFromRecord(record, sl.registryAccess());
        setChanged();
        syncToClients();
    }

    private record InstallFailure(int priority, Component message) {
        static InstallFailure of(int priority, String langKey, Object... args) {
            return new InstallFailure(priority, Component.translatable(langKey, args).withStyle(ChatFormatting.RED));
        }

        static InstallFailure moreRelevant(@Nullable InstallFailure current, @Nullable InstallFailure candidate) {
            if (candidate == null) {
                return current;
            }
            if (current == null || candidate.priority() > current.priority()) {
                return candidate;
            }
            return current;
        }
    }

    /**
     * Finds the best slot index inside {@code supported} for {@code incoming} and installs it automatically
     * (used by Shift+click in the capsule GUI and carried-item auto-install).
     * Organ-replacement implants prioritize replacing their matching default biological organ first.
     */
    public boolean tryAutoInstallImplant(ServerPlayer player, ItemStack incoming) {
        if (player == null || incoming == null || incoming.isEmpty() || !(incoming.getItem() instanceof ICyberwareItem cwItem)) {
            return false;
        }
        Set<CyberwareSlot> supported = cwItem.getSupportedSlots();
        if (supported == null || supported.isEmpty()) {
            sendInstallFailure(player, InstallFailure.of(10, "message.createcybernetics.clone_capsule.install_fail.unsupported_slot"));
            return false;
        }
        if (!(this.level instanceof ServerLevel sl)) {
            return false;
        }
        if (this.ownerUuid == null || this.storedBodyId == null) {
            sendInstallFailure(player, InstallFailure.of(100, "message.createcybernetics.clone_capsule.install_fail.empty"));
            return false;
        }
        if (!this.ownerUuid.equals(player.getUUID())) {
            sendInstallFailure(player, InstallFailure.of(100, "message.createcybernetics.clone_capsule.install_fail.not_owner"));
            return false;
        }
        Optional<CloneBodyRecord> recordOpt = CloneRegistrySavedData.get(sl).getBody(this.ownerUuid, this.storedBodyId);
        if (recordOpt.isEmpty()) {
            sendInstallFailure(player, InstallFailure.of(100, "message.createcybernetics.clone_capsule.install_fail.empty"));
            return false;
        }
        CloneBodyRecord record = recordOpt.get();
        if (record.status() != CloneBodyStatus.GROWING && record.status() != CloneBodyStatus.READY) {
            sendInstallFailure(player, InstallFailure.of(95, "message.createcybernetics.clone_capsule.install_fail.wrong_status", record.status().name()));
            return false;
        }

        ItemStack single = incoming.copyWithCount(1);
        PlayerCyberwareData data = ensureBodyCyberwareLoaded(record, sl.registryAccess());
        InstallFailure bestFailure = null;
        java.util.Map<CyberwareSlot, boolean[]> triedBySlot = new java.util.EnumMap<>(CyberwareSlot.class);

        for (CyberwareSlot slot : supported) {
            if (!cwItem.supportsSlot(single, slot)) {
                bestFailure = InstallFailure.moreRelevant(
                        bestFailure,
                        InstallFailure.of(10, "message.createcybernetics.clone_capsule.install_fail.unsupported_slot")
                );
                continue;
            }
            boolean[] tried = new boolean[slot.size];
            triedBySlot.put(slot, tried);
            boolean replacesSameSlot = cwItem.replacesOrgan(single, slot)
                    && cwItem.getReplacedOrgans(single, slot) != null
                    && cwItem.getReplacedOrgans(single, slot).contains(slot);

            if (replacesSameSlot) {
                // Pass 1A: replace the default biological organ matching this implant's replaced organ tag
                // (e.g. intestines implant replaces ORGANS[1] intestines instead of ORGANS[0] liver).
                TagKey<Item> replacedTag = cwItem.getReplacedOrganItemTag(single, slot);
                if (replacedTag != null) {
                    for (int i = 0; i < slot.size; i++) {
                        InstalledCyberware existing = data.get(slot, i);
                        if (existing != null && existing.getItem() != null
                                && isDefaultOrganAt(existing.getItem(), slot, i)
                                && existing.getItem().is(replacedTag)) {
                            tried[i] = true;
                            InstallFailure fail = attemptInstallImplant(player, incoming, slot, i);
                            if (fail == null) {
                                return true;
                            }
                            bestFailure = InstallFailure.moreRelevant(bestFailure, fail);
                        }
                    }
                }
                // Pass 1B: replace any default biological organ in this slot (e.g. BRAIN[0], LARM[0], HEART[0]).
                for (int i = 0; i < slot.size; i++) {
                    if (tried[i]) {
                        continue;
                    }
                    InstalledCyberware existing = data.get(slot, i);
                    if (existing != null && existing.getItem() != null
                            && isDefaultOrganAt(existing.getItem(), slot, i)) {
                        tried[i] = true;
                        InstallFailure fail = attemptInstallImplant(player, incoming, slot, i);
                        if (fail == null) {
                            return true;
                        }
                        bestFailure = InstallFailure.moreRelevant(bestFailure, fail);
                    }
                }
            }

            // Pass 2: empty slots.
            for (int i = 0; i < slot.size; i++) {
                if (tried[i]) {
                    continue;
                }
                InstalledCyberware existing = data.get(slot, i);
                if (existing == null || existing.getItem() == null || existing.getItem().isEmpty()) {
                    tried[i] = true;
                    InstallFailure fail = attemptInstallImplant(player, incoming, slot, i);
                    if (fail == null) {
                        return true;
                    }
                    bestFailure = InstallFailure.moreRelevant(bestFailure, fail);
                }
            }

            // Pass 3: default organ slots (for non-replacement items if no empty slot worked).
            if (!replacesSameSlot) {
                for (int i = 0; i < slot.size; i++) {
                    if (tried[i]) {
                        continue;
                    }
                    InstalledCyberware existing = data.get(slot, i);
                    if (existing != null && existing.getItem() != null
                            && isDefaultOrganAt(existing.getItem(), slot, i)) {
                        tried[i] = true;
                        InstallFailure fail = attemptInstallImplant(player, incoming, slot, i);
                        if (fail == null) {
                            return true;
                        }
                        bestFailure = InstallFailure.moreRelevant(bestFailure, fail);
                    }
                }
            }
        }

        // Pass 4: fallback across all supported slots (overwrites previous non-default implant if compatible).
        // Kept outside the main loop so multi-slot implants (e.g., Heavy Legs on LLEG/RLEG) fill the other
        // empty/default leg before overwriting an already installed copy on the first leg.
        for (CyberwareSlot slot : supported) {
            boolean[] tried = triedBySlot.get(slot);
            if (tried == null) {
                continue;
            }
            for (int i = 0; i < slot.size; i++) {
                if (tried[i]) {
                    continue;
                }
                InstallFailure fail = attemptInstallImplant(player, incoming, slot, i);
                if (fail == null) {
                    return true;
                }
                bestFailure = InstallFailure.moreRelevant(bestFailure, fail);
            }
        }

        if (bestFailure == null) {
            bestFailure = InstallFailure.of(1, "message.createcybernetics.clone_capsule.install_fail.slot_full");
        }
        sendInstallFailure(player, bestFailure);
        return false;
    }

    /**
     * Installs one cyberware item into the stored clone body's slot using base mod {@code SurgeryController} rules
     * (no custom humanity floor). Sends an actionbar failure reason when rejected.
     */
    public boolean installImplant(ServerPlayer player, ItemStack incoming, CyberwareSlot slot, int index) {
        InstallFailure failure = attemptInstallImplant(player, incoming, slot, index);
        if (failure != null) {
            sendInstallFailure(player, failure);
            return false;
        }
        return true;
    }

    /**
     * Attempts to install {@code incoming} into {@code slot[index]}.
     * Returns {@code null} on success, or an {@link InstallFailure} describing why installation was rejected.
     */
    @Nullable
    private InstallFailure attemptInstallImplant(ServerPlayer player, ItemStack incoming, CyberwareSlot slot, int index) {
        if (player == null || !(this.level instanceof ServerLevel sl)) {
            return InstallFailure.of(1, "message.createcybernetics.clone_capsule.install_fail.generic");
        }
        if (incoming == null || incoming.isEmpty() || slot == null || index < 0 || index >= slot.size) {
            return InstallFailure.of(10, "message.createcybernetics.clone_capsule.install_fail.unsupported_slot");
        }
        if (this.ownerUuid == null || this.storedBodyId == null) {
            return InstallFailure.of(100, "message.createcybernetics.clone_capsule.install_fail.empty");
        }
        if (!this.ownerUuid.equals(player.getUUID())) {
            return InstallFailure.of(100, "message.createcybernetics.clone_capsule.install_fail.not_owner");
        }
        if (!(incoming.getItem() instanceof ICyberwareItem cwItem)) {
            return InstallFailure.of(10, "message.createcybernetics.clone_capsule.install_fail.unsupported_slot");
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(sl);
        Optional<CloneBodyRecord> recordOpt = registry.getBody(this.ownerUuid, this.storedBodyId);
        if (recordOpt.isEmpty()) {
            return InstallFailure.of(100, "message.createcybernetics.clone_capsule.install_fail.empty");
        }
        CloneBodyRecord record = recordOpt.get();
        if (record.status() != CloneBodyStatus.GROWING && record.status() != CloneBodyStatus.READY) {
            return InstallFailure.of(95, "message.createcybernetics.clone_capsule.install_fail.wrong_status", record.status().name());
        }

        ItemStack singleIncoming = incoming.copyWithCount(1);
        if (!cwItem.supportsSlot(singleIncoming, slot)) {
            return InstallFailure.of(15, "message.createcybernetics.clone_capsule.install_fail.unsupported_slot");
        }

        PlayerCyberwareData data = ensureBodyCyberwareLoaded(record, sl.registryAccess());
        // Match base mod SurgeryController.hasAnyRequiredCyberwareItems (OR semantics within the target slot),
        // NOT ICyberwareItem.meetsCyberwareRequirements (which checks AND across every alternative item —
        // blocking eye upgrades that accept ANY of cybereyes / multioptics1..4 / monovision).
        Set<Item> reqItems = cwItem.requiresCyberware(singleIncoming, slot);
        if (reqItems != null && !reqItems.isEmpty()) {
            boolean hasAnyRequiredItem = false;
            for (int i = 0; i < slot.size && !hasAnyRequiredItem; i++) {
                if (i == index) {
                    continue;
                }
                InstalledCyberware installed = data.get(slot, i);
                if (installed == null) {
                    continue;
                }
                ItemStack installedStack = installed.getItem();
                if (installedStack != null && !installedStack.isEmpty() && reqItems.contains(installedStack.getItem())) {
                    hasAnyRequiredItem = true;
                }
            }
            if (!hasAnyRequiredItem) {
                String reqName = reqItems.iterator().next().getDescription().getString();
                return InstallFailure.of(60, "message.createcybernetics.clone_capsule.install_fail.missing_requirement", reqName);
            }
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
                TagKey<Item> firstTag = requiredTags.iterator().next();
                String tagLabel = firstTag != null ? firstTag.location().getPath().replace('_', ' ') : slot.name();
                return InstallFailure.of(55, "message.createcybernetics.clone_capsule.install_fail.missing_requirement", tagLabel);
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
                    return InstallFailure.of(70, "message.createcybernetics.clone_capsule.install_fail.incompatible", otherStack.getHoverName());
                }
                if (otherStack.getItem() instanceof ICyberwareItem otherCw
                        && otherCw.isIncompatibleWith(otherStack, otherSlot, singleIncoming, slot)) {
                    return InstallFailure.of(70, "message.createcybernetics.clone_capsule.install_fail.incompatible", otherStack.getHoverName());
                }
                if (otherSlot == slot) {
                    if (checkIncomingSameSlotBad
                            && cwItem.matchesAnyCyberwareTagAsInstalled(otherStack, otherSlot, incomingSameSlotBadTags)) {
                        return InstallFailure.of(70, "message.createcybernetics.clone_capsule.install_fail.incompatible", otherStack.getHoverName());
                    }
                    if (otherStack.getItem() instanceof ICyberwareItem otherCw) {
                        Set<TagKey<Item>> otherSameSlotBadTags = otherCw.sameSlotIncompatibleCyberwareTags(otherStack, otherSlot);
                        if (otherSameSlotBadTags != null && !otherSameSlotBadTags.isEmpty()
                                && otherCw.matchesAnyCyberwareTagAsInstalled(singleIncoming, slot, otherSameSlotBadTags)) {
                            return InstallFailure.of(70, "message.createcybernetics.clone_capsule.install_fail.incompatible", otherStack.getHoverName());
                        }
                    }
                }
            }
        }

        // Strict Heavy Chrome check: Faraday Circuit cannot coexist with cyberdecks or stored programs (and vice versa).
        boolean incomingIsFaraday = singleIncoming.is(ExpansionItems.BRAINUPGRADES_FARADAY_CIRCUIT.get());
        boolean incomingIsCyberdeckOrProg = HeavyChromeHelper.isCyberdeckOrProgram(singleIncoming);
        if (incomingIsFaraday) {
            for (int i = 0; i < PlayerCyberwareData.CYBERDECK_SLOT_COUNT; i++) {
                ItemStack prog = data.getCyberdeckStack(i);
                if (prog != null && !prog.isEmpty()) {
                    return InstallFailure.of(75, "message.createcybernetics.clone_capsule.install_fail.incompatible", prog.getHoverName());
                }
            }
        } else if (incomingIsCyberdeckOrProg) {
            for (int otherIdx = 0; otherIdx < CyberwareSlot.BRAIN.size; otherIdx++) {
                if (slot == CyberwareSlot.BRAIN && otherIdx == index) {
                    continue;
                }
                InstalledCyberware other = data.get(CyberwareSlot.BRAIN, otherIdx);
                if (other != null && other.getItem() != null
                        && other.getItem().is(ExpansionItems.BRAINUPGRADES_FARADAY_CIRCUIT.get())) {
                    return InstallFailure.of(75, "message.createcybernetics.clone_capsule.install_fail.incompatible", other.getItem().getHoverName());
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
            return InstallFailure.of(65, "message.createcybernetics.clone_capsule.install_fail.stack_limit", maxStacks);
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
        recomputeCloneVitality(data);

        if (!player.getAbilities().instabuild) {
            incoming.shrink(1);
        }

        if (!previousNonDefault.isEmpty()) {
            giveOrDropItem(player, previousNonDefault);
        }
        player.inventoryMenu.broadcastChanges();

        // If the last Heavy Legs implant was overwritten on an inactive clone body, return any cargo stored on that body.
        CompoundTag nextExpansionNbt = record.expansionStateNbt();
        if (previousNonDefault.is(ExpansionItems.LEGUPGRADES_HEAVY_LEGS.get())
                && !data.hasSpecificItem(ExpansionItems.LEGUPGRADES_HEAVY_LEGS.get(), CyberwareSlot.LLEG, CyberwareSlot.RLEG)
                && !nextExpansionNbt.isEmpty()) {
            ExpansionPlayerState bodyState = new ExpansionPlayerState();
            bodyState.deserializeNBT(nextExpansionNbt, sl.registryAccess());
            if (bodyState.hasAnyCargo()) {
                for (ItemStack cargoItem : bodyState.drainCargo()) {
                    if (!cargoItem.isEmpty()) {
                        giveOrDropItem(player, cargoItem);
                    }
                }
                nextExpansionNbt = bodyState.serializeNBT(sl.registryAccess());
            }
        }

        CloneBodyRecord updated = record.withSnapshot(
                data.serializeNBT(sl.registryAccess()),
                nextExpansionNbt,
                record.health(),
                record.foodLevel(),
                record.saturation(),
                record.timestamp()
        );
        registry.upsertBody(this.ownerUuid, updated);
        // Non-blocking warning if Hydraulic Musculature / Heavy Legs are preloaded while SynthSkin is present or Hydraulic Module is missing.
        boolean incomingIsHydraulicConsumer = singleIncoming.is(ExpansionItems.MUSCLEUPGRADES_HYDRAULIC_MUSCULATURE.get())
                || singleIncoming.is(ExpansionItems.LEGUPGRADES_HEAVY_LEGS.get());
        if (incomingIsHydraulicConsumer) {
            if (data.hasSpecificItem(ModItems.SKINUPGRADES_SYNTHSKIN.get(), CyberwareSlot.SKIN)) {
                player.displayClientMessage(
                        Component.translatable("message.createcybernetics.heavy_chrome.warn_synthskin")
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            } else if (!data.hasSpecificItem(ExpansionItems.LUNGSUPGRADES_HYDRAULIC_MODULE.get(), CyberwareSlot.LUNGS)) {
                player.displayClientMessage(
                        Component.translatable("message.createcybernetics.heavy_chrome.warn_no_hydraulic_module")
                                .withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
        } else if (singleIncoming.is(ModItems.SKINUPGRADES_SYNTHSKIN.get())
                && (data.hasSpecificItem(ExpansionItems.MUSCLEUPGRADES_HYDRAULIC_MUSCULATURE.get(), CyberwareSlot.MUSCLE)
                || data.hasSpecificItem(ExpansionItems.LEGUPGRADES_HEAVY_LEGS.get(), CyberwareSlot.LLEG, CyberwareSlot.RLEG))) {
            player.displayClientMessage(
                    Component.translatable("message.createcybernetics.heavy_chrome.warn_synthskin")
                            .withStyle(ChatFormatting.YELLOW),
                    true
            );
        }

        sl.playSound(null, this.worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.55F, 1.35F);
        setChanged();
        syncToClients();
        return null;
    }

    /**
     * Recomputes Humanity from installed implants and initializes Data Integrity when a Cerebral Processing Unit
     * occupies the clone's {@code BRAIN} slot (matching base mod {@code DataIntegrityHandler}).
     */
    private static void recomputeCloneVitality(PlayerCyberwareData data) {
        data.recomputeHumanityBaseFromInstalled();
        if (DataIntegrityHandler.hasCerebralProcessingUnit(data) && !data.hasInitializedDataIntegrity()) {
            data.setDataIntegrity(HumanityAttributeModifiers.getConfiguredBaseHumanity());
        }
    }

    private static void sendInstallFailure(@Nullable ServerPlayer player, @Nullable InstallFailure failure) {
        if (player != null && failure != null && failure.message() != null) {
            player.displayClientMessage(failure.message(), true);
        }
    }

    /**
     * Removes a non-default implant from the stored clone body, restores the slot's default organ if any,
     * returns the removed implant to the player, and persists the change to {@link CloneRegistrySavedData}.
     */
    public boolean removeImplant(ServerPlayer player, CyberwareSlot slot, int index) {
        return removeImplant(player, slot, index, false);
    }

    /**
     * Removes a non-default implant either onto the player's menu cursor (when {@code toCursor} is true
     * and the cursor is empty) or directly into the player's inventory.
     */
    public boolean removeImplant(ServerPlayer player, CyberwareSlot slot, int index, boolean toCursor) {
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

        recomputeCloneVitality(data);
        if (toCursor && player.containerMenu != null && player.containerMenu.getCarried().isEmpty()) {
            player.containerMenu.setCarried(removedStack);
        } else {
            giveOrDropItem(player, removedStack);
        }
        player.containerMenu.broadcastChanges();
        player.inventoryMenu.broadcastChanges();

        // If the last Heavy Legs implant was removed from an inactive clone body, return any cargo stored on that body.
        CompoundTag nextExpansionNbt = record.expansionStateNbt();
        if (removedStack.is(ExpansionItems.LEGUPGRADES_HEAVY_LEGS.get())
                && !data.hasSpecificItem(ExpansionItems.LEGUPGRADES_HEAVY_LEGS.get(), CyberwareSlot.LLEG, CyberwareSlot.RLEG)
                && !nextExpansionNbt.isEmpty()) {
            ExpansionPlayerState bodyState = new ExpansionPlayerState();
            bodyState.deserializeNBT(nextExpansionNbt, sl.registryAccess());
            if (bodyState.hasAnyCargo()) {
                for (ItemStack cargoItem : bodyState.drainCargo()) {
                    if (!cargoItem.isEmpty()) {
                        giveOrDropItem(player, cargoItem);
                    }
                }
                nextExpansionNbt = bodyState.serializeNBT(sl.registryAccess());
            }
        }

        CloneBodyRecord updated = record.withSnapshot(
                data.serializeNBT(sl.registryAccess()),
                nextExpansionNbt,
                record.health(),
                record.foodLevel(),
                record.saturation(),
                record.timestamp()
        );
        registry.upsertBody(this.ownerUuid, updated);
        sl.playSound(null, this.worldPosition, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.45F, 1.4F);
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
                    this.cachedBodyStatus = bound.status();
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
            this.cachedBodyStatus = record.status();
            this.growthProgress = record.growthProgress();
            this.growthTickAccumulator = (this.growthProgress / 100.0D) * Math.max(1, getConfiguredGrowthTicksBase());
            this.bodyCyberware = loadCyberwareFromRecord(record, provider);
            setChanged();
            syncToClients();
        } else if (this.storedBodyId != null || this.bodyCyberware != null) {
            this.storedBodyId = null;
            this.cachedBodyStatus = null;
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

                    // Drop any items stored inside the inactive body's 9-slot Heavy Legs cargo compartment.
                    List<ItemStack> cargoDrops = ExpansionPlayerState.readCargoFromNbt(record.expansionStateNbt(), sl.registryAccess());
                    for (ItemStack cargoStack : cargoDrops) {
                        if (cargoStack == null || cargoStack.isEmpty()) {
                            continue;
                        }
                        ItemEntity cargoEntity = new ItemEntity(sl, dropX, dropY, dropZ, cargoStack.copy());
                        cargoEntity.setDefaultPickUpDelay();
                        sl.addFreshEntity(cargoEntity);
                    }

                    registry.removeBody(this.ownerUuid, this.storedBodyId);
                    if (sl.getServer() != null) {
                        ServerPlayer ownerPlayer = sl.getServer().getPlayerList().getPlayer(this.ownerUuid);
                        if (ownerPlayer != null) {
                            com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads.sendCloneList(ownerPlayer);
                        }
                    }
                }
            }
        }

        // Drop contents of the redstone/FE power slot without duplication.
        ItemStack powerStack = this.powerSlot.getStackInSlot(0);
        if (!powerStack.isEmpty()) {
            ItemEntity powerDrop = new ItemEntity(
                    sl,
                    this.worldPosition.getX() + 0.5D,
                    this.worldPosition.getY() + 0.5D,
                    this.worldPosition.getZ() + 0.5D,
                    powerStack.copy()
            );
            powerDrop.setDefaultPickUpDelay();
            sl.addFreshEntity(powerDrop);
            this.powerSlot.setStackInSlot(0, ItemStack.EMPTY);
        }

        this.storedBodyId = null;
        this.cachedBodyStatus = null;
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
        if (this.ownerName != null && !this.ownerName.isBlank()) {
            tag.putString(TAG_OWNER_NAME, this.ownerName);
        }
        if (this.storedBodyId != null) {
            tag.putUUID(TAG_STORED_BODY_ID, this.storedBodyId);
        }
        tag.putInt(TAG_GROWTH_PROGRESS, this.growthProgress);
        tag.putDouble(TAG_GROWTH_TICK_ACCUMULATOR, this.growthTickAccumulator);
        tag.putFloat(TAG_LAST_KINETIC_RPM, this.lastKineticRpm);
        tag.putInt(TAG_ENERGY, this.energyStorage.getEnergyStored());
        tag.putBoolean(TAG_REDSTONE_POWERED, this.lastRedstonePowered);
        tag.put(TAG_POWER_SLOT, this.powerSlot.serializeNBT(registries));
        if (this.bodyCyberware != null) {
            tag.put(TAG_BODY_CYBERWARE, this.bodyCyberware.serializeNBT(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.ownerUuid = tag.hasUUID(TAG_OWNER_UUID) ? tag.getUUID(TAG_OWNER_UUID) : null;
        this.ownerName = tag.contains(TAG_OWNER_NAME, Tag.TAG_STRING) ? tag.getString(TAG_OWNER_NAME) : null;
        this.storedBodyId = tag.hasUUID(TAG_STORED_BODY_ID) ? tag.getUUID(TAG_STORED_BODY_ID) : null;
        this.cachedBodyStatus = null;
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
        this.lastRedstonePowered = tag.getBoolean(TAG_REDSTONE_POWERED);
        if (tag.contains(TAG_POWER_SLOT, Tag.TAG_COMPOUND)) {
            this.powerSlot.deserializeNBT(registries, tag.getCompound(TAG_POWER_SLOT));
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

    private static int getConfiguredRedstoneDustEnergy() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.CLONE.redstoneDustEnergy.get()
                : DEFAULT_REDSTONE_DUST_ENERGY;
    }

    private static int getConfiguredRedstoneBlockEnergy() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.CLONE.redstoneBlockEnergy.get()
                : DEFAULT_REDSTONE_BLOCK_ENERGY;
    }

    private static int getConfiguredRedstoneSignalEnergyPerTick() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.CLONE.redstoneSignalEnergyPerTick.get()
                : DEFAULT_REDSTONE_SIGNAL_ENERGY_PER_TICK;
    }

    /**
     * FE buffer for a Cloning Capsule that notifies the owning block entity on mutation
     * and enforces external receive limits from {@link ExpansionConfig.CloneConfig}.
     */
    public static final class CapsuleEnergyStorage extends EnergyStorage {

        private static final int SYNC_DELTA_THRESHOLD = 2500;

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

        public int receiveInternal(int amount) {
            if (amount <= 0 || this.energy >= this.capacity) {
                return 0;
            }
            int accepted = Math.min(amount, this.capacity - this.energy);
            this.energy += accepted;
            this.owner.setChanged();
            markDirtyOrSyncNow();
            return accepted;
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

package com.perigrine3.createcybernetics.expansion.network;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.surgery.DefaultOrgans;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import com.perigrine3.createcybernetics.expansion.client.ExpansionClientNetworkState;
import com.perigrine3.createcybernetics.expansion.clone.CloneBodyRecord;
import com.perigrine3.createcybernetics.expansion.clone.CloneBodyStatus;
import com.perigrine3.createcybernetics.expansion.clone.ClonePayloadHandler;
import com.perigrine3.createcybernetics.expansion.clone.CloneRegistrySavedData;
import com.perigrine3.createcybernetics.expansion.clone.CloningCapsuleBlockEntity;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeEvents;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAbility;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * Network payload registration, server-side ability validation/execution, and send helpers
 * for the cybernetics expansion module.
 *
 * <p>Dedicated-server safety: this class must never import {@code net.minecraft.client.*}.
 * Client payload handling is routed through {@link ClientBridge} only when
 * {@code FMLEnvironment.dist == Dist.CLIENT}.
 */
public final class ExpansionPayloads {
    public static final int MAX_SONAR_RESULTS = 256;
    public static final int MAX_CLONE_BODIES = 64;
    public static final int MAX_BODY_IMPLANTS = 70;
    private static final int MAX_SONAR_RADIUS = 24;
    private static final int MAX_DIMENSION_ID_LENGTH = 256;
    private static final UUID ZERO_UUID = new UUID(0L, 0L);

    private static final Map<ExpansionAbility, Predicate<ServerPlayer>> REQUIREMENTS =
            new ConcurrentHashMap<>();
    private static final Map<ExpansionAbility, BiConsumer<ServerPlayer, ExpansionPlayerState>> EXECUTORS =
            new ConcurrentHashMap<>();

    private ExpansionPayloads() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(ExpansionIds.NETWORK_NAMESPACE)
                .versioned(ExpansionIds.PROTOCOL_VERSION);

        registrar.playToServer(
                AbilityActionPayload.TYPE,
                AbilityActionPayload.STREAM_CODEC,
                ExpansionPayloads::onAbilityAction
        );
        registrar.playToClient(
                SonarPulsePayload.TYPE,
                SonarPulsePayload.STREAM_CODEC,
                ExpansionPayloads::onSonarPulse
        );
        registrar.playToClient(
                StateSyncPayload.TYPE,
                StateSyncPayload.STREAM_CODEC,
                ExpansionPayloads::onStateSync
        );
        registrar.playToClient(
                CloneListS2CPayload.TYPE,
                CloneListS2CPayload.STREAM_CODEC,
                ExpansionPayloads::onCloneList
        );
        registrar.playToServer(
                CloneActionC2SPayload.TYPE,
                CloneActionC2SPayload.STREAM_CODEC,
                ExpansionPayloads::onCloneAction
        );
        registrar.playToServer(
                OpenHeavyLegsCargoPayload.TYPE,
                OpenHeavyLegsCargoPayload.STREAM_CODEC,
                ExpansionPayloads::onOpenHeavyLegsCargo
        );
    }

    /**
     * Binds an installed-implant check for the given ability (used by Stage 3B–3D modules).
     */
    public static void bindRequirement(ExpansionAbility ability, Predicate<ServerPlayer> installedCheck) {
        Objects.requireNonNull(ability, "ability");
        if (installedCheck == null) {
            REQUIREMENTS.remove(ability);
        } else {
            REQUIREMENTS.put(ability, installedCheck);
        }
    }

    /**
     * Binds a custom server-side executor for the given ability (used by Stage 3B–3D modules).
     */
    public static void bindExecutor(ExpansionAbility ability, BiConsumer<ServerPlayer, ExpansionPlayerState> executor) {
        Objects.requireNonNull(ability, "ability");
        if (executor == null) {
            EXECUTORS.remove(ability);
        } else {
            EXECUTORS.put(ability, executor);
        }
    }

    public static void sendStateSync(ServerPlayer player) {
        if (player == null) {
            return;
        }
        ExpansionPlayerState state = ExpansionAttachments.get(player);
        ItemStack potion = state.getStoredPotion();
        ItemStack safePotion = (potion == null || potion.isEmpty()) ? ItemStack.EMPTY : potion.copy();

        PacketDistributor.sendToPlayer(player, new StateSyncPayload(
                state.getOverheat(),
                state.isOverheatLockedOut(),
                state.isThermalVisionActive(),
                state.getCooldown(ExpansionAbility.PNEUMATIC_BOOST),
                state.getCooldown(ExpansionAbility.THERMAL_TOGGLE),
                state.getCooldown(ExpansionAbility.MINERAL_SONAR),
                state.getCooldown(ExpansionAbility.ALCHEMICAL_TRIGGER),
                state.getDefibCooldownTicks(),
                state.getPneumaticActiveTicks(),
                state.getSonarActiveTicks(),
                state.getHeavyChromeFlags(),
                safePotion
        ));
    }

    public static void sendSonarPulse(
            ServerPlayer player,
            List<BlockPos> orePositions,
            BlockPos origin,
            int radius,
            int durationTicks
    ) {
        if (player == null) {
            return;
        }
        List<BlockPos> capped = clampPositions(orePositions);
        BlockPos safeOrigin = (origin == null) ? player.blockPosition() : origin.immutable();
        PacketDistributor.sendToPlayer(player, new SonarPulsePayload(
                capped,
                safeOrigin,
                Math.max(0, radius),
                Math.max(0, durationTicks)
        ));
    }

    /**
     * Validates and executes an ability trigger request on the server thread.
     *
     * <p>Stage 3A defaults:
     * <ul>
     *   <li>{@link ExpansionAbility#THERMAL_TOGGLE} toggles active thermal vision state.</li>
     *   <li>{@link ExpansionAbility#MINERAL_SONAR} scans loaded blocks tagged {@code #c:ores}
     *       within {@code min(config.radius, 24)} and sends a {@link SonarPulsePayload}.</li>
     *   <li>{@link ExpansionAbility#PNEUMATIC_BOOST} and {@link ExpansionAbility#ALCHEMICAL_TRIGGER}
     *       validate energy/cooldown/overheat/stored potion state and delegate movement/effect
     *       execution to their bound Stage 3B/3D executors.</li>
     * </ul>
     */
    public static void handleAbilityAction(ServerPlayer player, AbilityActionPayload payload) {
        if (player == null || payload == null || payload.ability() == null) {
            return;
        }
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        if (!player.hasData(ModAttachments.CYBERWARE) || !ExpansionConfig.SPEC.isLoaded()) {
            return;
        }

        ExpansionAbility ability = payload.ability();
        ExpansionPlayerState state = ExpansionAttachments.get(player);

        // Always allow shutting thermal vision OFF regardless of lockout, energy, or implant check.
        if (ability == ExpansionAbility.THERMAL_TOGGLE && state.isThermalVisionActive()) {
            state.setThermalVisionActive(false);
            ExpansionAttachments.syncNow(player);
            return;
        }

        Predicate<ServerPlayer> requirement = REQUIREMENTS.get(ability);
        if (requirement != null && !requirement.test(player)) {
            return;
        }

        if (state.isOverheatLockedOut() || state.isOnCooldown(ability)) {
            return;
        }
        if (ability == ExpansionAbility.ALCHEMICAL_TRIGGER && !state.hasStoredPotion()) {
            return;
        }

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        BiConsumer<ServerPlayer, ExpansionPlayerState> executor = EXECUTORS.get(ability);

        switch (ability) {
            case PNEUMATIC_BOOST -> {
                int energyCost = ExpansionConfig.PNEUMATIC_BOOSTER.energyCost.get();
                if (!data.tryConsumeEnergy(player, energyCost)) {
                    return;
                }
                state.addOverheat(ExpansionConfig.PNEUMATIC_BOOSTER.heatGain.get().floatValue());
                state.setCooldown(ability, ExpansionConfig.PNEUMATIC_BOOSTER.cooldownTicks.get());
                if (executor != null) {
                    executor.accept(player, state);
                }
            }
            case THERMAL_TOGGLE -> {
                int energyPerTick = ExpansionConfig.THERMAL_OPTICS.energyPerTick.get();
                if (data.getEnergyStored() < energyPerTick) {
                    return;
                }
                if (executor != null) {
                    executor.accept(player, state);
                } else {
                    state.setThermalVisionActive(true);
                }
            }
            case MINERAL_SONAR -> {
                int energyCost = ExpansionConfig.MINERAL_SONAR.energyCost.get();
                if (!data.tryConsumeEnergy(player, energyCost)) {
                    return;
                }
                state.addOverheat(ExpansionConfig.MINERAL_SONAR.heatGain.get().floatValue());
                state.setCooldown(ability, ExpansionConfig.MINERAL_SONAR.cooldownTicks.get());
                if (executor != null) {
                    executor.accept(player, state);
                } else {
                    performDefaultMineralSonar(player);
                }
            }
            case ALCHEMICAL_TRIGGER -> {
                int energyCost = ExpansionConfig.ALCHEMICAL_DISTILLER.energyCost.get();
                if (!data.tryConsumeEnergy(player, energyCost)) {
                    return;
                }
                state.addOverheat(ExpansionConfig.ALCHEMICAL_DISTILLER.heatGain.get().floatValue());
                state.setCooldown(ability, ExpansionConfig.ALCHEMICAL_DISTILLER.cooldownTicks.get());
                if (executor != null) {
                    executor.accept(player, state);
                }
            }
        }

        ExpansionAttachments.syncNow(player);
    }

    private static void performDefaultMineralSonar(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos origin = player.blockPosition();
        int radius = Math.min(Math.max(1, ExpansionConfig.MINERAL_SONAR.radius.get()), MAX_SONAR_RADIUS);
        int maxResults = Math.min(Math.max(0, ExpansionConfig.MINERAL_SONAR.maxResults.get()), MAX_SONAR_RESULTS);
        int durationTicks = Math.max(0, ExpansionConfig.MINERAL_SONAR.durationTicks.get());

        List<BlockPos> found = new ArrayList<>();
        if (maxResults > 0) {
            int radiusSq = radius * radius;
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            int ox = origin.getX();
            int oy = origin.getY();
            int oz = origin.getZ();

            outer:
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx * dx + dy * dy + dz * dz > radiusSq) {
                            continue;
                        }
                        cursor.set(ox + dx, oy + dy, oz + dz);
                        if (!level.isInWorldBounds(cursor) || !level.hasChunkAt(cursor)) {
                            continue;
                        }
                        if (level.getBlockState(cursor).is(Tags.Blocks.ORES)) {
                            found.add(cursor.immutable());
                            if (found.size() >= maxResults) {
                                break outer;
                            }
                        }
                    }
                }
            }
        }

        sendSonarPulse(player, found, origin, radius, durationTicks);
        ExpansionAttachments.get(player).setSonarActiveTicks(durationTicks);
    }

    public static void sendCloneList(ServerPlayer player) {
        if (player == null || player.getServer() == null) {
            return;
        }
        MinecraftServer server = player.getServer();
        CloneRegistrySavedData registry = CloneRegistrySavedData.get(server);
        UUID playerId = player.getUUID();
        Optional<UUID> activeBodyOpt = registry.getActiveBodyId(playerId);
        Optional<UUID> preferredRespawnOpt = registry.getPreferredRespawnBodyId(playerId);
        List<CloneBodyRecord> records = registry.getBodies(playerId);

        int limit = Math.min(records.size(), MAX_CLONE_BODIES);
        List<CloneBodyEntry> entries = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            CloneBodyRecord record = records.get(i);
            if (record == null || record.status() == CloneBodyStatus.DESTROYED) {
                continue;
            }
            entries.add(buildCloneBodyEntry(player, server, record));
        }

        PacketDistributor.sendToPlayer(player, new CloneListS2CPayload(
                activeBodyOpt.isPresent(),
                activeBodyOpt.orElse(ZERO_UUID),
                preferredRespawnOpt.isPresent(),
                preferredRespawnOpt.orElse(ZERO_UUID),
                entries
        ));
    }

    private static CloneBodyEntry buildCloneBodyEntry(
            ServerPlayer player,
            MinecraftServer server,
            CloneBodyRecord record
    ) {
        BlockPos capsulePos = record.capsulePos();
        boolean hasCapsulePos = capsulePos != null;
        int growthProgress = record.growthProgress();
        int energyStored = 0;
        int energyCapacity = 0;
        float kineticRpm = 0.0F;
        List<ItemStack> implants = null;

        if (capsulePos != null) {
            ServerLevel targetLevel = server.getLevel(record.dimension());
            if (targetLevel != null && targetLevel.isInWorldBounds(capsulePos) && targetLevel.hasChunkAt(capsulePos)) {
                BlockPos basePos = capsulePos;
                BlockState state = targetLevel.getBlockState(basePos);
                if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                        && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
                    BlockPos below = basePos.below();
                    if (targetLevel.isInWorldBounds(below) && targetLevel.hasChunkAt(below)) {
                        basePos = below;
                    }
                }
                BlockEntity be = targetLevel.getBlockEntity(basePos);
                if (be instanceof CloningCapsuleBlockEntity capsule) {
                    energyStored = capsule.getEnergyStored();
                    energyCapacity = capsule.getEnergyCapacity();
                    kineticRpm = capsule.getLastKineticRpm();
                    UUID storedBodyId = capsule.getStoredBodyId();
                    if (record.bodyId().equals(storedBodyId)) {
                        growthProgress = capsule.getGrowthProgress();
                        List<ItemStack> liveImplants = capsule.getInstalledImplantStacks();
                        if (liveImplants != null) {
                            implants = liveImplants;
                        }
                    }
                }
            }
        }

        if (implants == null) {
            implants = extractImplantsFromNbt(player, record.cyberwareNbt());
        }

        return new CloneBodyEntry(
                record.bodyId(),
                record.customName(),
                record.dimension().location().toString(),
                hasCapsulePos,
                hasCapsulePos ? capsulePos : BlockPos.ZERO,
                record.status(),
                growthProgress,
                record.timestamp(),
                implants,
                energyStored,
                energyCapacity,
                kineticRpm
        );
    }

    private static List<ItemStack> extractImplantsFromNbt(ServerPlayer player, CompoundTag cyberwareNbt) {
        if (cyberwareNbt == null || cyberwareNbt.isEmpty()) {
            return List.of();
        }
        PlayerCyberwareData temp = new PlayerCyberwareData();
        temp.deserializeNBT(cyberwareNbt, player.registryAccess());
        List<ItemStack> extracted = new ArrayList<>();
        for (CyberwareSlot slot : CyberwareSlot.values()) {
            InstalledCyberware[] arr = temp.getAll().get(slot);
            if (arr == null) {
                continue;
            }
            for (int i = 0; i < arr.length; i++) {
                InstalledCyberware installed = arr[i];
                if (installed == null) {
                    continue;
                }
                ItemStack stack = installed.getItem();
                if (stack != null && !stack.isEmpty()) {
                    ItemStack def = DefaultOrgans.get(slot, i);
                    if (def != null && !def.isEmpty() && stack.is(def.getItem())) {
                        continue;
                    }
                    extracted.add(stack.copy());
                    if (extracted.size() >= MAX_BODY_IMPLANTS) {
                        return extracted;
                    }
                }
            }
        }
        return extracted;
    }

    private static List<ItemStack> clampImplantStacks(@Nullable List<ItemStack> stacks) {
        if (stacks == null || stacks.isEmpty()) {
            return List.of();
        }
        int limit = Math.min(stacks.size(), MAX_BODY_IMPLANTS);
        List<ItemStack> out = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            ItemStack stack = stacks.get(i);
            out.add((stack == null || stack.isEmpty()) ? ItemStack.EMPTY : stack.copy());
        }
        return List.copyOf(out);
    }

    private static List<CloneBodyEntry> clampCloneEntries(@Nullable List<CloneBodyEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return List.of();
        }
        int limit = Math.min(entries.size(), MAX_CLONE_BODIES);
        List<CloneBodyEntry> out = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            CloneBodyEntry entry = entries.get(i);
            if (entry != null) {
                out.add(entry);
            }
        }
        return List.copyOf(out);
    }

    private static String truncateUtf(@Nullable String raw, int maxLength) {
        if (raw == null) {
            return "";
        }
        return raw.length() > maxLength ? raw.substring(0, maxLength) : raw;
    }

    private static List<BlockPos> clampPositions(List<BlockPos> orePositions) {
        if (orePositions == null || orePositions.isEmpty()) {
            return List.of();
        }
        int limit = Math.min(orePositions.size(), MAX_SONAR_RESULTS);
        List<BlockPos> out = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            BlockPos pos = orePositions.get(i);
            if (pos != null) {
                out.add(pos.immutable());
            }
        }
        return List.copyOf(out);
    }

    private static void onAbilityAction(AbilityActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                handleAbilityAction(serverPlayer, payload);
            }
        });
    }

    private static void onSonarPulse(SonarPulsePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                ClientBridge.handleSonarPulse(payload);
            }
        });
    }

    private static void onStateSync(StateSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                ClientBridge.handleStateSync(payload);
            }
        });
    }

    private static void onCloneList(CloneListS2CPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                ClientBridge.handleCloneList(payload);
            }
        });
    }

    private static void onCloneAction(CloneActionC2SPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                ClonePayloadHandler.handleAction(serverPlayer, payload);
            }
        });
    }

    private static void onOpenHeavyLegsCargo(OpenHeavyLegsCargoPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                HeavyChromeEvents.openCargoMenu(serverPlayer);
            }
        });
    }

    private static final class ClientBridge {
        private ClientBridge() {
        }

        private static void handleSonarPulse(SonarPulsePayload payload) {
            ExpansionClientNetworkState.handleSonarPulse(payload);
        }

        private static void handleStateSync(StateSyncPayload payload) {
            ExpansionClientNetworkState.handleStateSync(payload);
        }

        private static void handleCloneList(CloneListS2CPayload payload) {
            ExpansionClientNetworkState.handleCloneList(payload);
        }
    }

    public record AbilityActionPayload(ExpansionAbility ability) implements CustomPacketPayload {
        public static final Type<AbilityActionPayload> TYPE = new Type<>(ExpansionIds.of("ability_action"));
        public static final StreamCodec<ByteBuf, AbilityActionPayload> STREAM_CODEC = StreamCodec.composite(
                ExpansionAbility.STREAM_CODEC, AbilityActionPayload::ability,
                AbilityActionPayload::new
        );

        @Override
        public Type<AbilityActionPayload> type() {
            return TYPE;
        }
    }

    public record SonarPulsePayload(
            List<BlockPos> orePositions,
            BlockPos origin,
            int radius,
            int durationTicks
    ) implements CustomPacketPayload {
        public static final Type<SonarPulsePayload> TYPE = new Type<>(ExpansionIds.of("sonar_pulse"));
        public static final StreamCodec<ByteBuf, SonarPulsePayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_SONAR_RESULTS)), SonarPulsePayload::orePositions,
                BlockPos.STREAM_CODEC, SonarPulsePayload::origin,
                ByteBufCodecs.VAR_INT, SonarPulsePayload::radius,
                ByteBufCodecs.VAR_INT, SonarPulsePayload::durationTicks,
                SonarPulsePayload::new
        );

        public SonarPulsePayload {
            orePositions = clampPositions(orePositions);
            origin = (origin == null) ? BlockPos.ZERO : origin.immutable();
            radius = Math.max(0, radius);
            durationTicks = Math.max(0, durationTicks);
        }

        @Override
        public Type<SonarPulsePayload> type() {
            return TYPE;
        }
    }

    public record StateSyncPayload(
            float overheat,
            boolean overheatLockedOut,
            boolean thermalVisionActive,
            int pneumaticCooldown,
            int thermalCooldown,
            int sonarCooldown,
            int alchemicalCooldown,
            int defibCooldownTicks,
            int pneumaticActiveTicks,
            int sonarActiveTicks,
            int heavyChromeFlags,
            ItemStack storedPotion
    ) implements CustomPacketPayload {
        public static final Type<StateSyncPayload> TYPE = new Type<>(ExpansionIds.of("state_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StateSyncPayload> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> {
                    buf.writeFloat(payload.overheat());
                    buf.writeBoolean(payload.overheatLockedOut());
                    buf.writeBoolean(payload.thermalVisionActive());
                    buf.writeVarInt(payload.pneumaticCooldown());
                    buf.writeVarInt(payload.thermalCooldown());
                    buf.writeVarInt(payload.sonarCooldown());
                    buf.writeVarInt(payload.alchemicalCooldown());
                    buf.writeVarInt(payload.defibCooldownTicks());
                    buf.writeVarInt(payload.pneumaticActiveTicks());
                    buf.writeVarInt(payload.sonarActiveTicks());
                    buf.writeVarInt(payload.heavyChromeFlags());
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, payload.storedPotion());
                },
                buf -> new StateSyncPayload(
                        buf.readFloat(),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)
                )
        );

        public StateSyncPayload {
            storedPotion = (storedPotion == null) ? ItemStack.EMPTY : storedPotion;
        }

        @Override
        public Type<StateSyncPayload> type() {
            return TYPE;
        }
    }

    public enum CloneAction {
        START_GROWTH,
        RENAME_BODY,
        TRANSFER_CONSCIOUSNESS,
        INSTALL_IMPLANT_TO_CAPSULE,
        REMOVE_IMPLANT_FROM_CAPSULE,
        SET_RESPAWN_CLONE,
        INSTALL_CARRIED_IMPLANT;

        private static final CloneAction[] VALUES = values();

        public static final StreamCodec<ByteBuf, CloneAction> STREAM_CODEC = ByteBufCodecs.idMapper(
                ordinal -> VALUES[Mth.clamp(ordinal, 0, VALUES.length - 1)],
                Enum::ordinal
        );

        public static @Nullable CloneAction byOrdinal(int ordinal) {
            if (ordinal < 0 || ordinal >= VALUES.length) {
                return null;
            }
            return VALUES[ordinal];
        }
    }

    public record CloneBodyEntry(
            UUID bodyId,
            String customName,
            String dimensionId,
            boolean hasCapsulePos,
            BlockPos capsulePos,
            CloneBodyStatus status,
            int growthProgress,
            long timestamp,
            List<ItemStack> implants,
            int energyStored,
            int energyCapacity,
            float kineticRpm
    ) {
        private static final CloneBodyStatus[] STATUSES = CloneBodyStatus.values();

        public static final StreamCodec<RegistryFriendlyByteBuf, CloneBodyEntry> STREAM_CODEC = StreamCodec.of(
                (buf, entry) -> {
                    buf.writeUUID(entry.bodyId());
                    buf.writeUtf(entry.customName(), CloneBodyRecord.MAX_NAME_LENGTH);
                    buf.writeUtf(entry.dimensionId(), MAX_DIMENSION_ID_LENGTH);
                    buf.writeBoolean(entry.hasCapsulePos());
                    BlockPos.STREAM_CODEC.encode(buf, entry.capsulePos());
                    buf.writeVarInt(entry.status().ordinal());
                    buf.writeVarInt(entry.growthProgress());
                    buf.writeLong(entry.timestamp());
                    List<ItemStack> list = entry.implants();
                    int count = Math.min(list.size(), MAX_BODY_IMPLANTS);
                    buf.writeVarInt(count);
                    for (int i = 0; i < count; i++) {
                        ItemStack stack = list.get(i);
                        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack == null ? ItemStack.EMPTY : stack);
                    }
                    buf.writeVarInt(entry.energyStored());
                    buf.writeVarInt(entry.energyCapacity());
                    buf.writeFloat(entry.kineticRpm());
                },
                buf -> {
                    UUID bodyId = buf.readUUID();
                    String customName = buf.readUtf(CloneBodyRecord.MAX_NAME_LENGTH);
                    String dimensionId = buf.readUtf(MAX_DIMENSION_ID_LENGTH);
                    boolean hasCapsulePos = buf.readBoolean();
                    BlockPos capsulePos = BlockPos.STREAM_CODEC.decode(buf);
                    int statusOrdinal = buf.readVarInt();
                    CloneBodyStatus status = STATUSES[Mth.clamp(statusOrdinal, 0, STATUSES.length - 1)];
                    int growthProgress = buf.readVarInt();
                    long timestamp = buf.readLong();
                    int rawCount = buf.readVarInt();
                    int count = Mth.clamp(rawCount, 0, MAX_BODY_IMPLANTS);
                    List<ItemStack> implants = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        implants.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                    }
                    int energyStored = buf.readVarInt();
                    int energyCapacity = buf.readVarInt();
                    float kineticRpm = buf.readFloat();
                    return new CloneBodyEntry(
                            bodyId,
                            customName,
                            dimensionId,
                            hasCapsulePos,
                            capsulePos,
                            status,
                            growthProgress,
                            timestamp,
                            implants,
                            energyStored,
                            energyCapacity,
                            kineticRpm
                    );
                }
        );

        public CloneBodyEntry {
            Objects.requireNonNull(bodyId, "bodyId");
            customName = truncateUtf((customName == null || customName.isBlank()) ? "Clone" : customName, CloneBodyRecord.MAX_NAME_LENGTH);
            dimensionId = truncateUtf(
                    (dimensionId == null || dimensionId.isBlank()) ? Level.OVERWORLD.location().toString() : dimensionId,
                    MAX_DIMENSION_ID_LENGTH
            );
            capsulePos = (capsulePos == null) ? BlockPos.ZERO : capsulePos.immutable();
            status = (status == null) ? CloneBodyStatus.GROWING : status;
            growthProgress = Mth.clamp(growthProgress, CloneBodyRecord.MIN_GROWTH, CloneBodyRecord.MAX_GROWTH);
            implants = clampImplantStacks(implants);
            energyStored = Math.max(0, energyStored);
            energyCapacity = Math.max(0, energyCapacity);
            kineticRpm = Float.isFinite(kineticRpm) ? kineticRpm : 0.0F;
        }
    }

    public record CloneListS2CPayload(
            boolean hasActiveBody,
            UUID activeBodyId,
            boolean hasPreferredRespawnBody,
            UUID preferredRespawnBodyId,
            List<CloneBodyEntry> bodies
    ) implements CustomPacketPayload {
        public static final Type<CloneListS2CPayload> TYPE = new Type<>(ExpansionIds.of("clone_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CloneListS2CPayload> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> {
                    buf.writeBoolean(payload.hasActiveBody());
                    buf.writeUUID(payload.activeBodyId());
                    buf.writeBoolean(payload.hasPreferredRespawnBody());
                    buf.writeUUID(payload.preferredRespawnBodyId());
                    List<CloneBodyEntry> list = payload.bodies();
                    int count = Math.min(list.size(), MAX_CLONE_BODIES);
                    buf.writeVarInt(count);
                    for (int i = 0; i < count; i++) {
                        CloneBodyEntry.STREAM_CODEC.encode(buf, list.get(i));
                    }
                },
                buf -> {
                    boolean hasActiveBody = buf.readBoolean();
                    UUID activeBodyId = buf.readUUID();
                    boolean hasPreferredRespawnBody = buf.readBoolean();
                    UUID preferredRespawnBodyId = buf.readUUID();
                    int rawCount = buf.readVarInt();
                    int count = Mth.clamp(rawCount, 0, MAX_CLONE_BODIES);
                    List<CloneBodyEntry> bodies = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        bodies.add(CloneBodyEntry.STREAM_CODEC.decode(buf));
                    }
                    return new CloneListS2CPayload(
                            hasActiveBody,
                            activeBodyId,
                            hasPreferredRespawnBody,
                            preferredRespawnBodyId,
                            bodies
                    );
                }
        );

        public CloneListS2CPayload {
            if (!hasActiveBody || activeBodyId == null) {
                hasActiveBody = false;
                activeBodyId = ZERO_UUID;
            }
            if (!hasPreferredRespawnBody || preferredRespawnBodyId == null) {
                hasPreferredRespawnBody = false;
                preferredRespawnBodyId = ZERO_UUID;
            }
            bodies = clampCloneEntries(bodies);
        }

        @Override
        public Type<CloneListS2CPayload> type() {
            return TYPE;
        }
    }

    public record CloneActionC2SPayload(
            CloneAction action,
            BlockPos capsulePos,
            boolean hasBodyId,
            UUID bodyId,
            String text,
            int slotOrdinal,
            int slotIndex
    ) implements CustomPacketPayload {
        public static final Type<CloneActionC2SPayload> TYPE = new Type<>(ExpansionIds.of("clone_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CloneActionC2SPayload> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> {
                    CloneAction.STREAM_CODEC.encode(buf, payload.action());
                    BlockPos.STREAM_CODEC.encode(buf, payload.capsulePos());
                    buf.writeBoolean(payload.hasBodyId());
                    buf.writeUUID(payload.bodyId());
                    buf.writeUtf(payload.text(), CloneBodyRecord.MAX_NAME_LENGTH);
                    buf.writeVarInt(payload.slotOrdinal());
                    buf.writeVarInt(payload.slotIndex());
                },
                buf -> {
                    CloneAction action = CloneAction.STREAM_CODEC.decode(buf);
                    BlockPos capsulePos = BlockPos.STREAM_CODEC.decode(buf);
                    boolean hasBodyId = buf.readBoolean();
                    UUID bodyId = buf.readUUID();
                    String text = buf.readUtf(CloneBodyRecord.MAX_NAME_LENGTH);
                    int slotOrdinal = buf.readVarInt();
                    int slotIndex = buf.readVarInt();
                    return new CloneActionC2SPayload(action, capsulePos, hasBodyId, bodyId, text, slotOrdinal, slotIndex);
                }
        );

        public CloneActionC2SPayload {
            action = (action == null) ? CloneAction.START_GROWTH : action;
            capsulePos = (capsulePos == null) ? BlockPos.ZERO : capsulePos.immutable();
            if (!hasBodyId || bodyId == null) {
                hasBodyId = false;
                bodyId = ZERO_UUID;
            }
            text = truncateUtf(text, CloneBodyRecord.MAX_NAME_LENGTH);
        }

        @Override
        public Type<CloneActionC2SPayload> type() {
            return TYPE;
        }
    }

    public record OpenHeavyLegsCargoPayload() implements CustomPacketPayload {
        public static final OpenHeavyLegsCargoPayload INSTANCE = new OpenHeavyLegsCargoPayload();
        public static final Type<OpenHeavyLegsCargoPayload> TYPE = new Type<>(ExpansionIds.of("open_heavy_legs_cargo"));
        public static final StreamCodec<ByteBuf, OpenHeavyLegsCargoPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<OpenHeavyLegsCargoPayload> type() {
            return TYPE;
        }
    }
}

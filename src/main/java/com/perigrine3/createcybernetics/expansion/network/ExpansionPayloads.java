package com.perigrine3.createcybernetics.expansion.network;

import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import com.perigrine3.createcybernetics.expansion.client.ExpansionClientNetworkState;
import com.perigrine3.createcybernetics.expansion.event.OrgansExpansionEvents;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAbility;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    private static final int MAX_SONAR_RADIUS = 24;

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
        registrar.playToServer(
                OrganConsumeHoldPayload.TYPE,
                OrganConsumeHoldPayload.STREAM_CODEC,
                ExpansionPayloads::onOrganConsumeHold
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
                state.getAdrenalineActiveTicks(),
                state.getAdrenalineCooldownTicks(),
                state.getDefibCooldownTicks(),
                state.getPneumaticActiveTicks(),
                state.getSonarActiveTicks(),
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

    private static void onOrganConsumeHold(OrganConsumeHoldPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                OrgansExpansionEvents.onConsumeHoldPacket(serverPlayer, payload.held());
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

    private static final class ClientBridge {
        private ClientBridge() {
        }

        private static void handleSonarPulse(SonarPulsePayload payload) {
            ExpansionClientNetworkState.handleSonarPulse(payload);
        }

        private static void handleStateSync(StateSyncPayload payload) {
            ExpansionClientNetworkState.handleStateSync(payload);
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
            int adrenalineActiveTicks,
            int adrenalineCooldownTicks,
            int defibCooldownTicks,
            int pneumaticActiveTicks,
            int sonarActiveTicks,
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
                    buf.writeVarInt(payload.adrenalineActiveTicks());
                    buf.writeVarInt(payload.adrenalineCooldownTicks());
                    buf.writeVarInt(payload.defibCooldownTicks());
                    buf.writeVarInt(payload.pneumaticActiveTicks());
                    buf.writeVarInt(payload.sonarActiveTicks());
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

    public record OrganConsumeHoldPayload(boolean held) implements CustomPacketPayload {
        public static final Type<OrganConsumeHoldPayload> TYPE = new Type<>(ExpansionIds.of("organ_consume_hold"));
        public static final StreamCodec<ByteBuf, OrganConsumeHoldPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, OrganConsumeHoldPayload::held,
                OrganConsumeHoldPayload::new
        );

        @Override
        public Type<OrganConsumeHoldPayload> type() {
            return TYPE;
        }
    }
}

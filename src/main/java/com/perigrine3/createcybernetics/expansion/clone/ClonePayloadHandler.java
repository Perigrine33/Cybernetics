package com.perigrine3.createcybernetics.expansion.clone;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Server-side handler for {@link ExpansionPayloads.CloneActionC2SPayload}.
 * Validates reach, ownership, and slot bounds before mutating capsule or registry state.
 */
public final class ClonePayloadHandler {

    private static final double MAX_CAPSULE_REACH_SQ = 12.0D * 12.0D;
    private static final CyberwareSlot[] CYBERWARE_SLOTS = CyberwareSlot.values();

    private ClonePayloadHandler() {
    }

    public static void handleAction(ServerPlayer player, ExpansionPayloads.CloneActionC2SPayload payload) {
        if (player == null || payload == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }

        ExpansionPayloads.CloneAction action = payload.action();
        if (action == null) {
            ExpansionPayloads.sendCloneList(player);
            return;
        }

        switch (action) {
            case START_GROWTH, INSTALL_IMPLANT_TO_CAPSULE, REMOVE_IMPLANT_FROM_CAPSULE ->
                    handleCapsuleAction(player, payload, action);
            case RENAME_BODY -> handleRenameBody(player, server, payload);
            case TRANSFER_CONSCIOUSNESS -> handleTransfer(player, payload);
        }

        ExpansionPayloads.sendCloneList(player);
    }

    private static void handleCapsuleAction(
            ServerPlayer player,
            ExpansionPayloads.CloneActionC2SPayload payload,
            ExpansionPayloads.CloneAction action
    ) {
        ServerLevel level = player.serverLevel();
        BlockPos rawPos = payload.capsulePos();
        if (rawPos == null || !level.isInWorldBounds(rawPos) || !level.hasChunkAt(rawPos)) {
            return;
        }
        double distSq = player.distanceToSqr(
                rawPos.getX() + 0.5D,
                rawPos.getY() + 0.5D,
                rawPos.getZ() + 0.5D
        );
        if (distSq > MAX_CAPSULE_REACH_SQ) {
            return;
        }

        BlockPos basePos = resolveBasePos(level, rawPos);
        if (basePos == null) {
            return;
        }
        double baseDistSq = player.distanceToSqr(
                basePos.getX() + 0.5D,
                basePos.getY() + 0.5D,
                basePos.getZ() + 0.5D
        );
        if (baseDistSq > MAX_CAPSULE_REACH_SQ) {
            return;
        }

        if (!(level.getBlockEntity(basePos) instanceof CloningCapsuleBlockEntity capsule)) {
            return;
        }

        UUID ownerUuid = capsule.getOwnerUuid();
        if (ownerUuid != null && !ownerUuid.equals(player.getUUID()) && !player.hasPermissions(2)) {
            return;
        }

        switch (action) {
            case START_GROWTH -> {
                String customName = (payload.text() == null || payload.text().isBlank()) ? null : payload.text();
                capsule.startGrowth(player, customName);
            }
            case INSTALL_IMPLANT_TO_CAPSULE -> {
                CyberwareSlot slot = resolveSlot(payload.slotOrdinal());
                if (slot == null || payload.slotIndex() < 0 || payload.slotIndex() >= slot.size) {
                    return;
                }
                ItemStack incoming = resolveIncomingImplant(player, payload.text());
                if (!incoming.isEmpty()) {
                    capsule.installImplant(player, incoming, slot, payload.slotIndex());
                }
            }
            case REMOVE_IMPLANT_FROM_CAPSULE -> {
                CyberwareSlot slot = resolveSlot(payload.slotOrdinal());
                if (slot == null || payload.slotIndex() < 0 || payload.slotIndex() >= slot.size) {
                    return;
                }
                capsule.removeImplant(player, slot, payload.slotIndex());
            }
            default -> {
            }
        }
    }

    private static void handleRenameBody(
            ServerPlayer player,
            MinecraftServer server,
            ExpansionPayloads.CloneActionC2SPayload payload
    ) {
        if (!payload.hasBodyId() || payload.bodyId() == null) {
            return;
        }
        CloneRegistrySavedData registry = CloneRegistrySavedData.get(server);
        UUID playerId = player.getUUID();
        registry.getBody(playerId, payload.bodyId()).ifPresent(existing -> {
            if (existing.status() == CloneBodyStatus.DESTROYED) {
                return;
            }
            CloneBodyRecord renamed = existing.withCustomName(payload.text());
            if (!renamed.customName().equals(existing.customName())) {
                registry.upsertBody(playerId, renamed);
            }
        });
    }

    private static void handleTransfer(ServerPlayer player, ExpansionPayloads.CloneActionC2SPayload payload) {
        if (!payload.hasBodyId() || payload.bodyId() == null) {
            return;
        }
        CloneTransferResult result = CloneTransferService.getInstance().transferToBody(player, payload.bodyId());
        if (!result.isSuccess()) {
            player.sendSystemMessage(Component.literal(result.message()));
        }
    }

    private static @Nullable BlockPos resolveBasePos(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            if (!level.isInWorldBounds(below) || !level.hasChunkAt(below)) {
                return null;
            }
            return below;
        }
        return pos;
    }

    private static @Nullable CyberwareSlot resolveSlot(int ordinal) {
        if (ordinal < 0 || ordinal >= CYBERWARE_SLOTS.length) {
            return null;
        }
        return CYBERWARE_SLOTS[ordinal];
    }

    private static ItemStack resolveIncomingImplant(ServerPlayer player, @Nullable String text) {
        if (text != null && !text.isBlank()) {
            try {
                int invIndex = Integer.parseInt(text.trim());
                if (invIndex >= 0 && invIndex < player.getInventory().items.size()) {
                    ItemStack stack = player.getInventory().items.get(invIndex);
                    if (!stack.isEmpty()) {
                        return stack;
                    }
                }
            } catch (NumberFormatException ignored) {
                // Fall back to held items when text is not an inventory slot index.
            }
        }
        ItemStack mainHand = player.getMainHandItem();
        if (!mainHand.isEmpty()) {
            return mainHand;
        }
        return player.getOffhandItem();
    }
}

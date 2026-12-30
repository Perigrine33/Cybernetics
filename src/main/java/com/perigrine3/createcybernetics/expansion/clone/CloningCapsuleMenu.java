package com.perigrine3.createcybernetics.expansion.clone;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Container menu for the Cloning Capsule.
 *
 * <p>Dedicated-server safe: must never reference {@code net.minecraft.client.*}.
 * Exposes the standard 3x9 player inventory and 1x9 hotbar anchored to the bottom
 * of {@link #BASE_GUI_WIDTH} x {@link #BASE_GUI_HEIGHT}, plus packet helpers that
 * match {@link ClonePayloadHandler}'s exact server contract.
 */
public class CloningCapsuleMenu extends AbstractContainerMenu {

    public static final int BASE_GUI_WIDTH = 368;
    public static final int BASE_GUI_HEIGHT = 236;
    public static final int PLAYER_INV_WIDTH = 162;
    public static final int PLAYER_INV_X = (BASE_GUI_WIDTH - PLAYER_INV_WIDTH) / 2;
    public static final int PLAYER_INV_Y = BASE_GUI_HEIGHT - 79;
    public static final int HOTBAR_OFFSET_Y = 58;

    private static final int PLAYER_MAIN_SLOT_START = 0;
    private static final int PLAYER_MAIN_SLOT_END = 27;
    private static final int HOTBAR_SLOT_START = 27;
    private static final int HOTBAR_SLOT_END = 36;
    private static final double MAX_INTERACT_DIST_SQ = 8.0D * 8.0D;
    private static final UUID ZERO_UUID = new UUID(0L, 0L);

    private final Inventory playerInventory;
    private final BlockPos capsulePos;

    public CloningCapsuleMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, extraData.readBlockPos());
    }

    public CloningCapsuleMenu(int containerId, Inventory playerInv, BlockPos capsulePos) {
        super(CloneBlocks.CLONING_CAPSULE_MENU.get(), containerId);
        this.playerInventory = playerInv;
        this.capsulePos = capsulePos == null ? BlockPos.ZERO : capsulePos.immutable();

        addPlayerInventorySlots(playerInv);
    }

    private void addPlayerInventorySlots(Inventory playerInv) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(
                        playerInv,
                        col + row * 9 + 9,
                        PLAYER_INV_X + col * 18,
                        PLAYER_INV_Y + row * 18
                ));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(
                    playerInv,
                    col,
                    PLAYER_INV_X + col * 18,
                    PLAYER_INV_Y + HOTBAR_OFFSET_Y
            ));
        }
    }

    public BlockPos getCapsulePos() {
        return this.capsulePos;
    }

    public Inventory getPlayerInventory() {
        return this.playerInventory;
    }

    @Nullable
    public CloningCapsuleBlockEntity getBlockEntity() {
        Level level = this.playerInventory.player.level();
        BlockPos basePos = resolveBasePos(level, this.capsulePos);
        if (basePos == null) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(basePos);
        return be instanceof CloningCapsuleBlockEntity capsule ? capsule : null;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index >= PLAYER_MAIN_SLOT_START && index < PLAYER_MAIN_SLOT_END) {
            if (!this.moveItemStackTo(stack, HOTBAR_SLOT_START, HOTBAR_SLOT_END, false)) {
                return ItemStack.EMPTY;
            }
        } else if (index >= HOTBAR_SLOT_START && index < HOTBAR_SLOT_END) {
            if (!this.moveItemStackTo(stack, PLAYER_MAIN_SLOT_START, PLAYER_MAIN_SLOT_END, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }

        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (player == null || !player.isAlive()) {
            return false;
        }
        Level level = player.level();
        BlockPos basePos = resolveBasePos(level, this.capsulePos);
        if (basePos == null) {
            return false;
        }

        double distSq = player.distanceToSqr(
                basePos.getX() + 0.5D,
                basePos.getY() + 0.5D,
                basePos.getZ() + 0.5D
        );
        if (distSq > MAX_INTERACT_DIST_SQ) {
            return false;
        }

        if (level instanceof ServerLevel sl) {
            return CloningCapsuleBlock.isValidCapsule(sl, basePos);
        }
        return level.getBlockState(basePos).is(CloneBlocks.CLONE_CAPSULE.get())
                && level.getBlockEntity(basePos) instanceof CloningCapsuleBlockEntity;
    }

    public void startGrowth(@Nullable String name) {
        if (!this.playerInventory.player.level().isClientSide) {
            return;
        }
        String sanitized = (name == null) ? "" : name.trim();
        PacketDistributor.sendToServer(new ExpansionPayloads.CloneActionC2SPayload(
                ExpansionPayloads.CloneAction.START_GROWTH,
                this.capsulePos,
                false,
                ZERO_UUID,
                sanitized,
                0,
                0
        ));
    }

    public void renameBody(UUID bodyId, String newName) {
        if (!this.playerInventory.player.level().isClientSide || bodyId == null) {
            return;
        }
        String sanitized = (newName == null) ? "" : newName.trim();
        PacketDistributor.sendToServer(new ExpansionPayloads.CloneActionC2SPayload(
                ExpansionPayloads.CloneAction.RENAME_BODY,
                this.capsulePos,
                true,
                bodyId,
                sanitized,
                0,
                0
        ));
    }

    public void transferToBody(UUID bodyId) {
        if (!this.playerInventory.player.level().isClientSide || bodyId == null) {
            return;
        }
        PacketDistributor.sendToServer(new ExpansionPayloads.CloneActionC2SPayload(
                ExpansionPayloads.CloneAction.TRANSFER_CONSCIOUSNESS,
                this.capsulePos,
                true,
                bodyId,
                "",
                0,
                0
        ));
    }

    /**
     * Requests installing an implant into the capsule's stored clone body.
     * Uses main hand (falling back to offhand) on the server when no inventory index is specified.
     */
    public void installImplant(CyberwareSlot slot, int slotIndex) {
        installImplantFromInventory(slot, slotIndex, -1);
    }

    /**
     * Requests installing an implant from the given player inventory slot index ({@code 0..35})
     * into the capsule's stored clone body; negative values fall back to main/offhand.
     */
    public void installImplantFromInventory(CyberwareSlot slot, int slotIndex, int playerInvSlot) {
        if (!this.playerInventory.player.level().isClientSide || slot == null || slotIndex < 0 || slotIndex >= slot.size) {
            return;
        }
        String slotRef = (playerInvSlot >= 0 && playerInvSlot < 36) ? Integer.toString(playerInvSlot) : "";
        PacketDistributor.sendToServer(new ExpansionPayloads.CloneActionC2SPayload(
                ExpansionPayloads.CloneAction.INSTALL_IMPLANT_TO_CAPSULE,
                this.capsulePos,
                false,
                ZERO_UUID,
                slotRef,
                slot.ordinal(),
                slotIndex
        ));
    }

    public void removeImplant(CyberwareSlot slot, int slotIndex) {
        if (!this.playerInventory.player.level().isClientSide || slot == null || slotIndex < 0 || slotIndex >= slot.size) {
            return;
        }
        PacketDistributor.sendToServer(new ExpansionPayloads.CloneActionC2SPayload(
                ExpansionPayloads.CloneAction.REMOVE_IMPLANT_FROM_CAPSULE,
                this.capsulePos,
                false,
                ZERO_UUID,
                "",
                slot.ordinal(),
                slotIndex
        ));
    }

    @Nullable
    private static BlockPos resolveBasePos(Level level, BlockPos pos) {
        if (level == null || pos == null || !level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            BlockPos below = pos.below();
            if (!level.isInWorldBounds(below) || !level.isLoaded(below)) {
                return null;
            }
            return below;
        }
        return pos;
    }
}

package com.perigrine3.createcybernetics.expansion.clone;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Compact container menu for the Cloning Capsule ({@code 368x224}, safely clears the viewport on GUI Scale 1–4).
 *
 * <p>Dedicated-server safe: must never reference {@code net.minecraft.client.*}.
 * Slot {@code 0} is the redstone/FE power input slot; slots {@code 1..36} are the player inventory and hotbar.
 */
public class CloningCapsuleMenu extends AbstractContainerMenu {

    public static final int BASE_GUI_WIDTH = 368;
    public static final int BASE_GUI_HEIGHT = 224;
    public static final int PLAYER_INV_WIDTH = 162;
    public static final int PLAYER_INV_X = (BASE_GUI_WIDTH - PLAYER_INV_WIDTH) / 2;
    public static final int PLAYER_INV_Y = 145;
    public static final int HOTBAR_OFFSET_Y = 56;

    public static final int POWER_SLOT_X = 72;
    public static final int POWER_SLOT_Y = 166;

    public static final int POWER_SLOT_INDEX = 0;
    private static final int PLAYER_MAIN_SLOT_START = 1;
    private static final int PLAYER_MAIN_SLOT_END = 28;
    private static final int HOTBAR_SLOT_START = 28;
    private static final int HOTBAR_SLOT_END = 37;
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

        CloningCapsuleBlockEntity be = getBlockEntity();
        ItemStackHandler powerHandler = (be != null)
                ? be.getPowerSlot()
                : new ItemStackHandler(1) {
                    @Override
                    public boolean isItemValid(int slot, ItemStack stack) {
                        return CloningCapsuleBlockEntity.isPowerItem(stack);
                    }
                };

        // Slot 0: redstone dust / redstone block / FE item power input.
        this.addSlot(new SlotItemHandler(powerHandler, 0, POWER_SLOT_X, POWER_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return CloningCapsuleBlockEntity.isPowerItem(stack);
            }
        });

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
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index == POWER_SLOT_INDEX) {
            if (!this.moveItemStackTo(stack, PLAYER_MAIN_SLOT_START, HOTBAR_SLOT_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // 1. Shift+click redstone/FE items straight into the power slot.
            if (CloningCapsuleBlockEntity.isPowerItem(stack)) {
                if (this.moveItemStackTo(stack, POWER_SLOT_INDEX, POWER_SLOT_INDEX + 1, false)) {
                    if (stack.isEmpty()) {
                        slot.setByPlayer(ItemStack.EMPTY);
                    } else {
                        slot.setChanged();
                    }
                    slot.onTake(player, stack);
                    // Return EMPTY so AbstractContainerMenu.doClick stops after topping up the single power slot
                    // instead of teleporting leftover items between main inventory and hotbar.
                    return ItemStack.EMPTY;
                }
            }

            // 2. Shift+click cyberware implants directly into the clone body inside this capsule.
            if (stack.getItem() instanceof ICyberwareItem) {
                if (!player.level().isClientSide && player instanceof ServerPlayer sp) {
                    CloningCapsuleBlockEntity be = getBlockEntity();
                    ItemStack attempt = copy.copy();
                    if (be != null && be.tryAutoInstallImplant(sp, attempt)) {
                        if (!sp.getAbilities().instabuild && attempt.getCount() < copy.getCount()) {
                            stack.shrink(copy.getCount() - attempt.getCount());
                        }
                        if (stack.isEmpty()) {
                            slot.setByPlayer(ItemStack.EMPTY);
                        } else {
                            slot.setChanged();
                        }
                        ExpansionPayloads.sendCloneList(sp);
                        broadcastChanges();
                    }
                }
                // Always return EMPTY after custom-installing 1 implant so AbstractContainerMenu.doClick
                // cannot loop infinitely (especially in Creative mode where instabuild skips shrinking).
                return ItemStack.EMPTY;
            }

            // 3. Fallback: swap between main inventory and hotbar.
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

    public void setRespawnClone(UUID bodyId) {
        if (!this.playerInventory.player.level().isClientSide || bodyId == null) {
            return;
        }
        PacketDistributor.sendToServer(new ExpansionPayloads.CloneActionC2SPayload(
                ExpansionPayloads.CloneAction.SET_RESPAWN_CLONE,
                this.capsulePos,
                true,
                bodyId,
                "",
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

    public void installImplant(CyberwareSlot slot, int slotIndex) {
        installImplantFromInventory(slot, slotIndex, -1);
    }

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

    /**
     * Installs one item from the player's menu cursor ({@code getCarried()}) into the capsule body.
     * Pass {@code slot == null} or {@code slotIndex < 0} to let the server pick the best slot automatically.
     */
    public void installCarriedImplant(@Nullable CyberwareSlot slot, int slotIndex) {
        if (!this.playerInventory.player.level().isClientSide) {
            return;
        }
        int ordinal = (slot != null) ? slot.ordinal() : 0;
        int resolvedIndex = (slot != null && slotIndex >= 0 && slotIndex < slot.size) ? slotIndex : -1;
        PacketDistributor.sendToServer(new ExpansionPayloads.CloneActionC2SPayload(
                ExpansionPayloads.CloneAction.INSTALL_CARRIED_IMPLANT,
                this.capsulePos,
                false,
                ZERO_UUID,
                "",
                ordinal,
                resolvedIndex
        ));
    }

    public void removeImplant(CyberwareSlot slot, int slotIndex) {
        removeImplant(slot, slotIndex, false);
    }

    public void removeImplant(CyberwareSlot slot, int slotIndex, boolean toCursor) {
        if (!this.playerInventory.player.level().isClientSide || slot == null || slotIndex < 0 || slotIndex >= slot.size) {
            return;
        }
        PacketDistributor.sendToServer(new ExpansionPayloads.CloneActionC2SPayload(
                ExpansionPayloads.CloneAction.REMOVE_IMPLANT_FROM_CAPSULE,
                this.capsulePos,
                false,
                ZERO_UUID,
                toCursor ? "cursor" : "",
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

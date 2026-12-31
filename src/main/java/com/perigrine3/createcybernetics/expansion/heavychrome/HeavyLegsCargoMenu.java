package com.perigrine3.createcybernetics.expansion.heavychrome;

import com.perigrine3.createcybernetics.expansion.clone.CloneBlocks;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Shared 9-slot cargo container menu unlocked by installing one or two Heavy Legs.
 * Dedicated-server safe: never references {@code net.minecraft.client.*}.
 *
 * <p>Slots {@code 0..8} are the Heavy Legs cargo row; slots {@code 9..35} are the player
 * main inventory; slots {@code 36..44} are the player hotbar.
 */
public class HeavyLegsCargoMenu extends AbstractContainerMenu {

    public static final int CARGO_SLOT_COUNT = ExpansionPlayerState.CARGO_SIZE;
    private static final int PLAYER_INV_START = CARGO_SLOT_COUNT;
    private static final int PLAYER_INV_END = PLAYER_INV_START + 27;
    private static final int HOTBAR_START = PLAYER_INV_END;
    private static final int HOTBAR_END = HOTBAR_START + 9;

    private final Container cargoContainer;
    private final Player owner;

    public HeavyLegsCargoMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, new SimpleContainer(CARGO_SLOT_COUNT));
    }

    public HeavyLegsCargoMenu(int containerId, Inventory playerInv, Player owner) {
        this(containerId, playerInv, new PlayerStateCargoContainer(owner));
    }

    private HeavyLegsCargoMenu(int containerId, Inventory playerInv, Container cargoContainer) {
        super(CloneBlocks.HEAVY_LEGS_CARGO_MENU.get(), containerId);
        checkContainerSize(cargoContainer, CARGO_SLOT_COUNT);
        this.cargoContainer = cargoContainer;
        this.owner = playerInv.player;

        // 1 row x 9 columns cargo compartment
        for (int col = 0; col < CARGO_SLOT_COUNT; col++) {
            this.addSlot(new Slot(this.cargoContainer, col, 8 + col * 18, 18));
        }

        // Player main inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 51 + row * 18));
            }
        }

        // Player hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 109));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive() && HeavyChromeHelper.hasHeavyLegs(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index < CARGO_SLOT_COUNT) {
            if (!this.moveItemStackTo(stack, PLAYER_INV_START, HOTBAR_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!this.moveItemStackTo(stack, 0, CARGO_SLOT_COUNT, false)) {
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
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer sp) {
            ExpansionAttachments.syncIfDirty(sp);
        }
    }

    /**
     * Live {@link Container} view directly backed by the player's {@link ExpansionPlayerState}
     * 9-slot cargo array so no duplicate copy ever exists.
     */
    private static final class PlayerStateCargoContainer implements Container {
        private final Player player;

        PlayerStateCargoContainer(Player player) {
            this.player = player;
        }

        private ExpansionPlayerState state() {
            return ExpansionAttachments.get(this.player);
        }

        @Override
        public int getContainerSize() {
            return CARGO_SLOT_COUNT;
        }

        @Override
        public boolean isEmpty() {
            return !state().hasAnyCargo();
        }

        @Override
        public ItemStack getItem(int slot) {
            return state().getCargoStack(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            if (amount <= 0) {
                return ItemStack.EMPTY;
            }
            ExpansionPlayerState st = state();
            ItemStack current = st.getCargoStack(slot);
            if (current.isEmpty()) {
                return ItemStack.EMPTY;
            }
            ItemStack split = current.split(amount);
            st.setCargoStack(slot, current.isEmpty() ? ItemStack.EMPTY : current);
            st.markDirty();
            return split;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ExpansionPlayerState st = state();
            ItemStack current = st.getCargoStack(slot);
            if (current.isEmpty()) {
                return ItemStack.EMPTY;
            }
            st.setCargoStack(slot, ItemStack.EMPTY);
            st.markDirty();
            return current;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            state().setCargoStack(slot, stack);
        }

        @Override
        public void setChanged() {
            state().markDirty();
        }

        @Override
        public boolean stillValid(Player player) {
            return player == this.player && player.isAlive() && HeavyChromeHelper.hasHeavyLegs(player);
        }

        @Override
        public void clearContent() {
            state().clearCargo();
        }
    }
}

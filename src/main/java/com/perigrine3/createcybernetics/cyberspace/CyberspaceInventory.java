package com.perigrine3.createcybernetics.cyberspace;

import com.perigrine3.createcybernetics.compat.curios.CuriosCompat;
import com.perigrine3.createcybernetics.compat.curios.CuriosInventoryAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

public final class CyberspaceInventory {

    private static final String ITEMS = "Items";
    private static final String CURIOS = "Curios";
    private static final String SLOT = "Slot";
    private static final String STACK = "Stack";
    private static final String SELECTED_SLOT = "SelectedSlot";

    private CyberspaceInventory() {
    }

    static void closeMenus(ServerPlayer player) {
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        player.inventoryMenu.removed(player);
        if (CuriosCompat.isLoaded()) {
            CuriosInventoryAccess.flushInvalidStacks(player);
        }
    }

    public static CompoundTag save(ServerPlayer player) {
        CompoundTag snapshot = new CompoundTag();
        ListTag items = new ListTag();
        Inventory inventory = player.getInventory();

        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) continue;

            CompoundTag entry = new CompoundTag();
            entry.putInt(SLOT, slot);
            entry.put(STACK, stack.save(player.registryAccess()));
            items.add(entry);
        }

        snapshot.put(ITEMS, items);
        snapshot.putInt(SELECTED_SLOT, inventory.selected);
        if (CuriosCompat.isLoaded()) {
            snapshot.put(CURIOS, CuriosInventoryAccess.save(player));
        }
        return snapshot;
    }

    public static void restore(ServerPlayer player, CompoundTag snapshot) {
        clearSlots(player);
        Inventory inventory = player.getInventory();

        ListTag items = snapshot.getList(ITEMS, Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag entry = items.getCompound(i);
            int slot = entry.getInt(SLOT);
            if (slot >= 0 && slot < inventory.getContainerSize()) {
                inventory.setItem(slot, readStack(player.registryAccess(), entry));
            }
        }

        if (snapshot.contains(SELECTED_SLOT, Tag.TAG_INT)) {
            inventory.selected = Math.clamp(snapshot.getInt(SELECTED_SLOT), 0, 8);
        }

        boolean hasCurios = CuriosCompat.isLoaded();
        ListTag curios = snapshot.getList(CURIOS, Tag.TAG_COMPOUND);
        for (int i = 0; i < curios.size(); i++) {
            CompoundTag entry = curios.getCompound(i);
            ItemStack stack = readStack(player.registryAccess(), entry);
            if (stack.isEmpty() || (hasCurios && CuriosInventoryAccess.restoreSlot(player, entry, stack))) {
                continue;
            }

            // A slot can be unavailable after a Curios configuration change.
            player.getInventory().placeItemBackInInventory(stack);
        }
        sync(player);
    }

    static void clear(ServerPlayer player) {
        clearSlots(player);
        sync(player);
    }

    public static void forEachStack(CompoundTag snapshot, HolderLookup.Provider registries, Consumer<ItemStack> consumer) {
        for (String key : new String[]{ITEMS, CURIOS}) {
            ListTag entries = snapshot.getList(key, Tag.TAG_COMPOUND);
            for (int i = 0; i < entries.size(); i++) {
                ItemStack stack = readStack(registries, entries.getCompound(i));
                if (!stack.isEmpty()) {
                    consumer.accept(stack);
                }
            }
        }
    }

    private static ItemStack readStack(HolderLookup.Provider registries, CompoundTag entry) {
        return ItemStack.parseOptional(registries, entry.getCompound(STACK));
    }

    private static void clearSlots(ServerPlayer player) {
        if (CuriosCompat.isLoaded()) {
            CuriosInventoryAccess.clear(player);
        }
        player.getInventory().clearContent();
    }

    private static void sync(ServerPlayer player) {
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        player.containerMenu.broadcastChanges();
    }
}

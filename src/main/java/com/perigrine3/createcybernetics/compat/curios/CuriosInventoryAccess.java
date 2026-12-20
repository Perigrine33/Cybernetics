package com.perigrine3.createcybernetics.compat.curios;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

public final class CuriosInventoryAccess {
    private static final String SLOT_TYPE = "SlotType";
    private static final String SLOT = "Slot";
    private static final String COSMETIC = "Cosmetic";
    private static final String STACK = "Stack";

    private CuriosInventoryAccess() {}

    public static void flushInvalidStacks(ServerPlayer player) {
        CuriosApi.getCuriosInventory(player).ifPresent(handler -> handler.handleInvalidStacks());
    }

    public static ListTag save(ServerPlayer player) {
        ListTag entries = new ListTag();
        CuriosApi.getCuriosInventory(player).ifPresent(handler -> handler.getCurios().forEach((type, slots) -> {
            saveSlots(player, entries, type, slots.getStacks(), false);
            saveSlots(player, entries, type, slots.getCosmeticStacks(), true);
        }));
        return entries;
    }

    private static void saveSlots(ServerPlayer player, ListTag entries, String type, IDynamicStackHandler slots, boolean cosmetic) {
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            ItemStack stack = slots.getStackInSlot(slot);
            if (stack.isEmpty()) continue;

            CompoundTag entry = new CompoundTag();
            entry.putString(SLOT_TYPE, type);
            entry.putInt(SLOT, slot);
            entry.putBoolean(COSMETIC, cosmetic);
            entry.put(STACK, stack.save(player.registryAccess()));
            entries.add(entry);
        }
    }

    public static void clear(ServerPlayer player) {
        CuriosApi.getCuriosInventory(player).ifPresent(handler -> handler.getCurios().values().forEach(slots -> {
            clearSlots(slots.getStacks());
            clearSlots(slots.getCosmeticStacks());
        }));
    }

    private static void clearSlots(IDynamicStackHandler slots) {
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            if (!slots.getStackInSlot(slot).isEmpty()) {
                slots.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
    }

    public static boolean restoreSlot(ServerPlayer player, CompoundTag entry, ItemStack stack) {
        var slots = CuriosApi.getCuriosInventory(player)
                .flatMap(handler -> handler.getStacksHandler(entry.getString(SLOT_TYPE)))
                .orElse(null);
        if (slots == null) return false;

        var inventory = entry.getBoolean(COSMETIC) ? slots.getCosmeticStacks() : slots.getStacks();
        int slot = entry.getInt(SLOT);
        if (slot < 0 || slot >= inventory.getSlots() || !inventory.getStackInSlot(slot).isEmpty()) return false;

        inventory.setStackInSlot(slot, stack);
        return true;
    }
}

package com.perigrine3.createcybernetics.screen.container;

import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ComponentItemHandler;

public class CyberdeckInventoryHandler extends ComponentItemHandler {
    private final Runnable onChange;

    public CyberdeckInventoryHandler(ItemStack deck, Runnable onChange) {
        super(deck, DataComponents.CONTAINER, PlayerCyberwareData.CYBERDECK_SLOT_COUNT);
        this.onChange = onChange;
    }

    @Override
    protected void onContentsChanged(int slot, ItemStack oldStack, ItemStack newStack) {
        onChange.run();
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (slot >= 0 && slot < PlayerCyberwareData.CYBERDECK_QUICKHACK_SLOT_COUNT) {
            return stack.is(ModTags.Items.QUICKHACK_SHARDS);
        }

        if (slot == PlayerCyberwareData.CYBERDECK_MICROPROGRAM_CHIP_SLOT) {
            return stack.is(ModTags.Items.MICROPROGRAM_SHARDS);
        }

        if (slot >= PlayerCyberwareData.CYBERDECK_MACROPROGRAM_SLOT_START && slot < PlayerCyberwareData.CYBERDECK_SLOT_COUNT) {
            return stack.is(ModTags.Items.MACROPROGRAMS);
        }

        return false;
    }
}
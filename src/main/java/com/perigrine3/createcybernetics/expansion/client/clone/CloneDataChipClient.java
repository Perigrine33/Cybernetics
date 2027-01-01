package com.perigrine3.createcybernetics.expansion.client.clone;

import com.perigrine3.createcybernetics.expansion.clone.CreateKineticCompat;
import com.perigrine3.createcybernetics.screen.custom.chipware.InfologReadScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * Client-only UI bridge for {@link com.perigrine3.createcybernetics.expansion.clone.CloneDataChipItem}.
 * Reuses the base mod's {@link InfologReadScreen} with a cloning-cyan accent on a local copy of the stack
 * so the real item stays free of dye data components.
 */
public final class CloneDataChipClient {

    private static final int CHIP_ACCENT_RGB = 0x2BE4FF;

    private CloneDataChipClient() {
    }

    public static boolean isShiftDown() {
        return Screen.hasShiftDown();
    }

    public static void openGuide(ItemStack stack) {
        ItemStack displayStack = stack.copy();
        displayStack.set(DataComponents.DYED_COLOR, new DyedItemColor(CHIP_ACCENT_RGB, false));

        String title = Component.translatable("item.createcybernetics.clone_data_chip.guide.title").getString();
        String createStatusKey = CreateKineticCompat.isCreateLoaded()
                ? "item.createcybernetics.clone_data_chip.guide.power_create_loaded"
                : "item.createcybernetics.clone_data_chip.guide.power_create_optional";

        String text = String.join("\n\n",
                Component.translatable("item.createcybernetics.clone_data_chip.guide.overview").getString(),
                Component.translatable(
                        "item.createcybernetics.clone_data_chip.guide.power",
                        Component.translatable(createStatusKey).getString()
                ).getString(),
                Component.translatable("item.createcybernetics.clone_data_chip.guide.growing").getString(),
                Component.translatable("item.createcybernetics.clone_data_chip.guide.implants").getString(),
                Component.translatable("item.createcybernetics.clone_data_chip.guide.transfer").getString()
        );

        Minecraft.getInstance().setScreen(new InfologReadScreen(null, displayStack, title, text));
    }
}

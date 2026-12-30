package com.perigrine3.createcybernetics.expansion;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Shared tooltip renderer for expansion implants so multi-line localized descriptions
 * render cleanly without raw newline glyphs.
 */
public final class ExpansionTooltips {

    private ExpansionTooltips() {
    }

    public static void appendImplantTooltip(List<Component> tooltip, String itemId, int humanityCost) {
        if (Screen.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.createcybernetics.humanity", humanityCost)
                    .withStyle(ChatFormatting.GOLD));
            String raw = Component.translatable("tooltip.createcybernetics." + itemId + ".desc").getString();
            for (String line : raw.split("\n")) {
                tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            }
        } else {
            tooltip.add(Component.translatable("tooltip.createcybernetics.expansion.shift_hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}

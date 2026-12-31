package com.perigrine3.createcybernetics.expansion.client.heavychrome;

import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeHelper;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;

/**
 * Adds a compact cargo bay shortcut button above the top-right edge of {@link InventoryScreen}
 * whenever the local player has Heavy Legs installed. Uses Forge screen events instead of a mixin,
 * and repositions dynamically so toggling the recipe book or JEI/EMI never causes overlap.
 */
public final class InventoryCargoButtonHandler {

    private static final int BUTTON_WIDTH = 46;
    private static final int BUTTON_HEIGHT = 14;
    private static final int TOP_GAP = 2;

    private static @Nullable WeakReference<InventoryScreen> activeScreenRef = null;
    private static @Nullable WeakReference<Button> activeButtonRef = null;

    private InventoryCargoButtonHandler() {
    }

    @SubscribeEvent
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen inv)) {
            clearRefs();
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (!shouldShowCargoButton(mc)) {
            clearRefs();
            return;
        }

        int bx = computeButtonX(inv);
        int by = computeButtonY(inv);

        Button cargoButton = Button.builder(
                        Component.translatable("gui.createcybernetics.heavy_legs_cargo.button"),
                        btn -> PacketDistributor.sendToServer(ExpansionPayloads.OpenHeavyLegsCargoPayload.INSTANCE)
                )
                .bounds(bx, by, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("gui.createcybernetics.heavy_legs_cargo.tooltip")))
                .build();

        event.addListener(cargoButton);
        activeScreenRef = new WeakReference<>(inv);
        activeButtonRef = new WeakReference<>(cargoButton);
    }

    @SubscribeEvent
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen inv)) {
            return;
        }
        InventoryScreen tracked = activeScreenRef != null ? activeScreenRef.get() : null;
        Button button = activeButtonRef != null ? activeButtonRef.get() : null;
        if (tracked != inv || button == null) {
            return;
        }

        boolean visible = shouldShowCargoButton(Minecraft.getInstance());
        button.visible = visible;
        button.active = visible;
        if (visible) {
            int bx = computeButtonX(inv);
            int by = computeButtonY(inv);
            if (button.getX() != bx || button.getY() != by) {
                button.setPosition(bx, by);
            }
        }
    }

    private static boolean shouldShowCargoButton(Minecraft mc) {
        if (mc.player == null) {
            return false;
        }
        if (HeavyChromeHelper.hasHeavyLegs(mc.player)) {
            return true;
        }
        return mc.player.hasData(ExpansionAttachments.EXPANSION_STATE)
                && ExpansionAttachments.get(mc.player).hasHeavyLegsFlag();
    }

    private static int computeButtonX(InventoryScreen inv) {
        int rawX = inv.getGuiLeft() + inv.getXSize() - BUTTON_WIDTH;
        return Mth.clamp(rawX, 2, Math.max(2, inv.width - BUTTON_WIDTH - 2));
    }

    private static int computeButtonY(InventoryScreen inv) {
        int rawY = inv.getGuiTop() - BUTTON_HEIGHT - TOP_GAP;
        return Mth.clamp(rawY, 2, Math.max(2, inv.height - BUTTON_HEIGHT - 2));
    }

    private static void clearRefs() {
        activeScreenRef = null;
        activeButtonRef = null;
    }
}

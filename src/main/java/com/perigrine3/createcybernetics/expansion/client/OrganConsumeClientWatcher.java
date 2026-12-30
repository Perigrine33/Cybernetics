package com.perigrine3.createcybernetics.expansion.client;

import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Reports right-click release edges to the server so timed consumption of inedible
 * Bio-Reactor organics and Steam Boiler fuel aborts cleanly without wasting items.
 */
public final class OrganConsumeClientWatcher {

    private static boolean wasUseHeld = false;

    private OrganConsumeClientWatcher() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            wasUseHeld = false;
            return;
        }

        boolean heldNow = mc.screen == null && mc.options.keyUse.isDown();
        if (wasUseHeld && !heldNow) {
            PacketDistributor.sendToServer(new ExpansionPayloads.OrganConsumeHoldPayload(false));
        }
        wasUseHeld = heldNow;
    }

    public static void reset() {
        wasUseHeld = false;
    }
}

package com.perigrine3.createcybernetics.expansion.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client-only initialization entrypoint for the cybernetics expansion module.
 */
public final class ExpansionClientSetup {
    private ExpansionClientSetup() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(ExpansionKeyMappings::register);
        modEventBus.addListener(ExpansionHudOverlay::registerGuiLayers);
        NeoForge.EVENT_BUS.register(ExpansionKeyMappings.ClientInputHandler.class);
        NeoForge.EVENT_BUS.register(ExpansionWorldRenderer.class);
        NeoForge.EVENT_BUS.register(ExpansionTelescopeClient.class);
        NeoForge.EVENT_BUS.register(ExpansionSteamParticlesClient.class);
        NeoForge.EVENT_BUS.register(OrganConsumeClientWatcher.class);
        NeoForge.EVENT_BUS.addListener(ExpansionClientSetup::onClientLogout);
    }

    private static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ExpansionClientNetworkState.clear();
        ExpansionHudOverlay.clearCache();
        ExpansionTelescopeClient.reset();
        ExpansionSteamParticlesClient.reset();
        OrganConsumeClientWatcher.reset();
    }
}

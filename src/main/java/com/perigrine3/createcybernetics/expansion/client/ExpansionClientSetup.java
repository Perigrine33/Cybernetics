package com.perigrine3.createcybernetics.expansion.client;

import com.perigrine3.createcybernetics.expansion.client.clone.CloneVisualCache;
import com.perigrine3.createcybernetics.expansion.client.clone.CloningCapsuleBlockEntityRenderer;
import com.perigrine3.createcybernetics.expansion.client.clone.CloningCapsuleScreen;
import com.perigrine3.createcybernetics.expansion.client.heavychrome.HeavyLegsCargoScreen;
import com.perigrine3.createcybernetics.expansion.client.heavychrome.InventoryCargoButtonHandler;
import com.perigrine3.createcybernetics.expansion.clone.CloneBlocks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Client-only initialization entrypoint for the cybernetics expansion module.
 */
public final class ExpansionClientSetup {
    private ExpansionClientSetup() {
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(ExpansionKeyMappings::register);
        modEventBus.addListener(ExpansionHudOverlay::registerGuiLayers);
        modEventBus.addListener(ExpansionClientSetup::registerScreens);
        modEventBus.addListener(ExpansionClientSetup::registerBlockEntityRenderers);
        modEventBus.addListener(ExpansionClientSetup::registerReloadListeners);
        NeoForge.EVENT_BUS.register(ExpansionKeyMappings.ClientInputHandler.class);
        NeoForge.EVENT_BUS.register(ExpansionWorldRenderer.class);
        NeoForge.EVENT_BUS.register(ExpansionSteamParticlesClient.class);
        NeoForge.EVENT_BUS.register(OrganEatHandRenderer.class);
        NeoForge.EVENT_BUS.register(InventoryCargoButtonHandler.class);
        NeoForge.EVENT_BUS.addListener(ExpansionClientSetup::onClientLogout);
        NeoForge.EVENT_BUS.addListener(ExpansionClientSetup::onLevelUnload);
    }

    private static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) rm -> {
            ExpansionHudOverlay.clearCache();
            CloneVisualCache.clear();
        });
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(CloneBlocks.CLONING_CAPSULE_MENU.get(), CloningCapsuleScreen::new);
        event.register(CloneBlocks.HEAVY_LEGS_CARGO_MENU.get(), HeavyLegsCargoScreen::new);
    }

    private static void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                CloneBlocks.CLONING_CAPSULE_BE.get(),
                CloningCapsuleBlockEntityRenderer::new
        );
    }

    private static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ExpansionClientNetworkState.clear();
        ExpansionHudOverlay.clearCache();
        ExpansionWorldRenderer.clearCache();
        ExpansionSteamParticlesClient.reset();
        CloneVisualCache.clear();
        InventoryCargoButtonHandler.clearRefs();
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel clientLevel) {
            CloneVisualCache.clearIfLevel(clientLevel);
            ExpansionWorldRenderer.clearCache();
        }
    }
}

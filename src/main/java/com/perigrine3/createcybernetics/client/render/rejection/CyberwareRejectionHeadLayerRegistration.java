package com.perigrine3.createcybernetics.client.render.rejection;

import com.perigrine3.createcybernetics.CreateCybernetics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CyberwareRejectionHeadLayerRegistration {

    private CyberwareRejectionHeadLayerRegistration() {
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        // No-op: consolidated into UnifiedCyberwarePlayerLayer (registered in SkinLayerRegistration).
    }
}
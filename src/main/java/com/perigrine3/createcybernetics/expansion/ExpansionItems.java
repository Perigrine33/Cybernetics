package com.perigrine3.createcybernetics.expansion;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Deferred item registry for expansion implants and components.
 */
public final class ExpansionItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExpansionIds.MOD_ID);

    private ExpansionItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}

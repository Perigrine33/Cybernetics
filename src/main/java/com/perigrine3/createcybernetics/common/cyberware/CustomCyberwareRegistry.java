package com.perigrine3.createcybernetics.common.cyberware;

import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class CustomCyberwareRegistry {
    public static final ResourceKey<Registry<CustomCyberwareDefinition>> KEY = ResourceKey.createRegistryKey(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "cyberware"));

    private CustomCyberwareRegistry() {}

    @SubscribeEvent
    public static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(KEY, CustomCyberwareDefinition.CODEC, CustomCyberwareDefinition.CODEC);
    }
}

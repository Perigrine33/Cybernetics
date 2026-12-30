package com.perigrine3.createcybernetics.expansion.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAbility;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.util.Lazy;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Key mappings and client tick input dispatch for expansion implant abilities.
 * Registered explicitly via {@link ExpansionClientSetup#init}.
 */
public final class ExpansionKeyMappings {
    public static final String CATEGORY = ExpansionIds.KEY_CATEGORY;

    public static final Lazy<KeyMapping> PNEUMATIC_BOOST = Lazy.of(() ->
            new KeyMapping(
                    ExpansionIds.key("key", "pneumatic_boost"),
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_Z,
                    CATEGORY
            ));

    public static final Lazy<KeyMapping> THERMAL_TOGGLE = Lazy.of(() ->
            new KeyMapping(
                    ExpansionIds.key("key", "thermal_toggle"),
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_Y,
                    CATEGORY
            ));

    public static final Lazy<KeyMapping> MINERAL_SONAR = Lazy.of(() ->
            new KeyMapping(
                    ExpansionIds.key("key", "mineral_sonar"),
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_O,
                    CATEGORY
            ));

    public static final Lazy<KeyMapping> ALCHEMICAL_TRIGGER = Lazy.of(() ->
            new KeyMapping(
                    ExpansionIds.key("key", "alchemical_trigger"),
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_APOSTROPHE,
                    CATEGORY
            ));

    // Hold key (polled via isDown() in ExpansionTelescopeClient; no tap-toggle packet).
    public static final Lazy<KeyMapping> OPTICAL_TELESCOPE = Lazy.of(() ->
            new KeyMapping(
                    ExpansionIds.key("key", "optical_telescope"),
                    InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_SEMICOLON,
                    CATEGORY
            ));

    private ExpansionKeyMappings() {
    }

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(PNEUMATIC_BOOST.get());
        event.register(THERMAL_TOGGLE.get());
        event.register(MINERAL_SONAR.get());
        event.register(ALCHEMICAL_TRIGGER.get());
        event.register(OPTICAL_TELESCOPE.get());
    }

    public static final class ClientInputHandler {
        private ClientInputHandler() {
        }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                return;
            }

            dispatchIfPressed(PNEUMATIC_BOOST.get(), ExpansionAbility.PNEUMATIC_BOOST);
            dispatchIfPressed(THERMAL_TOGGLE.get(), ExpansionAbility.THERMAL_TOGGLE);
            dispatchIfPressed(MINERAL_SONAR.get(), ExpansionAbility.MINERAL_SONAR);
            dispatchIfPressed(ALCHEMICAL_TRIGGER.get(), ExpansionAbility.ALCHEMICAL_TRIGGER);
        }

        private static void dispatchIfPressed(KeyMapping mapping, ExpansionAbility ability) {
            if (!mapping.consumeClick()) {
                return;
            }
            // Drain any extra buffered clicks in the same tick so toggles do not double-flip.
            while (mapping.consumeClick()) {
                // Intentionally discarded.
            }
            PacketDistributor.sendToServer(new ExpansionPayloads.AbilityActionPayload(ability));
        }
    }
}

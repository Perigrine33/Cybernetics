package com.perigrine3.createcybernetics.expansion.event;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAbility;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side event handler and ability requirement bindings for the 5 Stage 3C eye implants.
 * Explicitly registered via {@link #register()} (no {@code @EventBusSubscriber}).
 */
public final class EyesExpansionEvents {

    private static final int DEFAULT_ADAPTIVE_NV_ENERGY_PER_TICK = 4;
    private static final int DEFAULT_ADAPTIVE_NV_LIGHT_THRESHOLD = 7;
    private static final int NIGHT_VISION_DURATION_TICKS = 220;
    private static final int NIGHT_VISION_REFRESH_THRESHOLD_TICKS = 60;

    private static final Set<UUID> GRANTED_NIGHT_VISION = ConcurrentHashMap.newKeySet();

    private EyesExpansionEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.register(EyesExpansionEvents.class);
        ExpansionPayloads.bindRequirement(
                ExpansionAbility.THERMAL_TOGGLE,
                player -> hasInstalled(player, ExpansionItems.EYEUPGRADES_THERMALSCANNER.get())
        );
        ExpansionPayloads.bindRequirement(
                ExpansionAbility.MINERAL_SONAR,
                player -> hasInstalled(player, ExpansionItems.EYEUPGRADES_MINERALSONAR.get())
        );
    }

    public static boolean hasInstalled(Player player, Item item) {
        if (player == null || item == null || !player.hasData(ModAttachments.CYBERWARE)) {
            return false;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return false;
        }
        for (int i = 0; i < CyberwareSlot.EYES.size; i++) {
            InstalledCyberware cw = data.get(CyberwareSlot.EYES, i);
            if (cw == null || cw.isBroken()) {
                continue;
            }
            ItemStack stack = cw.getItem();
            if (stack == null || stack.isEmpty() || stack.getItem() != item) {
                continue;
            }
            if (!data.isEnabled(CyberwareSlot.EYES, i)) {
                continue;
            }
            return true;
        }
        return false;
    }

    public static boolean hasPowered(Player player, Item item) {
        if (player == null || item == null || !player.hasData(ModAttachments.CYBERWARE)) {
            return false;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return false;
        }
        for (int i = 0; i < CyberwareSlot.EYES.size; i++) {
            InstalledCyberware cw = data.get(CyberwareSlot.EYES, i);
            if (cw == null || cw.isBroken() || !cw.isPowered()) {
                continue;
            }
            ItemStack stack = cw.getItem();
            if (stack == null || stack.isEmpty() || stack.getItem() != item) {
                continue;
            }
            if (!data.isEnabled(CyberwareSlot.EYES, i)) {
                continue;
            }
            if (item instanceof com.perigrine3.createcybernetics.api.ICyberwareItem cwItem
                    && cwItem.requiresEnergyToFunction(player, stack, CyberwareSlot.EYES)
                    && data.getEnergyStored() <= 0) {
                continue;
            }
            return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        UUID uuid = player.getUUID();

        // Safety cleanup: disable thermal vision if Thermal Scanner is removed or disabled.
        if ((player.level().getGameTime() % 20L) == 0L && player.hasData(ExpansionAttachments.EXPANSION_STATE)) {
            ExpansionPlayerState state = ExpansionAttachments.get(player);
            if (state.isThermalVisionActive()
                    && !hasInstalled(player, ExpansionItems.EYEUPGRADES_THERMALSCANNER.get())) {
                state.setThermalVisionActive(false);
                ExpansionAttachments.syncNow(player);
            }
        }

        // Adaptive Night Vision: grant/refresh Night Vision only below the configured light threshold.
        // Throttled to every 5 ticks (0.25s) to avoid per-tick light engine & slot scans; effect duration is 220 ticks.
        if ((player.tickCount % 5) != 0) {
            return;
        }

        if (!player.hasData(ModAttachments.CYBERWARE)) {
            revokeGrantedNightVision(player, uuid);
            return;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            revokeGrantedNightVision(player, uuid);
            return;
        }

        Item adaptiveNvItem = ExpansionItems.EYEUPGRADES_ADAPTIVENIGHTVISION.get();
        boolean nvInstalled = false;
        boolean nvPowered = false;
        for (int i = 0; i < CyberwareSlot.EYES.size; i++) {
            InstalledCyberware cw = data.get(CyberwareSlot.EYES, i);
            if (cw == null || cw.isBroken()) {
                continue;
            }
            ItemStack stack = cw.getItem();
            if (stack == null || stack.isEmpty() || stack.getItem() != adaptiveNvItem) {
                continue;
            }
            if (!data.isEnabled(CyberwareSlot.EYES, i)) {
                continue;
            }
            nvInstalled = true;
            if (cw.isPowered()) {
                boolean energyOk = !(adaptiveNvItem instanceof com.perigrine3.createcybernetics.api.ICyberwareItem cwItem
                        && cwItem.requiresEnergyToFunction(player, stack, CyberwareSlot.EYES))
                        || data.getEnergyStored() > 0;
                if (energyOk) {
                    nvPowered = true;
                    break;
                }
            }
        }

        if (!nvInstalled) {
            revokeGrantedNightVision(player, uuid);
            return;
        }

        int lightThreshold = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.ADAPTIVE_NIGHT_VISION.lightThreshold.get()
                : DEFAULT_ADAPTIVE_NV_LIGHT_THRESHOLD;
        int energyPerTick = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.ADAPTIVE_NIGHT_VISION.energyPerTick.get()
                : DEFAULT_ADAPTIVE_NV_ENERGY_PER_TICK;

        int light = player.level().getMaxLocalRawBrightness(player.blockPosition());
        if (light < lightThreshold) {
            // Passive energy drain is now handled by the base mod energy tick via AdaptiveNightVisionItem#getEnergyUsedPerTick.
            boolean hasPower = nvPowered && (energyPerTick <= 0 || data.getEnergyStored() > 0);
            if (hasPower) {
                MobEffectInstance existing = player.getEffect(MobEffects.NIGHT_VISION);
                if (existing == null || existing.getDuration() < NIGHT_VISION_REFRESH_THRESHOLD_TICKS) {
                    player.addEffect(new MobEffectInstance(
                            MobEffects.NIGHT_VISION,
                            NIGHT_VISION_DURATION_TICKS,
                            0,
                            false,
                            false,
                            false
                    ));
                    GRANTED_NIGHT_VISION.add(uuid);
                }
            } else {
                revokeGrantedNightVision(player, uuid);
            }
        } else {
            revokeGrantedNightVision(player, uuid);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        GRANTED_NIGHT_VISION.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        GRANTED_NIGHT_VISION.clear();
    }

    private static void revokeGrantedNightVision(ServerPlayer player, UUID uuid) {
        if (GRANTED_NIGHT_VISION.remove(uuid)) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }
}

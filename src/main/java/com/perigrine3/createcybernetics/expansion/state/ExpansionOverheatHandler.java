package com.perigrine3.createcybernetics.expansion.state;

import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.event.EyesExpansionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server-side handler for expansion overheat progression, cooldown ticking,
 * lockout state transitions, lifecycle cloning, and dirty-flag state syncing.
 */
public final class ExpansionOverheatHandler {

    private ExpansionOverheatHandler() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!ExpansionConfig.SPEC.isLoaded()) {
            return;
        }

        ExpansionPlayerState state = ExpansionAttachments.get(player);
        boolean immediateSync = state.tickCooldowns();
        long gameTime = player.level().getGameTime();
        boolean isSecondTick = (gameTime % 20L) == 0L;

        if (state.isThermalVisionActive()) {
            PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
            int energyPerTick = ExpansionConfig.THERMAL_OPTICS.energyPerTick.get();
            // Energy drain is handled by the base mod energy tick via ThermalScannerItem#getEnergyUsedPerTick (no double-drain).
            boolean powered = !state.isOverheatLockedOut()
                    && EyesExpansionEvents.hasPowered(player, ExpansionItems.EYEUPGRADES_THERMALSCANNER.get())
                    && data != null
                    && (energyPerTick <= 0 || data.getEnergyStored() > 0);
            if (!powered) {
                state.setThermalVisionActive(false);
                immediateSync = true;
            } else if (isSecondTick) {
                state.addOverheat(ExpansionConfig.THERMAL_OPTICS.heatGainPerSecond.get().floatValue());
            }
        }

        if (state.getOverheat() > ExpansionPlayerState.MIN_OVERHEAT || state.isOverheatLockedOut()) {
            float maxOverheat = (float) Math.min(ExpansionPlayerState.MAX_OVERHEAT, ExpansionConfig.OVERHEAT.maxOverheat.get());
            float passiveCool = ExpansionConfig.OVERHEAT.passiveCoolPerTick.get().floatValue();
            if (passiveCool > 0.0F && state.getOverheat() > ExpansionPlayerState.MIN_OVERHEAT) {
                state.coolOverheat(passiveCool);
            }
            if (state.getOverheat() > maxOverheat) {
                state.setOverheat(maxOverheat);
            }

            float heat = state.getOverheat();
            float lockoutThreshold = ExpansionConfig.OVERHEAT.overheatLockoutThreshold.get().floatValue();
            float resumeThreshold = ExpansionConfig.OVERHEAT.overheatResumeThreshold.get().floatValue();

            if (!state.isOverheatLockedOut() && heat >= lockoutThreshold) {
                state.setOverheatLockedOut(true);
                if (state.isThermalVisionActive()) {
                    state.setThermalVisionActive(false);
                }
                immediateSync = true;
            } else if (state.isOverheatLockedOut() && heat <= resumeThreshold) {
                state.setOverheatLockedOut(false);
                immediateSync = true;
            }

            if (isSecondTick) {
                double damageThreshold = ExpansionConfig.OVERHEAT.overheatDamageThreshold.get();
                double damagePerSecond = ExpansionConfig.OVERHEAT.overheatDamagePerSecond.get();
                if (damagePerSecond > 0.0D && state.getOverheat() >= damageThreshold) {
                    player.hurt(player.damageSources().generic(), (float) damagePerSecond);
                }
            }
        }

        if (immediateSync) {
            ExpansionAttachments.syncNow(player);
        } else {
            ExpansionAttachments.syncIfDirty(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ExpansionAttachments.syncNow(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ExpansionAttachments.syncNow(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ExpansionAttachments.syncNow(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        Player cloned = event.getEntity();
        if (cloned.level().isClientSide()) {
            return;
        }
        Player original = event.getOriginal();
        boolean includeVolatile = !event.isWasDeath();
        ExpansionPlayerState target = ExpansionAttachments.get(cloned);
        if (original.hasData(ExpansionAttachments.EXPANSION_STATE)) {
            target.copyFrom(ExpansionAttachments.get(original), includeVolatile);
        } else if (!includeVolatile) {
            target.resetVolatileState();
        }
    }
}

package com.perigrine3.createcybernetics.expansion.client;

import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAbility;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Client-only cache for expansion network state (active sonar pulses, synced player state, and clone bodies).
 */
public final class ExpansionClientNetworkState {
    private static List<BlockPos> sonarOres = List.of();
    private static BlockPos sonarOrigin = BlockPos.ZERO;
    private static int sonarRadius = 0;
    private static long sonarExpireGameTime = 0L;

    private static @Nullable UUID activeBodyId = null;
    private static @Nullable UUID preferredRespawnBodyId = null;
    private static List<ExpansionPayloads.CloneBodyEntry> cloneBodies = List.of();

    private ExpansionClientNetworkState() {
    }

    public static void handleSonarPulse(ExpansionPayloads.SonarPulsePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        sonarOres = List.copyOf(payload.orePositions());
        sonarOrigin = payload.origin().immutable();
        sonarRadius = Math.max(0, payload.radius());
        sonarExpireGameTime = mc.level.getGameTime() + Math.max(0, payload.durationTicks());
    }

    public static void handleStateSync(ExpansionPayloads.StateSyncPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        ExpansionPlayerState state = ExpansionAttachments.get(mc.player);
        state.setOverheat(payload.overheat());
        state.setOverheatLockedOut(payload.overheatLockedOut());
        state.setThermalVisionActive(payload.thermalVisionActive());
        state.setCooldown(ExpansionAbility.PNEUMATIC_BOOST, payload.pneumaticCooldown());
        state.setCooldown(ExpansionAbility.THERMAL_TOGGLE, payload.thermalCooldown());
        state.setCooldown(ExpansionAbility.MINERAL_SONAR, payload.sonarCooldown());
        state.setCooldown(ExpansionAbility.ALCHEMICAL_TRIGGER, payload.alchemicalCooldown());
        state.setAdrenalineActiveTicks(payload.adrenalineActiveTicks());
        state.setAdrenalineCooldownTicks(payload.adrenalineCooldownTicks());
        state.setDefibCooldownTicks(payload.defibCooldownTicks());
        state.setPneumaticActiveTicks(payload.pneumaticActiveTicks());
        state.setSonarActiveTicks(payload.sonarActiveTicks());

        ItemStack potion = payload.storedPotion();
        if (potion.isEmpty()) {
            state.clearStoredPotion();
        } else {
            state.setStoredPotion(potion.copy());
        }

        state.markSynced(mc.level.getGameTime());
        state.clearDirty();
    }

    public static List<BlockPos> getActiveSonarOres(long gameTime) {
        if (!isSonarActive(gameTime)) {
            return List.of();
        }
        return sonarOres;
    }

    public static BlockPos getSonarOrigin() {
        return sonarOrigin;
    }

    public static int getSonarRadius() {
        return sonarRadius;
    }

    public static long getSonarExpireGameTime() {
        return sonarExpireGameTime;
    }

    public static boolean isSonarActive(long gameTime) {
        return gameTime < sonarExpireGameTime && !sonarOres.isEmpty();
    }

    public static void handleCloneList(ExpansionPayloads.CloneListS2CPayload payload) {
        if (payload == null) {
            return;
        }
        activeBodyId = payload.hasActiveBody() ? payload.activeBodyId() : null;
        preferredRespawnBodyId = payload.hasPreferredRespawnBody() ? payload.preferredRespawnBodyId() : null;
        cloneBodies = List.copyOf(payload.bodies());
    }

    public static List<ExpansionPayloads.CloneBodyEntry> getCloneBodies() {
        return cloneBodies;
    }

    public static @Nullable UUID getActiveBodyId() {
        return activeBodyId;
    }

    public static @Nullable UUID getPreferredRespawnBodyId() {
        return preferredRespawnBodyId;
    }

    public static void clear() {
        sonarOres = List.of();
        sonarOrigin = BlockPos.ZERO;
        sonarRadius = 0;
        sonarExpireGameTime = 0L;
        activeBodyId = null;
        preferredRespawnBodyId = null;
        cloneBodies = List.of();
    }
}

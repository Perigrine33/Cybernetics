package com.perigrine3.createcybernetics.expansion.client;

import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Spawns steam exhaust particles behind the local player during Pneumatic Boost bursts.
 * Registered explicitly on {@code NeoForge.EVENT_BUS} via {@link ExpansionClientSetup#init}.
 */
public final class ExpansionSteamParticlesClient {

    private static final int BURST_DURATION_TICKS = 10;

    private static int prevPneumaticActiveTicks = 0;
    private static int burstTicksRemaining = 0;

    private ExpansionSteamParticlesClient() {
    }

    public static void reset() {
        prevPneumaticActiveTicks = 0;
        burstTicksRemaining = 0;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            reset();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        if (!mc.player.hasData(ExpansionAttachments.EXPANSION_STATE)) {
            reset();
            return;
        }

        ExpansionPlayerState state = ExpansionAttachments.get(mc.player);
        int activeTicks = state.getPneumaticActiveTicks();

        if (activeTicks > prevPneumaticActiveTicks) {
            burstTicksRemaining = BURST_DURATION_TICKS;
        }
        prevPneumaticActiveTicks = activeTicks;

        if (activeTicks <= 0) {
            burstTicksRemaining = 0;
            return;
        }

        if (burstTicksRemaining <= 0) {
            return;
        }

        Vec3 back = mc.player.getLookAngle().scale(-1.0D);
        double baseX = mc.player.getX() + back.x * 0.35D;
        double baseY = mc.player.getY() + 0.9D + back.y * 0.15D;
        double baseZ = mc.player.getZ() + back.z * 0.35D;
        RandomSource random = mc.level.random;

        boolean initialBurst = burstTicksRemaining == BURST_DURATION_TICKS;
        int cloudCount = initialBurst ? 6 : 2;
        int poofCount = initialBurst ? 4 : 1;
        int smokeCount = initialBurst ? 4 : (burstTicksRemaining % 2 == 0 ? 1 : 0);

        spawnCluster(mc, random, ParticleTypes.CLOUD, baseX, baseY, baseZ, back, cloudCount, 0.22D, 0.16D);
        spawnCluster(mc, random, ParticleTypes.POOF, baseX, baseY, baseZ, back, poofCount, 0.18D, 0.14D);
        if (smokeCount > 0) {
            spawnCluster(mc, random, ParticleTypes.CAMPFIRE_COSY_SMOKE, baseX, baseY, baseZ, back, smokeCount, 0.12D, 0.08D);
        }

        burstTicksRemaining--;
    }

    private static void spawnCluster(
            Minecraft mc,
            RandomSource random,
            ParticleOptions particle,
            double baseX,
            double baseY,
            double baseZ,
            Vec3 back,
            int count,
            double spread,
            double speed
    ) {
        for (int i = 0; i < count; i++) {
            double ox = (random.nextDouble() - 0.5D) * spread * 2.0D;
            double oy = (random.nextDouble() - 0.5D) * spread;
            double oz = (random.nextDouble() - 0.5D) * spread * 2.0D;

            double vx = back.x * speed + (random.nextDouble() - 0.5D) * 0.06D;
            double vy = back.y * speed * 0.5D + 0.02D + random.nextDouble() * 0.04D;
            double vz = back.z * speed + (random.nextDouble() - 0.5D) * 0.06D;

            mc.level.addParticle(particle, baseX + ox, baseY + oy, baseZ + oz, vx, vy, vz);
        }
    }
}

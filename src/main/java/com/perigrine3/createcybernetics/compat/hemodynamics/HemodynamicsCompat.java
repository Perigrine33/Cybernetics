package com.perigrine3.createcybernetics.compat.hemodynamics;

import breenihilation.hemodynamics.api.HemodynamicsAPI;
import breenihilation.hemodynamics.blood.BloodEmission;
import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.joml.Vector3f;

public final class HemodynamicsCompat {
    private static final DustParticleOptions BLOOD =
            new DustParticleOptions(new Vector3f(0.75f, 0.05f, 0.05f), 1.25f);
    private static boolean enabled = ModList.get().isLoaded("hemodynamics");

    private HemodynamicsCompat() {}

    public static void surgeryPulse(ServerLevel level, Player patient, int pulse, int count) {
        if (!trySpatter(level, patient, pulse, count)) {
            level.sendParticles(BLOOD, patient.getX(), patient.getY() + 1.0, patient.getZ(),
                    10, 0.2, 0.35, 0.2, 1);
        }
    }

    public static boolean trySpatter(ServerLevel level, Player patient, int pulse, int count) {
        if (!enabled) return false;
        try {
            // Sample the center of each interval so the first and last pulses match.
            double progress = (pulse + 0.5) / count;
            float intensity = (float) (0.5 - 0.5 * Math.cos(Math.TAU * progress));
            int fromEnd = Math.min(pulse, count - 1 - pulse);
            // Preserve the center hit (both center hits for even-length procedures).
            float wallScale = fromEnd == (count - 1) / 2 ? 1.0F : switch (fromEnd) {
                case 0 -> 0.55F;
                case 1 -> 0.8F;
                default -> 1.0F;
            };
            Api.spray(level, patient, intensity, pulse == 0, wallScale);
            return true;
        } catch (LinkageError | RuntimeException failure) {
            enabled = false;
            CreateCybernetics.LOGGER.warn("Disabling Hemodynamics surgery effects", failure);
            return false;
        }
    }

    // Load the optional API only when Hemodynamics is installed.
    private static final class Api {
        static void spray(ServerLevel level, Player patient, float intensity, boolean firstPulse, float wallScale) {
            if (!HemodynamicsAPI.hasBlood(patient)) return;

            Vec3 origin = patient.getBoundingBox().getCenter();
            Direction head = patient.getBedOrientation();
            if (patient.isSleeping() && head != null) {
                origin = origin.relative(head.getOpposite(), 0.55).add(0, 0.2, 0);
            }
            double angle = level.random.nextDouble() * Math.TAU;
            Vec3 direction = new Vec3(Math.cos(angle), 0.75, Math.sin(angle)).normalize();
            float speed = 0.15F + 0.25F * intensity;
            float volume = 0.06F + 0.24F * intensity;
            HemodynamicsAPI.emit(level, new BloodEmission(BloodEmission.Kind.SPRAY, origin, direction,
                    0.4F, speed, 0.12F, 0.08F, volume, patient.getId(), level.random.nextLong()));
            if (firstPulse) {
                // Hemodynamics maps stains relative to body yaw even on a sleeping player.
                Vec3 front = Vec3.directionFromRotation(0, patient.yBodyRot);
                Vec3 side = new Vec3(front.z, 0, -front.x);
                double mirror = Math.cos(angle) < 0 ? -1 : 1;
                for (int i = 0; i < 6; i++) {
                    // Two legs, torso, both arms and head, once per procedure.
                    double offset = switch (i) {
                        case 0, 1 -> i == 0 ? -0.12 : 0.12;
                        case 3, 4 -> i == 3 ? -0.36 : 0.36;
                        default -> 0.12 * Math.cos(angle + i);
                    };
                    double height = 0.28 + i * 0.26 + 0.06 * Math.sin(angle + i);
                    Vec3 point = patient.position().add(0, height, 0)
                            .add(side.scale(offset * mirror)).add(front.scale(0.13));
                    HemodynamicsAPI.stain(patient, point, front.reverse(), 0.004);
                }
            }

            // Stop each splash at the first solid surface, including closed chamber walls.
            int splashes = Math.round((2 + Math.round(6 * intensity)) * wallScale);
            float radius = (0.13F + 0.22F * intensity) * wallScale;
            for (int i = 0; i < splashes; i++) {
                double azimuth = angle + Math.TAU * i / splashes;
                double rise = level.random.nextDouble() * 0.7 - 0.15;
                Vec3 travel = new Vec3(Math.cos(azimuth), rise, Math.sin(azimuth)).normalize();
                var hit = level.clip(new ClipContext(origin, origin.add(travel.scale(4)),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, patient));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection().getAxis().isHorizontal()) {
                    HemodynamicsAPI.spatter(level, hit.getLocation(), hit.getDirection(), travel, volume, radius);
                }
            }
        }
    }
}

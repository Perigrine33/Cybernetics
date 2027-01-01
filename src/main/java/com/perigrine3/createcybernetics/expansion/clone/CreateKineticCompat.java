package com.perigrine3.createcybernetics.expansion.clone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * Reflection-based soft compatibility bridge for Create rotational kinetics (SU/RPM).
 * Never statically references Create classes so the mod runs cleanly with or without Create installed.
 */
public final class CreateKineticCompat {

    private static final String CREATE_MOD_ID = "create";
    private static final String KINETIC_BE_CLASS = "com.simibubi.create.content.kinetics.base.KineticBlockEntity";
    private static final Direction[] SAMPLE_DIRECTIONS = {
            Direction.DOWN,
            Direction.NORTH,
            Direction.SOUTH,
            Direction.EAST,
            Direction.WEST
    };

    private static volatile boolean initialized = false;
    private static volatile Class<?> kineticBeClass;
    private static volatile Method getSpeedMethod;
    private static volatile Method isOverStressedMethod;

    private CreateKineticCompat() {
    }

    public static boolean isCreateLoaded() {
        return ModList.get().isLoaded(CREATE_MOD_ID);
    }

    private static boolean ensureReflectionReady() {
        if (!isCreateLoaded()) {
            return false;
        }
        if (initialized) {
            return kineticBeClass != null && getSpeedMethod != null;
        }
        synchronized (CreateKineticCompat.class) {
            if (initialized) {
                return kineticBeClass != null && getSpeedMethod != null;
            }
            try {
                Class<?> cls = Class.forName(KINETIC_BE_CLASS);
                Method speed = cls.getMethod("getSpeed");
                Method overStressed = null;
                try {
                    overStressed = cls.getMethod("isOverStressed");
                } catch (NoSuchMethodException ignored) {
                    // Optional across Create minor versions.
                }
                kineticBeClass = cls;
                getSpeedMethod = speed;
                isOverStressedMethod = overStressed;
            } catch (Throwable ignored) {
                kineticBeClass = null;
                getSpeedMethod = null;
                isOverStressedMethod = null;
            } finally {
                initialized = true;
            }
        }
        return kineticBeClass != null && getSpeedMethod != null;
    }

    /**
     * Samples the highest non-overstressed absolute RPM from adjacent Create kinetic block entities
     * connected to the capsule base (4 horizontal sides and directly underneath).
     *
     * @return absolute RPM (&gt; 0 when receiving valid rotational power), or {@code 0.0F} if unavailable
     */
    public static float sampleAdjacentKineticRpm(Level level, BlockPos basePos) {
        if (level == null || basePos == null || !ensureReflectionReady()) {
            return 0.0F;
        }

        Class<?> cls = kineticBeClass;
        Method speedMethod = getSpeedMethod;
        Method overStressedMethod = isOverStressedMethod;
        if (cls == null || speedMethod == null) {
            return 0.0F;
        }

        float bestRpm = 0.0F;
        BlockPos.MutableBlockPos neighborPos = new BlockPos.MutableBlockPos();

        for (Direction dir : SAMPLE_DIRECTIONS) {
            neighborPos.setWithOffset(basePos, dir);
            if (!level.isLoaded(neighborPos)) {
                continue;
            }
            BlockEntity neighborBe = level.getBlockEntity(neighborPos);
            if (neighborBe == null || !cls.isInstance(neighborBe)) {
                continue;
            }
            try {
                if (overStressedMethod != null && Boolean.TRUE.equals(overStressedMethod.invoke(neighborBe))) {
                    continue;
                }
                Object rawSpeed = speedMethod.invoke(neighborBe);
                if (rawSpeed instanceof Number num) {
                    float rpm = Math.abs(num.floatValue());
                    if (Float.isFinite(rpm) && rpm > bestRpm) {
                        bestRpm = rpm;
                    }
                }
            } catch (Throwable ignored) {
                // Keep soft-compat resilient against unexpected Create API changes.
            }
        }
        return bestRpm;
    }
}

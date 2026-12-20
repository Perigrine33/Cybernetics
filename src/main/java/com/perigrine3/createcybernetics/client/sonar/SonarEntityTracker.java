package com.perigrine3.createcybernetics.client.sonar;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class SonarEntityTracker {
    public static final int REVEAL_TICKS = 140;

    private static final Map<Integer, TrackedEntity> TRACKED = new HashMap<>();

    private SonarEntityTracker() {
    }

    public static void mark(LivingEntity entity) {
        Minecraft mc = Minecraft.getInstance();

        if (mc.level == null || mc.player == null) {
            return;
        }

        if (entity == mc.player || entity.isRemoved() || !entity.isAlive()) {
            return;
        }

        long expiresAt = mc.level.getGameTime() + REVEAL_TICKS;

        TrackedEntity tracked = TRACKED.get(entity.getId());

        if (tracked != null) {
            tracked.expiresAt = expiresAt;
            return;
        }

        TRACKED.put(entity.getId(), new TrackedEntity(entity, expiresAt));
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();

        if (mc.level == null) {
            clear();
            return;
        }

        long now = mc.level.getGameTime();

        Iterator<Map.Entry<Integer, TrackedEntity>> iterator = TRACKED.entrySet().iterator();

        while (iterator.hasNext()) {
            TrackedEntity tracked = iterator.next().getValue();
            LivingEntity entity = tracked.entity;

            if (entity == null || entity.isRemoved() || !entity.isAlive() || now >= tracked.expiresAt) {
                iterator.remove();
            }
        }
    }

    static float strength(LivingEntity entity) {
        TrackedEntity tracked = TRACKED.get(entity.getId());
        if (tracked == null || tracked.entity != entity) return 0.0F;

        long remaining = tracked.expiresAt - entity.level().getGameTime();
        return Math.clamp(remaining / (float) REVEAL_TICKS, 0.0F, 1.0F);
    }

    public static void clear() {
        TRACKED.clear();
    }

    private static final class TrackedEntity {
        private final LivingEntity entity;
        private long expiresAt;

        private TrackedEntity(LivingEntity entity, long expiresAt) {
            this.entity = entity;
            this.expiresAt = expiresAt;
        }
    }
}
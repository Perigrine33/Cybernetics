package com.perigrine3.createcybernetics.expansion.client;

import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.event.EyesExpansionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * Client-side zoom, scroll magnification, and rangefinder raycast logic for the Optical Telescope implant.
 * Registered explicitly on {@code NeoForge.EVENT_BUS} via {@link ExpansionClientSetup#init}.
 */
public final class ExpansionTelescopeClient {

    private static final double DEFAULT_MAX_DISTANCE = 96.0D;
    private static final float DEFAULT_MIN_FOV_MULTIPLIER = 0.15F;
    private static final float DEFAULT_MAX_FOV_MULTIPLIER = 0.75F;
    private static final float DEFAULT_ZOOM_MULTIPLIER = 0.35F;
    private static final float SCROLL_ZOOM_STEP = 0.06F;
    private static final float ZOOM_IN_LERP_SPEED = 12.0F;
    private static final float ZOOM_OUT_LERP_SPEED = 14.0F;
    private static final float IDLE_EPSILON = 0.002F;

    private static float currentZoomMultiplier = DEFAULT_ZOOM_MULTIPLIER;
    private static float smoothedFovModifier = 1.0F;
    private static boolean zooming = false;
    private static long lastFrameNanos = 0L;

    private ExpansionTelescopeClient() {
    }

    public static boolean isZooming() {
        return zooming;
    }

    public static float getCurrentZoomMultiplier() {
        return Mth.clamp(currentZoomMultiplier, getMinFovMultiplier(), getMaxFovMultiplier());
    }

    public static void reset() {
        zooming = false;
        smoothedFovModifier = 1.0F;
        currentZoomMultiplier = DEFAULT_ZOOM_MULTIPLIER;
        lastFrameNanos = 0L;
    }

    @SubscribeEvent
    public static void onComputeFovModifier(ComputeFovModifierEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getPlayer() != mc.player) {
            return;
        }

        boolean active = canZoom(mc);
        zooming = active;

        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0.016F : Mth.clamp((now - lastFrameNanos) * 1.0E-9F, 0.0F, 0.1F);
        lastFrameNanos = now;

        float minFov = getMinFovMultiplier();
        float maxFov = getMaxFovMultiplier();
        currentZoomMultiplier = Mth.clamp(currentZoomMultiplier, minFov, maxFov);

        float target = active ? currentZoomMultiplier : 1.0F;
        if (!active && Math.abs(smoothedFovModifier - 1.0F) < IDLE_EPSILON) {
            smoothedFovModifier = 1.0F;
            return;
        }

        float speed = active ? ZOOM_IN_LERP_SPEED : ZOOM_OUT_LERP_SPEED;
        float alpha = 1.0F - (float) Math.exp(-speed * dt);
        smoothedFovModifier = Mth.lerp(alpha, smoothedFovModifier, target);
        if (!active && Math.abs(smoothedFovModifier - 1.0F) < IDLE_EPSILON) {
            smoothedFovModifier = 1.0F;
            return;
        }

        event.setNewFovModifier(event.getNewFovModifier() * smoothedFovModifier);
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!canZoom(mc)) {
            return;
        }

        double scrollY = event.getScrollDeltaY();
        if (scrollY == 0.0D) {
            return;
        }

        float minFov = getMinFovMultiplier();
        float maxFov = getMaxFovMultiplier();
        // Scroll up zooms in (smaller FOV multiplier); scroll down zooms out.
        currentZoomMultiplier = Mth.clamp(
                currentZoomMultiplier - (float) scrollY * SCROLL_ZOOM_STEP,
                minFov,
                maxFov
        );
        event.setCanceled(true);
    }

    /**
     * Raycasts from the local player's eyes up to the configured max distance against blocks and pickable entities.
     *
     * @return distance in meters to the nearest hit, or {@code -1.0D} if nothing is hit
     */
    public static double getTargetDistance(Minecraft mc) {
        if (mc == null || mc.player == null || mc.level == null) {
            return -1.0D;
        }

        double maxDist = getMaxDistance();
        float partialTick = mc.getTimer().getGameTimeDeltaPartialTick(true);
        Vec3 eyePos = mc.player.getEyePosition(partialTick);
        Vec3 lookVec = mc.player.getViewVector(partialTick);
        Vec3 endPos = eyePos.add(lookVec.scale(maxDist));

        BlockHitResult blockHit = mc.level.clip(new ClipContext(
                eyePos,
                endPos,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                mc.player
        ));

        boolean hitBlock = blockHit.getType() != HitResult.Type.MISS;
        Vec3 entityEnd = hitBlock ? blockHit.getLocation() : endPos;
        double closestDistSqr = hitBlock ? eyePos.distanceToSqr(blockHit.getLocation()) : -1.0D;

        AABB searchBox = mc.player.getBoundingBox().expandTowards(lookVec.scale(maxDist)).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                mc.level,
                mc.player,
                eyePos,
                entityEnd,
                searchBox,
                entity -> !entity.isSpectator() && entity.isPickable() && entity != mc.player
        );

        if (entityHit != null) {
            double entityDistSqr = eyePos.distanceToSqr(entityHit.getLocation());
            if (closestDistSqr < 0.0D || entityDistSqr < closestDistSqr) {
                closestDistSqr = entityDistSqr;
            }
        }

        return closestDistSqr < 0.0D ? -1.0D : Math.sqrt(closestDistSqr);
    }

    private static boolean canZoom(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null) {
            return false;
        }
        if (!ExpansionKeyMappings.OPTICAL_TELESCOPE.get().isDown()) {
            return false;
        }
        return EyesExpansionEvents.hasPowered(mc.player, ExpansionItems.EYEUPGRADES_OPTICALTELESCOPE.get());
    }

    private static double getMaxDistance() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.OPTICAL_TELESCOPE.maxDistance.get()
                : DEFAULT_MAX_DISTANCE;
    }

    private static float getMinFovMultiplier() {
        float min = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.OPTICAL_TELESCOPE.minFovMultiplier.get().floatValue()
                : DEFAULT_MIN_FOV_MULTIPLIER;
        float max = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.OPTICAL_TELESCOPE.maxFovMultiplier.get().floatValue()
                : DEFAULT_MAX_FOV_MULTIPLIER;
        return Math.min(min, max);
    }

    private static float getMaxFovMultiplier() {
        float min = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.OPTICAL_TELESCOPE.minFovMultiplier.get().floatValue()
                : DEFAULT_MIN_FOV_MULTIPLIER;
        float max = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.OPTICAL_TELESCOPE.maxFovMultiplier.get().floatValue()
                : DEFAULT_MAX_FOV_MULTIPLIER;
        return Math.max(min, max);
    }
}

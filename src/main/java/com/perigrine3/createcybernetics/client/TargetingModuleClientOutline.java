package com.perigrine3.createcybernetics.client;

import com.perigrine3.createcybernetics.CreateCybernetics;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT)
public final class TargetingModuleClientOutline {

    private static final IntSet TARGET_ID = new IntOpenHashSet(1);
    private static LivingEntity target;
    private static long expiresAtGameTime = 0L;

    private TargetingModuleClientOutline() {}

    public static void clearTarget() {
        TARGET_ID.clear();
        target = null;
        expiresAtGameTime = 0L;
    }

    public static void setTarget(int entityId, int durationTicks) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;

        if (level == null) return;

        if (entityId < 0 || (player != null && entityId == player.getId())) {
            clearTarget();
            return;
        }

        if (!TARGET_ID.contains(entityId)) target = null;
        TARGET_ID.clear();
        TARGET_ID.add(entityId);
        expiresAtGameTime = level.getGameTime() + Math.max(1, durationTicks);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) return;

        // Style Over Substance hooks this check to enforce its visor requirements.
        if (TARGET_ID.isEmpty()) return;
        if (level.getGameTime() >= expiresAtGameTime
                || !(level.getEntity(TARGET_ID.iterator().nextInt()) instanceof LivingEntity living)
                || living == player || !living.isAlive()) {
            clearTarget();
            return;
        }
        target = living;
    }

    public static int outlineColor(Entity entity) {
        return entity == target && entity.level().getGameTime() < expiresAtGameTime ? 0xFFFF8C00 : 0;
    }
}

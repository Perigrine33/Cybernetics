package com.perigrine3.createcybernetics.client;

import com.perigrine3.createcybernetics.client.render.TrajectoryPreviewClient;
import com.perigrine3.createcybernetics.client.sonar.SonarClientEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class EntityHighlightColors {
    private EntityHighlightColors() {}

    public static int color(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || entity == mc.player || entity.level() != mc.level || !entity.isAlive()) return 0;

        int color = QuickhackClientOutline.color(entity);
        if (color != QuickhackClientOutline.NO_OUTLINE) return 0xFF000000 | color;

        color = TargetingModuleClientOutline.outlineColor(entity);
        if (color != 0) return color;
        color = TrajectoryPreviewClient.outlineColor(entity);
        if (color != 0) return color;
        color = ThreatMatrixClientOutline.outlineColor(entity);
        if (color != 0) return color;
        return entity instanceof LivingEntity living ? SonarClientEvents.outlineColor(living) : 0;
    }
}

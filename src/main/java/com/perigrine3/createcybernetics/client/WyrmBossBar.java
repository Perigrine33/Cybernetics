package com.perigrine3.createcybernetics.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.WyrmEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT)
public final class WyrmBossBar {

    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("boss_bar/white_background");
    private static final ResourceLocation PROGRESS = ResourceLocation.withDefaultNamespace("boss_bar/white_progress");
    private static final int WIDTH = 182;
    private static final int HEIGHT = 5;

    private WyrmBossBar() {
    }

    @SubscribeEvent
    public static void render(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var name = event.getBossEvent().getName();
        if (!(name.getContents() instanceof TranslatableContents contents)
                || !WyrmEntity.BOSS_BAR_NAME.equals(contents.getKey())) return;

        event.setCanceled(true);
        var graphics = event.getGuiGraphics();
        int x = event.getX();
        int y = event.getY();
        int progress = Mth.lerpDiscrete(event.getBossEvent().getProgress(), 0, WIDTH);
        RenderSystem.enableBlend();
        try {
            graphics.setColor(1.0F, 0.56F, 0.13F, 1.0F);
            graphics.blitSprite(BACKGROUND, x, y, WIDTH, HEIGHT);
            if (progress > 0) {
                graphics.blitSprite(PROGRESS, WIDTH, HEIGHT, 0, 0, x, y, progress, HEIGHT);
            }
        } finally {
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
        graphics.drawCenteredString(Minecraft.getInstance().font, name, x + WIDTH / 2, y - 9, 0xFFFFFF);
    }
}

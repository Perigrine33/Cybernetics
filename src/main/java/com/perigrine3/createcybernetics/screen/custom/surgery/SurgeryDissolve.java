package com.perigrine3.createcybernetics.screen.custom.surgery;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

@EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SurgeryDissolve implements AutoCloseable {
    static final int WIDTH = 170, HEIGHT = 128 - SurgeryPreview.PANEL_TOP;
    private static ShaderInstance shader;
    private TextureTarget player;
    private TextureTarget detail;

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "surgery_dissolve"),
                DefaultVertexFormat.POSITION_TEX), loaded -> shader = loaded);
    }

    boolean render(GuiGraphics gui, int left, int top, float progress, Runnable drawPlayer, Runnable drawDetail) {
        if (shader == null) return false;
        Minecraft mc = Minecraft.getInstance();
        var window = mc.getWindow();
        double scale = window.getGuiScale();
        int width = (int) Math.round(WIDTH * scale);
        int height = (int) Math.round(HEIGHT * scale);
        gui.flush();
        try {
            if (player == null || player.width != width || player.height != height) {
                close();
                player = new TextureTarget(width, height, true, Minecraft.ON_OSX);
                detail = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            }
            capture(gui, player, left, top, drawPlayer);
            capture(gui, detail, left, top, drawDetail);
        } finally {
            mc.getMainRenderTarget().bindWrite(true);
        }

        int oldTexture = RenderSystem.getShaderTexture(0);
        int oldOverlay = RenderSystem.getShaderTexture(1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, player.getColorTextureId());
        RenderSystem.setShaderTexture(1, detail.getColorTextureId());
        shader.safeGetUniform("Progress").set(progress);
        var matrix = gui.pose().last().pose();
        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(matrix, left, top, 100).setUv(0, 1);
        buffer.addVertex(matrix, left, top + HEIGHT, 100).setUv(0, 0);
        buffer.addVertex(matrix, left + WIDTH, top + HEIGHT, 100).setUv(1, 0);
        buffer.addVertex(matrix, left + WIDTH, top, 100).setUv(1, 1);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.setShaderTexture(0, oldTexture);
        RenderSystem.setShaderTexture(1, oldOverlay);
        RenderSystem.disableBlend();
        return true;
    }

    private static void capture(GuiGraphics gui, TextureTarget target, int left, int top, Runnable draw) {
        var window = Minecraft.getInstance().getWindow();
        double scale = window.getGuiScale();
        target.setClearColor(0, 0, 0, 0);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(false);
        // Offset the normal GUI viewport so only the preview rectangle lands in the texture.
        RenderSystem.viewport(-(int) Math.round(left * scale),
                (int) Math.round((top + HEIGHT) * scale) - window.getHeight(), window.getWidth(), window.getHeight());
        draw.run();
        gui.flush();
    }

    @Override
    public void close() {
        if (player == null && detail == null) return;
        if (player != null) player.destroyBuffers();
        if (detail != null) detail.destroyBuffers();
        player = detail = null;
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }
}

package com.perigrine3.createcybernetics.entity.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.perigrine3.createcybernetics.entity.projectile.MacroprogramArrow;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TippableArrowRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;

public class MacroprogramArrowRenderer extends ArrowRenderer<MacroprogramArrow> {

    public MacroprogramArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(MacroprogramArrow arrow) {
        return TippableArrowRenderer.NORMAL_ARROW_LOCATION;
    }

    @Override
    public void render(MacroprogramArrow arrow, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        int color = arrow.getColor();
        RenderType arrowLayer = RenderType.entityCutout(getTextureLocation(arrow));
        super.render(arrow, yaw, partialTick, pose, layer -> {
            VertexConsumer vertices = buffers.getBuffer(layer);
            if (layer != arrowLayer) return vertices;

            return new VertexConsumerWrapper(vertices) {
                @Override
                public VertexConsumer setColor(int red, int green, int blue, int alpha) {
                    return super.setColor(color >> 16 & 255, color >> 8 & 255, color & 255, alpha);
                }
            };
        }, light);
    }
}

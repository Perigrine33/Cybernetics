package com.perigrine3.createcybernetics.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.client.skin.SkinRenderTypes;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class AttachmentModelRenderer {
    private AttachmentModelRenderer() {}

    public static void render(Model model, ResourceLocation texture, RenderType baseType,
                              PoseStack pose, MultiBufferSource buffers, int light, int color, boolean glint) {
        model.renderToBuffer(pose, buffers.getBuffer(baseType), light, OverlayTexture.NO_OVERLAY, color);
        if (glint) {
            model.renderToBuffer(pose, buffers.getBuffer(SkinRenderTypes.translucentGlintOverlay(texture)),
                    light, OverlayTexture.NO_OVERLAY, color);
        }
    }
}

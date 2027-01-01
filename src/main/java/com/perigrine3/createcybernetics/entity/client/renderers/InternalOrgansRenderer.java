package com.perigrine3.createcybernetics.entity.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.client.models.InternalOrgans;
import com.perigrine3.createcybernetics.entity.custom.InternalOrgansEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class InternalOrgansRenderer extends EntityRenderer<InternalOrgansEntity> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            CreateCybernetics.MODID, "textures/entity/organs.png");
    private final InternalOrgans model;

    public InternalOrgansRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new InternalOrgans(context.bakeLayer(InternalOrgans.LAYER_LOCATION));
    }

    @Override
    public void render(InternalOrgansEntity entity, float yaw, float partialTick, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        model.setupAnim(entity, 0, 0, 0, 0, 0);
        stack.pushPose();
        try {
            stack.scale(-1f, -1f, 1f);
            stack.translate(0, -1.5f, 0);
            model.renderToBuffer(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    light, OverlayTexture.NO_OVERLAY);
        } finally {
            stack.popPose();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(InternalOrgansEntity entity) {
        return TEXTURE;
    }
}

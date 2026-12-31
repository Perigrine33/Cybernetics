package com.perigrine3.createcybernetics.entity.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.client.models.WyrmModel;
import com.perigrine3.createcybernetics.entity.custom.WyrmEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class WyrmRenderer extends EntityRenderer<WyrmEntity> {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            CreateCybernetics.MODID, "textures/entity/wyrm.png");
    private final WyrmModel model;

    public WyrmRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new WyrmModel(context.bakeLayer(WyrmModel.LAYER_LOCATION));
        shadowRadius = 0.5F * WyrmEntity.DEFAULT_SCALE;
    }

    @Override
    public boolean shouldRender(WyrmEntity entity, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(entity, frustum, x, y, z)) return true;
        if (!entity.shouldRender(x, y, z)) return false;

        Vec3[] centers = entity.sampleBody(1.0F);
        AABB bounds = new AABB(centers[0], centers[0]);
        for (Vec3 center : centers) {
            bounds = bounds.minmax(new AABB(center, center));
        }
        return frustum.isVisible(bounds.inflate(entity.getScale()));
    }

    @Override
    public void render(WyrmEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        boolean visible = !entity.isInvisible();
        if (visible || Minecraft.getInstance().shouldEntityAppearGlowing(entity)) {
            var renderType = visible ? RenderType.entityCutoutNoCull(TEXTURE) : RenderType.outline(TEXTURE);
            Vec3 origin = new Vec3(entity.xOld, entity.yOld, entity.zOld).lerp(entity.position(), partialTick);
            var bodyBuffers = CyberspaceEnemyTint.apply(entity, TEXTURE, renderType, buffers);
            model.renderBody(poseStack, bodyBuffers.getBuffer(renderType), packedLight,
                    LivingEntityRenderer.getOverlayCoords(entity, 0.0F), origin, entity.sampleBody(partialTick),
                    entity.flightDirection(partialTick), entity.getScale());
        }
        super.render(entity, yaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(WyrmEntity entity) {
        return TEXTURE;
    }
}

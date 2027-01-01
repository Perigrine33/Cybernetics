package com.perigrine3.createcybernetics.entity.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.client.models.DragonModel;
import com.perigrine3.createcybernetics.entity.custom.DragonEntity;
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

public final class DragonRenderer extends EntityRenderer<DragonEntity> {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            CreateCybernetics.MODID, "textures/entity/dragon.png");
    private final DragonModel model;

    public DragonRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new DragonModel(context.bakeLayer(DragonModel.LAYER_LOCATION));
        shadowRadius = 0.65F;
    }

    @Override
    public boolean shouldRender(DragonEntity entity, Frustum frustum, double x, double y, double z) {
        if (super.shouldRender(entity, frustum, x, y, z)) return true;
        if (!entity.shouldRender(x, y, z)) return false;

        Vec3[] centers = entity.sampleBody(1.0F);
        AABB bounds = new AABB(centers[0], centers[0]);
        for (Vec3 center : centers) {
            bounds = bounds.minmax(new AABB(center, center));
        }
        return frustum.isVisible(bounds.inflate(3.2 * entity.getScale()));
    }

    @Override
    public void render(DragonEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        boolean visible = !entity.isInvisible();
        if (visible || Minecraft.getInstance().shouldEntityAppearGlowing(entity)) {
            var renderType = visible ? RenderType.entityCutoutNoCull(TEXTURE) : RenderType.outline(TEXTURE);
            Vec3 origin = new Vec3(entity.xOld, entity.yOld, entity.zOld).lerp(entity.position(), partialTick);
            var bodyBuffers = CyberspaceEnemyTint.apply(entity, TEXTURE, renderType, buffers);
            model.renderBody(poseStack, bodyBuffers.getBuffer(renderType), packedLight,
                    LivingEntityRenderer.getOverlayCoords(entity, 0.0F), origin, entity, partialTick);
        }
        super.render(entity, yaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(DragonEntity entity) {
        return TEXTURE;
    }
}

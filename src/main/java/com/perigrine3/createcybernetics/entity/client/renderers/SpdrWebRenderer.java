package com.perigrine3.createcybernetics.entity.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.perigrine3.createcybernetics.entity.projectile.SpdrWebProjectile;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class SpdrWebRenderer extends EntityRenderer<SpdrWebProjectile> {

    private static final int SPOKES = 8;
    private static final double[] RINGS = {0.32, 0.63, 0.93};
    private static final Vec3[] RIM = new Vec3[SPOKES];

    static {
        for (int index = 0; index < SPOKES; index++) {
            double angle = Math.PI * 2.0 * index / SPOKES;
            RIM[index] = new Vec3(Math.cos(angle), 0.15 * Math.sin(angle * 3), Math.sin(angle))
                    .scale(SpdrWebProjectile.WEB_RADIUS);
        }
    }

    public SpdrWebRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SpdrWebProjectile web, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        pose.pushPose();
        if (!web.isAnchored()) {
            pose.scale(0.23F, 0.23F, 0.23F);
        }
        var lines = buffers.getBuffer(RenderType.lines());
        for (int index = 0; index < SPOKES; index++) {
            Vec3 end = RIM[index];
            Vec3 next = RIM[(index + 1) % SPOKES];
            line(lines, pose.last(), Vec3.ZERO, end, 140);
            for (double ring : RINGS) {
                line(lines, pose.last(), end.scale(ring), next.scale(ring), 65);
            }
        }
        pose.popPose();
        super.render(web, yaw, partialTick, pose, buffers, light);
    }

    private static void line(VertexConsumer lines, PoseStack.Pose pose, Vec3 start, Vec3 end, int green) {
        Vec3 normal = end.subtract(start).normalize();
        lines.addVertex(pose.pose(), (float) start.x, (float) start.y, (float) start.z)
                .setColor(223, green, 255, 255).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
        lines.addVertex(pose.pose(), (float) end.x, (float) end.y, (float) end.z)
                .setColor(223, green, 255, 255).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    @Override
    public ResourceLocation getTextureLocation(SpdrWebProjectile web) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}

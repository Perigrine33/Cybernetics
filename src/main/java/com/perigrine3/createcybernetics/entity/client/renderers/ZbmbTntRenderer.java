package com.perigrine3.createcybernetics.entity.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TntRenderer;
import net.minecraft.world.entity.item.PrimedTnt;

public final class ZbmbTntRenderer extends TntRenderer {

    public ZbmbTntRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.15F;
    }

    @Override
    public void render(PrimedTnt tnt, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.scale(0.35F, 0.35F, 0.35F);
        super.render(tnt, yaw, partialTick, pose, buffers, light);
        pose.popPose();
    }
}

package com.perigrine3.createcybernetics.entity.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.VexRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Vex;

public final class WispRenderer extends VexRenderer {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            CreateCybernetics.MODID, "textures/entity/wisp.png");

    public WispRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(Vex entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        var body = getRenderType(entity, true, false, false);
        super.render(entity, yaw, partialTick, pose, CyberspaceEnemyTint.apply(entity, TEXTURE, body, buffers), light);
    }

    @Override
    public ResourceLocation getTextureLocation(Vex entity) {
        return TEXTURE;
    }
}

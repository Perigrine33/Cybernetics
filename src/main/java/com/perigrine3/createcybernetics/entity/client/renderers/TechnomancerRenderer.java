package com.perigrine3.createcybernetics.entity.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.block.ServerTowerBlock;
import com.perigrine3.createcybernetics.client.skin.SkinRenderTypes;
import com.perigrine3.createcybernetics.entity.client.models.TechnomancerModel;
import com.perigrine3.createcybernetics.entity.custom.TechnomancerEntity;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

public final class TechnomancerRenderer extends MobRenderer<TechnomancerEntity, TechnomancerModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/technomancer.png");

    public TechnomancerRenderer(EntityRendererProvider.Context context) {
        super(context, new TechnomancerModel(context.bakeLayer(TechnomancerModel.LAYER_LOCATION)), 0.5F);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    protected RenderType getRenderType(TechnomancerEntity entity, boolean visible, boolean translucent, boolean glowing) {
        if (visible && entity.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) {
            return SkinRenderTypes.cyberspacePlayer(TEXTURE);
        }
        return super.getRenderType(entity, visible, translucent, glowing);
    }

    @Override
    public void render(TechnomancerEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int light) {
        var body = getRenderType(entity, true, false, false);
        super.render(entity, yaw, partialTick, pose, CyberspaceEnemyTint.apply(entity, TEXTURE, body, buffer), light);
        entity.towerAnchor().ifPresent(pos -> {
            Direction facing = entity.level().getBlockState(pos).getOptionalValue(ServerTowerBlock.FACING).orElse(Direction.NORTH);
            JackedInPlayerBodyRenderer.renderTether(entity, pos, facing, partialTick, pose, buffer, light);
        });
    }

    @Override
    public ResourceLocation getTextureLocation(TechnomancerEntity entity) {
        return TEXTURE;
    }
}

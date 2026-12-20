package com.perigrine3.createcybernetics.entity.client.renderers;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.client.model.CyberentityAttachmentLayer;
import com.perigrine3.createcybernetics.entity.client.models.CyberpillagerModel;
import com.perigrine3.createcybernetics.entity.custom.CyberpillagerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

public class CyberpillagerRenderer extends MobRenderer<CyberpillagerEntity, CyberpillagerModel<CyberpillagerEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/cyberpillager.png");

    public CyberpillagerRenderer(EntityRendererProvider.Context context) {
        super(context, new CyberpillagerModel<>(context.bakeLayer(CyberpillagerModel.LAYER_LOCATION)), 0.5F);
        this.addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getItemInHandRenderer()));
        this.addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        this.addLayer(new CyberentityAttachmentLayer<>(this, context));
    }

    @Override
    public ResourceLocation getTextureLocation(CyberpillagerEntity entity) {
        return TEXTURE;
    }
}

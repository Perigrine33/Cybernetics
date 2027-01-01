package com.perigrine3.createcybernetics.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.client.CyberElytraClient;
import com.perigrine3.createcybernetics.client.model.AttachmentModelRenderer;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.enchantment.CyberwareEnchantments;
import com.perigrine3.createcybernetics.item.ModItems;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class CyberElytraRenderLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static final ResourceLocation DEFAULT_WINGS = ResourceLocation.withDefaultNamespace("textures/entity/elytra.png");

    private final ElytraModel<AbstractClientPlayer> cyberElytraModel;

    public CyberElytraRenderLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                                  EntityModelSet modelSet) {
        super(parent);
        this.cyberElytraModel = new ElytraModel<>(modelSet.bakeLayer(CyberElytraClient.CYBER_ELYTRA_LAYER));
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTicks,
                       float ageInTicks, float netHeadYaw, float headPitch) {

        ItemStack implant = getActiveCyberElytra(player);
        if (implant.isEmpty()) return;

        poseStack.pushPose();

        poseStack.translate(0.0F, 0.0F, 0.125F);

        EntityModel<AbstractClientPlayer> parentModel = this.getParentModel();
        parentModel.copyPropertiesTo(this.cyberElytraModel);
        this.cyberElytraModel.setupAnim(player, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);

        PlayerSkin skin = player.getSkin();
        ResourceLocation tex = skin.elytraTexture();
        if (tex == null && player.isModelPartShown(PlayerModelPart.CAPE)) {
            tex = skin.capeTexture();
        }
        int color = tex == null ? 0xFF999999 : 0xFFFFFFFF;
        if (tex == null) tex = DEFAULT_WINGS;

        AttachmentModelRenderer.render(this.cyberElytraModel, tex, RenderType.entityCutoutNoCull(tex),
                poseStack, buffer, packedLight, color, implant.isEnchanted());

        poseStack.popPose();
    }

    public static ItemStack getActiveCyberElytra(AbstractClientPlayer player) {
        if (player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)
                || ModItems.BONEUPGRADES_ELYTRA == null || !player.hasData(ModAttachments.CYBERWARE)) {
            return ItemStack.EMPTY;
        }
        return CyberwareEnchantments.installedStack(player, CyberwareSlot.BONE, ModItems.BONEUPGRADES_ELYTRA.get());
    }
}

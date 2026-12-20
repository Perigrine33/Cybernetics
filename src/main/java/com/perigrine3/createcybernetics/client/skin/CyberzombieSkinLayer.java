package com.perigrine3.createcybernetics.client.skin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.entity.client.models.CyberzombieModel;
import com.perigrine3.createcybernetics.entity.custom.CyberzombieEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.Player;

public final class CyberzombieSkinLayer extends RenderLayer<CyberzombieEntity, CyberzombieModel<CyberzombieEntity>> {
    private final PlayerModel<CyberzombieEntity> overlayModel = new PlayerModel<>(
            LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.02F), false), 64, 64).bakeRoot(),
            false);

    public CyberzombieSkinLayer(RenderLayerParent<CyberzombieEntity, CyberzombieModel<CyberzombieEntity>> parent) {
        super(parent);
        // Baby Cyberzombies are scaled by their renderer, including all render layers.
        overlayModel.young = false;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int light, CyberzombieEntity zombie,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        var viewer = Minecraft.getInstance().getCameraEntity();
        if (viewer instanceof Player player ? zombie.isInvisibleTo(player) : zombie.isInvisible()) return;

        SkinModifierState skin = SkinModifierManager.getCyberzombieSkinState(zombie);
        if (skin == null || (!skin.hasModifiers() && !skin.hasHighlights())) return;

        // Use the zombie's transforms with a wide player mesh so each limb uses its own skin UVs.
        ModelPart waist = getParentModel().root().getChild("waist");
        ModelPart body = waist.getChild("body");
        overlayModel.body.loadPose(PartPose.ZERO);
        overlayModel.head.copyFrom(body.getChild("head"));
        overlayModel.rightArm.copyFrom(body.getChild("rightArm"));
        overlayModel.leftArm.copyFrom(body.getChild("leftArm"));
        overlayModel.rightLeg.copyFrom(body.getChild("rightLeg"));
        overlayModel.leftLeg.copyFrom(body.getChild("leftLeg"));
        overlayModel.hat.copyFrom(overlayModel.head);
        overlayModel.jacket.copyFrom(overlayModel.body);
        overlayModel.rightSleeve.copyFrom(overlayModel.rightArm);
        overlayModel.leftSleeve.copyFrom(overlayModel.leftArm);
        overlayModel.rightPants.copyFrom(overlayModel.rightLeg);
        overlayModel.leftPants.copyFrom(overlayModel.leftLeg);

        poseStack.pushPose();
        try {
            waist.translateAndRotate(poseStack);
            body.translateAndRotate(poseStack);
            renderSkin(skin, poseStack, buffer, light, LivingEntityRenderer.getOverlayCoords(zombie, 0.0F));
        } finally {
            poseStack.popPose();
        }
    }

    private void renderSkin(SkinModifierState skin, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        for (SkinModifier modifier : skin.getModifiers()) {
            var texture = modifier.getTexture(PlayerSkin.Model.WIDE);
            SkinOverlayModelRenderer.renderModifier(overlayModel, modifier, poseStack,
                    buffer.getBuffer(RenderType.entityTranslucent(texture)), light, overlay, modifier.getColor());
            if (modifier.hasGlint()) {
                SkinOverlayModelRenderer.renderModifier(overlayModel, modifier, poseStack,
                        buffer.getBuffer(SkinRenderTypes.translucentGlintOverlay(texture)), light, overlay, modifier.getColor());
            }
        }
        for (SkinHighlight highlight : skin.getHighlights()) {
            var texture = highlight.getTexture(PlayerSkin.Model.WIDE);
            boolean tinted = highlight.isEmissive() && highlight.tintOnEmissive();
            RenderType type = tinted ? SkinRenderTypes.emissiveTinted(texture) : RenderType.entityTranslucent(texture);
            int color = highlight.isEmissive() && !tinted ? 0xFFFFFFFF : highlight.getColor();
            overlayModel.renderToBuffer(poseStack, buffer.getBuffer(type),
                    highlight.isEmissive() ? LightTexture.FULL_BRIGHT : light, overlay, color);
        }
    }
}

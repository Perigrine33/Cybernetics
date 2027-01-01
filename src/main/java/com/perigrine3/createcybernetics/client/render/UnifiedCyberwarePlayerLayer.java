package com.perigrine3.createcybernetics.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.ConfigValues;
import com.perigrine3.createcybernetics.client.CyberspaceColorConfigClient;
import com.perigrine3.createcybernetics.client.model.AttachmentAnchor;
import com.perigrine3.createcybernetics.client.model.AttachmentModelRenderer;
import com.perigrine3.createcybernetics.client.model.PlayerAttachment;
import com.perigrine3.createcybernetics.client.model.PlayerAttachmentManager;
import com.perigrine3.createcybernetics.client.model.PlayerAttachmentState;
import com.perigrine3.createcybernetics.client.render.attachment.CyberwarePlayerAttachment;
import com.perigrine3.createcybernetics.client.render.attachment.CyberwarePlayerAttachmentRegistry;
import com.perigrine3.createcybernetics.client.render.rejection.CyberwareRejectionHeadLayer;
import com.perigrine3.createcybernetics.client.skin.SkinHighlight;
import com.perigrine3.createcybernetics.client.skin.SkinModifier;
import com.perigrine3.createcybernetics.client.skin.SkinModifierManager;
import com.perigrine3.createcybernetics.client.skin.SkinModifierState;
import com.perigrine3.createcybernetics.client.skin.SkinOverlayModelRenderer;
import com.perigrine3.createcybernetics.client.skin.SkinRenderTypes;
import com.perigrine3.createcybernetics.client.skin.SkinVanillaWearVisibility;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;

import java.util.List;

/**
 * Single consolidated player {@link RenderLayer} replacing the 6 separate
 * cyberware layers previously attached to both WIDE and SLIM {@code PlayerRenderer}s:
 * <ol>
 *   <li>Skin modifiers (with armor-coverage masking)</li>
 *   <li>Skin highlights / emissive overlays (with armor-coverage masking)</li>
 *   <li>External addon player attachments ({@link CyberwarePlayerAttachmentRegistry})</li>
 *   <li>Built-in 3D cyberware attachments ({@link PlayerAttachmentManager})</li>
 *   <li>Cyber Elytra ({@link CyberElytraRenderLayer})</li>
 *   <li>Cyberware rejection head glitch ({@link CyberwareRejectionHeadLayer})</li>
 * </ol>
 *
 * <p>Uses only vanilla {@link RenderLayer} APIs and existing {@link SkinRenderTypes}
 * so it stays compatible with Sodium and EntityCulling.
 */
public final class UnifiedCyberwarePlayerLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private final CyberElytraRenderLayer cyberElytraLayer;
    private final CyberwareRejectionHeadLayer rejectionHeadLayer;

    public UnifiedCyberwarePlayerLayer(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
            EntityModelSet modelSet
    ) {
        super(parent);
        this.cyberElytraLayer = new CyberElytraRenderLayer(parent, modelSet);
        this.rejectionHeadLayer = new CyberwareRejectionHeadLayer(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (player == null) return;

        PlayerModel<AbstractClientPlayer> model = this.getParentModel();
        PlayerSkin.Model modelType = player.getSkin().model();
        boolean viewerCanSee = shouldRenderToViewer(player);
        boolean hideUnderArmor = CyberwareArmorVisibility.isHideUnderArmorEnabled(player);

        // Passes 1 & 2: Skin modifiers + skin highlights (shared SkinModifierState lookup)
        if (viewerCanSee) {
            boolean cyberspaceAvatar = SkinModifierManager.isCyberspaceAvatar(player);
            SkinModifierState skinState = SkinModifierManager.getPlayerSkinState(player);

            boolean renderSkin = cyberspaceAvatar || (skinState != null && skinState.hasModifiers());
            boolean renderHighlights = skinState != null && skinState.hasHighlights();

            if (renderSkin || renderHighlights) {
                boolean prevHead = model.head.visible;
                boolean prevHat = model.hat.visible;
                boolean prevBody = model.body.visible;
                boolean prevJacket = model.jacket.visible;
                boolean prevLeftArm = model.leftArm.visible;
                boolean prevLeftSleeve = model.leftSleeve.visible;
                boolean prevRightArm = model.rightArm.visible;
                boolean prevRightSleeve = model.rightSleeve.visible;
                boolean prevLeftLeg = model.leftLeg.visible;
                boolean prevLeftPants = model.leftPants.visible;
                boolean prevRightLeg = model.rightLeg.visible;
                boolean prevRightPants = model.rightPants.visible;

                try {
                    if (cyberspaceAvatar) {
                        if (hideUnderArmor) {
                            CyberwareArmorVisibility.applySkinArmorMask(player, model);
                        }
                        ResourceLocation texture = player.getSkin().texture();
                        int cyberspaceColor = CyberspaceColorConfigClient.getColor(player.getUUID());
                        var vc = buffer.getBuffer(SkinRenderTypes.cyberspacePlayer(texture));
                        model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, cyberspaceColor);
                    }

                    SkinVanillaWearVisibility.pushSuppress();
                    try {
                        if (skinState != null && skinState.hasModifiers()) {
                            renderSkinModifiers(poseStack, buffer, packedLight, player, model, modelType,
                                    skinState, cyberspaceAvatar, hideUnderArmor);
                        }
                        if (renderHighlights) {
                            renderSkinHighlights(poseStack, buffer, packedLight, player, model, modelType,
                                    skinState, hideUnderArmor);
                        }
                    } finally {
                        SkinVanillaWearVisibility.popSuppress();
                    }
                } finally {
                    model.head.visible = prevHead;
                    model.hat.visible = prevHat;
                    model.body.visible = prevBody;
                    model.jacket.visible = prevJacket;
                    model.leftArm.visible = prevLeftArm;
                    model.leftSleeve.visible = prevLeftSleeve;
                    model.rightArm.visible = prevRightArm;
                    model.rightSleeve.visible = prevRightSleeve;
                    model.leftLeg.visible = prevLeftLeg;
                    model.leftPants.visible = prevLeftPants;
                    model.rightLeg.visible = prevRightLeg;
                    model.rightPants.visible = prevRightPants;
                }
            }
        }

        // Pass 3: External addon attachments (zero-alloc fast path when no providers registered)
        if (!player.isInvisible()) {
            renderExternalAttachments(poseStack, buffer, packedLight, player, model, partialTick);
        }

        // Pass 4: Built-in 3D cyberware attachments (respects armor visibility & WIDE/SLIM offsets)
        renderBuiltInAttachments(poseStack, buffer, packedLight, player, model, modelType,
                partialTick, viewerCanSee, hideUnderArmor);

        // Pass 5: Cyber Elytra
        this.cyberElytraLayer.render(poseStack, buffer, packedLight, player,
                limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);

        // Pass 6: Cyberware rejection head visuals
        if (!ConfigValues.EPILEPSY_MODE
                && !(hideUnderArmor && CyberwareArmorVisibility.isHeadCovered(player))) {
            this.rejectionHeadLayer.render(poseStack, buffer, packedLight, player,
                    limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
        }
    }

    private static void renderSkinModifiers(
            PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> model,
            PlayerSkin.Model modelType, SkinModifierState state,
            boolean cyberspaceAvatar, boolean hideUnderArmor
    ) {
        applyOverlayVisibility(player, model);
        if (hideUnderArmor) {
            CyberwareArmorVisibility.applySkinArmorMask(player, model);
        }

        int cyberspaceColor = cyberspaceAvatar ? CyberspaceColorConfigClient.getColor(player.getUUID()) : 0xFFFFFFFF;

        if (state == null || !state.hasModifiers()) return;

        for (SkinModifier modifier : state.getModifiers()) {
            if (modifier == null) continue;

            poseStack.pushPose();
            try {
                ResourceLocation texture = modifier.getTexture(modelType);
                RenderType renderType = cyberspaceAvatar
                        ? SkinRenderTypes.cyberspacePlayer(texture)
                        : RenderType.entityTranslucent(texture);
                int color = cyberspaceAvatar ? cyberspaceColor : modifier.getColor();

                var baseVc = buffer.getBuffer(renderType);
                SkinOverlayModelRenderer.renderModifier(
                        model, modifier, poseStack, baseVc, packedLight, OverlayTexture.NO_OVERLAY, color);

                if (modifier.hasGlint()) {
                    var glintVc = buffer.getBuffer(SkinRenderTypes.translucentGlintOverlay(texture));
                    SkinOverlayModelRenderer.renderModifier(
                            model, modifier, poseStack, glintVc, packedLight, OverlayTexture.NO_OVERLAY, modifier.getColor());
                }
            } finally {
                poseStack.popPose();
            }
        }
    }

    private static void renderSkinHighlights(
            PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> model,
            PlayerSkin.Model modelType, SkinModifierState state, boolean hideUnderArmor
    ) {
        applyHighlightVisibility(player, model);
        if (hideUnderArmor) {
            CyberwareArmorVisibility.applySkinArmorMask(player, model);
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            for (SkinHighlight highlight : state.getHighlights()) {
                if (highlight == null) continue;

                ResourceLocation tex = highlight.getTexture(modelType);
                RenderType rt;
                int light;
                int color;

                if (highlight.isEmissive()) {
                    light = 0x00F000F0;
                    if (highlight.tintOnEmissive()) {
                        rt = SkinRenderTypes.emissiveTinted(tex);
                        color = highlight.getColor();
                    } else {
                        rt = RenderType.entityTranslucent(tex);
                        color = 0xFFFFFFFF;
                    }
                } else {
                    light = packedLight;
                    rt = RenderType.entityTranslucent(tex);
                    color = highlight.getColor();
                }

                var vc = buffer.getBuffer(rt);
                model.renderToBuffer(poseStack, vc, light, OverlayTexture.NO_OVERLAY, color);
            }
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    private static void renderExternalAttachments(
            PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel,
            float partialTick
    ) {
        List<CyberwarePlayerAttachment> attachments = CyberwarePlayerAttachmentRegistry.getAttachments(player);
        if (attachments.isEmpty()) return;

        for (CyberwarePlayerAttachment attachment : attachments) {
            if (attachment == null) continue;

            Model model = attachment.model(player);
            ResourceLocation texture = attachment.texture(player);
            if (model == null || texture == null) continue;

            poseStack.pushPose();
            try {
                attachment.setupPose(poseStack, player, parentModel, partialTick);

                AttachmentModelRenderer.render(
                        model,
                        texture,
                        RenderType.entityTranslucent(texture),
                        poseStack,
                        buffer,
                        attachment.packedLight(player, packedLight),
                        attachment.color(player),
                        attachment.sourceStack(player).isEnchanted()
                );
            } finally {
                poseStack.popPose();
            }
        }
    }

    private static void renderBuiltInAttachments(
            PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> pm,
            PlayerSkin.Model modelType, float partialTick,
            boolean viewerCanSee, boolean hideUnderArmor
    ) {
        PlayerAttachmentState state = PlayerAttachmentManager.getState(player);
        if (state == null || state.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        Entity cam = mc.getCameraEntity();
        boolean isFirstPerson = mc.options.getCameraType().isFirstPerson();
        boolean isLocalViewTarget = (cam == player);
        boolean isGuiRender = mc.screen != null;

        for (PlayerAttachment att : state.all()) {
            if (att.respectsInvisibility() && !viewerCanSee) continue;

            // Suppress thirdPersonOnly attachments only on the local player in first person (never in GUIs).
            if (att.thirdPersonOnly() && isFirstPerson && isLocalViewTarget && !isGuiRender) {
                continue;
            }

            if (hideUnderArmor && CyberwareArmorVisibility.shouldHideAnchor(player, att.anchor())) {
                continue;
            }

            ModelPart anchorPart = resolveAnchor(pm, att.anchor());
            if (anchorPart == null) continue;

            poseStack.pushPose();
            try {
                anchorPart.translateAndRotate(poseStack);
                att.setupPose(poseStack, player, pm, modelType, partialTick);

                ResourceLocation tex = att.texture(modelType);
                Model m = att.model(modelType);

                AttachmentModelRenderer.render(
                        m, tex, m.renderType(tex), poseStack, buffer,
                        packedLight, att.color(), state.hasGlint(att));
            } finally {
                poseStack.popPose();
            }
        }
    }

    private static void applyOverlayVisibility(AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> model) {
        boolean hasLeftArm = CyberwareLimbHider.shouldRenderLeftArm(player);
        boolean hasRightArm = CyberwareLimbHider.shouldRenderRightArm(player);
        boolean hasLeftLeg = CyberwareLimbHider.shouldRenderLeftLeg(player);
        boolean hasRightLeg = CyberwareLimbHider.shouldRenderRightLeg(player);

        model.head.visible = true;
        model.body.visible = true;

        model.leftArm.visible = hasLeftArm;
        model.rightArm.visible = hasRightArm;
        model.leftLeg.visible = hasLeftLeg;
        model.rightLeg.visible = hasRightLeg;

        model.hat.visible = SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.HAT);
        model.jacket.visible = SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.JACKET);

        model.leftSleeve.visible = hasLeftArm
                && SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.LEFT_SLEEVE);
        model.rightSleeve.visible = hasRightArm
                && SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.RIGHT_SLEEVE);
        model.leftPants.visible = hasLeftLeg
                && SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.LEFT_PANTS_LEG);
        model.rightPants.visible = hasRightLeg
                && SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.RIGHT_PANTS_LEG);
    }

    private static void applyHighlightVisibility(AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> model) {
        model.head.visible = true;
        model.body.visible = true;
        model.leftArm.visible = true;
        model.rightArm.visible = true;
        model.leftLeg.visible = true;
        model.rightLeg.visible = true;

        model.hat.visible = SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.HAT);
        model.jacket.visible = SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.JACKET);
        model.leftSleeve.visible = SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.LEFT_SLEEVE);
        model.rightSleeve.visible = SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.RIGHT_SLEEVE);
        model.leftPants.visible = SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.LEFT_PANTS_LEG);
        model.rightPants.visible = SkinVanillaWearVisibility.isModelPartShownNow(player, PlayerModelPart.RIGHT_PANTS_LEG);
    }

    private static ModelPart resolveAnchor(PlayerModel<?> pm, AttachmentAnchor anchor) {
        return switch (anchor) {
            case HEAD -> pm.head;
            case BODY -> pm.body;
            case RIGHT_ARM -> pm.rightArm;
            case LEFT_ARM -> pm.leftArm;
            case RIGHT_LEG -> pm.rightLeg;
            case LEFT_LEG -> pm.leftLeg;
        };
    }

    private static boolean shouldRenderToViewer(AbstractClientPlayer target) {
        Minecraft mc = Minecraft.getInstance();
        Entity cam = mc.getCameraEntity();
        if (cam instanceof Player viewer) {
            return !target.isInvisibleTo(viewer);
        }
        return !target.isInvisible();
    }
}

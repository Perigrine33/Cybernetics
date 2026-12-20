package com.perigrine3.createcybernetics.client.skin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.capabilities.ModMobAttachments;
import com.perigrine3.createcybernetics.entity.client.models.CyberskeletonModel;
import com.perigrine3.createcybernetics.entity.custom.CyberskeletonEntity;
import com.perigrine3.createcybernetics.item.ModItems;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.function.Supplier;

public final class CyberskeletonBoneOverlayLayer
        extends RenderLayer<CyberskeletonEntity, CyberskeletonModel<CyberskeletonEntity>> {
    private static final List<BoneOverlay> OVERLAYS = List.of(
            new BoneOverlay(ModItems.BASECYBERWARE_LINEARFRAME, "linear_frame"),
            new BoneOverlay(ModItems.BONEUPGRADES_CAPACITORFRAME, "capacitor_frame"),
            new BoneOverlay(ModItems.BONEUPGRADES_BONEBATTERY, "marrow_battery"),
            new BoneOverlay(ModItems.BONEUPGRADES_BONELACING, "bonelacing"),
            new BoneOverlay(ModItems.BONEUPGRADES_BONEFLEX, "boneflex"),
            new BoneOverlay(ModItems.BONEUPGRADES_PIEZO, "piezo"),
            new BoneOverlay(ModItems.BONEUPGRADES_ELYTRA, "deployable_elytra", true),
            new BoneOverlay(ModItems.BONEUPGRADES_SANDEVISTAN, "sandevistan", true),
            new BoneOverlay(ModItems.BONEUPGRADES_SPINALINJECTOR, "spinal_injector", true),
            new BoneOverlay(ModItems.BONEUPGRADES_CYBERSKULL, "titanium_skull"));

    private final CyberskeletonModel<CyberskeletonEntity> overlayModel =
            new CyberskeletonModel<>(CyberskeletonModel.createBoneOverlayLayer().bakeRoot());
    private final ModelPart jacket = createJacket();

    public CyberskeletonBoneOverlayLayer(
            RenderLayerParent<CyberskeletonEntity, CyberskeletonModel<CyberskeletonEntity>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int light, CyberskeletonEntity entity,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (entity.isInvisible()) return;
        var data = entity.getExistingDataOrNull(ModMobAttachments.CYBERENTITY_CYBERWARE);
        if (data == null) return;

        overlayModel.copyPoseFrom(getParentModel());
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        for (BoneOverlay implant : OVERLAYS) {
            if (implant.item() != null && data.hasSpecificItem(implant.item().get(), CyberwareSlot.BONE)) {
                overlayModel.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityTranslucent(implant.texture())),
                        light, overlay, 0xFFFFFFFF);
                if (implant.jacketTexture() != null) {
                    renderJacket(poseStack, buffer, light, overlay, implant.jacketTexture());
                }
            }
        }
    }

    private static ModelPart createJacket() {
        MeshDefinition mesh = new MeshDefinition();
        // These textures place their outer details in the 64x64 player jacket UVs.
        mesh.getRoot().addOrReplaceChild("jacket", CubeListBuilder.create().texOffs(16, 32)
                .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("jacket");
    }

    private void renderJacket(PoseStack poseStack, MultiBufferSource buffer, int light, int overlay,
                              ResourceLocation texture) {
        ModelPart waist = overlayModel.root();
        poseStack.pushPose();
        try {
            waist.translateAndRotate(poseStack);
            waist.getChild("body").translateAndRotate(poseStack);
            jacket.render(poseStack, buffer.getBuffer(RenderType.entityTranslucent(texture)), light, overlay, 0xFFFFFFFF);
        } finally {
            poseStack.popPose();
        }
    }

    private record BoneOverlay(Supplier<? extends Item> item, ResourceLocation texture, ResourceLocation jacketTexture) {
        private BoneOverlay(Supplier<? extends Item> item, String textureName) {
            this(item, textureName, false);
        }

        private BoneOverlay(Supplier<? extends Item> item, String textureName, boolean hasJacketTexture) {
            this(item, ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID,
                    "textures/gui/robosurgeon/" + textureName + "_robosurgeonoverlay.png"),
                    hasJacketTexture ? ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID,
                            "textures/entity/" + textureName + ".png") : null);
        }
    }
}

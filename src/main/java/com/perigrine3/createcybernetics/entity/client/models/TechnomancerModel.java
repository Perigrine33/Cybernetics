package com.perigrine3.createcybernetics.entity.client.models;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.client.anims.TechnomancerAnimations;
import com.perigrine3.createcybernetics.entity.custom.TechnomancerEntity;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;

public final class TechnomancerModel extends HierarchicalModel<TechnomancerEntity> implements ArmedModel {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "technomancer"), "main");
    private final ModelPart root, head, rightLeg, leftLeg, arms, rightArm, leftArm;

    public TechnomancerModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        rightLeg = root.getChild("RightLeg");
        leftLeg = root.getChild("LeftLeg");
        arms = root.getChild("arms");
        rightArm = root.getChild("RightArm");
        leftArm = root.getChild("LeftArm");
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void translateToHand(HumanoidArm arm, PoseStack pose) {
        (arm == HumanoidArm.RIGHT ? rightArm : leftArm).translateAndRotate(pose);
    }

    private boolean cyberspace;

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
        super.renderToBuffer(pose, buffer, light, overlay, cyberspace ? 0xFF00C878 : color);
    }

    @Override
    public void setupAnim(TechnomancerEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        cyberspace = entity.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL);
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        rightLeg.xRot = Mth.cos(swing * 0.6662F) * 1.4F * amount;
        leftLeg.xRot = -rightLeg.xRot;
        arms.visible = entity.getMainHandItem().isEmpty() && entity.getOffhandItem().isEmpty()
                && !entity.casting.isStarted() && !entity.finishing.isStarted();
        rightArm.visible = leftArm.visible = !arms.visible;
        animate(entity.casting, TechnomancerAnimations.quickhacking_start, age);
        animate(entity.finishing, TechnomancerAnimations.quickhacking_end, age);
        if (cyberspace && entity.isUsingItem()) {
            ModelPart main = entity.getMainArm() == HumanoidArm.RIGHT ? rightArm : leftArm;
            ModelPart off = main == rightArm ? leftArm : rightArm;
            if (entity.getUsedItemHand() == InteractionHand.OFF_HAND) {
                off.xRot = -1.15F;
            } else {
                main.xRot = off.xRot = head.xRot - Mth.HALF_PI;
                main.yRot = head.yRot;
                off.yRot = head.yRot + (main == rightArm ? 0.45F : -0.45F);
            }
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create().texOffs(32, 7).addBox(4.1F, -10.5F, 2.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(35, 13).addBox(-3.0F, -5.0F, 4.5F, 6.0F, 3.0F, 0.0F, new CubeDeformation(0.0F))
                .texOffs(0, 0).addBox(-4.0F, -10.0F, -4.0F, 8.0F, 10.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition nose = head.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(24, 0).addBox(-1.0F, -1.0F, -6.0F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -2.0F, 0.0F));

        PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 20).addBox(-4.0F, 0.0F, -3.0F, 8.0F, 12.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition RightLeg = partdefinition.addOrReplaceChild("RightLeg", CubeListBuilder.create().texOffs(0, 22).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-2.0F, 12.0F, 0.0F));

        PartDefinition LeftLeg = partdefinition.addOrReplaceChild("LeftLeg", CubeListBuilder.create().texOffs(0, 22).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(2.0F, 12.0F, 0.0F));

        PartDefinition arms = partdefinition.addOrReplaceChild("arms", CubeListBuilder.create().texOffs(44, 22).addBox(-8.0F, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.0F))
                .texOffs(44, 22).mirror().addBox(4.0F, -2.0F, -2.0F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false)
                .texOffs(18, 26).addBox(-4.0F, 2.0F, -2.0F, 8.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

        PartDefinition RightArm = partdefinition.addOrReplaceChild("RightArm", CubeListBuilder.create().texOffs(40, 46).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-5.0F, 2.0F, 0.0F));

        PartDefinition LeftArm = partdefinition.addOrReplaceChild("LeftArm", CubeListBuilder.create().texOffs(40, 46).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offset(5.0F, 2.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }
}

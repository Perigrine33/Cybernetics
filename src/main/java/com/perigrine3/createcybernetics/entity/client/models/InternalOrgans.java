package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.InternalOrgansEntity;
import com.perigrine3.createcybernetics.entity.custom.InternalOrgansEntity.Focus;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;

public final class InternalOrgans extends HierarchicalModel<InternalOrgansEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "internal_organs"), "main");

    private final ModelPart root;
    private final ModelPart brain, eyes, nerves, lungs, heart, stomach, liver;

    public InternalOrgans(ModelPart root) {
        this.root = root;
        ModelPart nervousSystem = root.getChild("nervousSystem");
        brain = nervousSystem.getChild("Brain");
        eyes = nervousSystem.getChild("Eyes");
        nerves = nervousSystem.getChild("Nerves");
        lungs = root.getChild("Lungs");
        heart = root.getChild("Heart");
        stomach = root.getChild("Stomach");
        liver = root.getChild("bb_main");
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(InternalOrgansEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        Focus focus = entity.getFocus();
        brain.visible = focus == Focus.BRAIN || focus == Focus.EYES;
        eyes.visible = focus == Focus.EYES;
        nerves.visible = focus == Focus.BRAIN;
        heart.visible = focus == Focus.HEART;
        lungs.visible = focus == Focus.LUNGS;
        stomach.visible = liver.visible = focus == Focus.ORGANS;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition nervousSystem = partdefinition.addOrReplaceChild("nervousSystem", CubeListBuilder.create(),
                PartPose.offset(-1.0F, 22.0F, 1.0F));

        PartDefinition brain = nervousSystem.addOrReplaceChild("Brain", CubeListBuilder.create()
                .texOffs(42, 0).addBox(-2.5F, -1.4F, -3.0F, 5.0F, 3.0F, 6.0F, CubeDeformation.NONE),
                PartPose.offset(1.0F, -28.5F, -1.0F));

        brain.addOrReplaceChild("Brainstem_r1", CubeListBuilder.create()
                .texOffs(30, 0).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 7.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.0F, 3.0F, 1.5F, -0.0436F, 0.0F, 0.0F));

        brain.addOrReplaceChild("Brain_r1", CubeListBuilder.create()
                .texOffs(34, 0).addBox(-2.0F, -1.0F, -2.5F, 4.0F, 2.0F, 3.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.0F, 2.0F, 2.0F, 0.1309F, 0.0F, 0.0F));

        PartDefinition eyes = nervousSystem.addOrReplaceChild("Eyes", CubeListBuilder.create()
                .texOffs(44, 10).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, CubeDeformation.NONE)
                .texOffs(53, 11).addBox(-0.5F, -0.5F, -1.05F, 1.0F, 1.0F, 0.0F, CubeDeformation.NONE)
                .texOffs(44, 10).addBox(3.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, CubeDeformation.NONE)
                .texOffs(53, 11).addBox(3.5F, -0.5F, -1.05F, 1.0F, 1.0F, 0.0F, CubeDeformation.NONE),
                PartPose.offset(-1.0F, -26.0F, -3.9F));

        eyes.addOrReplaceChild("ocularNerve_r1", CubeListBuilder.create()
                .texOffs(36, 9).addBox(-0.5F, -0.5F, -1.5F, 1.0F, 1.0F, 3.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(3.5F, -0.5F, 1.5F, 0.3491F, -0.2618F, 0.0F));

        eyes.addOrReplaceChild("ocularNerve_r2", CubeListBuilder.create()
                .texOffs(36, 9).addBox(-0.5F, -0.5F, -1.5F, 1.0F, 1.0F, 3.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.5F, -0.5F, 1.5F, 0.3491F, 0.2618F, 0.0F));

        PartDefinition nerves = nervousSystem.addOrReplaceChild("Nerves", CubeListBuilder.create(),
                PartPose.offset(1.0F, -22.0F, 0.5F));

        nerves.addOrReplaceChild("cube_r1", CubeListBuilder.create()
                .texOffs(36, 36).addBox(-7.0F, -0.0304F, 0.6972F, 14.0F, 16.0F, 0.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.0F, -2.0152F, -0.8486F, -0.0873F, 0.0F, 0.0873F));

        nerves.addOrReplaceChild("cube_r2", CubeListBuilder.create()
                .texOffs(36, 31).addBox(-7.0F, 0.0F, 0.0F, 14.0F, 16.0F, 0.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.0F, -2.0F, 0.0F, 0.0F, 0.0F, -0.0873F));

        PartDefinition lungs = partdefinition.addOrReplaceChild("Lungs", CubeListBuilder.create()
                .texOffs(36, 18).addBox(-1.0F, -23.25F, 0.0F, 2.0F, 1.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 24.0F, 0.0F));

        lungs.addOrReplaceChild("Lungs_r1", CubeListBuilder.create()
                .texOffs(25, 17).addBox(-0.5F, -0.5F, -1.5F, 3.0F, 5.0F, 2.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(1.0F, -23.0F, 1.0F, 0.0F, -0.0436F, -0.0873F));

        lungs.addOrReplaceChild("Lungs_r2", CubeListBuilder.create()
                .texOffs(25, 17).addBox(-2.5F, -0.5F, -1.5F, 3.0F, 5.0F, 2.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(-1.0F, -23.0F, 1.0F, 0.0F, 0.0436F, 0.0873F));

        lungs.addOrReplaceChild("trachea_r1", CubeListBuilder.create()
                .texOffs(37, 18).addBox(-0.5F, -2.5F, -0.5F, 1.0F, 3.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.0F, -23.0F, 0.5F, 0.1309F, 0.0F, 0.0F));

        PartDefinition heart = partdefinition.addOrReplaceChild("Heart", CubeListBuilder.create()
                .texOffs(56, 11).addBox(-1.1667F, -0.9167F, -1.0F, 2.0F, 3.0F, 2.0F, CubeDeformation.NONE)
                .texOffs(60, 16).addBox(-0.9167F, -1.4167F, -0.5F, 1.0F, 1.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.1667F, 1.9167F, -0.75F, -0.0436F, 0.1745F, 0.1745F));

        heart.addOrReplaceChild("cube_r3", CubeListBuilder.create()
                .texOffs(56, 16).addBox(-1.0F, -1.5F, 0.0F, 2.0F, 3.0F, 0.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.5833F, 0.3333F, 0.0F, 0.0F, -0.4363F, 0.0F));

        PartDefinition stomach = partdefinition.addOrReplaceChild("Stomach", CubeListBuilder.create()
                .texOffs(0, 46).addBox(0.0F, -1.0F, 0.5F, 1.0F, 5.0F, 1.0F, CubeDeformation.NONE)
                .texOffs(0, 52).addBox(-3.0F, 2.0F, 1.0F, 6.0F, 7.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 2.5F, -0.75F));

        stomach.addOrReplaceChild("cube_r4", CubeListBuilder.create()
                .texOffs(4, 47).addBox(-2.0F, -1.5F, -1.0F, 4.0F, 3.0F, 2.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.0F, 6.5F, 0.5F, 0.0F, 0.0F, -0.5236F));

        PartDefinition liver = partdefinition.addOrReplaceChild("bb_main", CubeListBuilder.create(),
                PartPose.offset(0.0F, 24.0F, 0.0F));

        liver.addOrReplaceChild("Liver_r1", CubeListBuilder.create()
                .texOffs(45, 23).addBox(-3.0F, -1.5F, -1.0F, 6.0F, 3.0F, 2.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.0512F, -17.6724F, -0.3F, 0.0F, 0.0F, 0.0873F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }
}

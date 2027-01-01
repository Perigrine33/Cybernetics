package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.SrphmEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SrphmModel extends HierarchicalModel<SrphmEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "srphm"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart eye;
    private final BossLookPose lookPose = new BossLookPose();
    private final ModelPart[] discs = new ModelPart[3];
    private final ModelPart[] wings = new ModelPart[6];

    public SrphmModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("bone");
        this.eye = body.getChild("eye");
        for (int index = 0; index < discs.length; index++) {
            discs[index] = body.getChild("disc" + (index + 1));
        }
        wings[0] = body.getChild("wing");
        for (int index = 1; index < wings.length; index++) {
            wings[index] = body.getChild("wing" + (index + 1));
        }
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(SrphmEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partialTick = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
        Vector3f direction = BossLookPose.targetDirection(entity, partialTick, body.x, body.y, body.z);
        Quaternionf gaze = new Quaternionf();
        if (direction != null) {
            direction.rotateY(-body.yRot);
            // The pupil is on the west face. Rolling around its axis preserves the gaze direction.
            gaze.rotationTo(new Vector3f(-1, 0, 0), direction).rotateX(direction.z * 0.25F);
        }
        BossLookPose.apply(eye, lookPose.smooth(entity, ageInTicks, gaze));
        discs[0].yRot += ageInTicks * 0.035F;
        discs[1].zRot -= ageInTicks * 0.027F;
        discs[2].xRot += ageInTicks * 0.02F;
        for (int index = 0; index < wings.length; index++) {
            wings[index].xRot += 0.16F * Mth.sin(ageInTicks * 0.24F + index / 2 * 0.8F);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition bone = partdefinition.addOrReplaceChild("bone", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -34.0F, 0.0F, 0.0F, -1.5708F, 0.0F));

        PartDefinition eye = bone.addOrReplaceChild("eye", CubeListBuilder.create().texOffs(116, 438).addBox(-8.0F, -8.0F, -8.0F, 16.0F, 16.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition disc1 = bone.addOrReplaceChild("disc1", CubeListBuilder.create().texOffs(116, 405).addBox(-16.0F, -16.0F, -0.5F, 32.0F, 32.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -0.5F));

        PartDefinition disc2 = bone.addOrReplaceChild("disc2", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, -0.5F));

        PartDefinition cube_r1 = disc2.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(248, 405).addBox(-16.0F, -16.0F, -0.5F, 32.0F, 32.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

        PartDefinition disc3 = bone.addOrReplaceChild("disc3", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, -0.5F));

        PartDefinition cube_r2 = disc3.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(182, 405).addBox(-16.0F, -16.0F, -0.5F, 32.0F, 32.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -1.5708F, 0.0F));

        PartDefinition wing = bone.addOrReplaceChild("wing", CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -45.0F, -1.0F, 2.0F, 45.0F, 90.0F, new CubeDeformation(0.0F))
                .texOffs(368, 0).addBox(-1.0F, -45.0F, 89.0F, 2.0F, 35.0F, 56.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.0F, 30.0F, 0.4363F, -0.0873F, -0.2618F));

        PartDefinition wing2 = bone.addOrReplaceChild("wing2", CubeListBuilder.create().texOffs(0, 135).addBox(-1.0F, -45.0F, -1.0F, 2.0F, 45.0F, 90.0F, new CubeDeformation(0.0F))
                .texOffs(368, 91).addBox(-1.0F, -45.0F, 89.0F, 2.0F, 35.0F, 56.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.0F, -30.0F, 0.4363F, -3.0543F, -0.2618F));

        PartDefinition wing3 = bone.addOrReplaceChild("wing3", CubeListBuilder.create().texOffs(184, 0).addBox(-1.0F, -45.0F, -1.0F, 2.0F, 45.0F, 90.0F, new CubeDeformation(0.0F))
                .texOffs(368, 182).addBox(-1.0F, -45.0F, 89.0F, 2.0F, 35.0F, 56.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, 2.0F, 11.0F, -0.1745F, 0.5236F, 0.1745F));

        PartDefinition wing4 = bone.addOrReplaceChild("wing4", CubeListBuilder.create().texOffs(184, 135).addBox(-1.0F, -45.0F, -1.0F, 2.0F, 45.0F, 90.0F, new CubeDeformation(0.0F))
                .texOffs(368, 273).addBox(-1.0F, -45.0F, 89.0F, 2.0F, 35.0F, 56.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, 2.0F, -11.0F, -0.1745F, 2.6616F, 0.1745F));

        PartDefinition wing5 = bone.addOrReplaceChild("wing5", CubeListBuilder.create().texOffs(0, 270).addBox(-1.0F, -45.0F, -1.0F, 2.0F, 45.0F, 90.0F, new CubeDeformation(0.0F))
                .texOffs(368, 364).addBox(-1.0F, -45.0F, 89.0F, 2.0F, 35.0F, 56.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, 6.0F, 11.0F, -1.0472F, -0.3491F, -0.4363F));

        PartDefinition wing6 = bone.addOrReplaceChild("wing6", CubeListBuilder.create().texOffs(184, 270).addBox(-1.0F, -45.0F, -1.0F, 2.0F, 45.0F, 90.0F, new CubeDeformation(0.0F))
                .texOffs(0, 405).addBox(-1.0F, -45.0F, 89.0F, 2.0F, 35.0F, 56.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, 6.0F, -11.0F, -1.0472F, -2.7925F, -0.4363F));

        return LayerDefinition.create(meshdefinition, 512, 512);
    }
}

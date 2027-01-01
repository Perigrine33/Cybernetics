package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.client.anims.WthrAnimations;
import com.perigrine3.createcybernetics.entity.custom.WthrEntity;
import net.minecraft.client.animation.KeyframeAnimations;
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

public final class WthrModel extends HierarchicalModel<WthrEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "wthr"), "main");
    private static final float MAX_HEAD_TILT = 35.0F * Mth.DEG_TO_RAD;

    private final ModelPart root;
    private final ModelPart headTilt;
    private final ModelPart head, spine, heart;
    private final BossLookPose lookPose = new BossLookPose();
    private final Vector3f animationScratch = new Vector3f();

    public WthrModel(ModelPart root) {
        this.root = root;
        this.headTilt = root.getChild("head_tilt");
        head = headTilt.getChild("HEADS");
        spine = root.getChild("bone1");
        heart = root.getChild("heart");
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(WthrEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        KeyframeAnimations.animate(this, WthrAnimations.HEAD_ROTATION, Math.round(ageInTicks * 50.0F),
                1.0F, animationScratch);
        float partialTick = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
        Vector3f direction = BossLookPose.targetDirection(entity, partialTick,
                headTilt.x + head.x, headTilt.y + head.y - 8.0, headTilt.z + head.z);
        Quaternionf correction = new Quaternionf();
        if (direction != null) {
            Vector3f unspun = new Vector3f(direction).rotateY(-head.yRot);
            Vector3f closestFace = Math.abs(unspun.x) > Math.abs(unspun.z)
                    ? new Vector3f(Math.copySign(1.0F, unspun.x), 0, 0)
                    : new Vector3f(0, 0, Math.copySign(1.0F, unspun.z));
            Vector3f face = closestFace.rotateY(head.yRot);
            float tilt = (float) Math.atan2(direction.y, Math.max(0.0F, face.dot(direction)));
            correction.rotationAxis(Mth.clamp(tilt, -MAX_HEAD_TILT, MAX_HEAD_TILT), -face.z, 0.0F, face.x);
        }
        BossLookPose.apply(headTilt, lookPose.smooth(entity, ageInTicks, correction));
        spine.xRot += 0.10F * Mth.sin(ageInTicks * 0.16F);
        float pulse = 1.0F + 0.12F * Mth.sin(ageInTicks * 0.45F);
        heart.xScale = heart.yScale = heart.zScale = pulse;
        long warmUp = entity.warmUpMillis(partialTick);
        if (warmUp >= 0) {
            KeyframeAnimations.animate(this, WthrAnimations.LASER_WARM_UP, warmUp, 1.0F, animationScratch);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition headTilt = partdefinition.addOrReplaceChild("head_tilt", CubeListBuilder.create(), PartPose.offset(0.0F, -26.0F, 1.0F));
        headTilt.addOrReplaceChild("HEADS", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-8.0F, -16.0F, -8.0F, 16.0F, 16.0F, 16.0F), PartPose.ZERO);

        PartDefinition bone1 = partdefinition.addOrReplaceChild("bone1", CubeListBuilder.create().texOffs(0, 57).addBox(-2.0F, -8.5F, -3.0F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
                .texOffs(0, 81).addBox(0.0F, -8.5F, 1.0F, 0.0F, 10.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -16.5F, 5.0F, 0.0873F, 0.0F, 0.0F));

        PartDefinition cube_r1 = bone1.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(0, 37).addBox(-12.0F, -1.5F, -1.0F, 20.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F));

        PartDefinition cube_r2 = bone1.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(12, 67).addBox(-1.5F, -3.0F, -2.0F, 7.0F, 6.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.5F, -5.5422F, -0.0664F, 0.0436F, -0.2618F, 0.0F));

        PartDefinition cube_r3 = bone1.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(12, 67).addBox(-5.5F, -3.0F, -2.0F, 7.0F, 6.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.5F, -5.5422F, -0.0664F, 0.0436F, 0.2618F, 0.0F));

        PartDefinition cube_r4 = bone1.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(0, 32).addBox(-8.0F, -1.5F, -1.0F, 16.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.0F, 0.0F, 0.0436F, 0.0F, 0.0F));

        PartDefinition rib1_rightrib = bone1.addOrReplaceChild("1_rightrib", CubeListBuilder.create().texOffs(20, 124).addBox(-2F, -1.5F, -9.5F, 2F, 3F, 10F, new CubeDeformation(0.0F)), PartPose.offset(-7.0F, -4.7601F, -0.4948F));

        PartDefinition cube_r5 = rib1_rightrib.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(66, 27).addBox(-1F, -1.5F, -1.5F, 8F, 3F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -9.0F, 0.0F, 0.1309F, 0.0F));

        PartDefinition rib1_leftrib = bone1.addOrReplaceChild("1_leftrib", CubeListBuilder.create().texOffs(20, 124).addBox(-1F, -1.5F, -9.5F, 2F, 3F, 10F, new CubeDeformation(0.0F)), PartPose.offset(8.0F, -4.7601F, -0.4948F));

        PartDefinition cube_r6 = rib1_leftrib.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(66, 27).addBox(-7F, -1.5F, -1.5F, 8F, 3F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 0.0F, -9.0F, 0.0F, -0.1309F, 0.0F));

        PartDefinition rib2_leftrib = bone1.addOrReplaceChild("2_leftrib", CubeListBuilder.create(), PartPose.offset(10.0F, 0.2399F, -1.4948F));

        PartDefinition cube_r7 = rib2_leftrib.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(20, 124).addBox(-1F, -1.5F, -10.5F, 2F, 3F, 11F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 1.0F, -0.0436F, 0.0F, 0.0F));

        PartDefinition cube_r8 = rib2_leftrib.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(66, 24).addBox(-9F, -1.7399F, -1.5F, 10F, 3F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 0.0F, -9.0F, -0.0436F, -0.1309F, 0.0F));

        PartDefinition rib2_rightrib = bone1.addOrReplaceChild("2_rightrib", CubeListBuilder.create(), PartPose.offset(-10.0F, 0.2399F, -0.4948F));

        PartDefinition cube_r9 = rib2_rightrib.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(66, 24).addBox(-1F, -1.7399F, -1.5F, 10F, 3F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 0.0F, -10.0F, -0.0436F, 0.1309F, 0.0F));

        PartDefinition cube_r10 = rib2_rightrib.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(20, 124).addBox(-1F, -1.5F, -10.5F, 2F, 3F, 11F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.0F, 0.0F));

        PartDefinition bone2 = bone1.addOrReplaceChild("bone2", CubeListBuilder.create().texOffs(0, 57).addBox(-2.0F, 0.0F, -4.0F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
                .texOffs(0, 81).addBox(0.0F, 0.0F, 0.0F, 0.0F, 10.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.5F, 1.0F, -0.1745F, 0.0F, 0.0F));

        PartDefinition cube_r11 = bone2.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(0, 47).addBox(-8.0F, -1.5F, -1.0F, 16.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 8.5F, -1.0F, -0.0436F, 0.0F, 0.0F));

        PartDefinition cube_r12 = bone2.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(0, 42).addBox(-10.0F, -1.5F, -1.0F, 18.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 3.5F, -1.0F, 0.0436F, 0.0F, 0.0F));

        PartDefinition rib3_rightrib = bone2.addOrReplaceChild("3_rightrib", CubeListBuilder.create(), PartPose.offset(-8.0F, 3.7399F, -1.4948F));

        PartDefinition cube_r13 = rib3_rightrib.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(66, 21).addBox(-1F, -1.7399F, -1.5F, 9F, 3F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.0F, -9.0F, 0.1309F, 0.1309F, 0.0F));

        PartDefinition cube_r14 = rib3_rightrib.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(20, 124).addBox(-2F, -1.5F, -9.5F, 2F, 3F, 10F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0873F, 0.0F, 0.0F));

        PartDefinition rib3_leftrib = bone2.addOrReplaceChild("3_leftrib", CubeListBuilder.create(), PartPose.offset(8.0F, 3.7399F, -1.4948F));

        PartDefinition cube_r15 = rib3_leftrib.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(20, 124).addBox(0F, -1.5F, -9.5F, 2F, 3F, 10F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0873F, 0.0F, 0.0F));

        PartDefinition cube_r16 = rib3_leftrib.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(66, 21).addBox(-8F, -1.7399F, -1.5F, 9F, 3F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.0F, -9.0F, 0.1309F, -0.1309F, 0.0F));

        PartDefinition rib4_rightrib = bone2.addOrReplaceChild("4_rightrib", CubeListBuilder.create().texOffs(20, 124).addBox(-1F, -1.5F, -8.5F, 2F, 3F, 9F, new CubeDeformation(0.0F)), PartPose.offset(8.0F, 8.7399F, -1.4948F));

        PartDefinition cube_r17 = rib4_rightrib.addOrReplaceChild("cube_r17", CubeListBuilder.create().texOffs(66, 18).addBox(-7F, -1.7399F, -1.5F, 8F, 3F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 0.0F, -8.0F, 0.1745F, -0.1309F, 0.0F));

        PartDefinition rib4_leftrib = bone2.addOrReplaceChild("4_leftrib", CubeListBuilder.create().texOffs(20, 124).addBox(-1F, -1.5F, -8.5F, 2F, 3F, 9F, new CubeDeformation(0.0F)), PartPose.offset(-8.0F, 8.7399F, -1.4948F));

        PartDefinition cube_r18 = rib4_leftrib.addOrReplaceChild("cube_r18", CubeListBuilder.create().texOffs(66, 18).addBox(-1F, -1.7399F, -1.5F, 8F, 3F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 0.0F, -8.0F, 0.1745F, 0.1309F, 0.0F));

        PartDefinition bone3 = bone2.addOrReplaceChild("bone3", CubeListBuilder.create().texOffs(0, 52).addBox(-7.0F, 2.0F, -2.0F, 14.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(0, 57).addBox(-2.0F, 0.0F, -4.0F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
                .texOffs(0, 93).addBox(0.0F, 0.0F, 0.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, -0.1745F, 0.0F, 0.0F));

        PartDefinition rib5_rightrib = bone3.addOrReplaceChild("5_rightrib", CubeListBuilder.create(), PartPose.offset(-3.0F, 4.7399F, -7.4948F));

        PartDefinition cube_r19 = rib5_rightrib.addOrReplaceChild("cube_r19", CubeListBuilder.create().texOffs(20, 124).addBox(-1F, -1.5F, -6.5F, 2F, 3F, 7F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, -1.0F, 6.0F, 0.0873F, 0.0F, 0.0F));

        PartDefinition cube_r20 = rib5_rightrib.addOrReplaceChild("cube_r20", CubeListBuilder.create().texOffs(66, 30).addBox(-1F, -1.7399F, -1.5F, 5F, 3F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 0.0F, 0.0F, 0.4363F, 0.0873F, 0.0F));

        PartDefinition rib5_leftrib = bone3.addOrReplaceChild("5_leftrib", CubeListBuilder.create(), PartPose.offset(6.0F, 4.7399F, -7.4948F));

        PartDefinition cube_r21 = rib5_leftrib.addOrReplaceChild("cube_r21", CubeListBuilder.create().texOffs(20, 124).addBox(-1F, -1.5F, -6.5F, 2F, 3F, 7F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -1.0F, 6.0F, 0.0873F, 0.0F, 0.0F));

        PartDefinition cube_r22 = rib5_leftrib.addOrReplaceChild("cube_r22", CubeListBuilder.create().texOffs(66, 30).addBox(-4F, -1.7399F, -1.5F, 5F, 3F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.4363F, -0.0873F, 0.0F));

        PartDefinition bone4 = bone3.addOrReplaceChild("bone4", CubeListBuilder.create().texOffs(0, 71).addBox(-1.5F, 0.0F, 0.5F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(0, 104).addBox(0.0F, 0.0F, 3.5F, 0.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 10.0F, -4.0F, 0.1745F, 0.0F, 0.0F));

        PartDefinition bone5 = bone4.addOrReplaceChild("bone5", CubeListBuilder.create().texOffs(0, 80).addBox(-1.0F, 0.0F, 0.5F, 2.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 6.0F, 0.5F, 0.5236F, 0.0F, 0.0F));

        PartDefinition heart = partdefinition.addOrReplaceChild("heart", CubeListBuilder.create(), PartPose.offset(0.0F, -15.0F, -1.0F));

        PartDefinition cube_r23 = heart.addOrReplaceChild("cube_r23", CubeListBuilder.create().texOffs(16, 57).addBox(-2.0F, -3.0F, -2.0F, 4.0F, 6.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.0436F, 0.3927F, 0.1309F));

        return LayerDefinition.create(meshdefinition, 128, 128);
    }
}

package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.RavenEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class RavenModel extends HierarchicalModel<RavenEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "raven"), "main");
    private final ModelPart root;
    private final ModelPart body;

    public RavenModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3, -3, -5, 6, 6, 11)
                        .texOffs(0, 18).addBox(-2.5F, -2, 6, 5, 1, 7)
                        .texOffs(24, 18).addBox(-1.5F, -2, 13, 3, 1, 2),
                PartPose.offset(0, 18, 0));
        body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(34, 0).addBox(-3, -5, -5, 6, 6, 6)
                        .texOffs(34, 12).addBox(-2, -2, -9, 4, 2, 4)
                        .texOffs(50, 12).addBox(-1, -2, -11, 2, 3, 2),
                PartPose.offset(0, -1, -4));
        for (int sign : new int[]{-1, 1}) {
            var wing = body.addOrReplaceChild(sign == 1 ? "left" : "right",
                    CubeListBuilder.create().mirror(sign < 0)
                            .texOffs(0, 27).addBox(sign > 0 ? 0 : -9, -1, -2, 9, 2, 10),
                    PartPose.offset(sign * 2.5F, -2, -2));
            wing.addOrReplaceChild("primaries", CubeListBuilder.create().mirror(sign < 0)
                            .texOffs(0, 39).addBox(sign > 0 ? 0 : -11, -0.5F, -2, 11, 1, 3)
                            .texOffs(0, 43).addBox(sign > 0 ? 0 : -9, -0.5F, 1, 9, 1, 3)
                            .texOffs(0, 47).addBox(sign > 0 ? 0 : -6, -0.5F, 4, 6, 1, 3),
                    PartPose.offset(sign * 9, 0, 0));
            body.addOrReplaceChild("talon" + sign, CubeListBuilder.create()
                            .texOffs(38, 27).addBox(-0.5F, 0, 0, 1, 2, 3)
                            .texOffs(46, 27).addBox(-1, 1, -1, 2, 1, 2),
                    PartPose.offset(sign * 1.5F, 2, 2));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(RavenEntity mob, float walk, float amount, float age, float yaw, float pitch) {
        float dive = Mth.clamp((float) -mob.getDeltaMovement().y, 0, 1);
        float flap = Mth.sin(age * 0.63F) * (1 - dive);
        float peck = Mth.sin(attackTime * Mth.PI);
        body.xRot = 0.95F * dive - 0.12F + 0.32F * peck;
        ModelPart head = body.getChild("head");
        head.xRot = 0.42F * peck - body.xRot * 0.3F;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.45F;
        head.z = -4 - 2.5F * peck;
        ModelPart left = body.getChild("left");
        ModelPart right = body.getChild("right");
        left.zRot = -0.23F + flap * 0.78F;
        right.zRot = -left.zRot;
        left.yRot = -0.08F - dive * 0.78F;
        right.yRot = -left.yRot;
        left.getChild("primaries").zRot = 0.32F - flap * 0.4F;
        right.getChild("primaries").zRot = -left.getChild("primaries").zRot;
    }
}

package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.SkunkEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class SkunkModel extends HierarchicalModel<SkunkEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "skunk"), "main");
    private final ModelPart root;

    public SkunkModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -3, -5, 7, 6, 11), PartPose.offset(0, 18, 0));
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(36, 0).addBox(-3.5F, -3, -5, 7, 6, 6)
                .texOffs(36, 12).addBox(-1.5F, 0, -7, 3, 2, 2)
                .texOffs(46, 12).addBox(-3.5F, -5, -3, 2, 2, 2)
                .texOffs(46, 12).addBox(1.5F, -5, -3, 2, 2, 2), PartPose.offset(0, 18, -5));
        var tail = root.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-2, -2, 0, 4, 4, 6), PartPose.offset(0, 18, 4));
        tail.addOrReplaceChild("plume", CubeListBuilder.create()
                        .texOffs(20, 18).addBox(-3.5F, -3, -1, 7, 6, 10)
                        .texOffs(0, 34).addBox(-2.5F, -2, 9, 5, 4, 3),
                PartPose.offsetAndRotation(0, 0, 5, 0.94F, 0, 0));
        for (int i = 0; i < 4; i++) {
            root.addOrReplaceChild("leg" + i, CubeListBuilder.create()
                            .texOffs(16, 34).addBox(-1, 0, -2, 2, 4, 3),
                    PartPose.offset(i % 2 == 0 ? -2 : 2, 20, i < 2 ? -3 : 4));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(SkunkEntity mob, float walk, float amount, float age, float yaw, float pitch) {
        ModelPart head = root.getChild("head");
        head.xRot = pitch * Mth.DEG_TO_RAD;
        head.yRot = yaw * Mth.DEG_TO_RAD;
        ModelPart tail = root.getChild("tail");
        tail.xRot = 0.94F - amount * 0.5F + 0.09F * Mth.sin(age * 0.14F);
        tail.yRot = 0.16F * Mth.sin(age * 0.19F) + 0.2F * amount * Mth.sin(walk);
        float step = 0.95F * amount * Mth.cos(walk * 1.45F);
        root.getChild("leg0").xRot = root.getChild("leg3").xRot = step;
        root.getChild("leg1").xRot = root.getChild("leg2").xRot = -step;
    }
}

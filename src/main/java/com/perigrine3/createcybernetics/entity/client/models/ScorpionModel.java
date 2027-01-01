package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.ScorpionEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class ScorpionModel extends HierarchicalModel<ScorpionEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "scorpion"), "main");
    private final ModelPart root;
    private final ModelPart[] legs = new ModelPart[8];

    public ScorpionModel(ModelPart root) {
        this.root = root;
        for (int i = 0; i < legs.length; i++) {
            legs[i] = root.getChild("leg" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("carapace", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3, -2, -6, 6, 4, 6)
                .texOffs(24, 0).addBox(-3.5F, -2, 0, 7, 4, 7), PartPose.offset(0, 20, 0));
        for (int side : new int[]{-1, 1}) {
            root.addOrReplaceChild(side == 1 ? "left" : "right", CubeListBuilder.create().mirror(side < 0)
                            .texOffs(0, 12).addBox(-1, -1, -4, 2, 2, 5)
                            .texOffs(14, 12).addBox(-2, -1.5F, -8, 4, 3, 5)
                            .texOffs(32, 12).addBox(side > 0 ? 1 : -2, -1, -11, 1, 2, 3)
                            .texOffs(32, 12).addBox(side > 0 ? -2 : 1, -1, -10, 1, 2, 2),
                    PartPose.offset(side * 3, 20, -3));
        }
        for (int i = 0; i < 8; i++) {
            int side = i % 2 == 0 ? 1 : -1;
            root.addOrReplaceChild("leg" + i, CubeListBuilder.create()
                            .texOffs(0, 20).addBox(side > 0 ? 0 : -5, 0, -0.5F, 5, 1, 1)
                            .texOffs(12, 20).addBox(side > 0 ? 4 : -5, 1, -0.5F, 1, 3, 1),
                    PartPose.offset(side * 2.5F, 20, -3 + i / 2 * 2.5F));
        }
        var tail = root.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(0, 25).addBox(-1.5F, -1.5F, -1, 3, 3, 6), PartPose.offset(0, 20, 6));
        var arch = tail.addOrReplaceChild("arch", CubeListBuilder.create()
                .texOffs(18, 25).addBox(-1, -1, -1, 2, 2, 6), PartPose.offset(0, 0, 4));
        var barb = arch.addOrReplaceChild("barb", CubeListBuilder.create()
                .texOffs(34, 25).addBox(-1.5F, -1.5F, -1, 3, 3, 6), PartPose.offset(0, 0, 5));
        barb.addOrReplaceChild("needle", CubeListBuilder.create()
                .texOffs(0, 35).addBox(-1, -1, 0, 2, 2, 3)
                .texOffs(10, 35).addBox(-0.5F, -0.5F, 3, 1, 1, 3), PartPose.offset(0, 0, 4));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(ScorpionEntity mob, float walk, float amount, float age, float yaw, float pitch) {
        float stab = Mth.sin(attackTime * Mth.PI);
        for (int i = 0; i < legs.length; i++) {
            int side = i % 2 == 0 ? 1 : -1;
            float phase = walk * 1.8F + i / 2 * 2.3F + (side > 0 ? Mth.PI : 0);
            legs[i].yRot = side * (0.7F - i / 2 * 0.46F + 0.38F * amount * Mth.cos(phase));
            legs[i].zRot = -side * 0.3F * amount * Math.max(0, Mth.sin(phase));
        }
        float spread = 0.34F + 0.07F * Mth.sin(age * 0.2F) - stab * 0.2F;
        root.getChild("left").yRot = -spread;
        root.getChild("right").yRot = spread;
        ModelPart tail = root.getChild("tail");
        ModelPart arch = tail.getChild("arch");
        ModelPart barb = arch.getChild("barb");
        tail.xRot = 0.95F + 1.55F * stab + 0.08F * Mth.sin(age * 0.15F);
        tail.yRot = 0.12F * Mth.sin(age * 0.17F);
        arch.xRot = 1.15F - 0.65F * stab;
        barb.xRot = 1.05F - 0.9F * stab;
        ModelPart needle = barb.getChild("needle");
        needle.xRot = 0.9F - 0.79F * stab;
        needle.zScale = 1 + 0.55F * stab;
    }
}

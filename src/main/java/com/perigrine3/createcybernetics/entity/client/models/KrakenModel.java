package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.KrakenEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class KrakenModel extends HierarchicalModel<KrakenEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "kraken"), "main");
    private final ModelPart root;
    private final ModelPart mantle;
    private final ModelPart[] arms = new ModelPart[8];

    public KrakenModel(ModelPart root) {
        this.root = root;
        this.mantle = root.getChild("mantle");
        for (int i = 0; i < arms.length; i++) {
            arms[i] = root.getChild("arm" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        var mantle = root.addOrReplaceChild("mantle", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, -10, -7, 14, 12, 14)
                .texOffs(56, 0).addBox(-6, -16, -4, 12, 7, 12)
                .texOffs(0, 26).addBox(-4, -19, 0, 8, 4, 9)
                .texOffs(34, 26).addBox(-5, -8, -8, 10, 7, 2)
                .texOffs(58, 26).addBox(-6, 2, -5, 12, 3, 11), PartPose.offset(0, 13, 0));
        for (int side : new int[]{-1, 1}) {
            mantle.addOrReplaceChild("fin" + side, CubeListBuilder.create().mirror(side < 0)
                            .texOffs(0, 40).addBox(side > 0 ? 0 : -5, -2, -2, 5, 3, 10)
                            .texOffs(30, 40).addBox(side > 0 ? 2 : -5, -2, 8, 3, 2, 4),
                    PartPose.offsetAndRotation(side * 5, -10, 1, 0.3F, side * 0.2F, -side * 0.55F));
        }
        for (int i = 0; i < 8; i++) {
            var base = root.addOrReplaceChild("arm" + i, CubeListBuilder.create()
                    .texOffs(0, 54).addBox(-2, -2, -9, 4, 4, 10), PartPose.ZERO);
            var elbow = base.addOrReplaceChild("elbow", CubeListBuilder.create(), PartPose.offset(0, 0, -8));
            var mid = elbow.addOrReplaceChild("mid", CubeListBuilder.create()
                    .texOffs(28, 54).addBox(-1.5F, -1.5F, -8, 3, 3, 9), PartPose.ZERO);
            var wrist = mid.addOrReplaceChild("wrist", CubeListBuilder.create(), PartPose.offset(0, 0, -7));
            var end = wrist.addOrReplaceChild("end", CubeListBuilder.create()
                    .texOffs(52, 54).addBox(-1, -1, -7, 2, 2, 8), PartPose.ZERO);
            end.addOrReplaceChild("tip", CubeListBuilder.create()
                    .texOffs(72, 54).addBox(-1, -1, -5, 2, 2, 6), PartPose.offset(0, 0, -6));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(KrakenEntity mob, float walk, float amount, float age, float yaw, float pitch) {
        var captive = mob.isAlive() && mob.captiveId() != -1 ? mob.level().getEntity(mob.captiveId()) : null;
        float turn = 0, reach = 0, lift = 0;
        if (captive != null) {
            double dx = captive.getX() - mob.getX(), dz = captive.getZ() - mob.getZ();
            turn = (float) Math.atan2(dx, dz) + mob.yBodyRot * Mth.DEG_TO_RAD;
            reach = (float) Math.sqrt(dx * dx + dz * dz) * 16 / mob.getScale();
            lift = (float) (captive.getY(0.5) - mob.getY()) * 16 / mob.getScale() - 9;
        }
        pose(walk, amount, age, yaw, turn, reach, lift);
    }

    private void pose(float walk, float amount, float age, float yaw,
                      float turn, float reach, float lift) {
        float phase = age * 0.075F + walk * 0.55F;
        float sway = Mth.sin(phase) * (0.35F + amount);
        mantle.x = sway;
        mantle.y = 13 + Mth.sin(phase * 0.7F) * 0.4F;
        mantle.zRot = -sway * 0.08F;
        mantle.yRot = Mth.clamp(yaw * Mth.DEG_TO_RAD, -0.6F, 0.6F);
        mantle.xRot = 0.12F * amount;
        for (int i = 0; i < arms.length; i++) {
            ModelPart base = arms[i];
            ModelPart elbow = base.getChild("elbow");
            ModelPart mid = elbow.getChild("mid");
            ModelPart wrist = mid.getChild("wrist");
            ModelPart end = wrist.getChild("end");
            ModelPart tip = end.getChild("tip");
            int side = i % 2 == 0 ? 1 : -1;
            float angle = side * (0.39F + i / 2 * Mth.HALF_PI / 2);
            float wave = phase + side * 0.8F - i / 2 * 1.3F;
            boolean grip = i < 2 && reach > 0;
            elbow.zScale = grip ? 1 : 1.4F;
            elbow.xRot = grip ? 0 : -0.94F;
            if (grip) {
                float length = Math.max(8, reach - 2);
                base.setPos(-side * 6 * Mth.cos(turn) - 2 * Mth.sin(turn), 15,
                        side * 6 * Mth.sin(turn) - 2 * Mth.cos(turn));
                base.yRot = turn;
                base.xRot = -(float) Math.atan2(lift, length);
                base.zScale = (float) Math.sqrt(length * length + lift * lift) / 15;
                wrist.zScale = 1 / base.zScale;
                mid.xRot = mid.yRot = 0;
                end.xRot = -base.xRot;
                end.yRot = -side * 0.34F;
                tip.xRot = side * 0.35F;
                tip.yRot = -side * 1.15F;
            } else {
                base.zScale = wrist.zScale = 1;
                base.setPos(sway * 0.6F - 4 * Mth.sin(angle), 15, -4 * Mth.cos(angle));
                base.yRot = angle + 0.15F * Mth.sin(wave);
                base.xRot = 0.94F;
                mid.xRot = 0.13F;
                end.xRot = -0.17F;
                tip.xRot = -0.2F + 0.2F * Mth.sin(wave - 3);
                mid.yRot = 0.36F * Mth.sin(wave - 0.9F);
                end.yRot = 0.52F * Mth.sin(wave - 1.8F);
                tip.yRot = 0.68F * Mth.sin(wave - 2.7F) + side * 0.3F;
            }
        }
    }
}

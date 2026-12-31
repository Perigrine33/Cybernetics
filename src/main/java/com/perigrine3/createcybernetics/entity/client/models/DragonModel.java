package com.perigrine3.createcybernetics.entity.client.models;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.DragonEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class DragonModel {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "dragon"), "main");
    private final ModelPart head;
    private final ModelPart[] body = new ModelPart[DragonEntity.SEGMENTS];

    public DragonModel(ModelPart root) {
        this.head = root.getChild("head");
        for (int i = 0; i < body.length; i++) {
            body[i] = root.getChild("ring" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, -6, -6, 14, 11, 13)
                .texOffs(54, 0).addBox(-5, -2, -15, 10, 4, 9), PartPose.ZERO);
        head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(54, 13).addBox(-4.5F, 0, -11, 9, 3, 11), PartPose.offset(0, 2, -4));
        for (int side : new int[]{-1, 1}) {
            head.addOrReplaceChild("horn" + side, CubeListBuilder.create()
                            .texOffs(92, 0).addBox(-1.5F, -2, -1, 3, 3, 9)
                            .texOffs(92, 12).addBox(-1, -2, 8, 2, 2, 5),
                    PartPose.offsetAndRotation(side * 5, -5, 1, 0.48F, side * 0.34F, 0));
        }
        for (int i = 0; i < DragonEntity.SEGMENTS; i++) {
            var ring = root.addOrReplaceChild("ring" + i, CubeListBuilder.create()
                    .texOffs(0, 28).addBox(-6, -6, -5, 12, 12, 10)
                    .texOffs(44, 28).addBox(-1, -9, 0, 2, 3, 5), PartPose.ZERO);
            if (i != 2) continue;
            for (int side : new int[]{-1, 1}) {
                var wing = ring.addOrReplaceChild(side > 0 ? "left" : "right",
                        CubeListBuilder.create().mirror(side < 0)
                                .texOffs(0, 50).addBox(side > 0 ? 0 : -23, -1, -4, 23, 2, 4)
                                .texOffs(0, 58).addBox(side > 0 ? 0 : -23, 0, 0, 23, 0, 26),
                        PartPose.offset(side * 4, -3, 0));
                wing.addOrReplaceChild("tip", CubeListBuilder.create().mirror(side < 0)
                                .texOffs(54, 50).addBox(side > 0 ? 0 : -22, -1, -3, 22, 2, 3)
                                .texOffs(0, 86).addBox(side > 0 ? 0 : -22, 0, 0, 22, 0, 30),
                        PartPose.offsetAndRotation(side * 23, 0, -1, 0, -side * 0.35F, 0));
            }
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    public void renderBody(PoseStack pose, VertexConsumer vertices, int light, int overlay, Vec3 origin,
                           DragonEntity dragon, float partialTick) {
        Vec3[] centers = dragon.sampleBody(partialTick);
        float age = dragon.tickCount + partialTick;
        float scale = dragon.getScale();
        head.getChild("jaw").xRot = dragon.breathing() ? 0.62F : 0.65F * Mth.sin(dragon.getAttackAnim(partialTick) * Mth.PI);
        WyrmModel.renderPart(head, pose, vertices, light, overlay, centers[0].subtract(origin),
                dragon.getViewVector(partialTick), scale);
        for (int i = 0; i < body.length; i++) {
            ModelPart ring = body[i];
            ring.xScale = ring.yScale = 1 - 0.11F * Math.max(0, i - 2);
            if (i == 2) {
                ModelPart left = ring.getChild("left");
                ModelPart right = ring.getChild("right");
                left.zRot = -0.25F + 0.68F * Mth.sin(age * 0.35F);
                right.zRot = -left.zRot;
                left.getChild("tip").zRot = 0.28F + 0.48F * Mth.sin(age * 0.35F - 1.2F);
                right.getChild("tip").zRot = -left.getChild("tip").zRot;
            }
            Vec3 tangent = centers[i].subtract(centers[i + 2]);
            if (tangent.lengthSqr() < 1.0E-8) {
                tangent = centers[i].subtract(centers[i + 1]);
            }
            WyrmModel.renderPart(ring, pose, vertices, light, overlay, centers[i + 1].subtract(origin), tangent, scale);
        }
    }
}

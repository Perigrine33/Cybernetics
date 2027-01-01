package com.perigrine3.createcybernetics.entity.client.models;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.WyrmEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class WyrmModel {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "wyrm"), "main");

    // Atlas coordinates and cube width, ordered from the head to the tail.
    private static final int[][] SEGMENT_TEXTURES = {
            {0, 0, 16},
            {0, 64, 16},
            {64, 0, 16},
            {64, 32, 15},
            {64, 63, 15},
            {64, 94, 15},
            {0, 96, 15},
            {126, 32, 14},
            {122, 125, 14},
            {62, 125, 14},
            {126, 62, 14},
            {0, 127, 13},
            {128, 0, 13},
            {58, 155, 13},
            {126, 92, 13},
            {172, 155, 12},
            {0, 156, 12},
            {116, 155, 12},
            {182, 121, 12},
            {170, 183, 11},
            {0, 184, 11},
            {54, 184, 11},
            {116, 183, 11},
            {186, 0, 10},
            {184, 92, 10},
            {186, 52, 10},
            {186, 26, 10},
            {208, 210, 9},
            {0, 211, 9},
            {108, 210, 9},
            {158, 210, 9},
            {224, 183, 8},
            {50, 211, 8},
            {50, 235, 8},
            {228, 149, 8},
            {190, 235, 7},
            {0, 236, 7},
            {98, 235, 7},
            {144, 235, 7},
    };

    private final ModelPart head;
    private final ModelPart[] body = new ModelPart[WyrmEntity.BODY_SEGMENTS];

    public WyrmModel(ModelPart root) {
        this.head = root.getChild("head");
        for (int index = 0; index < body.length; index++) {
            body[index] = root.getChild("segment_" + index);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 32)
                .addBox(-8, -8, -8, 16, 16, 16), PartPose.ZERO);
        var teeth = head.addOrReplaceChild("teeth", CubeListBuilder.create(), PartPose.offset(0, 7.5F, -8));
        teeth.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(98, 211).addBox(0.0F, -7.5F, -4.0F, 0.0F, 15.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.5F, -7.5F, 0.0F, 0.0F, -0.1745F, 0.0F));
        teeth.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(108, 184).addBox(0.0F, -7.5F, -4.0F, 0.0F, 15.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.5F, -7.5F, 0.0F, 0.0F, 0.1745F, 0.0F));
        teeth.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(182, 149).addBox(-7.5F, 0.0F, -4.0F, 15.0F, 0.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -15.0F, 0.0F, 0.1745F, 0.0F, 0.0F));
        teeth.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(126, 121).addBox(-7.5F, 0.0F, -4.0F, 15.0F, 0.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.1745F, 0.0F, 0.0F));

        for (int index = 0; index < SEGMENT_TEXTURES.length; index++) {
            int[] segment = SEGMENT_TEXTURES[index];
            int width = segment[2];
            root.addOrReplaceChild("segment_" + index, CubeListBuilder.create().texOffs(segment[0], segment[1])
                    .addBox(-width / 2.0F, -width / 2.0F, -8, width, width, 16), PartPose.ZERO);
        }

        return LayerDefinition.create(mesh, 512, 512);
    }

    public void renderBody(PoseStack pose, VertexConsumer vertices, int light, int overlay, Vec3 origin,
                           Vec3[] centers, Vec3 headDirection, float scale) {
        renderPart(head, pose, vertices, light, overlay, centers[0].subtract(origin), headDirection, scale);
        for (int index = 0; index < body.length; index++) {
            Vec3 tangent = centers[index].subtract(centers[index + 2]);
            if (tangent.lengthSqr() < 1.0E-8) {
                tangent = centers[index].subtract(centers[index + 1]);
            }
            renderPart(body[index], pose, vertices, light, overlay, centers[index + 1].subtract(origin), tangent, scale);
        }
    }

    static void renderPart(ModelPart part, PoseStack pose, VertexConsumer vertices, int light,
                           int overlay, Vec3 offset, Vec3 direction, float scale) {
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(-direction.x, -direction.z)));
        pose.mulPose(Axis.XP.rotation((float) Math.atan2(direction.y, direction.horizontalDistance())));
        pose.scale(scale, -scale, scale);
        part.render(pose, vertices, light, overlay);
        pose.popPose();
    }
}

package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.K1ngEntity;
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
import net.minecraft.world.entity.monster.Monster;

public final class K1ngModel<T extends Monster> extends HierarchicalModel<T> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "k1ng"), "main");
    private final ModelPart root;
    private final ModelPart upperBody;
    private final ModelPart head;

    public K1ngModel(ModelPart root) {
        this.root = root;
        this.upperBody = root.getChild("upperBody");
        this.head = upperBody.getChild("head");
    }

    @Override
    public ModelPart root() {
        return root;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 68).addBox(-18.0F, -2.0F, -2.0F, 20.0F, 24.0F, 17.0F, new CubeDeformation(0.0F)), PartPose.offset(8.0F, 2.0F, -4.0F));

        PartDefinition upperBody = partdefinition.addOrReplaceChild("upperBody", CubeListBuilder.create(), PartPose.offset(0.0F, 1.0F, 2.5F));

        PartDefinition top_r1 = upperBody.addOrReplaceChild("top_r1", CubeListBuilder.create().texOffs(3, 29).addBox(-9.0F, -23.0F, -7.5F, 18.0F, 24.0F, 15.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.2182F, 0.0F, 0.0F));

        PartDefinition head = upperBody.addOrReplaceChild("head", CubeListBuilder.create().texOffs(90, 0).addBox(-6.0F, -12.0F, -6.0F, 12.0F, 12.0F, 12.0F, new CubeDeformation(0.0F))
                .texOffs(72, 44).addBox(-6.0F, -21.0F, -6.0F, 12.0F, 8.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -20.0F, -11.5F));

        PartDefinition lightbeam = head.addOrReplaceChild("lightbeam", CubeListBuilder.create().texOffs(0, 149).addBox(-9.0F, -10.0F, 0.0F, 10.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offset(4.5F, -0.5F, -4.5F));

        PartDefinition mask = head.addOrReplaceChild("mask", CubeListBuilder.create().texOffs(0, 109).addBox(-10.0F, -11.0F, -1.0F, 11.0F, 11.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offset(4.5F, -0.5F, -4.5F));

        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override
    public void setupAnim(T entity, float swing, float amount, float age, float yaw, float pitch) {
        float pulse = Mth.sin(age * (entity instanceof K1ngEntity ? 0.18F : 0.29F));
        ModelPart beam = head.getChild("lightbeam");
        beam.xScale = beam.yScale = 1 + 0.05F * pulse;
        float weight = Math.min(1, amount * 2.5F);
        float phase = swing * 0.55F;
        float step = 0.5F - 0.5F * Mth.cos(phase * 2);
        float strike = Mth.sin(attackTime * Mth.PI);
        upperBody.xRot = 0.105F * step * weight + 0.28F * strike;
        upperBody.zRot = 0.045F * Mth.sin(phase) * weight;
        upperBody.y = 1 + 0.65F * step * weight;
        head.xRot = Mth.clamp(pitch, -25, 30) * Mth.DEG_TO_RAD - upperBody.xRot * 0.5F;
        head.yRot = Mth.clamp(yaw, -45, 45) * Mth.DEG_TO_RAD;
    }
}

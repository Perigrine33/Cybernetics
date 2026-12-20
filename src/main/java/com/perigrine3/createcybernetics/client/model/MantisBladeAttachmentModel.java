package com.perigrine3.createcybernetics.client.model;

import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;

public final class MantisBladeAttachmentModel extends HierarchicalModel<LivingEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "mantis_blade"), "main");

    private final ModelPart root;
    private final Vector3f animationVector = new Vector3f();

    public MantisBladeAttachmentModel(ModelPart root) {
        this.root = root;
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {}

    void applyPose(AnimationDefinition animation, long elapsedMillis) {
        root.getAllParts().forEach(ModelPart::resetPose);
        KeyframeAnimations.animate(this, animation, elapsedMillis, 1.0F, animationVector);
    }

    public static LayerDefinition createLayer() {
        var mesh = new MeshDefinition();
        // The export uses player coordinates. Subtract the left arm's (5, 2, 0) pivot for the attachment.
        var housing = mesh.getRoot().addOrReplaceChild("mantis_blade",
                CubeListBuilder.create().texOffs(10, 7).addBox(0.8033F, -5.0655F, -0.5F, 1, 1, 1),
                PartPose.offsetAndRotation(3, 8, 0, 0, 0, 0.2618F));
        housing.addOrReplaceChild("cube_r1",
                CubeListBuilder.create().texOffs(0, 7).addBox(0, -4, -1, 1, 4, 2),
                PartPose.offsetAndRotation(-0.7717F, 0.0845F, 0, 0, 0, 0.4363F));
        housing.addOrReplaceChild("cube_r2",
                CubeListBuilder.create().texOffs(6, 7).addBox(0, -4, -0.5F, 1, 4, 1),
                PartPose.offsetAndRotation(-0.7717F, -0.9155F, 0, 0, 0, 0.4363F));
        var blade = housing.addOrReplaceChild("blade",
                CubeListBuilder.create().texOffs(0, 4).addBox(-0.5F, -2.5F, -0.5F, 4, 2, 1),
                PartPose.offsetAndRotation(1.3033F, -4.5655F, 0, 0, 0, 1.5272F));
        blade.addOrReplaceChild("bone",
                CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -2.35F, 0, 12, 4, 0),
                PartPose.offset(0.1967F, 0, 0));
        return LayerDefinition.create(mesh, 32, 32);
    }
}

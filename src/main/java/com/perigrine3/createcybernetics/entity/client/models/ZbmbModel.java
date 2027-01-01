package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.ZbmbEntity;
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

public final class ZbmbModel extends HierarchicalModel<ZbmbEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "zbmb"), "main");
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart belly;

    public ZbmbModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("Body");
        this.belly = body.getChild("belly");
    }

    @Override
    public ModelPart root() {
        return root;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition Body = partdefinition.addOrReplaceChild("Body", CubeListBuilder.create(), PartPose.offset(0, -4, -2));
        Body.addOrReplaceChild("belly", CubeListBuilder.create().texOffs(0, 0).addBox(-16.0F, -29.0F, -14.0F, 32.0F, 46.0F, 32.0F, new CubeDeformation(0.0F)), PartPose.ZERO);

        PartDefinition Head = Body.addOrReplaceChild("Head", CubeListBuilder.create(), PartPose.offset(2.0F, -25.0F, -1.0F));

        PartDefinition Head_r1 = Head.addOrReplaceChild("Head_r1", CubeListBuilder.create().texOffs(0, 78).addBox(-12.0F, -20.0F, -8.0F, 20.0F, 20.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.1309F, 0.0F, 0.0F));

        PartDefinition leg0 = Body.addOrReplaceChild("leg0", CubeListBuilder.create().texOffs(80, 78).addBox(-5.0F, 0.0F, -5.0F, 10.0F, 18.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, 10.0F, 18.0F));

        PartDefinition leg1 = Body.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(80, 106).addBox(-5.0F, 0.0F, -5.0F, 10.0F, 18.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offset(16.0F, 10.0F, 18.0F));

        PartDefinition leg2 = Body.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(0, 118).addBox(-5.0F, 0.0F, -5.0F, 10.0F, 18.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, 10.0F, -14.0F));

        PartDefinition leg3 = Body.addOrReplaceChild("leg3", CubeListBuilder.create().texOffs(40, 118).addBox(-5.0F, 0.0F, -5.0F, 10.0F, 18.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offset(16.0F, 10.0F, -14.0F));

        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override
    public void setupAnim(ZbmbEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        float stride = Mth.sin(swing * 0.48F) * Math.min(0.34F, amount * 2);
        body.getChild("leg0").xRot = body.getChild("leg3").xRot = stride;
        body.getChild("leg1").xRot = body.getChild("leg2").xRot = -stride;
        body.zRot = stride * 0.1F;

        float fuse = entity.swelling(age - entity.tickCount);
        float pulse = Mth.sin(age * 0.12F) * 0.045F;
        float surge = fuse * fuse;
        belly.xScale = belly.zScale = 1.06F + pulse + surge * 0.95F;
        belly.yScale = 1 + pulse * 0.5F + surge * 0.19F;
        belly.z = 2 * (1 - belly.zScale);
        body.getChild("Head").y = -25 - 29 * (belly.yScale - 1);
    }
}
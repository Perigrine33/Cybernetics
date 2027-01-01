package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.SpdrEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

public final class SpdrModel extends HierarchicalModel<SpdrEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "spdr"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart[] right = new ModelPart[5];
    private final ModelPart[] left = new ModelPart[5];
    private final Map<SpdrEntity, FootContacts> footContacts = new WeakHashMap<>();

    private record FootContacts(int tick, Direction normal, float[] offsets) {
    }

    public SpdrModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("body").getChild("head");
        ModelPart rightLegs = root.getChild("right_legs");
        ModelPart leftLegs = root.getChild("left_legs");
        for (int index = 0; index < right.length; index++) {
            right[index] = rightLegs.getChild("r" + (index + 1));
            left[index] = leftLegs.getChild("l" + (index + 1));
        }
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(SpdrEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        Direction surface = entity.getSurfaceNormal();
        if (surface == Direction.UP) {
            head.yRot += netHeadYaw * Mth.DEG_TO_RAD;
            head.xRot += headPitch * Mth.DEG_TO_RAD;
        } else if (entity.getAttack() == SpdrEntity.Attack.IDLE) {
            limbSwing = ageInTicks * 0.55F;
            limbSwingAmount = 0.8F;
        }
        FootContacts contacts = footContacts.get(entity);
        if (contacts == null || contacts.tick() != entity.tickCount || contacts.normal() != surface) {
            contacts = new FootContacts(entity.tickCount, surface, sampleFeet(entity, surface));
            footContacts.put(entity, contacts);
        }
        for (int index = 0; index < right.length; index++) {
            float gait = limbSwing * 0.75F + index * Mth.PI;
            float sweep = 0.25F * Mth.cos(gait) * limbSwingAmount;
            float lift = 0.22F * Mth.sin(gait) * limbSwingAmount;
            right[index].yRot += sweep;
            left[index].yRot += sweep;
            right[index].zRot += Math.max(0.0F, lift) + contacts.offsets()[index];
            left[index].zRot -= Math.max(0.0F, -lift) + contacts.offsets()[index + right.length];
        }

        int front = right.length - 1;
        switch (entity.getAttack()) {
            case SWIPE -> {
                right[front].yRot -= 0.7F;
                right[front].zRot += 0.36F;
            }
            case GRAB_WINDUP, GRABBING -> {
                float reach = entity.getAttack() == SpdrEntity.Attack.GRABBING ? 0.8F : 0.45F;
                right[front].yRot -= reach;
                left[front].yRot += reach;
                head.xRot += reach * 0.5F;
            }
            case LUNGE_WINDUP, LUNGING -> {
                float spread = entity.getAttack() == SpdrEntity.Attack.LUNGING ? 0.5F : -0.3F;
                for (int index = 0; index < right.length; index++) {
                    right[index].zRot += spread;
                    left[index].zRot -= spread;
                }
            }
            case WEB_WINDUP -> head.xRot -= 0.38F;
            default -> {
            }
        }
    }

    private float[] sampleFeet(SpdrEntity entity, Direction surface) {
        float[] offsets = new float[right.length + left.length];
        if (!entity.onGround() && surface == Direction.UP) return offsets;

        Vec3 normal = Vec3.atLowerCornerOf(surface.getNormal());
        Vec3 forward = surface.getAxis().isHorizontal() ? new Vec3(0, 1, 0)
                : Vec3.directionFromRotation(0, entity.yBodyRot);
        Vec3 side = forward.cross(normal);
        double extent = (surface.getAxis().isHorizontal() ? entity.getBbWidth() : entity.getBbHeight()) * 0.5;
        Vec3 surfaceOrigin = entity.getBoundingBox().getCenter().subtract(normal.scale(extent));
        for (int index = 0; index < offsets.length; index++) {
            int leg = index % right.length;
            double sideSign = index < right.length ? 1.0 : -1.0;
            Vec3 foot = surfaceOrigin.add(side.scale(sideSign * 2.8 * entity.getScale()))
                    .add(forward.scale((leg - 2) * 0.48 * entity.getScale()));
            var hit = entity.level().clip(new ClipContext(foot.add(normal.scale(0.9)),
                    foot.subtract(normal.scale(1.25)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
            if (hit.getType() == HitResult.Type.BLOCK) {
                offsets[index] = Mth.clamp((float) hit.getLocation().subtract(foot).dot(normal) * 0.4F, -0.48F, 0.48F);
            }
        }
        return offsets;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, -10.0F, 14.0F));

        PartDefinition butt = body.addOrReplaceChild("butt", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition cube_r1 = butt.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-17.0F, -27.0F, 0.0F, 34.0F, 34.0F, 40.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.1309F, 0.0F, 0.0F));

        PartDefinition abdomen = body.addOrReplaceChild("abdomen", CubeListBuilder.create().texOffs(1, 74).addBox(-9.5F, -10.0F, -10.0F, 19.0F, 20.0F, 35.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -3.0F, -20.0F));

        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 7.0F, -10.0F));

        PartDefinition cube_r2 = head.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(110, 74).addBox(-10.0F, -43.0F, -20.0F, 20.0F, 43.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.2182F, 0.0F, 0.0F));

        PartDefinition right_legs = partdefinition.addOrReplaceChild("right_legs", CubeListBuilder.create(), PartPose.offset(-10.0F, -10.5F, 11.0F));

        PartDefinition r1 = right_legs.addOrReplaceChild("r1", CubeListBuilder.create().texOffs(0, 129).addBox(-29.0F, -3.5F, -3.5F, 30.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.3491F, 0.3491F, 0.4363F));

        PartDefinition bone = r1.addOrReplaceChild("bone", CubeListBuilder.create().texOffs(148, 151).addBox(-30.0F, -3.0F, -3.0F, 30.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0472F));

        PartDefinition bone3 = bone.addOrReplaceChild("bone3", CubeListBuilder.create().texOffs(190, 70).addBox(-29.5F, -2.5F, -2.5F, 30.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-30.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6981F));

        PartDefinition r2 = right_legs.addOrReplaceChild("r2", CubeListBuilder.create().texOffs(0, 143).addBox(-29.0F, -3.5F, -3.5F, 30.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -6.0F, 0.1745F, 0.1745F, 0.4363F));

        PartDefinition bone5 = r2.addOrReplaceChild("bone5", CubeListBuilder.create().texOffs(148, 163).addBox(-30.0F, -3.0F, -3.0F, 30.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0472F));

        PartDefinition bone6 = bone5.addOrReplaceChild("bone6", CubeListBuilder.create().texOffs(190, 90).addBox(-29.5F, -2.5F, -2.5F, 30.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-30.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6981F));

        PartDefinition r3 = right_legs.addOrReplaceChild("r3", CubeListBuilder.create().texOffs(148, 14).addBox(-29.0F, -3.5F, -3.5F, 30.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -12.0F, 0.0F, 0.0F, 0.4363F));

        PartDefinition bone9 = r3.addOrReplaceChild("bone9", CubeListBuilder.create().texOffs(0, 169).addBox(-30.0F, -3.0F, -3.0F, 30.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0472F));

        PartDefinition bone10 = bone9.addOrReplaceChild("bone10", CubeListBuilder.create().texOffs(190, 110).addBox(-29.5F, -2.5F, -2.5F, 30.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-30.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6981F));

        PartDefinition r4 = right_legs.addOrReplaceChild("r4", CubeListBuilder.create().texOffs(148, 42).addBox(-29.0F, -3.5F, -3.5F, 30.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -18.0F, -0.1745F, -0.1745F, 0.4363F));

        PartDefinition bone13 = r4.addOrReplaceChild("bone13", CubeListBuilder.create().texOffs(72, 177).addBox(-30.0F, -3.0F, -3.0F, 30.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0472F));

        PartDefinition bone14 = bone13.addOrReplaceChild("bone14", CubeListBuilder.create().texOffs(0, 193).addBox(-29.5F, -2.5F, -2.5F, 30.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-30.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6981F));

        PartDefinition r5 = right_legs.addOrReplaceChild("r5", CubeListBuilder.create().texOffs(148, 137).addBox(-29.0F, -3.5F, -3.5F, 30.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -24.0F, -0.3491F, -0.3491F, 0.4363F));

        PartDefinition bone17 = r5.addOrReplaceChild("bone17", CubeListBuilder.create().texOffs(144, 187).addBox(-30.0F, -3.0F, -3.0F, 30.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0472F));

        PartDefinition bone18 = bone17.addOrReplaceChild("bone18", CubeListBuilder.create().texOffs(70, 201).addBox(-29.5F, -2.5F, -2.5F, 30.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-30.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6981F));

        PartDefinition left_legs = partdefinition.addOrReplaceChild("left_legs", CubeListBuilder.create(), PartPose.offset(10.0F, -10.5F, 11.0F));

        PartDefinition l1 = left_legs.addOrReplaceChild("l1", CubeListBuilder.create().texOffs(74, 137).addBox(-29.0F, -3.5F, -3.5F, 30.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.7925F, 0.3491F, 2.7053F));

        PartDefinition bone2 = l1.addOrReplaceChild("bone2", CubeListBuilder.create().texOffs(0, 157).addBox(-30.0F, -3.0F, -3.0F, 30.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0472F));

        PartDefinition bone4 = bone2.addOrReplaceChild("bone4", CubeListBuilder.create().texOffs(190, 80).addBox(-29.5F, -2.5F, -2.5F, 30.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-30.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6981F));

        PartDefinition l2 = left_legs.addOrReplaceChild("l2", CubeListBuilder.create().texOffs(148, 0).addBox(-29.0F, -3.5F, -3.5F, 30.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -6.0F, 2.9671F, 0.1745F, 2.7053F));

        PartDefinition bone7 = l2.addOrReplaceChild("bone7", CubeListBuilder.create().texOffs(72, 165).addBox(-30.0F, -3.0F, -3.0F, 30.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0472F));

        PartDefinition bone8 = bone7.addOrReplaceChild("bone8", CubeListBuilder.create().texOffs(190, 100).addBox(-29.5F, -2.5F, -2.5F, 30.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-30.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6981F));

        PartDefinition l3 = left_legs.addOrReplaceChild("l3", CubeListBuilder.create().texOffs(148, 28).addBox(-29.0F, -3.5F, -3.5F, 30.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -12.0F, 3.1416F, 0.0F, 2.7053F));

        PartDefinition bone11 = l3.addOrReplaceChild("bone11", CubeListBuilder.create().texOffs(144, 175).addBox(-30.0F, -3.0F, -3.0F, 30.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0472F));

        PartDefinition bone12 = bone11.addOrReplaceChild("bone12", CubeListBuilder.create().texOffs(190, 120).addBox(-29.5F, -2.5F, -2.5F, 30.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-30.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6981F));

        PartDefinition l4 = left_legs.addOrReplaceChild("l4", CubeListBuilder.create().texOffs(148, 56).addBox(-29.0F, -3.5F, -3.5F, 30.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -18.0F, -2.9671F, -0.1745F, 2.7053F));

        PartDefinition bone15 = l4.addOrReplaceChild("bone15", CubeListBuilder.create().texOffs(0, 181).addBox(-30.0F, -3.0F, -3.0F, 30.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0472F));

        PartDefinition bone16 = bone15.addOrReplaceChild("bone16", CubeListBuilder.create().texOffs(144, 199).addBox(-29.5F, -2.5F, -2.5F, 30.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-30.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6981F));

        PartDefinition l5 = left_legs.addOrReplaceChild("l5", CubeListBuilder.create().texOffs(74, 151).addBox(-29.0F, -3.5F, -3.5F, 30.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -24.0F, -2.7925F, -0.3491F, 2.7053F));

        PartDefinition bone19 = l5.addOrReplaceChild("bone19", CubeListBuilder.create().texOffs(72, 189).addBox(-30.0F, -3.0F, -3.0F, 30.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0472F));

        PartDefinition bone20 = bone19.addOrReplaceChild("bone20", CubeListBuilder.create().texOffs(0, 203).addBox(-29.5F, -2.5F, -2.5F, 30.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-30.5F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6981F));

        return LayerDefinition.create(meshdefinition, 512, 512);
    }
}

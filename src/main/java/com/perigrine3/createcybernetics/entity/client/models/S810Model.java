package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.S810Entity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class S810Model extends HierarchicalModel<S810Entity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "s810"), "main");
    private final ModelPart root;
    private final ModelPart face;
    private final ModelPart[][] arms = new ModelPart[10][4];

    public S810Model(ModelPart root) {
        this.root = root;
        this.face = root.getChild("face");
        for (int arm = 0; arm < arms.length; arm++) {
            ModelPart[] chain = arms[arm];
            chain[0] = root.getChild(arm == 0 ? "tentacle" : "tentacle" + (arm + 1));
            for (int joint = 1; joint < chain.length; joint++) {
                chain[joint] = chain[joint - 1].getChild(Integer.toString(arm * 3 + joint));
            }
        }
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(S810Entity entity, float stride, float movement, float age, float yaw, float pitch) {
        pose(entity.phase(), entity.phaseTicks() + age - entity.tickCount, movement, age, yaw);
    }

    private void pose(S810Entity.Phase action, float t, float movement, float age, float yaw) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float reach = 0, curl = 0, squash = 0;
        switch (action) {
            case REACH -> reach = Mth.clamp(t / 6, 0, 1);
            case PULL -> {
                curl = Mth.clamp(t / 8, 0, 1);
                reach = 1 - 0.55F * curl;
            }
            case BITE -> {
                curl = 1 - Mth.clamp(t / 7, 0, 1);
                reach = 0.45F * curl;
                root.z = -5 * curl;
                squash = -0.18F * curl;
            }
            case COIL -> squash = 0.32F * Mth.clamp(t / 10, 0, 1);
            case LUNGE -> {
                squash = -0.15F;
                root.xRot = -0.18F + 0.028F * t;
            }
            case IMPACT -> squash = 0.42F * (1 - Mth.clamp(t / 7, 0, 1));
            default -> {
            }
        }
        face.xRot = action == S810Entity.Phase.BITE ? 0.28F * curl : -0.4F * reach - 0.24F * curl;
        face.zRot = 0.07F * Mth.sin(age * 0.21F);
        float wave = age * 0.18F + 0.5F * Mth.sin(age * 0.31F);
        root.x = (0.45F + 2.3F * movement) * Mth.sin(wave);
        root.yRot = 0.09F * Mth.sin(wave - 0.7F) + yaw * Mth.DEG_TO_RAD * reach;
        root.zRot = 0.035F * Mth.sin(wave * 1.4F);
        root.yScale = 1 - squash + 0.025F * Mth.sin(age * 0.26F);
        root.y = 24 * (1 - root.yScale);
        root.xScale = 1 + squash * 0.4F;
        for (int arm = 0; arm < arms.length; arm++) {
            float beat = age * (0.13F + 0.023F * (arm % 5)) + arm * 2.4F;
            float side = arm == 3 ? 1 : -1;
            boolean front = arm == 3 || arm == 4;
            for (int joint = 0; joint < 4; joint++) {
                ModelPart part = arms[arm][joint];
                float phase = beat - joint * 0.94F + 0.55F * Mth.sin(wave + arm);
                float bend = (0.25F + joint * 0.13F) * Mth.sin(phase);
                float lift = 0.13F * Mth.cos(phase * 1.27F) + (joint == 0 ? 0.16F : 0);
                if (front) {
                    // The two forward chains spread, then hook inward at the tips.
                    bend = Mth.lerp(reach, bend, side * (joint == 0 ? -0.25F : 0.18F));
                    if (joint >= 2) {
                        bend += side * curl * 0.95F;
                    }
                    lift += reach * (joint == 0 ? 0.18F : -0.04F);
                }
                part.yRot += bend;
                part.zRot += (arm == 2 || arm == 9 ? -lift : lift);
            }
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition tentacle = partdefinition.addOrReplaceChild("tentacle", CubeListBuilder.create().texOffs(96, 0).addBox(-16.0F, -2.5F, -2.5F, 17.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(-13.0F, 16.5F, 1.5F));

        PartDefinition segment1 = tentacle.addOrReplaceChild("1", CubeListBuilder.create().texOffs(96, 40).addBox(-15.0F, -4.0F, -1.0F, 16.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-17.0F, 2.0F, -1.0F));

        PartDefinition segment2 = segment1.addOrReplaceChild("2", CubeListBuilder.create().texOffs(40, 86).addBox(-13.0F, -3.0F, -1.0F, 14.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, -0.5F, 0.5F));

        PartDefinition segment3 = segment2.addOrReplaceChild("3", CubeListBuilder.create().texOffs(0, 106).addBox(-10.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-14.0F, -0.5F, 0.5F));

        PartDefinition tentacle2 = partdefinition.addOrReplaceChild("tentacle2", CubeListBuilder.create().texOffs(96, 10).addBox(-16.0F, -2.5F, -2.5F, 17.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 5.5F, 16.5F, 0.0F, 0.0F, 1.5708F));

        PartDefinition segment4 = tentacle2.addOrReplaceChild("4", CubeListBuilder.create().texOffs(116, 90).addBox(-15.0F, -4.0F, -1.0F, 16.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-17.0F, 2.0F, -1.0F));

        PartDefinition segment5 = segment4.addOrReplaceChild("5", CubeListBuilder.create().texOffs(40, 92).addBox(-13.0F, -3.0F, -1.0F, 14.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, -0.5F, 0.5F));

        PartDefinition segment6 = segment5.addOrReplaceChild("6", CubeListBuilder.create().texOffs(140, 0).addBox(-10.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-14.0F, -0.5F, 0.5F));

        PartDefinition tentacle3 = partdefinition.addOrReplaceChild("tentacle3", CubeListBuilder.create().texOffs(96, 20).addBox(-16.0F, -2.5F, -2.5F, 17.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(20.0F, 10.5F, -5.5F, 0.0F, 0.0F, -3.1416F));

        PartDefinition segment7 = tentacle3.addOrReplaceChild("7", CubeListBuilder.create().texOffs(0, 120).addBox(-15.0F, -4.0F, -1.0F, 16.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-17.0F, 2.0F, -1.0F));

        PartDefinition segment8 = segment7.addOrReplaceChild("8", CubeListBuilder.create().texOffs(120, 128).addBox(-13.0F, -3.0F, -1.0F, 14.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, -0.5F, 0.5F));

        PartDefinition segment9 = segment8.addOrReplaceChild("9", CubeListBuilder.create().texOffs(140, 4).addBox(-10.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-14.0F, -0.5F, 0.5F));

        PartDefinition tentacle4 = partdefinition.addOrReplaceChild("tentacle4", CubeListBuilder.create().texOffs(96, 30).addBox(-16.0F, -2.5F, -2.5F, 17.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(16.0F, 19.5F, -10.5F, 0.0F, -1.5708F, 0.0F));

        PartDefinition segment10 = tentacle4.addOrReplaceChild("10", CubeListBuilder.create().texOffs(40, 120).addBox(-15.0F, -4.0F, -1.0F, 16.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-17.0F, 2.0F, -1.0F));

        PartDefinition segment11 = segment10.addOrReplaceChild("11", CubeListBuilder.create().texOffs(132, 106).addBox(-13.0F, -3.0F, -1.0F, 14.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, -0.5F, 0.5F));

        PartDefinition segment12 = segment11.addOrReplaceChild("12", CubeListBuilder.create().texOffs(140, 8).addBox(-10.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-14.0F, -0.5F, 0.5F));

        PartDefinition tentacle5 = partdefinition.addOrReplaceChild("tentacle5", CubeListBuilder.create().texOffs(40, 100).addBox(-16.0F, -2.5F, -2.5F, 17.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.0F, 11.5F, -7.5F, 0.0F, -1.5708F, 0.0F));

        PartDefinition segment13 = tentacle5.addOrReplaceChild("13", CubeListBuilder.create().texOffs(80, 120).addBox(-15.0F, -4.0F, -1.0F, 16.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-17.0F, 2.0F, -1.0F));

        PartDefinition segment14 = segment13.addOrReplaceChild("14", CubeListBuilder.create().texOffs(132, 112).addBox(-13.0F, -3.0F, -1.0F, 14.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, -0.5F, 0.5F));

        PartDefinition segment15 = segment14.addOrReplaceChild("15", CubeListBuilder.create().texOffs(140, 12).addBox(-10.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-14.0F, -0.5F, 0.5F));

        PartDefinition tentacle6 = partdefinition.addOrReplaceChild("tentacle6", CubeListBuilder.create().texOffs(84, 100).addBox(-16.0F, -2.5F, -2.5F, 17.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 15.5F, 21.5F, 0.0F, 1.5708F, 0.0F));

        PartDefinition segment16 = tentacle6.addOrReplaceChild("16", CubeListBuilder.create().texOffs(120, 120).addBox(-15.0F, -4.0F, -1.0F, 16.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-17.0F, 2.0F, -1.0F));

        PartDefinition segment17 = segment16.addOrReplaceChild("17", CubeListBuilder.create().texOffs(120, 134).addBox(-13.0F, -3.0F, -1.0F, 14.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, -0.5F, 0.5F));

        PartDefinition segment18 = segment17.addOrReplaceChild("18", CubeListBuilder.create().texOffs(140, 16).addBox(-10.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-14.0F, -0.5F, 0.5F));

        PartDefinition tentacle7 = partdefinition.addOrReplaceChild("tentacle7", CubeListBuilder.create().texOffs(0, 110).addBox(-16.0F, -2.5F, -2.5F, 17.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(16.0F, 20.5F, 11.5F, 0.0F, 1.5708F, 0.0F));

        PartDefinition segment19 = tentacle7.addOrReplaceChild("19", CubeListBuilder.create().texOffs(0, 128).addBox(-15.0F, -4.0F, -1.0F, 16.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-17.0F, 2.0F, -1.0F));

        PartDefinition segment20 = segment19.addOrReplaceChild("20", CubeListBuilder.create().texOffs(0, 136).addBox(-13.0F, -3.0F, -1.0F, 14.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, -0.5F, 0.5F));

        PartDefinition segment21 = segment20.addOrReplaceChild("21", CubeListBuilder.create().texOffs(140, 20).addBox(-10.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-14.0F, -0.5F, 0.5F));

        PartDefinition tentacle8 = partdefinition.addOrReplaceChild("tentacle8", CubeListBuilder.create().texOffs(44, 110).addBox(-16.0F, -2.5F, -2.5F, 17.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.0F, 9.5F, 19.5F, 0.0F, 1.5708F, 0.0F));

        PartDefinition segment22 = tentacle8.addOrReplaceChild("22", CubeListBuilder.create().texOffs(40, 128).addBox(-15.0F, -4.0F, -1.0F, 16.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-17.0F, 2.0F, -1.0F));

        PartDefinition segment23 = segment22.addOrReplaceChild("23", CubeListBuilder.create().texOffs(34, 136).addBox(-13.0F, -3.0F, -1.0F, 14.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, -0.5F, 0.5F));

        PartDefinition segment24 = segment23.addOrReplaceChild("24", CubeListBuilder.create().texOffs(140, 24).addBox(-10.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-14.0F, -0.5F, 0.5F));

        PartDefinition tentacle9 = partdefinition.addOrReplaceChild("tentacle9", CubeListBuilder.create().texOffs(88, 110).addBox(-16.0F, -2.5F, -2.5F, 17.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 19.5F, 9.5F, 0.0F, 0.7854F, 0.0F));

        PartDefinition segment25 = tentacle9.addOrReplaceChild("25", CubeListBuilder.create().texOffs(80, 128).addBox(-15.0F, -4.0F, -1.0F, 16.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-17.0F, 2.0F, -1.0F));

        PartDefinition segment26 = segment25.addOrReplaceChild("26", CubeListBuilder.create().texOffs(136, 40).addBox(-13.0F, -3.0F, -1.0F, 14.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, -0.5F, 0.5F));

        PartDefinition segment27 = segment26.addOrReplaceChild("27", CubeListBuilder.create().texOffs(140, 28).addBox(-10.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-14.0F, -0.5F, 0.5F));

        PartDefinition tentacle10 = partdefinition.addOrReplaceChild("tentacle10", CubeListBuilder.create().texOffs(116, 80).addBox(-16.0F, -2.5F, -2.5F, 17.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(20.0F, 19.5F, 7.5F, 0.0F, 0.7854F, -3.1416F));

        PartDefinition segment28 = tentacle10.addOrReplaceChild("28", CubeListBuilder.create().texOffs(128, 98).addBox(-15.0F, -4.0F, -1.0F, 16.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-17.0F, 2.0F, -1.0F));

        PartDefinition segment29 = segment28.addOrReplaceChild("29", CubeListBuilder.create().texOffs(68, 136).addBox(-13.0F, -3.0F, -1.0F, 14.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-16.0F, -0.5F, 0.5F));

        PartDefinition segment30 = segment29.addOrReplaceChild("30", CubeListBuilder.create().texOffs(140, 32).addBox(-10.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-14.0F, -0.5F, 0.5F));

        PartDefinition bb_main = partdefinition.addOrReplaceChild("bb_main", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -24.0F, -12.0F, 24.0F, 24.0F, 24.0F, new CubeDeformation(0.0F))
                .texOffs(76, 48).addBox(-13.0F, -16.0F, -8.0F, 16.0F, 16.0F, 16.0F, new CubeDeformation(0.0F))
                .texOffs(76, 80).addBox(12.0F, -20.0F, 0.0F, 10.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
                .texOffs(0, 48).addBox(-8.0F, -19.0F, 5.0F, 19.0F, 19.0F, 19.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));
        partdefinition.addOrReplaceChild("face", CubeListBuilder.create().texOffs(0, 86)
                .addBox(-5, -10, -10, 10, 10, 10), PartPose.offset(-2, 8, -5));

        return LayerDefinition.create(meshdefinition, 256, 256);
    }
}

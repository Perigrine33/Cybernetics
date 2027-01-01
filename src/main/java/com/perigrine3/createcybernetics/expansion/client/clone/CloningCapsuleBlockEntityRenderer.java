package com.perigrine3.createcybernetics.expansion.client.clone;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.perigrine3.createcybernetics.client.model.AttachmentAnchor;
import com.perigrine3.createcybernetics.client.model.AttachmentModelRenderer;
import com.perigrine3.createcybernetics.client.skin.SkinHighlight;
import com.perigrine3.createcybernetics.client.skin.SkinModifier;
import com.perigrine3.createcybernetics.client.skin.SkinModifierState;
import com.perigrine3.createcybernetics.client.skin.SkinOverlayModelRenderer;
import com.perigrine3.createcybernetics.client.skin.SkinRenderTypes;
import com.perigrine3.createcybernetics.expansion.clone.CloningCapsuleBlock;
import com.perigrine3.createcybernetics.expansion.clone.CloningCapsuleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

import java.util.EnumSet;
import java.util.UUID;

/**
 * 3D {@link BlockEntityRenderer} for the Cloning Capsule.
 * Renders the suspended clone body (owner skin, wide/slim variant, bio-fluid tint, growth scaling,
 * gentle bobbing, cached Stage 2 cyberware overlays and 3D attachments) inside the glass chamber,
 * plus light tick-throttled ambient bubble particles.
 */
public class CloningCapsuleBlockEntityRenderer implements BlockEntityRenderer<CloningCapsuleBlockEntity> {

    private static final int FULL_BRIGHT_LIGHT = 0x00F000F0;
    private static final int VIEW_DISTANCE = 48;

    // Interior chamber span in block-local Y relative to LOWER:
    // emitter_center top = 6.25/16 (~0.391), top_emitter_plate bottom = 26.75/16 (~1.672).
    private static final float CHAMBER_MID_Y = 1.03F;
    private static final float FULL_BODY_SCALE = 0.55F;
    private static final float MIN_GROWING_SCALE = 0.25F;
    private static final float BOB_AMPLITUDE = 0.025F;
    private static final float BOB_SPEED = 0.055F;

    private static final int GROWING_PARTICLE_INTERVAL_TICKS = 10;
    private static final int READY_PARTICLE_INTERVAL_TICKS = 28;

    private final PlayerModel<AbstractClientPlayer> wideModel;
    private final PlayerModel<AbstractClientPlayer> slimModel;
    private final BlockPos.MutableBlockPos upperPos = new BlockPos.MutableBlockPos();

    public CloningCapsuleBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.wideModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false);
        this.slimModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
    }

    @Override
    public void render(
            CloningCapsuleBlockEntity be,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        UUID bodyId = be.getStoredBodyId();
        UUID ownerUuid = be.getOwnerUuid();
        Level rawLevel = be.getLevel();
        if (bodyId == null || ownerUuid == null || !(rawLevel instanceof ClientLevel level)) {
            return;
        }

        BlockPos pos = be.getBlockPos();
        BlockState lowerState = be.getBlockState();
        if (!(lowerState.getBlock() instanceof CloningCapsuleBlock)
                || !lowerState.hasProperty(CloningCapsuleBlock.HALF)
                || lowerState.getValue(CloningCapsuleBlock.HALF) != DoubleBlockHalf.LOWER) {
            return;
        }

        this.upperPos.set(pos.getX(), pos.getY() + 1, pos.getZ());
        BlockState upperState = level.getBlockState(this.upperPos);
        if (!(upperState.getBlock() instanceof CloningCapsuleBlock)
                || !upperState.hasProperty(CloningCapsuleBlock.HALF)
                || upperState.getValue(CloningCapsuleBlock.HALF) != DoubleBlockHalf.UPPER) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        CloneVisualCache.ensureLevel(level);

        PlayerSkin skin = CloneVisualCache.resolveSkin(mc, ownerUuid);
        PlayerSkin.Model modelType = skin.model();
        PlayerModel<AbstractClientPlayer> model = (modelType == PlayerSkin.Model.SLIM) ? this.slimModel : this.wideModel;

        int growthPercent = Mth.clamp(be.getGrowthProgress(), 0, 100);
        float growth = growthPercent / 100.0F;
        boolean growing = growthPercent < 100;

        // Formative silhouette scaling (minimum 0.25x while > 0%, gently pulsing core if 0%).
        float scaleFactor = growing
                ? (growth > 0.0F ? Mth.lerp(growth, MIN_GROWING_SCALE, 1.0F) : 0.20F)
                : 1.0F;
        float finalScale = FULL_BODY_SCALE * scaleFactor;

        // Soft cyan-teal biovat translucent tint fading alpha proportionally with growth.
        int tintAlpha = Mth.clamp(Math.round(Mth.lerp(growth, 72.0F, 222.0F)), 0, 255);
        int tintRed = Mth.clamp(Math.round(Mth.lerp(growth, 132.0F, 188.0F)), 0, 255);
        int tintGreen = Mth.clamp(Math.round(Mth.lerp(growth, 228.0F, 242.0F)), 0, 255);
        int tintBlue = Mth.clamp(Math.round(Mth.lerp(growth, 242.0F, 248.0F)), 0, 255);
        int biovatColor = FastColor.ARGB32.color(tintAlpha, tintRed, tintGreen, tintBlue);

        float phase = (float) ((pos.asLong() & 0xFFL) * 0.17D);
        float time = (float) (level.getGameTime() + partialTick);
        float bobOffset = Mth.sin(time * BOB_SPEED + phase) * BOB_AMPLITUDE;
        float swayAngle = Mth.sin(time * (BOB_SPEED * 0.65F) + phase) * 0.035F;

        Direction facing = lowerState.hasProperty(CloningCapsuleBlock.FACING)
                ? lowerState.getValue(CloningCapsuleBlock.FACING)
                : Direction.NORTH;
        float facingYaw = facingYawDegrees(facing);

        CloneVisualCache.CachedCloneVisuals visuals = CloneVisualCache.getOrBuildVisuals(
                level, pos, bodyId, modelType, be.getBodyCyberwareData()
        );

        // Sample max light across both halves so a solid block next to only the lower plinth never darkens the clone.
        int upperLight = LevelRenderer.getLightColor(level, this.upperPos);
        int chamberLight = LightTexture.pack(
                Math.max(LightTexture.block(packedLight), LightTexture.block(upperLight)),
                Math.max(LightTexture.sky(packedLight), LightTexture.sky(upperLight))
        );

        poseStack.pushPose();
        try {
            // In PlayerModel space (with scale(-s, -s, s)), origin is midway between head top (-8px) and feet (+24px)
            // after shifting Y by +0.5 * s (since 1 model block = 16px, center = +8px = +0.5 * s below head pivot).
            poseStack.translate(0.5D, CHAMBER_MID_Y + bobOffset + (0.5F * finalScale), 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(facingYaw));
            poseStack.scale(-finalScale, -finalScale, finalScale);

            resetAndPoseModel(model, swayAngle);

            try {
                SkinModifierState skinState = visuals.skinState;

                // Hide vanilla outer layers masked by cyberware (e.g. GENOS_OUTER_HIDE / metal plating)
                // during base skin rendering so owner clothing does not protrude through the metallic chassis.
                boolean outerLayersHidden = false;
                if (skinState != null && skinState.shouldHideVanillaLayers()) {
                    EnumSet<SkinModifier.HideVanilla> hideMask = skinState.getHideMask();
                    if (!hideMask.isEmpty()) {
                        model.hat.visible = !hideMask.contains(SkinModifier.HideVanilla.HAT);
                        model.jacket.visible = !hideMask.contains(SkinModifier.HideVanilla.JACKET);
                        model.leftSleeve.visible = !hideMask.contains(SkinModifier.HideVanilla.LEFT_SLEEVE);
                        model.rightSleeve.visible = !hideMask.contains(SkinModifier.HideVanilla.RIGHT_SLEEVE);
                        model.leftPants.visible = !hideMask.contains(SkinModifier.HideVanilla.LEFT_PANTS);
                        model.rightPants.visible = !hideMask.contains(SkinModifier.HideVanilla.RIGHT_PANTS);
                        outerLayersHidden = true;
                    }
                }

                // 1. Base owner skin inside the fluid chamber.
                ResourceLocation skinTex = skin.texture();
                VertexConsumer baseVc = bufferSource.getBuffer(RenderType.entityTranslucent(skinTex));
                model.renderToBuffer(poseStack, baseVc, chamberLight, OverlayTexture.NO_OVERLAY, biovatColor);

                // Restore outer layers before cyberware overlays so trim/piston bands (e.g. iron_leftleg) still render.
                if (outerLayersHidden) {
                    model.hat.visible = true;
                    model.jacket.visible = true;
                    model.leftSleeve.visible = true;
                    model.rightSleeve.visible = true;
                    model.leftPants.visible = true;
                    model.rightPants.visible = true;
                }

                // 2. Cached Stage 2 skin modifiers & highlights (cyberarms, cyberlegs, cybereyes, plating, etc.).
                if (skinState != null) {
                    renderSkinOverlays(poseStack, bufferSource, chamberLight, model, modelType, skinState, biovatColor, tintAlpha);
                }

                // 3. Cached Stage 2 3D cyberware attachments anchored to the model parts.
                if (!visuals.attachments.isEmpty()) {
                    renderAttachments(poseStack, bufferSource, chamberLight, model, modelType, visuals, biovatColor);
                }
            } finally {
                resetModelState(model);
            }
        } finally {
            poseStack.popPose();
        }

        // Throttled ambient particles (only on tick advance, never per frame).
        if (!mc.isPaused()) {
            spawnAmbientParticles(level, pos, growing, level.getGameTime());
        }
    }

    private static void renderSkinOverlays(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            PlayerModel<AbstractClientPlayer> model,
            PlayerSkin.Model modelType,
            SkinModifierState skinState,
            int biovatColor,
            int tintAlpha
    ) {
        if (skinState.hasModifiers()) {
            for (SkinModifier modifier : skinState.getModifiers()) {
                if (modifier == null) {
                    continue;
                }
                ResourceLocation tex = modifier.getTexture(modelType);
                int color = multiplyArgb(modifier.getColor(), biovatColor);
                VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(tex));
                SkinOverlayModelRenderer.renderModifier(model, modifier, poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, color);

                if (modifier.hasGlint()) {
                    VertexConsumer glintVc = bufferSource.getBuffer(SkinRenderTypes.translucentGlintOverlay(tex));
                    SkinOverlayModelRenderer.renderModifier(model, modifier, poseStack, glintVc, packedLight, OverlayTexture.NO_OVERLAY, color);
                }
            }
        }

        if (skinState.hasHighlights()) {
            for (SkinHighlight highlight : skinState.getHighlights()) {
                if (highlight == null) {
                    continue;
                }
                ResourceLocation tex = highlight.getTexture(modelType);
                RenderType rt;
                int light;
                int color;

                if (highlight.isEmissive()) {
                    light = FULL_BRIGHT_LIGHT;
                    if (highlight.tintOnEmissive()) {
                        rt = SkinRenderTypes.emissiveTinted(tex);
                        color = scaleAlpha(highlight.getColor(), tintAlpha);
                    } else {
                        rt = RenderType.entityTranslucent(tex);
                        color = FastColor.ARGB32.color(tintAlpha, 255, 255, 255);
                    }
                } else {
                    light = packedLight;
                    rt = RenderType.entityTranslucent(tex);
                    color = multiplyArgb(highlight.getColor(), biovatColor);
                }

                VertexConsumer vc = bufferSource.getBuffer(rt);
                model.renderToBuffer(poseStack, vc, light, OverlayTexture.NO_OVERLAY, color);
            }
        }
    }

    private static void renderAttachments(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            PlayerModel<AbstractClientPlayer> model,
            PlayerSkin.Model modelType,
            CloneVisualCache.CachedCloneVisuals visuals,
            int biovatColor
    ) {
        for (CloneVisualCache.ResolvedAttachment att : visuals.attachments) {
            ModelPart anchorPart = resolveAnchor(model, att.anchor());
            if (anchorPart == null) {
                continue;
            }
            poseStack.pushPose();
            try {
                anchorPart.translateAndRotate(poseStack);
                Model attModel = att.resolveAndPoseModel(poseStack, modelType);
                ResourceLocation tex = att.texture();
                int color = multiplyArgb(att.color(), biovatColor);

                AttachmentModelRenderer.render(
                        attModel,
                        tex,
                        RenderType.entityTranslucent(tex),
                        poseStack,
                        bufferSource,
                        packedLight,
                        color,
                        att.glint()
                );
            } finally {
                poseStack.popPose();
            }
        }
    }

    private static void spawnAmbientParticles(ClientLevel level, BlockPos pos, boolean growing, long gameTime) {
        int interval = growing ? GROWING_PARTICLE_INTERVAL_TICKS : READY_PARTICLE_INTERVAL_TICKS;
        if (!CloneVisualCache.shouldSpawnParticle(pos, gameTime, interval)) {
            return;
        }

        RandomSource random = level.random;
        double baseX = pos.getX() + 0.5D;
        double baseZ = pos.getZ() + 0.5D;

        if (growing) {
            // Subtle rising bio-fluid bubbles/mist while growing (uses air-safe particles since the capsule is a dry block).
            double x = baseX + (random.nextDouble() - 0.5D) * 0.44D;
            double y = pos.getY() + 0.52D + random.nextDouble() * 0.55D;
            double z = baseZ + (random.nextDouble() - 0.5D) * 0.44D;
            level.addParticle(ParticleTypes.BUBBLE_POP, x, y, z, 0.0D, 0.03D, 0.0D);

            if (random.nextFloat() < 0.45F) {
                double mx = baseX + (random.nextDouble() - 0.5D) * 0.38D;
                double my = pos.getY() + 0.60D + random.nextDouble() * 0.70D;
                double mz = baseZ + (random.nextDouble() - 0.5D) * 0.38D;
                level.addParticle(
                        random.nextBoolean() ? ParticleTypes.END_ROD : ParticleTypes.CLOUD,
                        mx, my, mz,
                        0.0D, 0.015D, 0.0D
                );
            }
        } else {
            // Very sparse calm stasis glint / micro-bubble when ready.
            double x = baseX + (random.nextDouble() - 0.5D) * 0.42D;
            double y = pos.getY() + 0.65D + random.nextDouble() * 0.78D;
            double z = baseZ + (random.nextDouble() - 0.5D) * 0.42D;
            if (random.nextBoolean()) {
                level.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0D, 0.012D, 0.0D);
            } else {
                level.addParticle(ParticleTypes.BUBBLE_POP, x, y, z, 0.0D, 0.008D, 0.0D);
            }
        }
    }

    private static void resetAndPoseModel(PlayerModel<AbstractClientPlayer> model, float swayAngle) {
        resetModelState(model);

        // Relaxed suspended stasis pose: head slightly bowed, arms drifted slightly outward, legs gently trailing.
        model.head.xRot = 0.14F;
        model.hat.copyFrom(model.head);

        model.rightArm.xRot = -0.10F + swayAngle;
        model.rightArm.zRot = 0.18F;
        model.rightSleeve.copyFrom(model.rightArm);

        model.leftArm.xRot = -0.10F - swayAngle;
        model.leftArm.zRot = -0.18F;
        model.leftSleeve.copyFrom(model.leftArm);

        model.rightLeg.xRot = 0.06F - swayAngle * 0.5F;
        model.rightLeg.zRot = 0.03F;
        model.rightPants.copyFrom(model.rightLeg);

        model.leftLeg.xRot = 0.06F + swayAngle * 0.5F;
        model.leftLeg.zRot = -0.03F;
        model.leftPants.copyFrom(model.leftLeg);
    }

    private static void resetModelState(PlayerModel<AbstractClientPlayer> model) {
        model.crouching = false;
        model.riding = false;
        model.young = false;
        model.swimAmount = 0.0F;
        model.attackTime = 0.0F;

        model.head.resetPose();
        model.hat.resetPose();
        model.body.resetPose();
        model.jacket.resetPose();
        model.rightArm.resetPose();
        model.rightSleeve.resetPose();
        model.leftArm.resetPose();
        model.leftSleeve.resetPose();
        model.rightLeg.resetPose();
        model.rightPants.resetPose();
        model.leftLeg.resetPose();
        model.leftPants.resetPose();

        model.head.visible = true;
        model.hat.visible = true;
        model.body.visible = true;
        model.jacket.visible = true;
        model.rightArm.visible = true;
        model.rightSleeve.visible = true;
        model.leftArm.visible = true;
        model.leftSleeve.visible = true;
        model.rightLeg.visible = true;
        model.rightPants.visible = true;
        model.leftLeg.visible = true;
        model.leftPants.visible = true;
    }

    private static ModelPart resolveAnchor(PlayerModel<?> pm, AttachmentAnchor anchor) {
        return switch (anchor) {
            case HEAD -> pm.head;
            case BODY -> pm.body;
            case RIGHT_ARM -> pm.rightArm;
            case LEFT_ARM -> pm.leftArm;
            case RIGHT_LEG -> pm.rightLeg;
            case LEFT_LEG -> pm.leftLeg;
        };
    }

    private static float facingYawDegrees(Direction facing) {
        // PlayerModel front faces -Z; blockstate rotates clockwise around +Y (right-handed negative).
        return switch (facing) {
            case NORTH -> 0.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };
    }

    private static int multiplyArgb(int a, int b) {
        int alpha = (FastColor.ARGB32.alpha(a) * FastColor.ARGB32.alpha(b)) / 255;
        int red = (FastColor.ARGB32.red(a) * FastColor.ARGB32.red(b)) / 255;
        int green = (FastColor.ARGB32.green(a) * FastColor.ARGB32.green(b)) / 255;
        int blue = (FastColor.ARGB32.blue(a) * FastColor.ARGB32.blue(b)) / 255;
        return FastColor.ARGB32.color(alpha, red, green, blue);
    }

    private static int scaleAlpha(int argb, int factorAlpha) {
        int alpha = (FastColor.ARGB32.alpha(argb) * factorAlpha) / 255;
        return FastColor.ARGB32.color(
                alpha,
                FastColor.ARGB32.red(argb),
                FastColor.ARGB32.green(argb),
                FastColor.ARGB32.blue(argb)
        );
    }

    @Override
    public AABB getRenderBoundingBox(CloningCapsuleBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        return new AABB(
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                pos.getX() + 1.0D,
                pos.getY() + 2.0D,
                pos.getZ() + 1.0D
        );
    }

    @Override
    public boolean shouldRenderOffScreen(CloningCapsuleBlockEntity blockEntity) {
        return false;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }
}

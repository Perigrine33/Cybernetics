package com.perigrine3.createcybernetics.expansion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Sodium- and EntityCulling-safe world overlay renderer for Thermal Vision entity wireframes
 * and Mineral Sonar ore highlights. Uses standard {@code GameRenderer::getPositionColorShader}
 * with camera-relative world coordinates and no custom shaders or mixins.
 */
public final class ExpansionWorldRenderer {

    private static final double THERMAL_RANGE_SQR = 20.0D * 20.0D;
    private static final int DEFAULT_SONAR_DURATION_TICKS = 100;

    // Reusable scratch buffers so sonar rendering performs a single getBlockState pass with zero per-frame allocations.
    private static BlockPos[] sonarVisiblePositions = new BlockPos[0];
    private static boolean[] sonarVisibleRare = new boolean[0];

    private ExpansionWorldRenderer() {
    }

    public static void clearCache() {
        java.util.Arrays.fill(sonarVisiblePositions, null);
        sonarVisiblePositions = new BlockPos[0];
        sonarVisibleRare = new boolean[0];
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }

        long gameTime = mc.level.getGameTime();
        boolean drawThermal = mc.player.hasData(ExpansionAttachments.EXPANSION_STATE)
                && ExpansionAttachments.get(mc.player).isThermalVisionActive();
        List<BlockPos> sonarOres = ExpansionClientNetworkState.getActiveSonarOres(gameTime);
        boolean drawSonar = !sonarOres.isEmpty();

        if (!drawThermal && !drawSonar) {
            return;
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cameraPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();

        poseStack.pushPose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        try {
            Matrix4f matrix = poseStack.last().pose();

            if (drawThermal) {
                renderThermalEntities(mc, cameraPos, partialTick, matrix);
            }

            if (drawSonar) {
                renderSonarOres(mc, cameraPos, gameTime, partialTick, sonarOres, matrix);
            }
        } finally {
            RenderSystem.lineWidth(1.0F);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            poseStack.popPose();
        }
    }

    private static void renderThermalEntities(Minecraft mc, Vec3 cameraPos, float partialTick, Matrix4f matrix) {
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder lines = tesselator.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        boolean hasAny = false;

        RenderSystem.lineWidth(2.0F);

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || entity == mc.player || !living.isAlive()) {
                continue;
            }
            if (entity.distanceToSqr(mc.player) > THERMAL_RANGE_SQR) {
                continue;
            }

            double interpX = Mth.lerp(partialTick, entity.xo, entity.getX());
            double interpY = Mth.lerp(partialTick, entity.yo, entity.getY());
            double interpZ = Mth.lerp(partialTick, entity.zo, entity.getZ());

            double dx = interpX - entity.getX() - cameraPos.x;
            double dy = interpY - entity.getY() - cameraPos.y;
            double dz = interpZ - entity.getZ() - cameraPos.z;
            AABB raw = entity.getBoundingBox();

            boolean hostile = isHostile(living);
            float r = hostile ? 1.0F : 0.2F;
            float g = hostile ? 0.2F : 1.0F;
            float b = hostile ? 0.2F : 0.35F;

            addBoxLines(lines, matrix,
                    raw.minX + dx - 0.02D, raw.minY + dy - 0.02D, raw.minZ + dz - 0.02D,
                    raw.maxX + dx + 0.02D, raw.maxY + dy + 0.02D, raw.maxZ + dz + 0.02D,
                    r, g, b, 0.9F);
            hasAny = true;
        }

        if (hasAny) {
            drawIfNonEmpty(lines);
        } else {
            discardQuietly(lines);
        }
    }

    private static void renderSonarOres(
            Minecraft mc,
            Vec3 cameraPos,
            long gameTime,
            float partialTick,
            List<BlockPos> sonarOres,
            Matrix4f matrix
    ) {
        long expire = ExpansionClientNetworkState.getSonarExpireGameTime();
        float remaining = (float) (expire - gameTime) - partialTick;
        int totalDuration = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.MINERAL_SONAR.durationTicks.get()
                : DEFAULT_SONAR_DURATION_TICKS;
        float fadeWindow = Math.max(1.0F, Math.min(40.0F, totalDuration * 0.4F));
        float fade = Mth.clamp(remaining / fadeWindow, 0.0F, 1.0F);
        if (fade <= 0.01F) {
            return;
        }

        int oreListSize = sonarOres.size();
        if (sonarVisiblePositions.length < oreListSize) {
            sonarVisiblePositions = new BlockPos[oreListSize];
            sonarVisibleRare = new boolean[oreListSize];
        }

        Tesselator tesselator = Tesselator.getInstance();

        // Single chunk lookup pass: collect visible non-air ores & rarity while emitting translucent faces.
        BufferBuilder quads = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int visibleCount = 0;
        for (int i = 0; i < oreListSize; i++) {
            BlockPos pos = sonarOres.get(i);
            BlockState blockState = mc.level.getBlockState(pos);
            if (blockState.isAir()) {
                continue;
            }
            boolean rare = isRareOre(blockState);
            sonarVisiblePositions[visibleCount] = pos;
            sonarVisibleRare[visibleCount] = rare;
            visibleCount++;

            float r = rare ? 1.0F : 0.18F;
            float g = rare ? 0.85F : 0.95F;
            float b = rare ? 0.22F : 1.0F;

            double x0 = pos.getX() - cameraPos.x + 0.01D;
            double y0 = pos.getY() - cameraPos.y + 0.01D;
            double z0 = pos.getZ() - cameraPos.z + 0.01D;
            addBoxQuads(quads, matrix, x0, y0, z0, x0 + 0.98D, y0 + 0.98D, z0 + 0.98D, r, g, b, 0.16F * fade);
        }

        if (visibleCount == 0) {
            discardQuietly(quads);
            return;
        }
        drawIfNonEmpty(quads);

        // Crisp glowing wireframe edges reusing the cached positions & rarity flags.
        RenderSystem.lineWidth(2.0F);
        BufferBuilder lines = tesselator.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < visibleCount; i++) {
            BlockPos pos = sonarVisiblePositions[i];
            sonarVisiblePositions[i] = null;
            boolean rare = sonarVisibleRare[i];
            float r = rare ? 1.0F : 0.22F;
            float g = rare ? 0.88F : 0.98F;
            float b = rare ? 0.28F : 1.0F;

            double x0 = pos.getX() - cameraPos.x - 0.004D;
            double y0 = pos.getY() - cameraPos.y - 0.004D;
            double z0 = pos.getZ() - cameraPos.z - 0.004D;
            addBoxLines(lines, matrix, x0, y0, z0, x0 + 1.008D, y0 + 1.008D, z0 + 1.008D, r, g, b, 0.92F * fade);
        }
        drawIfNonEmpty(lines);
    }

    private static boolean isHostile(LivingEntity entity) {
        if (entity instanceof Player) {
            return false;
        }
        return entity instanceof Monster
                || entity instanceof Enemy
                || entity.getType().getCategory() == MobCategory.MONSTER;
    }

    private static boolean isRareOre(BlockState state) {
        return state.is(Blocks.DIAMOND_ORE)
                || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)
                || state.is(Blocks.EMERALD_ORE)
                || state.is(Blocks.DEEPSLATE_EMERALD_ORE)
                || state.is(Blocks.GOLD_ORE)
                || state.is(Blocks.DEEPSLATE_GOLD_ORE)
                || state.is(Blocks.NETHER_GOLD_ORE)
                || state.is(Blocks.ANCIENT_DEBRIS);
    }

    private static void drawIfNonEmpty(BufferBuilder builder) {
        MeshData mesh = builder.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
    }

    private static void discardQuietly(BufferBuilder builder) {
        MeshData mesh = builder.build();
        if (mesh != null) {
            mesh.close();
        }
    }

    private static void addBoxLines(
            BufferBuilder buffer,
            Matrix4f matrix,
            double minX,
            double minY,
            double minZ,
            double maxX,
            double maxY,
            double maxZ,
            float r,
            float g,
            float b,
            float a
    ) {
        float x0 = (float) minX;
        float y0 = (float) minY;
        float z0 = (float) minZ;
        float x1 = (float) maxX;
        float y1 = (float) maxY;
        float z1 = (float) maxZ;

        // Bottom ring.
        line(buffer, matrix, x0, y0, z0, x1, y0, z0, r, g, b, a);
        line(buffer, matrix, x1, y0, z0, x1, y0, z1, r, g, b, a);
        line(buffer, matrix, x1, y0, z1, x0, y0, z1, r, g, b, a);
        line(buffer, matrix, x0, y0, z1, x0, y0, z0, r, g, b, a);

        // Top ring.
        line(buffer, matrix, x0, y1, z0, x1, y1, z0, r, g, b, a);
        line(buffer, matrix, x1, y1, z0, x1, y1, z1, r, g, b, a);
        line(buffer, matrix, x1, y1, z1, x0, y1, z1, r, g, b, a);
        line(buffer, matrix, x0, y1, z1, x0, y1, z0, r, g, b, a);

        // Vertical pillars.
        line(buffer, matrix, x0, y0, z0, x0, y1, z0, r, g, b, a);
        line(buffer, matrix, x1, y0, z0, x1, y1, z0, r, g, b, a);
        line(buffer, matrix, x1, y0, z1, x1, y1, z1, r, g, b, a);
        line(buffer, matrix, x0, y0, z1, x0, y1, z1, r, g, b, a);
    }

    private static void line(
            BufferBuilder buffer,
            Matrix4f matrix,
            float x0,
            float y0,
            float z0,
            float x1,
            float y1,
            float z1,
            float r,
            float g,
            float b,
            float a
    ) {
        buffer.addVertex(matrix, x0, y0, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, a);
    }

    private static void addBoxQuads(
            BufferBuilder buffer,
            Matrix4f matrix,
            double minX,
            double minY,
            double minZ,
            double maxX,
            double maxY,
            double maxZ,
            float r,
            float g,
            float b,
            float a
    ) {
        float x0 = (float) minX;
        float y0 = (float) minY;
        float z0 = (float) minZ;
        float x1 = (float) maxX;
        float y1 = (float) maxY;
        float z1 = (float) maxZ;

        // North (-Z)
        buffer.addVertex(matrix, x0, y0, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x0, y1, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y1, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y0, z0).setColor(r, g, b, a);

        // South (+Z)
        buffer.addVertex(matrix, x1, y0, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x0, y1, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x0, y0, z1).setColor(r, g, b, a);

        // West (-X)
        buffer.addVertex(matrix, x0, y0, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x0, y1, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x0, y1, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x0, y0, z0).setColor(r, g, b, a);

        // East (+X)
        buffer.addVertex(matrix, x1, y0, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y1, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y0, z1).setColor(r, g, b, a);

        // Down (-Y)
        buffer.addVertex(matrix, x0, y0, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x0, y0, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y0, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y0, z1).setColor(r, g, b, a);

        // Up (+Y)
        buffer.addVertex(matrix, x0, y1, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x0, y1, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y1, z0).setColor(r, g, b, a);
    }
}

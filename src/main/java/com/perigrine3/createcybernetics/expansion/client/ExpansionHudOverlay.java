package com.perigrine3.createcybernetics.expansion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAbility;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Compact HUD overlay for expansion implant statuses, overheat meter, ability cooldowns,
 * and Heavy Chrome system warnings.
 * Registered explicitly on the mod event bus via {@link ExpansionClientSetup#init}.
 */
public final class ExpansionHudOverlay {

    private static final ResourceLocation LAYER_ID = ExpansionIds.of("expansion_hud");

    private static final ResourceLocation TEX_OVERHEAT = ExpansionIds.of("textures/gui/hud/hud_overheat.png");
    private static final ResourceLocation TEX_PNEUMATIC = ExpansionIds.of("textures/gui/hud/hud_pneumatic_boost.png");
    private static final ResourceLocation TEX_SONAR = ExpansionIds.of("textures/gui/hud/hud_mineral_sonar.png");
    private static final ResourceLocation TEX_THERMAL = ExpansionIds.of("textures/gui/hud/hud_thermal_active.png");

    private static final int PANEL_WIDTH = 98;
    private static final int PANEL_RIGHT_MARGIN = 8;
    private static final int PANEL_TOP_MARGIN = 12;
    private static final int ROW_HEIGHT = 18;
    private static final int ROW_GAP = 3;
    private static final int ICON_SIZE = 12;

    private static final int PANEL_BG = 0x9910141A;
    private static final int PANEL_BORDER = 0x664A5C6E;
    private static final int BAR_BG = 0xFF1F2630;
    private static final int TEXT_DIM = 0xFF9AA6B2;

    private static final Map<ResourceLocation, Boolean> TEXTURE_EXISTS_CACHE = new ConcurrentHashMap<>();

    private ExpansionHudOverlay() {
    }

    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(LAYER_ID, ExpansionHudOverlay::render);
    }

    public static void clearCache() {
        TEXTURE_EXISTS_CACHE.clear();
    }

    private static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) {
            return;
        }

        int screenWidth = mc.getWindow().getGuiScaledWidth();

        ExpansionPlayerState state = ExpansionAttachments.get(mc.player);
        long gameTime = mc.level.getGameTime();

        int x = screenWidth - PANEL_WIDTH - PANEL_RIGHT_MARGIN;
        int y = PANEL_TOP_MARGIN;

        float overheat = state.getOverheat();
        if (overheat > 0.1F || state.isOverheatLockedOut()) {
            drawOverheatRow(graphics, mc, x, y, overheat, state.isOverheatLockedOut());
            y += ROW_HEIGHT + ROW_GAP;
        }

        int pneuActive = state.getPneumaticActiveTicks();
        int pneuCooldown = state.getCooldown(ExpansionAbility.PNEUMATIC_BOOST);
        if (pneuActive > 0) {
            drawStatusRow(graphics, mc, x, y, TEX_PNEUMATIC, "PB",
                    Component.translatable("hud.createcybernetics.pneumatic").getString(),
                    formatSeconds(pneuActive), 0xFF38E8FF, 0xFF103038, false);
            y += ROW_HEIGHT + ROW_GAP;
        } else if (pneuCooldown > 0) {
            drawStatusRow(graphics, mc, x, y, TEX_PNEUMATIC, "PB",
                    Component.translatable("hud.createcybernetics.pneumatic").getString(),
                    formatSeconds(pneuCooldown), 0xFF6A7885, 0xFF1A2028, true);
            y += ROW_HEIGHT + ROW_GAP;
        }

        int sonarRemaining = Math.max(
                state.getSonarActiveTicks(),
                ExpansionClientNetworkState.isSonarActive(gameTime)
                        ? (int) Math.max(0L, ExpansionClientNetworkState.getSonarExpireGameTime() - gameTime)
                        : 0
        );
        int sonarCooldown = state.getCooldown(ExpansionAbility.MINERAL_SONAR);
        if (sonarRemaining > 0) {
            drawStatusRow(graphics, mc, x, y, TEX_SONAR, "SN",
                    Component.translatable("hud.createcybernetics.sonar").getString(),
                    formatSeconds(sonarRemaining), 0xFF33FFD6, 0xFF10332C, false);
            y += ROW_HEIGHT + ROW_GAP;
        } else if (sonarCooldown > 0) {
            drawStatusRow(graphics, mc, x, y, TEX_SONAR, "SN",
                    Component.translatable("hud.createcybernetics.sonar").getString(),
                    formatSeconds(sonarCooldown), 0xFF6A7885, 0xFF1A2028, true);
            y += ROW_HEIGHT + ROW_GAP;
        }

        if (state.isThermalVisionActive()) {
            drawStatusRow(graphics, mc, x, y, TEX_THERMAL, "TH",
                    Component.translatable("hud.createcybernetics.thermal").getString(),
                    "ON", 0xFFFF8C24, 0xFF382010, false);
            y += ROW_HEIGHT + ROW_GAP;
        }

        // Heavy Chrome warning banners (shown only when a corresponding status flag is active).
        int rightEdge = screenWidth - PANEL_RIGHT_MARGIN;
        if (state.isBrainFilterOffline()) {
            y = drawWarningRow(graphics, mc, rightEdge, y, screenWidth,
                    Component.translatable("hud.createcybernetics.warning.brain_filter_offline").getString(),
                    0xFFFF4030, 0xFFFFC0B0);
        }
        if (state.isHydraulicOffline()) {
            y = drawWarningRow(graphics, mc, rightEdge, y, screenWidth,
                    Component.translatable("hud.createcybernetics.warning.hydraulic_offline").getString(),
                    0xFFFF4030, 0xFFFFC0B0);
        }
        if (state.isHydraulicBlockedBySkin()) {
            drawWarningRow(graphics, mc, rightEdge, y, screenWidth,
                    Component.translatable("hud.createcybernetics.warning.skin_blocked").getString(),
                    0xFFFF9A24, 0xFFFFDFB0);
        }
    }

    private static void drawOverheatRow(GuiGraphics graphics, Minecraft mc, int x, int y, float overheat, boolean lockedOut) {
        float maxHeat = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.OVERHEAT.maxOverheat.get().floatValue()
                : 100.0F;
        float damageThreshold = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.OVERHEAT.overheatDamageThreshold.get().floatValue()
                : 85.0F;

        float safeMax = Math.max(1.0F, maxHeat);
        float fraction = Mth.clamp(overheat / safeMax, 0.0F, 1.0F);
        boolean aboveDamage = overheat >= damageThreshold;

        float pulse = lockedOut
                ? 0.5F + 0.5F * Mth.sin((System.currentTimeMillis() % 1000L) * 0.012566371F)
                : 0.0F;

        int borderColor = lockedOut
                ? lerpArgb(0xFFFF2A2A, 0xFFFFFFFF, pulse)
                : (aboveDamage ? 0xFFFF4030 : PANEL_BORDER);

        graphics.fill(x, y, x + PANEL_WIDTH, y + ROW_HEIGHT, PANEL_BG);
        drawBorder(graphics, x, y, PANEL_WIDTH, ROW_HEIGHT, borderColor);

        int iconX = x + 3;
        int iconY = y + (ROW_HEIGHT - ICON_SIZE) / 2;
        drawIconOrFallback(graphics, mc, TEX_OVERHEAT, iconX, iconY, ICON_SIZE, 0xFF381810, 0xFFFF7A18, "HT", false);

        int barX = iconX + ICON_SIZE + 4;
        int barW = PANEL_WIDTH - (barX - x) - 27;
        int barY = y + 6;
        int barH = 6;

        graphics.fill(barX, barY, barX + barW, barY + barH, BAR_BG);
        int fillW = Mth.clamp(Math.round(barW * fraction), 0, barW);
        int barColor;
        if (lockedOut) {
            barColor = lerpArgb(0xFFFF2020, 0xFFFFB040, pulse);
        } else if (aboveDamage) {
            barColor = 0xFFFF3030;
        } else if (fraction >= 0.6F) {
            barColor = 0xFFFF7A18;
        } else {
            barColor = 0xFFE6A23C;
        }
        if (fillW > 0) {
            graphics.fill(barX, barY, barX + fillW, barY + barH, barColor);
        }

        String pctText = Math.round(fraction * 100.0F) + "%";
        int pctColor = lockedOut ? borderColor : (aboveDamage ? 0xFFFF5555 : 0xFFFFD08A);
        int textX = x + PANEL_WIDTH - mc.font.width(pctText) - 3;
        int textY = y + (ROW_HEIGHT - mc.font.lineHeight) / 2 + 1;
        graphics.drawString(mc.font, pctText, textX, textY, pctColor, true);
    }

    private static void drawStatusRow(
            GuiGraphics graphics,
            Minecraft mc,
            int x,
            int y,
            ResourceLocation texture,
            String fallbackTag,
            String label,
            String value,
            int accentColor,
            int fallbackBgColor,
            boolean dimmed
    ) {
        graphics.fill(x, y, x + PANEL_WIDTH, y + ROW_HEIGHT, PANEL_BG);
        drawBorder(graphics, x, y, PANEL_WIDTH, ROW_HEIGHT, dimmed ? PANEL_BORDER : withAlpha(accentColor, 0xAA));

        int iconX = x + 3;
        int iconY = y + (ROW_HEIGHT - ICON_SIZE) / 2;
        drawIconOrFallback(graphics, mc, texture, iconX, iconY, ICON_SIZE, fallbackBgColor, accentColor, fallbackTag, dimmed);

        int textY = y + (ROW_HEIGHT - mc.font.lineHeight) / 2 + 1;
        int labelX = iconX + ICON_SIZE + 4;
        int valueW = mc.font.width(value);
        int valueX = x + PANEL_WIDTH - valueW - 4;
        int maxLabelW = Math.max(8, valueX - labelX - 3);
        String clippedLabel = mc.font.plainSubstrByWidth(label, maxLabelW);
        graphics.drawString(mc.font, clippedLabel, labelX, textY, dimmed ? TEXT_DIM : accentColor, true);

        graphics.drawString(mc.font, value, valueX, textY, dimmed ? TEXT_DIM : 0xFFFFFFFF, true);
    }

    private static void drawIconOrFallback(
            GuiGraphics graphics,
            Minecraft mc,
            ResourceLocation texture,
            int x,
            int y,
            int size,
            int fallbackBgColor,
            int accentColor,
            String shortTag,
            boolean dimmed
    ) {
        if (textureExists(mc, texture)) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            try {
                if (dimmed) {
                    RenderSystem.setShaderColor(0.65F, 0.65F, 0.65F, 0.65F);
                }
                graphics.blit(texture, x, y, 0.0F, 0.0F, size, size, size, size);
            } finally {
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
            return;
        }

        int bg = dimmed ? 0xCC1A1F26 : withAlpha(fallbackBgColor, 0xE6);
        int border = dimmed ? 0xFF4A5560 : withAlpha(accentColor, 0xFF);
        int topStrip = dimmed ? 0xFF39434D : withAlpha(accentColor, 0x88);
        graphics.fill(x, y, x + size, y + size, bg);
        graphics.fill(x + 1, y + 1, x + size - 1, y + 2, topStrip);
        drawBorder(graphics, x, y, size, size, border);

        String compact = shortTag.length() > 2 ? shortTag.substring(0, 2) : shortTag;
        float scale = 0.55F;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(x + size * 0.5F, y + size * 0.5F + 0.5F, 0.0F);
            pose.scale(scale, scale, 1.0F);
            int tw = mc.font.width(compact);
            int th = mc.font.lineHeight;
            graphics.drawString(mc.font, compact, -tw / 2, -th / 2 + 1, dimmed ? TEXT_DIM : accentColor, false);
        } finally {
            pose.popPose();
        }
    }

    private static int drawWarningRow(
            GuiGraphics graphics,
            Minecraft mc,
            int rightEdge,
            int y,
            int screenWidth,
            String message,
            int accentColor,
            int textColor
    ) {
        int maxAllowedWidth = Math.max(60, screenWidth - PANEL_RIGHT_MARGIN * 2);
        int textBudget = Math.max(40, maxAllowedWidth - 12);
        String clipped = mc.font.plainSubstrByWidth(message, textBudget);
        int width = Math.min(maxAllowedWidth, Math.max(PANEL_WIDTH, mc.font.width(clipped) + 12));
        int x = rightEdge - width;
        int height = 14;

        graphics.fill(x, y, x + width, y + height, 0xC8161214);
        drawBorder(graphics, x, y, width, height, 0x885C3A28);
        graphics.fill(x, y, x + 2, y + height, accentColor);

        int textY = y + (height - mc.font.lineHeight) / 2 + 1;
        graphics.drawString(mc.font, clipped, x + 6, textY, textColor, true);
        return y + height + ROW_GAP;
    }

    private static boolean textureExists(Minecraft mc, ResourceLocation rl) {
        return TEXTURE_EXISTS_CACHE.computeIfAbsent(
                rl,
                id -> mc.getResourceManager().getResource(id).isPresent()
        );
    }

    private static void drawBorder(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y + 1, x + 1, y + height - 1, color);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    private static String formatSeconds(int ticks) {
        return String.format(Locale.ROOT, "%.1fs", Math.max(0, ticks) / 20.0F);
    }

    private static int withAlpha(int rgbOrArgb, int alpha) {
        return ((alpha & 0xFF) << 24) | (rgbOrArgb & 0x00FFFFFF);
    }

    private static int lerpArgb(int colorA, int colorB, float t) {
        float clamped = Mth.clamp(t, 0.0F, 1.0F);
        int a = Math.round(Mth.lerp(clamped, (colorA >>> 24) & 0xFF, (colorB >>> 24) & 0xFF));
        int r = Math.round(Mth.lerp(clamped, (colorA >>> 16) & 0xFF, (colorB >>> 16) & 0xFF));
        int g = Math.round(Mth.lerp(clamped, (colorA >>> 8) & 0xFF, (colorB >>> 8) & 0xFF));
        int b = Math.round(Mth.lerp(clamped, colorA & 0xFF, colorB & 0xFF));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}

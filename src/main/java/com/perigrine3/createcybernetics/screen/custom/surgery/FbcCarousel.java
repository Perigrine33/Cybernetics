package com.perigrine3.createcybernetics.screen.custom.surgery;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile.FullBorgModel;
import com.perigrine3.createcybernetics.event.custom.FullBorgHandler;
import com.perigrine3.createcybernetics.screen.custom.surgery.SurgeryPreview.ViewMode;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

public final class FbcCarousel {
    private static final ResourceLocation ARROW = ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID,
            "textures/gui/robosurgeon/robosurgeon_interface_backbutton.png");
    private static final FullBorgModel[] MODELS = Arrays.stream(FullBorgModel.values())
            .filter(model -> model != FullBorgModel.NONE).toArray(FullBorgModel[]::new);
    private static final ResourceLocation[] WIDE = suitTextures("_wide.png");
    private static final ResourceLocation[] SLIM = suitTextures("_slim.png");
    private static final int STEP_MS = 280;
    private static final int BLUE = 0xFF23D9FF;
    private static final Rect NAV = new Rect(4, 117, 20, 10);
    private static final Rect PREVIOUS = new Rect(30, 96, 20, 10);
    private static final Rect NEXT = new Rect(126, 96, 20, 10);
    private static final Rect SELECT = new Rect(59, 111, 58, 15);

    private record Rect(int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private PlayerModel<Player> mannequin;
    private final EnumSet<FullBorgModel> installedSets = EnumSet.noneOf(FullBorgModel.class);
    private PlayerCyberwareData cachedData;
    private int cachedVersion;
    private FullBorgModel tooltipModel;
    private final List<Component> missingTooltip = new ArrayList<>();
    private boolean slim;
    private int index;
    private int direction;
    private long started;
    private boolean dragging;
    private double lastX, lastY;
    private float yaw, pitch;

    private static ResourceLocation[] suitTextures(String suffix) {
        ResourceLocation[] textures = new ResourceLocation[MODELS.length];
        for (int i = 0; i < MODELS.length; i++) {
            // Gemini's synthetic skin keeps the patient's appearance.
            if (MODELS[i] == FullBorgModel.GEMINI) continue;
            textures[i] = ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID,
                    "textures/entity/fbcs/" + MODELS[i].name().toLowerCase(Locale.ROOT) + suffix);
        }
        return textures;
    }

    public void renderNavigation(GuiGraphics gui, Font font, ViewMode view, int left, int top, int mx, int my) {
        boolean hover = NAV.contains(mx - left, my - top);
        gui.pose().pushPose();
        gui.pose().translate(left, top, 300);
        if (view == ViewMode.FULL_BODY) {
            button(gui, font, NAV, Component.translatable("gui.createcybernetics.fbcs"), hover, true);
        } else {
            arrow(gui, NAV, false, hover ? 1f : 0.35f);
        }
        gui.pose().popPose();
    }

    public ViewMode navigate(ViewMode view, Player patient, double x, double y) {
        if (!NAV.contains(x, y)) return view;
        clickSound();
        dragging = false;
        if (view != ViewMode.FULL_BODY) return view.parent;
        FullBorgModel selected = patient.getData(ModAttachments.CYBERWARE).getSelectedFbc();
        index = Math.max(0, Arrays.asList(MODELS).indexOf(selected));
        direction = 0;
        yaw = pitch = 0;
        return ViewMode.FBC;
    }

    public boolean click(Player patient, int containerId, double x, double y, int button) {
        if (x < 2 || x >= 174 || y < 2 || y >= 130) return false;
        if (button != 0 || direction != 0) return true;
        if (PREVIOUS.contains(x, y) || NEXT.contains(x, y)) {
            direction = PREVIOUS.contains(x, y) ? -1 : 1;
            started = Util.getMillis();
            yaw = pitch = 0;
            clickSound();
        } else if (SELECT.contains(x, y)) {
            var gameMode = Minecraft.getInstance().gameMode;
            var data = patient.getData(ModAttachments.CYBERWARE);
            if (gameMode != null && data.getSelectedFbc() != MODELS[index] && FullBorgHandler.hasSet(data, MODELS[index])) {
                gameMode.handleInventoryButtonClick(containerId, MODELS[index].ordinal());
                clickSound();
            }
        } else if (y < 95) {
            dragging = true;
            lastX = x;
            lastY = y;
        }
        return true;
    }

    public void endDrag() {
        dragging = false;
    }

    private void refreshInstalledSets(PlayerCyberwareData data) {
        if (cachedData == data && cachedVersion == data.getLoadoutVersion()) return;
        installedSets.clear();
        tooltipModel = null;
        for (FullBorgModel model : MODELS) {
            if (FullBorgHandler.hasSet(data, model)) installedSets.add(model);
        }
        cachedData = data;
        cachedVersion = data.getLoadoutVersion();
    }

    private static void clickSound() {
        var player = Minecraft.getInstance().player;
        if (player != null) player.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 1f, 1f);
    }

    public void render(GuiGraphics gui, Player patient, int left, int top, int mouseX, int mouseY) {
        int x = mouseX - left, y = mouseY - top;
        if (dragging) {
            yaw += (float) (x - lastX) * 3f;
            pitch = Mth.clamp(pitch + (float) (y - lastY) * 2f, -40f, 40f);
            lastX = x;
            lastY = y;
        }
        float progress = Mth.clamp((Util.getMillis() - started) / (float) STEP_MS, 0f, 1f);
        if (direction != 0 && progress >= 1f) {
            index = Math.floorMod(index + direction, MODELS.length);
            direction = 0;
        }
        float position = index + direction * progress * progress * (3f - 2f * progress);
        FullBorgModel focused = MODELS[Math.floorMod(Math.round(position), MODELS.length)];
        var data = patient.getData(ModAttachments.CYBERWARE);
        refreshInstalledSets(data);
        boolean installed = installedSets.contains(focused);
        boolean selected = data.getSelectedFbc() == focused;
        Font font = Minecraft.getInstance().font;

        gui.pose().pushPose();
        gui.pose().translate(left, top, 0);
        if (patient instanceof AbstractClientPlayer client) renderRing(gui, client.getSkin(), position, focused);
        gui.drawCenteredString(font, focused.name(), 88, 97, BLUE);
        arrow(gui, PREVIOUS, false, PREVIOUS.contains(x, y) ? 1f : 0.8f);
        arrow(gui, NEXT, true, NEXT.contains(x, y) ? 1f : 0.8f);
        button(gui, font, SELECT, Component.translatable(selected ? "gui.createcybernetics.fbc.selected"
                : "gui.createcybernetics.fbc.select"), !selected && SELECT.contains(x, y), installed && direction == 0);
        gui.pose().popPose();
        if (direction == 0 && !installed && SELECT.contains(x, y)) {
            gui.renderComponentTooltip(font, missingTooltip(data, focused), mouseX, mouseY);
        }
    }

    private List<Component> missingTooltip(PlayerCyberwareData data, FullBorgModel model) {
        if (tooltipModel == model) return missingTooltip;
        tooltipModel = model;
        missingTooltip.clear();
        missingTooltip.add(Component.translatable("gui.createcybernetics.fbc.missing").withStyle(ChatFormatting.RED));
        var missing = FullBorgHandler.missingImplants(data, model);
        if (!missing.isEmpty()) {
            missingTooltip.add(Component.translatable("gui.createcybernetics.fbc.missing_implants").withStyle(ChatFormatting.RED));
            for (var implant : missing) {
                var line = Component.literal("- ").append(implant.item().getDescription());
                if (implant.count() > 1) line.append(" (" + implant.count() + "x)");
                missingTooltip.add(line.withStyle(ChatFormatting.RED));
            }
        }
        return missingTooltip;
    }

    private void renderRing(GuiGraphics gui, PlayerSkin skin, float position, FullBorgModel focused) {
        boolean narrow = skin.model() == PlayerSkin.Model.SLIM;
        if (mannequin == null || slim != narrow) {
            slim = narrow;
            var layer = slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER;
            mannequin = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(layer), slim);
            mannequin.young = false;
            mannequin.leftArm.zRot = -0.09f;
            mannequin.rightArm.zRot = 0.09f;
            mannequin.leftSleeve.copyFrom(mannequin.leftArm);
            mannequin.rightSleeve.copyFrom(mannequin.rightArm);
        }

        gui.flush();
        Lighting.setupForEntityInInventory();
        try {
            for (int i = 0; i < MODELS.length; i++) {
                float angle = (i - position) * Mth.TWO_PI / MODELS.length;
                float depth = (1f + Mth.cos(angle)) * 0.5f;
                float focus = (float) Math.pow(depth, 22);
                float scale = 9f + 6f * depth + 20f * focus;
                float x = 88f + 72f * Mth.sin(angle);
                float feet = 34f + 56f * depth;
                int light = (int) (78 + 82 * depth + 95 * focus);
                int tint = 0xFF000000 | light * 0x010101;

                // Project the circle onto the panel, keeping the nearest suit in front in the depth buffer.
                var pose = gui.pose();
                pose.pushPose();
                pose.translate(x, feet - scale * 0.96f, 35f + 150f * depth);
                pose.scale(scale, scale, -scale);
                pose.mulPose(Axis.XP.rotationDegrees(pitch * focus));
                pose.mulPose(Axis.YP.rotationDegrees(30f * Mth.sin(angle) - yaw * focus));
                pose.translate(0f, -0.54f, 0f);
                ResourceLocation suit = slim ? SLIM[i] : WIDE[i];
                mannequin.hat.visible = mannequin.jacket.visible = suit == null;
                mannequin.leftSleeve.visible = mannequin.rightSleeve.visible = suit == null;
                mannequin.leftPants.visible = mannequin.rightPants.visible = suit == null;
                renderLayer(gui, skin.texture(), tint);
                if (suit != null) {
                    mannequin.setAllVisible(true);
                    renderLayer(gui, suit, tint);
                }
                pose.popPose();
                if (MODELS[i] != focused && installedSets.contains(MODELS[i])) {
                    // The standing mannequin is two model units tall, plus the outer skin layer.
                    drawSetMarker(gui, Math.round(x), Mth.floor(feet - 2.04f * scale) - 2);
                }
            }
            gui.flush();
        } finally {
            Lighting.setupFor3DItems();
        }
    }

    private static void drawSetMarker(GuiGraphics gui, int x, int tipY) {
        for (int row = 0; row < 4; row++) {
            int y = tipY - row;
            gui.fill(x - row - 1, y, x + row + 2, y + 1, 230, 0xFF063587);
            gui.fill(x - row, y, x + row + 1, y + 1, 231, BLUE);
        }
    }

    private void renderLayer(GuiGraphics gui, ResourceLocation texture, int tint) {
        mannequin.renderToBuffer(gui.pose(), gui.bufferSource().getBuffer(RenderType.entityCutoutNoCull(texture)),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tint);
    }

    private static void arrow(GuiGraphics gui, Rect rect, boolean mirror, float alpha) {
        RenderSystem.enableBlend();
        gui.setColor(1f, 1f, 1f, alpha);
        gui.blit(ARROW, rect.x, rect.y, rect.w, rect.h, mirror ? rect.w : 0f, 0f,
                mirror ? -rect.w : rect.w, rect.h, rect.w, rect.h);
        gui.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    private static void button(GuiGraphics gui, Font font, Rect rect, Component label, boolean hover, boolean enabled) {
        int color = !enabled ? 0xFF93999D : hover ? 0xFFFFFFFF : BLUE;
        gui.fill(rect.x, rect.y, rect.x + rect.w, rect.y + rect.h,
                !enabled ? 0xFF353D43 : hover ? 0xFF036091 : 0xFF083447);
        gui.renderOutline(rect.x, rect.y, rect.w, rect.h, color);
        float scale = Math.min(1f, (rect.w - 4f) / font.width(label));
        gui.pose().pushPose();
        gui.pose().translate(rect.x + rect.w / 2f, rect.y + (rect.h - 8f * scale) / 2f, 0);
        gui.pose().scale(scale, scale, 1);
        gui.drawString(font, label, -font.width(label) / 2, 0, color, false);
        gui.pose().popPose();
    }
}

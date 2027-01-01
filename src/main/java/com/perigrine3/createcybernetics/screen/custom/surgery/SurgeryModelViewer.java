package com.perigrine3.createcybernetics.screen.custom.surgery;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.perigrine3.createcybernetics.client.render.RobosurgeonPreviewOverlayContext;
import com.perigrine3.createcybernetics.client.skin.SkinModifierManager;
import com.perigrine3.createcybernetics.client.skin.SkinOverlayModelRenderer;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.screen.custom.surgery.SurgeryPreview.ViewMode;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.Supplier;

public final class SurgeryModelViewer {
    // PlayerRenderer applies this additional scale after the entity's scale attribute.
    private static final float PLAYER_SCALE = 0.9375f;
    private static final float FULL_SCALE = ViewMode.FULL_BODY.baseScale * PLAYER_SCALE;
    private static final int ZOOM_MS = 680;
    private static final float FRICTION = 0.92f;
    private static final float MAX_TILT_DEG = 28f;
    private final Skeleton skeleton = new Skeleton(EntityType.SKELETON, Minecraft.getInstance().level);
    private final SurgeryDissolve dissolve = new SurgeryDissolve();
    private PlayerModel<Skeleton> overlayModel;
    private boolean slimOverlays;
    private final ItemStack[] layers = {
            new ItemStack(ModItems.BODYPART_SKIN.get()), new ItemStack(ModItems.BODYPART_MUSCLE.get()), new ItemStack(Items.BONE)
    };

    private float rotation = 180f;
    private float spinVelocity;
    private float tiltX;
    private float tiltVelocity;
    private boolean dragging;
    private int lastMouseX;
    private int lastMouseY;
    private boolean hasLastMouseY;
    private boolean autoRotateEnabled = true;
    private long lastFrame;
    private ViewMode detailView = ViewMode.FULL_BODY;
    private long openedAt;
    private long zoomMillis;

    public SurgeryModelViewer() {
        skeleton.yBodyRot = skeleton.yBodyRotO = 180f;
        skeleton.yHeadRot = skeleton.yHeadRotO = 180f;
        skeleton.setYRot(180f);
        skeleton.yRotO = 180f;
    }

    public boolean isAutoRotateEnabled() {
        return autoRotateEnabled;
    }

    public void setAutoRotateEnabled(boolean enabled) {
        autoRotateEnabled = enabled;
        if (!enabled) spinVelocity = 0;
    }

    public void beginDrag(double mouseX) {
        dragging = true;
        lastMouseX = (int) mouseX;
        hasLastMouseY = false;
    }

    public void beginDrag(double mouseX, double mouseY) {
        dragging = true;
        lastMouseX = (int) mouseX;
        lastMouseY = (int) mouseY;
        hasLastMouseY = true;
    }

    public void endDrag() {
        dragging = false;
        hasLastMouseY = false;
    }

    public void triggerZoomReset() {
        openedAt = 0;
        lastFrame = 0;
        tiltX = 0f;
        tiltVelocity = 0f;
        spinVelocity = autoRotateEnabled ? 2f : 0f;
    }

    public Quaternionf getSpinQuaternion() {
        return new Quaternionf()
                .rotateX((float) Math.toRadians(180f + tiltX))
                .rotateY(rotation * Mth.DEG_TO_RAD);
    }

    private void updateRotation(int mouseX, int mouseY, boolean allowTilt) {
        if (dragging) {
            spinVelocity = (mouseX - lastMouseX) * 1.2f;
            rotation += spinVelocity;
            lastMouseX = mouseX;

            if (allowTilt) {
                if (hasLastMouseY) {
                    tiltVelocity = (mouseY - lastMouseY) * 0.6f;
                    tiltX = Mth.clamp(tiltX + tiltVelocity, -MAX_TILT_DEG, MAX_TILT_DEG);
                }
                lastMouseY = mouseY;
                hasLastMouseY = true;
            }
            return;
        }

        if (Math.abs(tiltVelocity) >= 0.05f) {
            tiltVelocity *= FRICTION;
            tiltX = Mth.clamp(tiltX + tiltVelocity, -MAX_TILT_DEG, MAX_TILT_DEG);
        } else {
            tiltVelocity = 0f;
        }

        spinVelocity *= FRICTION;
        if (!autoRotateEnabled) {
            if (Math.abs(spinVelocity) < 0.1f) spinVelocity = 0f;
            return;
        }

        rotation += spinVelocity;
        if (Math.abs(spinVelocity) < 0.1f) rotation += 0.3f;
    }

    public record Projection(float x, float y, float scale, Quaternionf spin) {}

    public Projection render(GuiGraphics gui, int x, int y, int mouseX, ViewMode requestedView, Player player,
                             Supplier<List<RobosurgeonPreviewOverlayContext.Entry>> boneOverlays) {
        return render(gui, x, y, mouseX, lastMouseY, requestedView, player, boneOverlays, false);
    }

    public Projection render(GuiGraphics gui, int x, int y, int mouseX, int mouseY, ViewMode requestedView, Player player,
                             Supplier<List<RobosurgeonPreviewOverlayContext.Entry>> boneOverlays) {
        return render(gui, x, y, mouseX, mouseY, requestedView, player, boneOverlays, true);
    }

    private Projection render(GuiGraphics gui, int x, int y, int mouseX, int mouseY, ViewMode requestedView, Player player,
                              Supplier<List<RobosurgeonPreviewOverlayContext.Entry>> boneOverlays, boolean allowTilt) {
        long now = Util.getMillis();
        if (lastFrame == 0) {
            openedAt = lastFrame = now;
            if (autoRotateEnabled) spinVelocity = 2f;
        }
        long delta = now - lastFrame;
        lastFrame = now;
        // Keep the outgoing detail's camera and overlays until the reverse sweep finishes.
        if (requestedView == ViewMode.FULL_BODY) {
            zoomMillis = Math.max(0, zoomMillis - delta);
            if (zoomMillis == 0) detailView = ViewMode.FULL_BODY;
        } else {
            detailView = requestedView;
            zoomMillis = Math.min(ZOOM_MS, zoomMillis + delta);
        }
        ViewMode view = detailView;
        if (view != ViewMode.SKIN) updateRotation(mouseX, mouseY, allowTilt);
        Quaternionf spin = getSpinQuaternion();
        float introScale = Mth.lerp(smooth((now - openedAt) / 320f), 0.4f, 1f);
        int top = y - SurgeryPreview.MODEL_Y + SurgeryPreview.PANEL_TOP;
        int screenW = gui.guiWidth();
        int screenH = gui.guiHeight();
        if (view == ViewMode.FULL_BODY) {
            dissolve.close();
            Projection pose = new Projection(x, y + (1 - introScale) * 20, FULL_SCALE * introScale, spin);
            int sx1 = Mth.clamp(x - 78, 0, screenW);
            int sy1 = Mth.clamp(top, 0, screenH);
            int sx2 = Mth.clamp(x + 72, sx1, screenW);
            int sy2 = Mth.clamp(y + 75, sy1, screenH);
            if (sx2 <= sx1 || sy2 <= sy1) return pose;
            gui.enableScissor(sx1, sy1, sx2, sy2);
            try {
                renderPlayer(gui, player, pose);
                renderLayerIcon(gui, x, y, now);
            } finally {
                gui.disableScissor();
            }
            return pose;
        }

        float progress = (float) zoomMillis / ZOOM_MS;
        float zoom = smooth(progress);
        float scale = Mth.lerp(zoom, FULL_SCALE * introScale, view.baseScale);
        float feet = y + Mth.lerp(zoom, (1f - introScale) * 20, view.verticalOffset);
        float offsetX = switch (view) {
            case LARM -> -40f;
            case RARM -> 40f;
            default -> 0f;
        };
        Projection pose = new Projection(x + offsetX * zoom, feet, scale, spin);
        int left = x - 85;
        if (progress < 1f) {
            Runnable from = () -> renderPlayer(gui, player, pose);
            Runnable to = () -> renderDetail(gui, x, y, view, pose, player, boneOverlays, zoom);
            float sweep = progress;
            if (view != ViewMode.SKIN) {
                // Keep the zoom continuous while reusing the two capture targets for each sweep.
                Runnable muscleLayer = () -> renderPatientLayers(gui, player, pose, false);
                if (progress < 0.5f) {
                    to = muscleLayer;
                    sweep = progress * 2f;
                } else {
                    from = muscleLayer;
                    sweep = progress * 2f - 1f;
                }
            }
            if (dissolve.render(gui, left, top, sweep, from, to)) return null;
        }

        dissolve.close();
        int sx1 = Mth.clamp(left, 0, screenW);
        int sy1 = Mth.clamp(top, 0, screenH);
        int sx2 = Mth.clamp(left + SurgeryDissolve.WIDTH, sx1, screenW);
        int sy2 = Mth.clamp(top + SurgeryDissolve.HEIGHT, sy1, screenH);
        if (sx2 <= sx1 || sy2 <= sy1) return pose;
        gui.enableScissor(sx1, sy1, sx2, sy2);
        try {
            renderDetail(gui, x, y, view, pose, player, boneOverlays, 1f);
        } finally {
            gui.disableScissor();
        }
        return pose;
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static void renderPlayer(GuiGraphics gui, Player player, Projection pose) {
        if (player == null) return;
        Pose oldPose = player.getPose();
        float b1 = player.yBodyRot, b2 = player.yBodyRotO;
        float h1 = player.yHeadRot, h2 = player.yHeadRotO;
        float yaw = player.getYRot(), yawO = player.yRotO;
        float pitch = player.getXRot(), pitchO = player.xRotO;
        try {
            player.setPose(Pose.STANDING);
            player.yBodyRot = player.yBodyRotO = 180f;
            player.yHeadRot = player.yHeadRotO = 180f;
            player.setYRot(180f);
            player.yRotO = 180f;
            player.setXRot(0f);
            player.xRotO = 0f;
            float entityScale = player.getScale();
            if (!Float.isFinite(entityScale) || entityScale <= 0) entityScale = 1f;
            float renderScale = pose.scale / (entityScale * PLAYER_SCALE);
            InventoryScreen.renderEntityInInventory(gui, pose.x, pose.y, renderScale, new Vector3f(), pose.spin, null, player);
        } finally {
            player.setPose(oldPose);
            player.yBodyRot = b1; player.yBodyRotO = b2;
            player.yHeadRot = h1; player.yHeadRotO = h2;
            player.setYRot(yaw); player.yRotO = yawO;
            player.setXRot(pitch); player.xRotO = pitchO;
        }
    }

    private void renderPatientLayers(GuiGraphics gui, Player player, Projection pose, boolean headOnly) {
        AbstractClientPlayer patient = player instanceof AbstractClientPlayer client ? client : null;
        var state = SkinModifierManager.getSurgeryPreviewState(patient, headOnly);
        if (!state.hasModifiers() && !state.hasHighlights()) return;
        PlayerSkin.Model modelType = patient == null ? PlayerSkin.Model.WIDE : patient.getSkin().model();
        boolean slim = modelType == PlayerSkin.Model.SLIM;
        if (overlayModel == null || slimOverlays != slim) {
            var layer = slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER;
            overlayModel = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(layer), slim);
            overlayModel.young = false;
            slimOverlays = slim;
        }

        var stack = gui.pose();
        stack.pushPose();
        Lighting.setupForEntityInInventory();
        try {
            // Match InventoryScreen and LivingEntityRenderer's feet-relative transform.
            stack.translate(pose.x, pose.y, 50f);
            stack.scale(pose.scale, pose.scale, -pose.scale);
            stack.mulPose(pose.spin);
            stack.scale(-1f, -1f, 1f);
            stack.translate(0f, -1.501f, 0f);
            overlayModel.setAllVisible(!headOnly);
            if (headOnly) {
                overlayModel.head.visible = overlayModel.hat.visible = true;
                // Keep the implant textures just outside the skull as it rotates.
                stack.scale(1.01f, 1.01f, 1.01f);
            }
            overlayModel.setupAnim(skeleton, 0f, 0f, 1f, 0f, 0f);
            SkinOverlayModelRenderer.renderLayers(overlayModel, modelType, state, stack, gui.bufferSource(),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            gui.flush();
        } finally {
            stack.popPose();
            Lighting.setupFor3DItems();
        }
    }

    private void renderLayerIcon(GuiGraphics gui, int x, int y, long now) {
        gui.pose().pushPose();
        gui.pose().translate(x + 43, y - 57, 100f);
        gui.pose().scale(1.75f, 1.75f, 1f);
        gui.renderItem(layers[(int) ((now / 350) % layers.length)], 0, 0);
        gui.pose().popPose();
    }

    private void renderDetail(GuiGraphics gui, int x, int y, ViewMode view, Projection pose, Player player,
                              Supplier<List<RobosurgeonPreviewOverlayContext.Entry>> boneOverlays, float zoom) {
        if (view == ViewMode.SKIN) {
            gui.pose().pushPose();
            gui.pose().translate(x - 1, y - 78, 100f);
            float size = Mth.lerp(zoom, 0.6f, 1.5f);
            gui.pose().scale(size, size, 1f);
            for (int i = 0; i < layers.length; i++) gui.renderItem(layers[i], (i - 1) * 18 - 8, -8);
            gui.pose().popPose();
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RobosurgeonPreviewOverlayContext.begin(skeleton, boneOverlays.get());
        try {
            InventoryScreen.renderEntityInInventory(gui, pose.x, pose.y, pose.scale, new Vector3f(), pose.spin, null, skeleton);
        } finally {
            RobosurgeonPreviewOverlayContext.end();
            RenderSystem.disableBlend();
        }
        renderPatientLayers(gui, player, pose, true);
    }

    public void close() {
        dissolve.close();
    }
}

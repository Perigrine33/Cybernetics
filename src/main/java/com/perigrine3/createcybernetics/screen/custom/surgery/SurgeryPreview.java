package com.perigrine3.createcybernetics.screen.custom.surgery;

import com.mojang.blaze3d.systems.RenderSystem;
import com.perigrine3.createcybernetics.screen.custom.surgery.SurgeryModelViewer.Projection;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

import java.util.List;

public final class SurgeryPreview {
    public enum ViewMode {
        FULL_BODY(null, 45, 0),
        FBC(FULL_BODY),
        HEAD(FULL_BODY, 110, 150),
        TORSO(FULL_BODY, 135, 110),
        SKIN(FULL_BODY, 75, 0),
        LARM(FULL_BODY, 130, 110),
        RARM(FULL_BODY, 130, 110),
        LLEG(FULL_BODY, 130, 20),
        RLEG(FULL_BODY, 130, 20),
        BRAIN(HEAD), EYES(HEAD),
        HEART(TORSO), LUNGS(TORSO), ORGANS(TORSO);

        public final ViewMode parent;
        public final int baseScale;
        public final int verticalOffset;

        ViewMode(ViewMode parent, int scale, int offsetY) {
            this.parent = parent == null ? this : parent;
            this.baseScale = scale;
            this.verticalOffset = offsetY;
        }

        ViewMode(ViewMode parent) {
            this(parent, parent.baseScale, parent.verticalOffset);
        }
    }

    static final int PANEL_TOP = 3;
    public static final int MODEL_Y = 105;
    private static final int SIZE = 16;
    private static final int TYPE_DELAY = 4;
    private int typingTicks;
    private String animatedTitle = "";
    private final ResourceLocation icon;
    private boolean markersEnabled = true;
    private ViewMode projectedView;

    private final List<Marker> markers = List.of(
            // Model pixels from the feet, with positive depth toward the face.
            new Marker(ViewMode.HEAD, "head", 0, 28, 0),
            new Marker(ViewMode.TORSO, "torso", 0, 20, 0),
            new Marker(ViewMode.LARM, "larm", 6, 16, 0),
            new Marker(ViewMode.RARM, "rarm", -6, 16, 0),
            new Marker(ViewMode.LLEG, "lleg", 2, 6, 0),
            new Marker(ViewMode.RLEG, "rleg", -2, 6, 0),
            new Marker(ViewMode.SKIN, "skin", 0, 0, 0),
            new Marker(ViewMode.BRAIN, "brain", 0, 30.5f, -1),
            new Marker(ViewMode.EYES, "eyes", -2, 28, 4),
            new Marker(ViewMode.EYES, "eyes", 2, 28, 4),
            new Marker(ViewMode.HEART, "heart", 1, 21, 1.5f),
            new Marker(ViewMode.LUNGS, "lungs", -1, 19, 1),
            new Marker(ViewMode.ORGANS, "organs", 0, 15, 1.5f)
    );

    public SurgeryPreview(ResourceLocation icon) {
        this.icon = icon;
    }

    public void renderTitle(GuiGraphics gui, Font font, int centerX, int top, String title) {
        if (!title.startsWith(animatedTitle)) {
            animatedTitle = "";
            typingTicks = 0;
        }
        if (animatedTitle.length() < title.length() && ++typingTicks >= TYPE_DELAY) {
            typingTicks = 0;
            animatedTitle = title.substring(0, animatedTitle.length() + 1);
        }

        gui.pose().pushPose();
        gui.pose().translate(centerX, top + 6, 0);
        gui.pose().scale(0.75f, 0.75f, 1f);
        gui.drawString(font, animatedTitle, -font.width(animatedTitle) / 2, 0, 65318, false);
        gui.pose().popPose();
    }

    public boolean markersEnabled() {
        return markersEnabled;
    }

    public void setMarkersEnabled(boolean enabled) {
        markersEnabled = enabled;
        projectedView = null;
    }

    public void renderMarkers(GuiGraphics gui, int modelX, int modelY, int mouseX, int mouseY,
                              ViewMode view, Projection pose, Font font) {
        projectedView = null;
        if (!markersEnabled || pose == null) return;

        for (Marker marker : markers) {
            if (marker.target.parent == view) marker.project(modelX, modelY, pose);
        }

        projectedView = view;
        Marker hovered = markerAt(view, mouseX, mouseY);
        gui.pose().pushPose();
        gui.pose().translate(0, 0, 200);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (Marker marker : markers) {
            if (marker.target.parent != view) continue;
            gui.setColor(1f, 1f, 1f, hovered == marker ? 1f : marker.alpha);
            gui.blit(icon, marker.x, marker.y, 0, 0, SIZE, SIZE, SIZE, SIZE);
        }
        gui.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
        gui.pose().popPose();

        if (hovered != null) gui.renderTooltip(font, hovered.tooltip, mouseX, mouseY);
    }

    public ViewMode tryClick(ViewMode view, double mouseX, double mouseY) {
        Marker marker = markerAt(view, mouseX, mouseY);
        return marker == null ? null : marker.target;
    }

    private Marker markerAt(ViewMode view, double mouseX, double mouseY) {
        if (!markersEnabled || view != projectedView) return null;
        Marker nearest = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (Marker marker : markers) {
            if (marker.target.parent != view || mouseX < marker.x || mouseX >= marker.x + SIZE
                    || mouseY < marker.y || mouseY >= marker.y + SIZE) continue;
            double dx = mouseX - (marker.x + SIZE / 2);
            double dy = mouseY - (marker.y + SIZE / 2);
            double distance = dx * dx + dy * dy;
            if (distance < bestDistance || (distance == bestDistance && marker.depth > nearest.depth)) {
                nearest = marker;
                bestDistance = distance;
            }
        }
        return nearest;
    }

    private static final class Marker {
        final ViewMode target;
        final Component tooltip;
        final Vector3f anchor;
        final Vector3f projected = new Vector3f();
        int x, y;
        float depth;
        float alpha = 0.2f;

        Marker(ViewMode target, String key, float x, float y, float z) {
            this.target = target;
            this.tooltip = Component.translatable("gui.marker." + key);
            this.anchor = new Vector3f(x, y, z);
        }

        void project(int modelX, int modelY, Projection pose) {
            if (target == ViewMode.SKIN) {
                x = modelX + 57 - SIZE / 2;
                y = modelY - 43 - SIZE / 2;
                return;
            }

            pose.spin().transform(-anchor.x, anchor.y, -anchor.z, projected);
            float scale = pose.scale() / 16f;
            x = Math.round(pose.x() + projected.x * scale) - SIZE / 2;
            y = Math.round(pose.y() + projected.y * scale) - SIZE / 2;
            depth = -projected.z;
            float radius = Math.max(2f, (float) Math.hypot(anchor.x, anchor.z));
            alpha = 0.2f + 0.1f * depth / radius;
        }
    }
}

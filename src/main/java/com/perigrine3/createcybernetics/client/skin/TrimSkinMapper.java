package com.perigrine3.createcybernetics.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.perigrine3.createcybernetics.api.CyberwareSlot;

/** Converts the shared 64x32 humanoid armor UVs into independent 64x64 player skin parts. */
final class TrimSkinMapper {
    private TrimSkinMapper() {}

    static NativeImage map(CyberwareSlot slot, NativeImage outer, NativeImage leggings, boolean slim) {
        int width = Math.max(outer == null ? 0 : outer.getWidth(), leggings == null ? 0 : leggings.getWidth());
        int size = 64 * Math.clamp(width / 64, 1, 4);
        NativeImage skin = new NativeImage(size, size, true);
        boolean body = slot == CyberwareSlot.SKIN;
        if (body) {
            copy(outer, skin, 0, 0, 32, 16, 0, 0, 32, false);
            copy(leggings, skin, 16, 16, 24, 16, 16, 16, 24, false);
            copy(outer, skin, 16, 16, 24, 16, 16, 16, 24, false);
        }
        int armWidth = slim ? 3 : 4;
        if (body || slot == CyberwareSlot.RARM) {
            limb(outer, skin, 40, 40, 16, armWidth, false);
            if (!body) limb(outer, skin, 40, 40, 32, armWidth, false);
        }
        if (body || slot == CyberwareSlot.LARM) {
            limb(outer, skin, 40, 32, 48, armWidth, true);
            if (!body) limb(outer, skin, 40, 48, 48, armWidth, true);
        }
        if (body || slot == CyberwareSlot.RLEG) {
            leg(outer, leggings, skin, 0, 16, false);
            if (!body) leg(outer, leggings, skin, 0, 32, false);
        }
        if (body || slot == CyberwareSlot.LLEG) {
            leg(outer, leggings, skin, 16, 48, true);
            if (!body) leg(outer, leggings, skin, 0, 48, true);
        }
        return skin;
    }

    private static void leg(NativeImage outer, NativeImage leggings, NativeImage skin, int x, int y, boolean left) {
        limb(leggings, skin, 0, x, y, 4, left);
        limb(outer, skin, 0, x, y, 4, left);
    }

    private static void limb(NativeImage src, NativeImage dst, int u, int x, int y, int width, boolean left) {
        if (src == null) return;
        // Mirror each face and swap the sides. Slim arms only shrink across the arm, never in depth.
        copy(src, dst, u + 4, 16, 4, 4, x + 4, y, width, left);
        copy(src, dst, u + 8, 16, 4, 4, x + 4 + width, y, width, left);
        copy(src, dst, u + (left ? 8 : 0), 20, 4, 12, x, y + 4, 4, left);
        copy(src, dst, u + 4, 20, 4, 12, x + 4, y + 4, width, left);
        copy(src, dst, u + (left ? 0 : 8), 20, 4, 12, x + 4 + width, y + 4, 4, left);
        copy(src, dst, u + 12, 20, 4, 12, x + 8 + width, y + 4, width, left);
    }

    private static void copy(NativeImage src, NativeImage dst, int u, int v, int width, int height,
                             int x, int y, int targetWidth, boolean mirror) {
        if (src == null) return;
        int scale = dst.getWidth() / 64;
        int columns = targetWidth * scale;
        // Sample the first frame of animated trims. Armor frames are twice as wide as they are tall.
        int frameHeight = Math.min(src.getHeight(), src.getWidth() / 2);
        for (int row = 0; row < height * scale; row++) {
            int sy = (v * scale + row) * frameHeight / (32 * scale);
            for (int col = 0; col < columns; col++) {
                int offset = mirror ? columns - 1 - col : col;
                // Sample pixel centers so both edges of a four-pixel motif survive on slim arms.
                int sx = (int) ((u + (offset + 0.5) * width / columns) * src.getWidth() / 64);
                int pixel = src.getPixelRGBA(sx, sy);
                if ((pixel >>> 24) != 0) dst.setPixelRGBA(x * scale + col, y * scale + row, pixel);
            }
        }
    }
}

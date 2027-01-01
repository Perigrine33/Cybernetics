package com.perigrine3.createcybernetics.entity.client.renderers;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.perigrine3.createcybernetics.client.skin.SkinRenderTypes;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;

final class CyberspaceEnemyTint {
    private CyberspaceEnemyTint() {
    }

    // Accent samples from the opaque pixels of each skin. WTHR retains its black texture.
    private static int accent(ResourceLocation texture) {
        return switch (texture.getPath()) {
            case "textures/entity/s810.png" -> 0xEC0101;
            case "textures/entity/wyrm.png" -> 0xFE8200;
            case "textures/entity/k1ng.png" -> 0xF9D500;
            case "textures/entity/zbmb.png" -> 0x1EF900;
            case "textures/entity/srphim.png" -> 0x0084FC;
            case "textures/entity/spdr.png" -> 0xF400FA;
            case "textures/entity/hellhound.png" -> 0xF26F00;
            case "textures/entity/skunk.png" -> 0x98FF54;
            case "textures/entity/scorpion.png" -> 0xFF34C8;
            case "textures/entity/raven.png" -> 0xD56FFF;
            case "textures/entity/dragon.png" -> 0xFEE70C;
            case "textures/entity/kraken.png" -> 0xFF9716;
            case "textures/entity/wisp.png" -> 0xDA0000;
            case "textures/entity/technomancer.png" -> 0x29FF00;
            default -> 0;
        };
    }

    static MultiBufferSource apply(Entity entity, ResourceLocation texture, RenderType body,
                                   MultiBufferSource buffers) {
        if (!entity.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL) || entity.isInvisible()) {
            return buffers;
        }
        int rgb = accent(texture);
        if (rgb == 0) return buffers;

        // Only replace the body pass. Held items, outlines and nameplates keep their own layers.
        return layer -> {
            if (layer != body) {
                return buffers.getBuffer(layer);
            }
            return new VertexConsumerWrapper(buffers.getBuffer(SkinRenderTypes.cyberspacePlayer(texture))) {
                @Override
                public VertexConsumer setColor(int red, int green, int blue, int alpha) {
                    return super.setColor(rgb >> 16, rgb >> 8 & 255, rgb & 255, alpha);
                }

                @Override
                public void addVertex(float x, float y, float z, int color, float u, float v,
                                      int overlay, int light, float nx, float ny, float nz) {
                    parent.addVertex(x, y, z, (color & 0xFF000000) | rgb, u, v, overlay, light, nx, ny, nz);
                }
            };
        };
    }
}

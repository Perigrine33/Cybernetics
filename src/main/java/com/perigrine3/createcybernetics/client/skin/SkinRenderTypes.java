package com.perigrine3.createcybernetics.client.skin;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.client.render.CyberspacePlayerShader;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SkinRenderTypes {
    private SkinRenderTypes() {}

    private static final Map<ResourceLocation, RenderType> EMISSIVE_TINTED_CACHE = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, RenderType> OVERLAY_GLINT_CACHE = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, RenderType> CYBERSPACE_PLAYER_CACHE = new ConcurrentHashMap<>();
    private static final ResourceLocation ENTITY_GLINT_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/misc/enchanted_glint_entity.png");
    private static ShaderInstance overlayGlintShader;

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "implant_glint"),
                DefaultVertexFormat.NEW_ENTITY), shader -> overlayGlintShader = shader);
    }

    private static final RenderStateShard.TransparencyStateShard CC_ADDITIVE_ALPHA =
            new RenderStateShard.TransparencyStateShard("cc_additive_alpha",
                    () -> {
                        RenderSystem.enableBlend();
                        RenderSystem.blendFuncSeparate(
                                GlStateManager.SourceFactor.SRC_ALPHA,
                                GlStateManager.DestFactor.ONE,
                                GlStateManager.SourceFactor.ONE,
                                GlStateManager.DestFactor.ONE
                        );
                    },
                    () -> {
                        RenderSystem.defaultBlendFunc();
                        RenderSystem.disableBlend();
                    });

    public static RenderType emissiveTinted(ResourceLocation tex) {
        return EMISSIVE_TINTED_CACHE.computeIfAbsent(tex, t ->
                RenderType.create(
                        "cc_emissive_tinted",
                        DefaultVertexFormat.NEW_ENTITY,
                        VertexFormat.Mode.QUADS,
                        256,
                        true,
                        true,
                        RenderType.CompositeState.builder()
                                .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                                .setTextureState(new RenderStateShard.TextureStateShard(t, false, false))
                                .setTransparencyState(CC_ADDITIVE_ALPHA)
                                .setCullState(RenderStateShard.NO_CULL)
                                .setLightmapState(RenderStateShard.LIGHTMAP)
                                .setOverlayState(RenderStateShard.OVERLAY)
                                .setDepthTestState(RenderStateShard.EQUAL_DEPTH_TEST)
                                .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                                .createCompositeState(true)
                )
        );
    }

    public static RenderType translucentGlintOverlay(ResourceLocation tex, RenderType glint) {
        return glint == RenderType.entityGlint() ? translucentGlintOverlay(tex) : glint;
    }

    public static RenderType translucentGlintOverlay(ResourceLocation tex) {
        return OVERLAY_GLINT_CACHE.computeIfAbsent(tex, t ->
                RenderType.create(
                        "cc_overlay_glint",
                        DefaultVertexFormat.NEW_ENTITY,
                        VertexFormat.Mode.QUADS,
                        256,
                        true,
                        true,
                        RenderType.CompositeState.builder()
                                .setShaderState(new RenderStateShard.ShaderStateShard(() -> overlayGlintShader))
                                .setTextureState(RenderStateShard.MultiTextureStateShard.builder()
                                        .add(t, false, false)
                                        .add(ENTITY_GLINT_TEXTURE, true, false)
                                        .build())
                                .setTransparencyState(RenderStateShard.GLINT_TRANSPARENCY)
                                .setCullState(RenderStateShard.NO_CULL)
                                .setDepthTestState(RenderStateShard.EQUAL_DEPTH_TEST)
                                .setTexturingState(RenderStateShard.ENTITY_GLINT_TEXTURING)
                                .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                                .createCompositeState(false)
                )
        );
    }

    public static RenderType cyberspacePlayer(ResourceLocation texture) {
        return CYBERSPACE_PLAYER_CACHE.computeIfAbsent(texture, t ->
                RenderType.create(
                        "createcybernetics_cyberspace_player",
                        DefaultVertexFormat.NEW_ENTITY,
                        VertexFormat.Mode.QUADS,
                        1536,
                        true,
                        true,
                        RenderType.CompositeState.builder()
                                .setShaderState(new RenderStateShard.ShaderStateShard(CyberspacePlayerShader::getShader))
                                .setTextureState(new RenderStateShard.TextureStateShard(t, false, false))
                                .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                                .setCullState(RenderStateShard.NO_CULL)
                                .setLightmapState(RenderStateShard.LIGHTMAP)
                                .setOverlayState(RenderStateShard.OVERLAY)
                                .createCompositeState(true)
                )
        );
    }
}

package com.perigrine3.createcybernetics.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.client.TrimColorPresets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT)
public final class CyberwareTrimOverlays {
    private CyberwareTrimOverlays() {}

    private record Key(ResourceLocation pattern, ResourceLocation outer, ResourceLocation leggings,
                       CyberwareSlot slot, int tint, boolean vanillaMaterial) {}

    private static final Map<Key, Optional<SkinModifier>> CACHE = new HashMap<>();
    private static final List<ResourceLocation> GENERATED = new ArrayList<>();

    @SubscribeEvent
    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            GENERATED.forEach(Minecraft.getInstance().getTextureManager()::release);
            GENERATED.clear();
            CACHE.clear();
            SkinModifierManager.clearMobSkinCache();
        });
    }

    static SkinModifier resolve(ArmorTrim trim, CyberwareSlot slot) {
        // Use a neutral armor base so metal trims don't get the matching-metal dark palette.
        Key key = new Key(trim.pattern().value().assetId(), trim.outerTexture(ArmorMaterials.LEATHER),
                trim.innerTexture(ArmorMaterials.LEATHER), slot, TrimColorPresets.colorFor(trim.material()),
                trim.material().unwrapKey().map(k -> k.location().getNamespace().equals("minecraft")).orElse(false));
        return CACHE.computeIfAbsent(key, CyberwareTrimOverlays::load).orElse(null);
    }

    private static Optional<SkinModifier> load(Key key) {
        SkinModifier authored = authoredOverlay(key);
        if (authored != null && key.vanillaMaterial) return Optional.of(authored);

        TextureAtlas atlas = Minecraft.getInstance().getModelManager().getAtlas(Sheets.ARMOR_TRIMS_SHEET);
        NativeImage outer = sprite(atlas, key.outer);
        NativeImage leggings = sprite(atlas, key.leggings);
        if (outer != null || leggings != null) {
            return Optional.ofNullable(generate(key.slot, outer, leggings, 0xFFFFFFFF));
        }
        if (authored != null) return Optional.of(authored);

        // Some packs supply the pattern without an atlas permutation for every other mod's material.
        try (NativeImage mask = readMask(key.pattern, "");
             NativeImage legs = readMask(key.pattern, "_leggings")) {
            return Optional.ofNullable(generate(key.slot, mask, legs, key.tint));
        } catch (IOException e) {
            CreateCybernetics.LOGGER.warn("Could not read armor trim {}", key.pattern, e);
            return Optional.empty();
        }
    }

    private static SkinModifier authoredOverlay(Key key) {
        if (!key.pattern.getNamespace().equals("minecraft")) return null;
        String base = "textures/entity/trims/" + key.pattern.getPath();
        String part = switch (key.slot) {
            case LARM -> "_left_wide";
            case RARM -> "_right_wide";
            case LLEG -> "_left_leg";
            case RLEG -> "_right_leg";
            case SKIN -> "_full_body";
            default -> throw new IllegalArgumentException("Unsupported trim slot " + key.slot);
        };
        String slimPart = key.slot == CyberwareSlot.SKIN ? "_slim_full_body" : part.replace("_wide", "_slim");
        var wide = ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, base + part + ".png");
        var slim = ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, base + slimPart + ".png");
        var resources = Minecraft.getInstance().getResourceManager();
        if (resources.getResource(wide).isEmpty() || resources.getResource(slim).isEmpty()) return null;
        return modifier(key.slot, wide, slim, key.tint);
    }

    private static NativeImage sprite(TextureAtlas atlas, ResourceLocation id) {
        var contents = atlas.getSprite(id).contents();
        return contents.name().equals(id) ? contents.getOriginalImage() : null;
    }

    private static NativeImage readMask(ResourceLocation pattern, String suffix) throws IOException {
        var file = pattern.withPath(path -> "textures/trims/models/armor/" + path + suffix + ".png");
        var resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) return null;
        try (var stream = resource.get().open()) {
            return NativeImage.read(stream);
        }
    }

    private static SkinModifier generate(CyberwareSlot slot, NativeImage outer, NativeImage leggings, int tint) {
        if (outer == null && (leggings == null || slot == CyberwareSlot.LARM || slot == CyberwareSlot.RARM)) return null;
        ResourceLocation wide = register(TrimSkinMapper.map(slot, outer, leggings, false));
        ResourceLocation slim = slot == CyberwareSlot.LLEG || slot == CyberwareSlot.RLEG
                ? wide : register(TrimSkinMapper.map(slot, outer, leggings, true));
        return modifier(slot, wide, slim, tint);
    }

    private static ResourceLocation register(NativeImage image) {
        ResourceLocation id = Minecraft.getInstance().getTextureManager()
                .register(CreateCybernetics.MODID + "_trim", new DynamicTexture(image));
        GENERATED.add(id);
        return id;
    }

    private static SkinModifier modifier(CyberwareSlot slot, ResourceLocation wide, ResourceLocation slim, int tint) {
        return switch (slot) {
            case LARM -> SkinModifier.leftArm(wide, slim, tint);
            case RARM -> SkinModifier.rightArm(wide, slim, tint);
            case LLEG -> SkinModifier.leftLeg(wide, slim, tint);
            case RLEG -> SkinModifier.rightLeg(wide, slim, tint);
            case SKIN -> new SkinModifier(wide, slim, tint, false, false,
                    EnumSet.noneOf(SkinModifier.HideVanilla.class), EnumSet.noneOf(HumanoidArm.class), true);
            default -> throw new IllegalArgumentException("Unsupported trim slot " + slot);
        };
    }
}

package com.perigrine3.createcybernetics.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
public abstract class CyberspaceVitalsHudMixin {
    @Unique
    private static final ResourceLocation createcybernetics$fullHeart =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/gui/hud/digital_heart_full.png");
    @Unique
    private static final ResourceLocation createcybernetics$halfHeart =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/gui/hud/digital_heart_half.png");
    @Unique
    private static final ResourceLocation createcybernetics$fullFood =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/gui/hud/digital_food_full.png");
    @Unique
    private static final ResourceLocation createcybernetics$halfFood =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/gui/hud/digital_food_half.png");

    @WrapOperation(method = "renderHeart", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private void createcybernetics$drawDigitalHeart(GuiGraphics graphics, ResourceLocation sprite,
                                                  int x, int y, int width, int height, Operation<Void> original,
                                                  @Local(argsOnly = true) Gui.HeartType type,
                                                  @Local(argsOnly = true, ordinal = 2) boolean halfHeart) {
        if (createcybernetics$isInCyberspace()
                && type != Gui.HeartType.CONTAINER && type != Gui.HeartType.ABSORBING) {
            graphics.blit(halfHeart ? createcybernetics$halfHeart : createcybernetics$fullHeart,
                    x, y, 0, 0, width, height, 9, 9);
        } else {
            original.call(graphics, sprite, x, y, width, height);
        }
    }

    @WrapOperation(method = "renderFood", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private void createcybernetics$drawDigitalFood(GuiGraphics graphics, ResourceLocation sprite,
                                                 int x, int y, int width, int height, Operation<Void> original) {
        if (!createcybernetics$isInCyberspace()) {
            original.call(graphics, sprite, x, y, width, height);
            return;
        }

        String path = sprite.getPath();
        boolean empty = path.startsWith("hud/food_empty");
        boolean hungry = path.endsWith("_hunger");
        ResourceLocation texture = path.startsWith("hud/food_half") ? createcybernetics$halfFood : createcybernetics$fullFood;
        graphics.setColor(hungry ? 0.65F : 1.0F, 1.0F, hungry ? 0.65F : 1.0F, empty ? 0.25F : 1.0F);
        graphics.blit(texture, x, y, 0, 0, width, height, 9, 9);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    @Unique
    private static boolean createcybernetics$isInCyberspace() {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension().equals(ModDimensions.CYBERSPACE_LEVEL);
    }
}

package com.perigrine3.createcybernetics.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.perigrine3.createcybernetics.client.EntityHighlightColors;
import com.perigrine3.createcybernetics.client.render.TrajectoryPreviewClient;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class EntityHighlightLevelRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void createcybernetics$prepareTrajectoryHighlight(CallbackInfo ci) {
        TrajectoryPreviewClient.prepareOutlineFrame();
    }

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getTeamColor()I"))
    private int createcybernetics$highlightColor(Entity entity, Operation<Integer> original,
                                               @Share("highlightColor") LocalIntRef highlightColor) {
        int color = EntityHighlightColors.color(entity);
        highlightColor.set(color);
        return color == 0 ? original.call(entity) : color;
    }

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/OutlineBufferSource;setColor(IIII)V"))
    private void createcybernetics$highlightOpacity(OutlineBufferSource buffer, int red, int green, int blue,
                                                  int alpha, Operation<Void> original,
                                                  @Share("highlightColor") LocalIntRef highlightColor) {
        int color = highlightColor.get();
        original.call(buffer, red, green, blue, color == 0 ? alpha : color >>> 24);
    }
}

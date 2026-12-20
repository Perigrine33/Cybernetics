package com.perigrine3.createcybernetics.mixin.client;

import com.perigrine3.createcybernetics.client.sonar.SonarClientEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class SonarHandGameRendererMixin {
    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LightTexture;turnOffLightLayer()V",
            shift = At.Shift.AFTER))
    private void createcybernetics$renderSonarOnFirstPersonHands(CallbackInfo ci) {
        // The hand depth is still available here, before screen effects and the GUI.
        SonarClientEvents.renderFirstPersonSonar(Minecraft.getInstance());
    }
}

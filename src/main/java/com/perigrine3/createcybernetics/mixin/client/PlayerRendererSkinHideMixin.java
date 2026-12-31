package com.perigrine3.createcybernetics.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.perigrine3.createcybernetics.client.skin.SkinModifierManager;
import com.perigrine3.createcybernetics.client.skin.SkinVanillaWearVisibility;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererSkinHideMixin {

    // renderHand draws the arm and sleeve directly, bypassing PlayerModel.bodyParts().
    @WrapWithCondition(method = "renderHand", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
    private boolean createcybernetics$showVanillaSleeve(ModelPart sleeve, PoseStack poseStack, VertexConsumer vertices,
                                                       int light, int overlay, @Local(argsOnly = true) AbstractClientPlayer player) {
        if (!sleeve.visible || SkinVanillaWearVisibility.isSuppressed()) return true;
        var model = ((PlayerRenderer) (Object) this).getModel();
        if (sleeve != model.rightSleeve && sleeve != model.leftSleeve) return true;
        var arm = sleeve == model.rightSleeve ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
        var state = SkinModifierManager.getPlayerSkinState(player);
        return state == null || !state.hidesVanillaSleeve(arm);
    }

    @Inject(
            method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD")
    )
    private void createcybernetics$pushCurrentRenderedPlayer(AbstractClientPlayer player, float entityYaw, float partialTicks,
                                                             PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                                             CallbackInfo ci) {
        SkinVanillaWearVisibility.pushPlayer(player);
    }

    @Inject(
            method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN")
    )
    private void createcybernetics$popCurrentRenderedPlayer(AbstractClientPlayer player, float entityYaw, float partialTicks,
                                                            PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                                            CallbackInfo ci) {
        SkinVanillaWearVisibility.popPlayer(player);
    }
}

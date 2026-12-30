package com.perigrine3.createcybernetics.expansion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.perigrine3.createcybernetics.expansion.event.OrgansExpansionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Reproduces vanilla first-person {@code UseAnim.EAT} arm motion when consuming inedible
 * Bio-Reactor organics or Steam Boiler fuels via {@code startUsingItem}, since those items
 * return {@code UseAnim.NONE} by default.
 */
public final class OrganEatHandRenderer {

    private static final float VANILLA_EAT_DURATION = 32.0F;

    private OrganEatHandRenderer() {
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !player.isUsingItem()) {
            return;
        }
        if (event.getHand() != player.getUsedItemHand()) {
            return;
        }
        if (!OrgansExpansionEvents.isCustomConsumableForRender(player, event.getItemStack())) {
            return;
        }

        HumanoidArm arm = (event.getHand() == InteractionHand.MAIN_HAND)
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        int direction = (arm == HumanoidArm.RIGHT) ? 1 : -1;

        float useTicks = player.getTicksUsingItem() + event.getPartialTick();
        float eatingCycle = useTicks % VANILLA_EAT_DURATION;
        float progress = eatingCycle / VANILLA_EAT_DURATION;

        applyVanillaEatTransform(event.getPoseStack(), eatingCycle, progress, direction);
    }

    private static void applyVanillaEatTransform(
            PoseStack poseStack,
            float useTicks,
            float progress,
            int direction
    ) {
        if (progress < 0.8F) {
            float chewBob = Mth.abs(Mth.cos(useTicks / 4.0F * (float) Math.PI) * 0.1F);
            poseStack.translate(0.0F, chewBob, 0.0F);
        }

        float raiseAmount = 1.0F - (float) Math.pow(progress, 27.0F);
        poseStack.translate(
                raiseAmount * 0.6F * direction,
                raiseAmount * -0.5F,
                0.0F
        );
        poseStack.mulPose(Axis.YP.rotationDegrees(direction * raiseAmount * 90.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(raiseAmount * 10.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(direction * raiseAmount * 30.0F));
    }
}

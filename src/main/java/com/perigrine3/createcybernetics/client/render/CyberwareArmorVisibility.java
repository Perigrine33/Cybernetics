package com.perigrine3.createcybernetics.client.render;

import com.perigrine3.createcybernetics.client.model.AttachmentAnchor;
import com.perigrine3.createcybernetics.client.skin.SkinModifier;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Centralizes armor-coverage checks for hiding cyberware skin overlays,
 * highlights, attachments, and head rejection visuals under equipped armor
 * when the player has enabled {@code hideUnderArmor}.
 */
public final class CyberwareArmorVisibility {

    private CyberwareArmorVisibility() {}

    public static boolean isHideUnderArmorEnabled(AbstractClientPlayer player) {
        if (player == null) return false;
        PlayerCyberwareData data = PlayerCyberwareData.getForVisual(player, player.registryAccess());
        return data != null && data.isHideUnderArmor();
    }

    public static boolean isHeadCovered(AbstractClientPlayer player) {
        return player != null && !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
    }

    public static boolean isChestCovered(AbstractClientPlayer player) {
        return player != null && !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
    }

    public static boolean isLegsCovered(AbstractClientPlayer player) {
        return player != null && !player.getItemBySlot(EquipmentSlot.LEGS).isEmpty();
    }

    public static boolean isFeetCovered(AbstractClientPlayer player) {
        return player != null && !player.getItemBySlot(EquipmentSlot.FEET).isEmpty();
    }

    public static boolean shouldHideAnchor(AbstractClientPlayer player, AttachmentAnchor anchor) {
        if (player == null || anchor == null || !isHideUnderArmorEnabled(player)) return false;

        return switch (anchor) {
            case HEAD -> isHeadCovered(player);
            case BODY, LEFT_ARM, RIGHT_ARM -> isChestCovered(player);
            case LEFT_LEG, RIGHT_LEG -> isLegsCovered(player) || isFeetCovered(player);
        };
    }

    public static boolean shouldHideModelPart(AbstractClientPlayer player, SkinModifier.OverlayPart part) {
        if (player == null || part == null || !isHideUnderArmorEnabled(player)) return false;

        return switch (part) {
            case HEAD, HAT -> isHeadCovered(player);
            case BODY, JACKET, LEFT_ARM, LEFT_SLEEVE, RIGHT_ARM, RIGHT_SLEEVE -> isChestCovered(player);
            case LEFT_LEG, LEFT_PANTS, RIGHT_LEG, RIGHT_PANTS -> isLegsCovered(player) || isFeetCovered(player);
        };
    }

    public static void applySkinArmorMask(AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> model) {
        if (player == null || model == null || !isHideUnderArmorEnabled(player)) return;

        if (isHeadCovered(player)) {
            model.head.visible = false;
            model.hat.visible = false;
        }

        if (isChestCovered(player)) {
            model.body.visible = false;
            model.jacket.visible = false;
            model.leftArm.visible = false;
            model.leftSleeve.visible = false;
            model.rightArm.visible = false;
            model.rightSleeve.visible = false;
        }

        if (isLegsCovered(player) || isFeetCovered(player)) {
            model.leftLeg.visible = false;
            model.leftPants.visible = false;
            model.rightLeg.visible = false;
            model.rightPants.visible = false;
        }
    }
}

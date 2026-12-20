package com.perigrine3.createcybernetics.common.effects;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.item.cyberware.arm.MantisBladeItem;
import com.perigrine3.createcybernetics.item.cyberware.arm.RetractableClawsItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

public enum ArmClawAttackAnimation {
    DOUBLE_ARM("claws_attack_doublearm"),
    SLAM("claws_slam"),
    MANTIS_LEFT(null),
    MANTIS_RIGHT(null);

    private static final float MIN_SLAM_FALL_DISTANCE = 1.5F;

    private final String clip;

    ArmClawAttackAnimation(String clip) {
        this.clip = clip;
    }

    public String clip() {
        return clip;
    }

    public static ArmClawAttackAnimation forHit(Player player, LivingEntity target) {
        if (!MantisBladeItem.canUseMantisBladeCombat(player) || player.isAutoSpinAttack()
                || !player.hasData(ModAttachments.CYBERWARE)) return null;

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        boolean mantis = hasPair(player, data, MantisBladeItem.class);
        if (mantis && !player.onGround() && !player.isFallFlying() && !player.isInWater()
                && player.fallDistance > MIN_SLAM_FALL_DISTANCE && player.getKnownMovement().y < 0.0
                && player.getY() > target.getY() + target.getBbHeight() * 0.5) {
            return SLAM;
        }
        return !mantis && hasPair(player, data, RetractableClawsItem.class) ? DOUBLE_ARM : null;
    }

    private static boolean hasPair(Player player, PlayerCyberwareData data, Class<? extends Item> itemType) {
        return hasActiveImplant(player, data, CyberwareSlot.LARM, itemType)
                && hasActiveImplant(player, data, CyberwareSlot.RARM, itemType);
    }

    private static boolean hasActiveImplant(Player player, PlayerCyberwareData data, CyberwareSlot slot,
                                           Class<? extends Item> itemType) {
        for (int index = 0; index < slot.size; index++) {
            var implant = data.get(slot, index);
            if (implant != null && itemType.isInstance(implant.getItem().getItem()) && implant.isPowered()
                    && data.isEnabled(slot, index) && data.isFunctional(player, slot, index)) return true;
        }
        return false;
    }
}

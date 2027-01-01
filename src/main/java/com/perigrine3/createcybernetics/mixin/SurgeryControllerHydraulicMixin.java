package com.perigrine3.createcybernetics.mixin;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.block.entity.RobosurgeonBlockEntity;
import com.perigrine3.createcybernetics.block.entity.SurgeryTableBlockEntity;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.surgery.SurgeryController;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Validates cross-slot requirements for Hydraulic Musculature (LUNGS Hydraulic Module +
 * SKIN Isothermal OR Metal Plating + no SynthSkin) against the effective post-surgery
 * configuration in both Robosurgeon and Surgery Table, reporting exact rejection reasons.
 */
@Mixin(SurgeryController.class)
public abstract class SurgeryControllerHydraulicMixin {

    @Unique
    private static final ThreadLocal<Player> createcybernetics$SURGERY_PLAYER = new ThreadLocal<>();

    @Shadow
    private static boolean hasAnyIncompatibleCyberware(
            PlayerCyberwareData data,
            RobosurgeonBlockEntity surgeon,
            boolean[] staged,
            boolean[] markedForRemoval,
            ItemStack installingStack,
            CyberwareSlot installingSlotType,
            int installingIndex
    ) {
        throw new AssertionError();
    }

    @Shadow
    private static boolean hasAnyIncompatibleCyberware(
            PlayerCyberwareData data,
            SurgeryTableBlockEntity surgeon,
            boolean[] staged,
            boolean[] markedForRemoval,
            ItemStack installingStack,
            CyberwareSlot installingSlotType,
            int installingIndex
    ) {
        throw new AssertionError();
    }

    @Inject(
            method = "performSurgery(Lnet/minecraft/world/entity/player/Player;Lcom/perigrine3/createcybernetics/block/entity/RobosurgeonBlockEntity;[Z[Z)F",
            at = @At("HEAD")
    )
    private static void createcybernetics$captureRobosurgeonPlayer(
            Player player,
            RobosurgeonBlockEntity surgeon,
            boolean[] staged,
            boolean[] markedForRemoval,
            CallbackInfoReturnable<Float> cir
    ) {
        createcybernetics$SURGERY_PLAYER.set(player);
    }

    @Inject(
            method = "performSurgery(Lnet/minecraft/world/entity/player/Player;Lcom/perigrine3/createcybernetics/block/entity/RobosurgeonBlockEntity;[Z[Z)F",
            at = @At("RETURN")
    )
    private static void createcybernetics$clearRobosurgeonPlayer(
            Player player,
            RobosurgeonBlockEntity surgeon,
            boolean[] staged,
            boolean[] markedForRemoval,
            CallbackInfoReturnable<Float> cir
    ) {
        createcybernetics$SURGERY_PLAYER.remove();
    }

    @Inject(
            method = "performSurgery(Lnet/minecraft/world/entity/player/Player;Lcom/perigrine3/createcybernetics/block/entity/SurgeryTableBlockEntity;[Z[Z)F",
            at = @At("HEAD")
    )
    private static void createcybernetics$captureSurgeryTablePlayer(
            Player player,
            SurgeryTableBlockEntity surgeon,
            boolean[] staged,
            boolean[] markedForRemoval,
            CallbackInfoReturnable<Float> cir
    ) {
        createcybernetics$SURGERY_PLAYER.set(player);
    }

    @Inject(
            method = "performSurgery(Lnet/minecraft/world/entity/player/Player;Lcom/perigrine3/createcybernetics/block/entity/SurgeryTableBlockEntity;[Z[Z)F",
            at = @At("RETURN")
    )
    private static void createcybernetics$clearSurgeryTablePlayer(
            Player player,
            SurgeryTableBlockEntity surgeon,
            boolean[] staged,
            boolean[] markedForRemoval,
            CallbackInfoReturnable<Float> cir
    ) {
        createcybernetics$SURGERY_PLAYER.remove();
    }

    @Redirect(
            method = "performSurgery(Lnet/minecraft/world/entity/player/Player;Lcom/perigrine3/createcybernetics/block/entity/RobosurgeonBlockEntity;[Z[Z)F",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/perigrine3/createcybernetics/common/surgery/SurgeryController;hasAnyIncompatibleCyberware(Lcom/perigrine3/createcybernetics/common/capabilities/PlayerCyberwareData;Lcom/perigrine3/createcybernetics/block/entity/RobosurgeonBlockEntity;[Z[ZLnet/minecraft/world/item/ItemStack;Lcom/perigrine3/createcybernetics/api/CyberwareSlot;I)Z"
            )
    )
    private static boolean createcybernetics$validateHydraulicRobosurgeon(
            PlayerCyberwareData data,
            RobosurgeonBlockEntity surgeon,
            boolean[] staged,
            boolean[] markedForRemoval,
            ItemStack installingStack,
            CyberwareSlot installingSlotType,
            int installingIndex
    ) {
        Component error = HeavyChromeHelper.validateHydraulicMusculatureSurgery(
                data, surgeon.inventory, staged, markedForRemoval, installingStack
        );
        if (error != null) {
            Player player = createcybernetics$SURGERY_PLAYER.get();
            if (player != null) {
                player.displayClientMessage(error, false);
            }
            return true;
        }
        return hasAnyIncompatibleCyberware(data, surgeon, staged, markedForRemoval, installingStack, installingSlotType, installingIndex);
    }

    @Redirect(
            method = "performSurgery(Lnet/minecraft/world/entity/player/Player;Lcom/perigrine3/createcybernetics/block/entity/SurgeryTableBlockEntity;[Z[Z)F",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/perigrine3/createcybernetics/common/surgery/SurgeryController;hasAnyIncompatibleCyberware(Lcom/perigrine3/createcybernetics/common/capabilities/PlayerCyberwareData;Lcom/perigrine3/createcybernetics/block/entity/SurgeryTableBlockEntity;[Z[ZLnet/minecraft/world/item/ItemStack;Lcom/perigrine3/createcybernetics/api/CyberwareSlot;I)Z"
            )
    )
    private static boolean createcybernetics$validateHydraulicSurgeryTable(
            PlayerCyberwareData data,
            SurgeryTableBlockEntity surgeon,
            boolean[] staged,
            boolean[] markedForRemoval,
            ItemStack installingStack,
            CyberwareSlot installingSlotType,
            int installingIndex
    ) {
        Component error = HeavyChromeHelper.validateHydraulicMusculatureSurgery(
                data, surgeon.inventory, staged, markedForRemoval, installingStack
        );
        if (error != null) {
            Player player = createcybernetics$SURGERY_PLAYER.get();
            if (player != null) {
                player.displayClientMessage(error, false);
            }
            return true;
        }
        return hasAnyIncompatibleCyberware(data, surgeon, staged, markedForRemoval, installingStack, installingSlotType, installingIndex);
    }
}

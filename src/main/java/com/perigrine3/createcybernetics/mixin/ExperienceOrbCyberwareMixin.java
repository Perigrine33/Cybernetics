package com.perigrine3.createcybernetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbCyberwareMixin {

    @WrapOperation(method = "repairPlayerItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getDamageValue()I"))
    private int createcybernetics$getImplantDamage(ItemStack stack, Operation<Integer> original,
                                                 @Local(argsOnly = true) ServerPlayer player) {
        InstalledCyberware implant = createcybernetics$findImplant(player, stack);
        return implant == null ? original.call(stack) : implant.getMaxDurability() - implant.getDurability();
    }

    @WrapOperation(method = "repairPlayerItems", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;setDamageValue(I)V"))
    private void createcybernetics$setImplantDamage(ItemStack stack, int damage, Operation<Void> original,
                                                  @Local(argsOnly = true) ServerPlayer player) {
        InstalledCyberware implant = createcybernetics$findImplant(player, stack);
        if (implant == null) {
            original.call(stack, damage);
        } else {
            implant.setDurability(implant.getMaxDurability() - damage);
            player.getData(ModAttachments.CYBERWARE).setDirty();
            ModAttachments.syncCyberware(player);
        }
    }

    @Unique
    private static InstalledCyberware createcybernetics$findImplant(ServerPlayer player, ItemStack stack) {
        for (InstalledCyberware[] implants : player.getData(ModAttachments.CYBERWARE).getAll().values()) {
            if (implants == null) continue;
            for (InstalledCyberware implant : implants) {
                if (implant != null && implant.getItem() == stack) return implant;
            }
        }
        return null;
    }
}

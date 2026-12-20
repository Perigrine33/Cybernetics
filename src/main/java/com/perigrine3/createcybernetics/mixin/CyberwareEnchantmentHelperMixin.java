package com.perigrine3.createcybernetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.CyberwareAccess;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.ModMobAttachments;
import com.perigrine3.createcybernetics.common.enchantment.CyberwareEnchantments;
import com.perigrine3.createcybernetics.common.enchantment.MantisBladeAttack;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Optional;

@Mixin(EnchantmentHelper.class)
public abstract class CyberwareEnchantmentHelperMixin {

    @Inject(method = "getEnchantmentLevel", at = @At("RETURN"), cancellable = true)
    private static void createcybernetics$lootingFromMantisBlade(Holder<Enchantment> enchantment, LivingEntity entity,
                                                               CallbackInfoReturnable<Integer> cir) {
        if (!enchantment.is(Enchantments.LOOTING)) return;

        int level = MantisBladeAttack.weapon(entity).getEnchantmentLevel(enchantment);
        if (level > cir.getReturnValueI()) cir.setReturnValue(level);
    }

    // NeoForge 21.1.268 delegates the four-argument method to the slot-aware overload.
    // Only the implementation visits the victim's equipment followed by the attacker's.
    @WrapOperation(method = {
            "processEquipmentDropChance(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;F)F",
            "processEquipmentDropChance(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;FLnet/minecraft/world/entity/EquipmentSlot;)F"
    }, require = 1, allow = 1, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;runIterationOnEquipment(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;)V"))
    private static void createcybernetics$includeBladeInEquipmentDrops(LivingEntity attacker,
            EnchantmentHelper.EnchantmentInSlotVisitor visitor, Operation<Void> original) {
        original.call(attacker, visitor);
        EnchantmentHelper.runIterationOnItem(MantisBladeAttack.weapon(attacker), EquipmentSlot.MAINHAND, attacker, visitor);
    }

    @Inject(method = "getDamageProtection", at = @At("RETURN"), cancellable = true)
    private static void createcybernetics$addImplantProtection(ServerLevel level, LivingEntity entity,
                                                             DamageSource source, CallbackInfoReturnable<Float> cir) {
        if (entity instanceof Player ? !entity.hasData(ModAttachments.CYBERWARE)
                : !entity.hasData(ModMobAttachments.CYBERENTITY_CYBERWARE)) return;

        var protection = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.PROTECTION).value();
        MutableFloat total = new MutableFloat(cir.getReturnValueF());
        for (var entry : CyberwareAccess.getAll(entity).entrySet()) {
            if (!CyberwareEnchantments.supportsProtection(entry.getKey()) || entry.getValue() == null) continue;

            for (InstalledCyberware implant : entry.getValue()) {
                if (implant == null) continue;
                int enchantmentLevel = CyberwareEnchantments.level(implant.getItem(), Enchantments.PROTECTION);
                if (enchantmentLevel > 0 && !implant.isBroken()) {
                    protection.modifyDamageProtection(level, enchantmentLevel, implant.getItem(), entity, source, total);
                }
            }
        }
        cir.setReturnValue(total.floatValue());
    }

    @WrapOperation(method = "getRandomItemWith", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/Util;getRandomSafe(Ljava/util/List;Lnet/minecraft/util/RandomSource;)Ljava/util/Optional;"))
    private static Optional<EnchantedItemInUse> createcybernetics$includeImplants(
            List<EnchantedItemInUse> candidates, RandomSource random,
            Operation<Optional<EnchantedItemInUse>> original,
            @Local(argsOnly = true) DataComponentType<?> component,
            @Local(argsOnly = true) LivingEntity entity) {
        if (component == EnchantmentEffectComponents.REPAIR_WITH_XP && entity instanceof ServerPlayer player) {
            for (InstalledCyberware[] implants : CyberwareAccess.getAll(player).values()) {
                if (implants == null) continue;
                for (InstalledCyberware implant : implants) {
                    if (implant != null && CyberwareEnchantments.level(implant.getItem(), Enchantments.MENDING) > 0
                            && !implant.isAtMaxDurability()) {
                        candidates.add(new EnchantedItemInUse(implant.getItem(), null, player, item -> {}));
                    }
                }
            }
        }
        return original.call(candidates, random);
    }
}

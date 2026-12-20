package com.perigrine3.createcybernetics.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.enchantment.CyberwareEnchantments;
import com.perigrine3.createcybernetics.common.enchantment.MantisBladeAttack;
import com.perigrine3.createcybernetics.common.effects.ArmClawAttackAnimation;
import com.perigrine3.createcybernetics.common.effects.ArmClawDoubleHit;
import com.perigrine3.createcybernetics.item.cyberware.arm.MantisBladeItem;
import com.perigrine3.createcybernetics.network.payload.ArmClawAttackAnimationPayload;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class MantisBladePlayerAttackMixin {
    @Unique
    private boolean createcybernetics$nextMantisOffhand;

    @WrapMethod(method = "attack")
    private void createcybernetics$attackWithBlade(Entity target, Operation<Void> original) {
        Player player = (Player) (Object) this;
        var selected = MantisBladeItem.findAttackBlade(player, createcybernetics$nextMantisOffhand);
        ItemStack blade = selected == null ? ItemStack.EMPTY : selected.getItem();
        MantisBladeAttack.withWeapon(player, blade.isEnchanted() ? blade : ItemStack.EMPTY,
                () -> original.call(target));
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean createcybernetics$animateArmClawHit(Entity target, DamageSource source, float damage,
                                                     Operation<Boolean> original) {
        if (!((Object) this instanceof ServerPlayer player) || !(target instanceof LivingEntity living)) {
            return original.call(target, source, damage);
        }

        ArmClawAttackAnimation animation = ArmClawAttackAnimation.forHit(player, living);
        var blade = MantisBladeItem.findAttackBlade(player, createcybernetics$nextMantisOffhand);
        boolean mantisSlash = blade != null && animation != ArmClawAttackAnimation.SLAM;
        if (mantisSlash) {
            animation = blade.getSlot() == CyberwareSlot.LARM
                    ? ArmClawAttackAnimation.MANTIS_LEFT : ArmClawAttackAnimation.MANTIS_RIGHT;
        }
        boolean doubleHit = animation == ArmClawAttackAnimation.DOUBLE_ARM;
        float firstDamage = doubleHit ? damage * 0.5F : damage;
        boolean hit = original.call(target, source, firstDamage);
        if (hit && animation != null) {
            if (mantisSlash) {
                boolean leftBlade = blade.getSlot() == CyberwareSlot.LARM;
                createcybernetics$nextMantisOffhand = leftBlade == (player.getMainArm() == HumanoidArm.LEFT);
            }
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                    new ArmClawAttackAnimationPayload(player.getId(), animation));
            if (doubleHit) ArmClawDoubleHit.queue(player, living, source, damage - firstDamage);
        }
        return hit;
    }

    @Inject(method = "getWeaponItem", at = @At("HEAD"), cancellable = true)
    private void createcybernetics$useBladeEnchantments(CallbackInfoReturnable<ItemStack> cir) {
        ItemStack blade = MantisBladeAttack.weapon((Player) (Object) this);
        if (!blade.isEmpty()) cir.setReturnValue(blade);
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getWeaponItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack createcybernetics$keepHeldItemForAttackCallbacks(Player player, Operation<ItemStack> original) {
        return MantisBladeAttack.weapon(player).isEmpty() ? original.call(player) : player.getMainHandItem();
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;canPerformAction(Lnet/neoforged/neoforge/common/ItemAbility;)Z"))
    private boolean createcybernetics$allowEnchantedBladeSweep(ItemStack stack, ItemAbility ability, Operation<Boolean> original) {
        ItemStack blade = MantisBladeAttack.weapon((Player) (Object) this);
        return ability == ItemAbilities.SWORD_SWEEP && CyberwareEnchantments.level(blade, Enchantments.SWEEPING_EDGE) > 0
                || original.call(stack, ability);
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D", ordinal = 1))
    private double createcybernetics$applySweepingEdge(Player player, Holder<Attribute> attribute, Operation<Double> original) {
        int level = CyberwareEnchantments.level(MantisBladeAttack.weapon(player), Enchantments.SWEEPING_EDGE);
        return original.call(player, attribute) + (double) level / (level + 1);
    }
}

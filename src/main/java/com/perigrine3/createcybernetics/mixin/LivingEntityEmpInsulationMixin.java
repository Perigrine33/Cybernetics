package com.perigrine3.createcybernetics.mixin;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.CyberwareAccess;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.ModMobAttachments;
import com.perigrine3.createcybernetics.common.enchantment.CyberwareEnchantments;
import com.perigrine3.createcybernetics.effect.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityEmpInsulationMixin {

    @ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), argsOnly = true)
    private MobEffectInstance createcybernetics$shortenEmp(MobEffectInstance effect) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity.level().isClientSide || !effect.getEffect().equals(ModEffects.EMP)
                || effect.getDuration() <= 0) return effect;
        if (entity instanceof Player ? !entity.hasData(ModAttachments.CYBERWARE)
                : !entity.hasData(ModMobAttachments.CYBERENTITY_CYBERWARE)) return effect;

        InstalledCyberware[] skin = CyberwareAccess.getAll(entity).get(CyberwareSlot.SKIN);
        if (skin == null) return effect;

        int insulation = 0;
        for (InstalledCyberware implant : skin) {
            if (implant != null && !implant.isBroken()) {
                insulation = Math.max(insulation, CyberwareEnchantments.level(implant.getItem(), CyberwareEnchantments.INSULATION));
            }
        }
        if (insulation <= 0) return effect;

        int duration = Math.max(1, Math.round(effect.getDuration() * (1.0F - 0.07F * Math.min(3, insulation))));
        MobEffectInstance shortened = new MobEffectInstance(effect.getEffect(), duration, effect.getAmplifier(),
                effect.isAmbient(), effect.isVisible(), effect.showIcon());
        shortened.getCures().clear();
        shortened.getCures().addAll(effect.getCures());
        return shortened;
    }
}

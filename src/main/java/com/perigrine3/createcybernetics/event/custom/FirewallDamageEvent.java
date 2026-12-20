package com.perigrine3.createcybernetics.event.custom;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramExecutionManager;
import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramRegistry;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.entity.custom.TechnomancerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class FirewallDamageEvent {
    private static final String REFLECTED_DAMAGE_FLAG = "CreateCyberneticsFirewallReflecting";

    private FirewallDamageEvent() {}

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();

        if (target instanceof ServerPlayer player) {
            if (!MacroprogramExecutionManager.isActive(player, MacroprogramRegistry.FIREWALL.id())) return;
        } else if (!(target instanceof TechnomancerEntity tech && tech.reflecting())) {
            return;
        }
        if (!target.isUsingItem() || !target.getUseItem().is(ModItems.MATERIALIZED_FIREWALL.get())) return;
        if (target.getPersistentData().getBoolean(REFLECTED_DAMAGE_FLAG)) return;

        Entity sourceEntity = event.getSource().getEntity();

        if (!(sourceEntity instanceof LivingEntity attacker)) return;
        if (attacker == target || attacker.getPersistentData().getBoolean(REFLECTED_DAMAGE_FLAG)) return;

        float reflectedDamage = event.getAmount();

        event.setCanceled(true);

        target.getPersistentData().putBoolean(REFLECTED_DAMAGE_FLAG, true);

        try {
            DamageSource reflectedSource = target instanceof ServerPlayer player
                    ? player.damageSources().playerAttack(player) : target.damageSources().mobAttack(target);
            attacker.hurt(reflectedSource, reflectedDamage);
        } finally {
            target.getPersistentData().remove(REFLECTED_DAMAGE_FLAG);
        }
    }
}
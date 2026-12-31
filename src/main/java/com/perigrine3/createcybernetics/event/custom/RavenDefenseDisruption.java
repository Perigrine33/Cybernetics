package com.perigrine3.createcybernetics.event.custom;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.util.CyberwareAttributeHelper;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public final class RavenDefenseDisruption {

    private static final String UNTIL = "CreateCyberneticsRavenDisruptionUntil";
    private static final int DURATION = 80;
    private static final ResourceLocation PENALTY =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "raven_disruption");

    private RavenDefenseDisruption() {
    }

    public static void apply(ServerPlayer player) {
        player.getPersistentData().putLong(UNTIL, player.level().getGameTime() + DURATION);
        var shield = ModItems.MATERIALIZED_FIREWALL.get();
        if (player.getUseItem().is(shield)) {
            player.stopUsingItem();
        }
        player.getCooldowns().addCooldown(shield, DURATION);
        update(player, true);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        long until = player.getPersistentData().getLong(UNTIL);
        if (until == 0) return;
        boolean active = player.level().getGameTime() < until;
        if (!active) {
            player.getPersistentData().remove(UNTIL);
        }
        update(player, active);
    }

    private static void update(ServerPlayer player, boolean active) {
        offsetBonus(player, Attributes.ARMOR, active);
        offsetBonus(player, Attributes.ARMOR_TOUGHNESS, active);
    }

    private static void offsetBonus(ServerPlayer player, Holder<Attribute> attribute, boolean active) {
        var instance = player.getAttribute(attribute);
        if (instance == null) return;
        double amount = active ? -CyberwareAttributeHelper.defensiveBonus(player, attribute) : 0;
        var current = instance.getModifier(PENALTY);
        if (current != null && current.amount() == amount) return;
        if (current != null) {
            instance.removeModifier(PENALTY);
        }
        if (amount != 0) {
            instance.addTransientModifier(new AttributeModifier(PENALTY, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }
}

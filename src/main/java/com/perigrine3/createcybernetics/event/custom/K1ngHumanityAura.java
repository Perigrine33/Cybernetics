package com.perigrine3.createcybernetics.event.custom;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.common.attributes.ModAttributes;
import com.perigrine3.createcybernetics.common.humanity.DataIntegrityHandler;
import com.perigrine3.createcybernetics.common.humanity.HumanityAttributeModifiers;
import com.perigrine3.createcybernetics.entity.custom.K1ngEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public final class K1ngHumanityAura {

    private static final ResourceLocation AURA = ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "k1ng_aura");
    private static final double RANGE = 32;
    private static final double FULL_STRENGTH = 3;

    private K1ngHumanityAura() {
    }

    // Updating from the player also clears the penalty when the boss dies or unloads.
    @SubscribeEvent
    public static void update(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 5 != 0) return;
        var humanity = player.getAttribute(ModAttributes.HUMANITY);
        if (humanity == null) return;

        int penalty = penaltyFor(player);
        AttributeModifier previous = humanity.getModifier(AURA);
        if (previous != null && previous.amount() == -penalty) return;
        if (previous != null) {
            humanity.removeModifier(AURA);
        }
        if (penalty > 0) {
            humanity.addTransientModifier(new AttributeModifier(AURA, -penalty, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private static int penaltyFor(ServerPlayer player) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) return 0;
        double nearest = RANGE;
        for (K1ngEntity king : player.level().getEntitiesOfClass(K1ngEntity.class, player.getBoundingBox().inflate(RANGE))) {
            if (king.isAlive()) {
                nearest = Math.min(nearest, player.distanceTo(king));
            }
        }
        if (nearest >= RANGE || DataIntegrityHandler.usesDataIntegrity(player)) return 0;
        double fraction = Mth.clampedMap(nearest, FULL_STRENGTH, RANGE, 0.5, 0);
        return Mth.floor(HumanityAttributeModifiers.getBase(player) * fraction);
    }
}

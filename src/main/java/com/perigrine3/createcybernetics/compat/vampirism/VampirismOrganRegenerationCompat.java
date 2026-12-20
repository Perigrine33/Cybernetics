package com.perigrine3.createcybernetics.compat.vampirism;

import com.perigrine3.createcybernetics.ConfigValues;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareDurabilityCategory;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.durability.CyberwareDurabilityManager;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class VampirismOrganRegenerationCompat {

    private VampirismOrganRegenerationCompat() {}

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event) {
        if (!VampirismCompat.isLoaded()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!VampirismCompat.isBloodRegenerationHeal(player, event.getAmount())) return;

        int amount = ConfigValues.REGENERATION_DURABILITY_REPAIR;
        if (amount <= 0 || !player.hasData(ModAttachments.CYBERWARE)) return;

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        data.getAll().forEach((slot, implants) -> {
            if (implants == null) return;
            for (var installed : implants) {
                if (installed == null) continue;
                var stack = installed.getItem();
                if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof ICyberwareItem item)) continue;

                var category = item.getDurabilityCategory(stack, slot);
                if (category == CyberwareDurabilityCategory.DEFAULT_ORGAN
                        || (category == CyberwareDurabilityCategory.WETWARE && item.replacesOrgan(stack, slot))) {
                    CyberwareDurabilityManager.repair(player, data, installed, amount);
                }
            }
        });
    }
}

package com.perigrine3.createcybernetics.common.cyberware;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.CyberwareAccess;
import com.perigrine3.createcybernetics.common.durability.CyberwareDurabilityManager;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile.CapabilityFlag;
import com.perigrine3.createcybernetics.common.scheduling.CyberwareProfileManager;
import com.perigrine3.createcybernetics.item.cyberware.CustomCyberwareItem;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class CustomCyberwareAttributes {
    private record Key(Holder<Attribute> attribute, ResourceLocation id) {}

    private static final Map<LivingEntity, Map<Key, AttributeModifier>> APPLIED = new WeakHashMap<>();

    private CustomCyberwareAttributes() {}

    public static void update(Player player, PlayerCyberwareData data) {
        if (APPLIED.containsKey(player)
                || CyberwareProfileManager.getProfile(player, data).hasCapability(CapabilityFlag.CUSTOM_CYBERWARE)) {
            update(player, data.getAll().values());
        }
    }

    public static void update(LivingEntity entity, Iterable<InstalledCyberware[]> slots) {
        Map<Key, AttributeModifier> desired = null;
        if (entity.isAlive()) {
            for (InstalledCyberware[] group : slots) {
                if (group == null) continue;
                for (int index = 0; index < group.length; index++) {
                    InstalledCyberware implant = group[index];
                    if (implant == null) continue;

                    var entry = CustomCyberwareItem.getEntry(implant.getItem());
                    if (entry == null || !entry.definition().slots().contains(implant.getSlot())
                            || entry.definition().modifiers().isEmpty()
                            || (entry.definition().energyPerTick() > 0 && (!(entity instanceof Player) || !implant.isPowered()))
                            || !CyberwareAccess.isEnabled(entity, implant.getSlot(), index)
                            || !CyberwareDurabilityManager.isFunctional(entity, implant)) continue;

                    if (desired == null) desired = new LinkedHashMap<>();
                    var modifiers = entry.definition().modifiers();
                    for (int ordinal = 0; ordinal < modifiers.size(); ordinal++) {
                        var spec = modifiers.get(ordinal);
                        if (entity.getAttribute(spec.attribute()) == null) continue;

                        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID,
                                "custom_cyberware/" + implant.getSlot().ordinal() + "/" + index + "/" + ordinal);
                        desired.put(new Key(spec.attribute(), id), new AttributeModifier(id, spec.amount(), spec.operation()));
                    }
                }
            }
        }

        var previous = APPLIED.get(entity);
        if (previous != null) {
            for (Key key : previous.keySet()) {
                if (desired != null && desired.containsKey(key)) continue;
                var attribute = entity.getAttribute(key.attribute());
                if (attribute != null) attribute.removeModifier(key.id());
            }
        }

        if (desired != null && !desired.isEmpty()) {
            desired.forEach((key, modifier) -> {
                var attribute = entity.getAttribute(key.attribute());
                if (!modifier.equals(attribute.getModifier(key.id()))) {
                    attribute.removeModifier(key.id());
                    attribute.addTransientModifier(modifier);
                }
            });
            APPLIED.put(entity, desired);
        } else if (previous != null) {
            APPLIED.remove(entity);
        }

        if ((previous != null || desired != null) && entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
    }
}

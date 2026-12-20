package com.perigrine3.createcybernetics.common.enchantment;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.CyberwareAccess;
import com.perigrine3.createcybernetics.common.durability.CyberwareDurabilityData;
import com.perigrine3.createcybernetics.item.cyberware.CustomCyberwareItem;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

public final class CyberwareEnchantments {
    public static final ResourceKey<Enchantment> OVERAMP = key("overamp");
    public static final ResourceKey<Enchantment> ION_RECURRENCE = key("ion_recurrence");
    public static final ResourceKey<Enchantment> ACCELERATION = key("acceleration");
    public static final ResourceKey<Enchantment> GENERATION = key("generation");
    public static final ResourceKey<Enchantment> STANDBY = key("standby");
    public static final ResourceKey<Enchantment> FAILOVER = key("failover");
    public static final ResourceKey<Enchantment> INSULATION = key("insulation");
    public static final ResourceKey<Enchantment> SURGE_RECOVERY = key("surge_recovery");
    public static final ResourceKey<Enchantment> HEAT_SINK = key("heat_sink");
    public static final ResourceKey<Enchantment> RECYCLING = key("recycling");
    public static final ResourceKey<Enchantment> REDUNDANCY = key("redundancy");
    public static final ResourceKey<Enchantment> INTEGRATION = key("integration");

    private static final TagKey<Item> CONTINUOUS_DRAW = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("createcybernetics", "enchantable/continuous_draw"));

    private CyberwareEnchantments() {}

    private static ResourceKey<Enchantment> key(String name) {
        return ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath("createcybernetics", name));
    }

    public static boolean isCyberware(ItemStack stack) {
        return stack.getItem() instanceof ICyberwareItem && !CyberwareDurabilityData.isBiological(stack);
    }

    public static boolean supportsProtection(CyberwareSlot slot) {
        return switch (slot) {
            case LARM, RARM, LLEG, RLEG, SKIN -> true;
            default -> false;
        };
    }

    public static boolean supportsProtection(ItemStack stack) {
        return stack.getItem() instanceof ICyberwareItem implant
                && implant.getSupportedSlots(stack).stream().anyMatch(CyberwareEnchantments::supportsProtection);
    }

    public static boolean appliesToImplants(Holder<Enchantment> enchantment) {
        return enchantment.is(Enchantments.UNBREAKING) || enchantment.is(Enchantments.MENDING)
                || enchantment.is(Enchantments.PROTECTION) || enchantment.is(OVERAMP)
                || enchantment.is(ION_RECURRENCE) || enchantment.is(ACCELERATION) || enchantment.is(GENERATION)
                || enchantment.is(Enchantments.EFFICIENCY) || enchantment.is(STANDBY) || enchantment.is(FAILOVER)
                || enchantment.is(INSULATION) || enchantment.is(SURGE_RECOVERY) || enchantment.is(HEAT_SINK)
                || enchantment.is(RECYCLING) || enchantment.is(REDUNDANCY) || enchantment.is(INTEGRATION);
    }

    public static boolean supportsEfficiency(ItemStack stack) {
        if (stack.getItem() instanceof CustomCyberwareItem item) {
            return item.getSupportedSlots(stack).stream().anyMatch(slot -> item.getEnergyUsedPerTick(null, stack, slot) > 0);
        }
        return stack.is(CONTINUOUS_DRAW);
    }

    public static int efficiency(ItemStack stack) {
        int efficiency = level(stack, Enchantments.EFFICIENCY);
        return efficiency > 0 && supportsEfficiency(stack) ? Math.min(5, efficiency) : 0;
    }

    public static int activationCost(ItemStack stack, int cost) {
        int standby = Math.min(3, customLevel(stack, STANDBY));
        return (int) ((cost * (100L - 10L * standby) + 50) / 100);
    }

    public static int humanityCost(ItemStack stack, int cost) {
        return cost > 0 && level(stack, INTEGRATION) > 0 ? Math.max(1, cost - 5) : cost;
    }

    public static int level(ItemStack stack, ResourceKey<Enchantment> key) {
        return level(stack, key, false);
    }

    public static int customLevel(ItemStack stack, ResourceKey<Enchantment> key) {
        return level(stack, key, true);
    }

    private static int level(ItemStack stack, ResourceKey<Enchantment> key, boolean checkSupportedItems) {
        if (!stack.isEnchanted() || !isCyberware(stack)) return 0;

        var enchantments = stack.getTagEnchantments();
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            if (enchantment.is(key) && (!checkSupportedItems || stack.is(enchantment.value().definition().supportedItems()))) {
                return enchantments.getLevel(enchantment);
            }
        }
        return 0;
    }

    public static int cooldown(ItemStack stack, int ticks) {
        return customLevel(stack, ACCELERATION) > 0 ? Math.round(ticks * 0.7F) : ticks;
    }

    public static int cooldown(LivingEntity entity, CyberwareSlot slot, Item implant, int ticks) {
        return cooldown(installedStack(entity, slot, implant), ticks);
    }

    public static ItemStack installedStack(LivingEntity entity, CyberwareSlot slot, Item implant) {
        InstalledCyberware[] installed = CyberwareAccess.getAll(entity).get(slot);
        if (installed != null) {
            for (InstalledCyberware entry : installed) {
                if (entry != null && entry.getItem().is(implant)
                        && CyberwareAccess.isEnabled(entity, slot, entry.getIndex())) {
                    return entry.getItem();
                }
            }
        }
        return ItemStack.EMPTY;
    }
}

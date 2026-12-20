package com.perigrine3.createcybernetics.common.energy;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.enchantment.CyberwareEnchantments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class EnergyFailover {
    private static final String SPENT = "CreateCyberneticsFailoverSpent";

    private EnergyFailover() {}

    public static int release(Map<CyberwareSlot, InstalledCyberware[]> loadout, LivingEntity entity,
                              int shortage, boolean spend) {
        int released = 0;
        List<ItemStack> batteries = spend ? new ArrayList<>() : List.of();
        for (InstalledCyberware[] implants : loadout.values()) {
            if (implants == null) continue;
            for (InstalledCyberware implant : implants) {
                if (implant == null || implant.isBroken()) continue;
                ItemStack stack = implant.getItem();
                if (CyberwareEnchantments.customLevel(stack, CyberwareEnchantments.FAILOVER) == 0
                        || isSpent(stack) || !(stack.getItem() instanceof ICyberwareItem battery)) continue;

                int reserve = battery.getEnergyCapacity(entity, stack, implant.getSlot()) / 20;
                if (reserve <= 0) continue;

                released += reserve;
                if (spend) batteries.add(stack);
                if (released >= shortage) {
                    for (ItemStack source : batteries) {
                        CustomData.update(DataComponents.CUSTOM_DATA, source, tag -> tag.putBoolean(SPENT, true));
                    }
                    return released;
                }
            }
        }
        return 0;
    }

    public static void onRecharge(Map<CyberwareSlot, InstalledCyberware[]> loadout, int before, int after, int capacity) {
        if (before > capacity / 2 || after <= capacity / 2) return;

        for (InstalledCyberware[] implants : loadout.values()) {
            if (implants == null) continue;
            for (InstalledCyberware implant : implants) {
                if (implant == null) continue;
                ItemStack stack = implant.getItem();
                if (isSpent(stack)) {
                    CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(SPENT));
                }
            }
        }
    }

    private static boolean isSpent(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(SPENT);
    }
}

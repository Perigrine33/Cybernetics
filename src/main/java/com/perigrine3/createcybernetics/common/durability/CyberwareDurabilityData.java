package com.perigrine3.createcybernetics.common.durability;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.common.enchantment.CyberwareEnchantments;
import com.perigrine3.createcybernetics.item.cyberware.organs.DenseBatteryItem;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;

public final class CyberwareDurabilityData {

    private static final String NBT_DURABILITY = "CreateCyberneticsDurability";
    private static final String NBT_DAMAGE = "CreateCyberneticsDurabilityDamage";
    private static final String NBT_REDUNDANCY_SPENT = "CreateCyberneticsRedundancySpent";
    private static final String NBT_REPAIR_FATIGUE = "CreateCyberneticsRepairFatigue";

    private CyberwareDurabilityData() {}

    public static boolean supportsDurability(ItemStack stack, CyberwareSlot slot) {
        if (stack == null || stack.isEmpty()) return false;
        if (slot == null) return false;
        if (!(stack.getItem() instanceof ICyberwareItem cyberwareItem)) return false;

        return cyberwareItem.getMaxCyberwareDurability(stack, slot) > 0;
    }

    public static boolean isBiological(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;

        return stack.is(ModTags.Items.WETWARE_ITEM);
    }

    public static boolean isBiological(ItemStack stack, CyberwareSlot slot) {
        return isBiological(stack) && supportsDurability(stack, slot);
    }

    public static int getMaxDurability(ItemStack stack, CyberwareSlot slot) {
        if (stack == null || stack.isEmpty()) return 0;
        if (slot == null) return 0;
        if (!(stack.getItem() instanceof ICyberwareItem cyberwareItem)) return 0;

        int base = Math.max(1, cyberwareItem.getMaxCyberwareDurability(stack, slot));
        int unbreaking = CyberwareEnchantments.level(stack, Enchantments.UNBREAKING);
        int ionRecurrence = CyberwareEnchantments.customLevel(stack, CyberwareEnchantments.ION_RECURRENCE);
        return Math.round(base * (1.0F + 0.15F * unbreaking + (ionRecurrence > 0 ? 0.5F : 0.0F)));
    }

    public static int getDurability(ItemStack stack, CyberwareSlot slot) {
        int maxDurability = getMaxDurability(stack, slot);
        if (maxDurability <= 0) return 0;

        CompoundTag tag = getTag(stack);

        if (tag.contains(NBT_DAMAGE)) {
            return Mth.clamp(maxDurability - tag.getInt(NBT_DAMAGE), 0, maxDurability);
        }
        if (tag.contains(NBT_DURABILITY) && stack.getItem() instanceof ICyberwareItem implant) {
            // Legacy Dense Battery stacks stored remaining durability against a 2,500-point cap.
            int base = implant instanceof DenseBatteryItem ? 2500 : Math.max(1, implant.getMaxCyberwareDurability(stack, slot));
            int damage = base - Mth.clamp(tag.getInt(NBT_DURABILITY), 0, base);
            return maxDurability - damage;
        }
        return maxDurability;
    }

    public static void setDurability(ItemStack stack, CyberwareSlot slot, int durability) {
        if (stack == null || stack.isEmpty()) return;

        int maxDurability = getMaxDurability(stack, slot);
        if (maxDurability <= 0) return;

        CompoundTag tag = getTag(stack);
        tag.remove(NBT_DURABILITY);
        tag.putInt(NBT_DAMAGE, maxDurability - Mth.clamp(durability, 0, maxDurability));
        if (durability >= maxDurability) tag.remove(NBT_REDUNDANCY_SPENT);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static boolean spendRedundancy(ItemStack stack) {
        if (CyberwareEnchantments.level(stack, CyberwareEnchantments.REDUNDANCY) == 0) return false;

        CompoundTag tag = getTag(stack);
        if (tag.getBoolean(NBT_REDUNDANCY_SPENT)) return false;
        tag.putBoolean(NBT_REDUNDANCY_SPENT, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return true;
    }

    public static int getRepairFatigue(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;

        return Mth.clamp(getTag(stack).getInt(NBT_REPAIR_FATIGUE), 0, 100);
    }

    public static void setRepairFatigue(ItemStack stack, int fatigue) {
        if (stack == null || stack.isEmpty()) return;

        CompoundTag tag = getTag(stack);
        tag.putInt(NBT_REPAIR_FATIGUE, Mth.clamp(fatigue, 0, 100));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static void fullyRepair(ItemStack stack, CyberwareSlot slot) {
        if (stack == null || stack.isEmpty()) return;
        if (!isBiological(stack, slot)) return;

        setDurability(stack, slot, getMaxDurability(stack, slot));
        setRepairFatigue(stack, 0);
    }

    public static boolean isDamaged(ItemStack stack, CyberwareSlot slot) {
        if (!supportsDurability(stack, slot)) return false;

        int maxDurability = getMaxDurability(stack, slot);
        return getDurability(stack, slot) < maxDurability;
    }

    private static CompoundTag getTag(ItemStack stack) {
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        return customData.copyTag();
    }
}

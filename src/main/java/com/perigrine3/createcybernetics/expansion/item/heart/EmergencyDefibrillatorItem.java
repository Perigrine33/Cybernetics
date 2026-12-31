package com.perigrine3.createcybernetics.expansion.item.heart;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Set;

/**
 * Rechargeable cyber-heart implant that prevents fatal damage by discharging a large
 * fraction of the player's battery capacity, knocking back nearby entities, and entering a long cooldown.
 */
public class EmergencyDefibrillatorItem extends Item implements ICyberwareItem {

    private static final int DEFAULT_HUMANITY_COST = 12;
    private static final int DEFAULT_ENERGY_COST = 5000;

    public EmergencyDefibrillatorItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        com.perigrine3.createcybernetics.expansion.ExpansionTooltips.appendImplantTooltip(tooltip, "heartupgrades_emergency_defibrillator", getHumanityCost());
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.HEART);
    }

    @Override
    public Set<TagKey<Item>> requiresCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(ModTags.Items.HEART_ITEMS);
    }

    @Override
    public Set<Item> incompatibleCyberware(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(ModItems.HEARTUPGRADES_DEFIBRILLATOR.get());
    }

    @Override
    public boolean replacesOrgan() {
        return false;
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans() {
        return Set.of();
    }

    @Override
    public int getHumanityCost() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.humanityCost.get()
                : DEFAULT_HUMANITY_COST;
    }

    @Override
    public int getEnergyUsedPerTick(net.minecraft.world.entity.LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return 0;
    }

    @Override
    public int getEnergyActivationCost(net.minecraft.world.entity.LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.energyCost.get()
                : DEFAULT_ENERGY_COST;
    }

    @Override
    public boolean requiresEnergyToFunction(net.minecraft.world.entity.LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }
}

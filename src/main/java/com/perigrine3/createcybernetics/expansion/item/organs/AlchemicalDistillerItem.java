package com.perigrine3.createcybernetics.expansion.item.organs;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Set;

/**
 * Alchemical Distiller gut implant: stores a potion dose for on-demand injection and extends
 * durations of ingested and administered potion effects.
 */
public class AlchemicalDistillerItem extends Item implements ICyberwareItem {

    public static final int DEFAULT_HUMANITY_COST = 9;
    public static final int DEFAULT_ENERGY_COST = 250;

    public AlchemicalDistillerItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        com.perigrine3.createcybernetics.expansion.ExpansionTooltips.appendImplantTooltip(tooltip, "organsupgrades_alchemicaldistiller", getHumanityCost());
    }

    @Override
    public int getHumanityCost() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.ALCHEMICAL_DISTILLER.humanityCost.get()
                : DEFAULT_HUMANITY_COST;
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.ORGANS);
    }

    @Override
    public Set<TagKey<Item>> requiresCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(ModTags.Items.INTESTINES_ITEMS);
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
    public int getEnergyUsedPerTick(net.minecraft.world.entity.LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return 0;
    }

    @Override
    public int getEnergyActivationCost(net.minecraft.world.entity.LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.ALCHEMICAL_DISTILLER.energyCost.get()
                : DEFAULT_ENERGY_COST;
    }

    @Override
    public boolean requiresEnergyToFunction(net.minecraft.world.entity.LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }
}

package com.perigrine3.createcybernetics.expansion.item.heavychrome;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.common.humanity.HumanityAttributeModifiers;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionTooltips;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeEvents;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Set;

/**
 * Heavy Chrome brain implant providing a dynamic -40% humanity cost discount across all
 * installed implants while powered and un-EMP'd, at the price of a constant heavy FE drain.
 */
public class BrainFilterItem extends Item implements ICyberwareItem {

    private static final int DEFAULT_HUMANITY_COST = 0;
    private static final int DEFAULT_ENERGY_PER_TICK = 12;

    public BrainFilterItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ExpansionTooltips.appendImplantTooltip(tooltip, "brainupgrades_brain_filter", getHumanityCost());
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.BRAIN);
    }

    @Override
    public Set<TagKey<Item>> requiresCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(ModTags.Items.BRAIN_ITEMS);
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
                ? ExpansionConfig.BRAIN_FILTER.humanityCost.get()
                : DEFAULT_HUMANITY_COST;
    }

    @Override
    public int getEnergyUsedPerTick(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.BRAIN_FILTER.energyPerTick.get()
                : DEFAULT_ENERGY_PER_TICK;
    }

    @Override
    public boolean requiresEnergyToFunction(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }

    @Override
    public void onRemoved(LivingEntity entity) {
        if (entity instanceof Player player && !player.level().isClientSide) {
            HumanityAttributeModifiers.clearBonus(player, HeavyChromeEvents.BRAIN_FILTER_BONUS_KEY);
        }
    }

    @Override
    public void onPowerLost(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        if (entity instanceof Player player && !player.level().isClientSide) {
            HumanityAttributeModifiers.clearBonus(player, HeavyChromeEvents.BRAIN_FILTER_BONUS_KEY);
        }
    }
}

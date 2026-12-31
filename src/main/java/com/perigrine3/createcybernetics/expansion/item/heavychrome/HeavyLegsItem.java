package com.perigrine3.createcybernetics.expansion.item.heavychrome;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionTooltips;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeEvents;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Set;

/**
 * Heavy Chrome full leg replacement granting per-leg armor & knockback resistance when supplied
 * with hydraulic pressure and no synthetic skin. Installing 1 or 2 legs also unlocks a shared
 * 9-slot cargo compartment stored on the body.
 */
public class HeavyLegsItem extends Item implements ICyberwareItem {

    private static final int DEFAULT_HUMANITY_COST = 8;
    private static final int DEFAULT_ENERGY_PER_TICK = 3;

    public HeavyLegsItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ExpansionTooltips.appendImplantTooltip(tooltip, "legupgrades_heavy_legs", getHumanityCost());
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.LLEG, CyberwareSlot.RLEG);
    }

    @Override
    public Set<TagKey<Item>> requiresCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of();
    }

    @Override
    public boolean replacesOrgan() {
        return true;
    }

    @Override
    public boolean replacesOrgan(ItemStack stack, CyberwareSlot slot) {
        return slot == CyberwareSlot.LLEG || slot == CyberwareSlot.RLEG;
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans() {
        return Set.of(CyberwareSlot.LLEG, CyberwareSlot.RLEG);
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans(ItemStack stack, CyberwareSlot slot) {
        if (slot == CyberwareSlot.LLEG || slot == CyberwareSlot.RLEG) {
            return Set.of(slot);
        }
        return Set.of();
    }

    @Override
    public TagKey<Item> getReplacedOrganItemTag(ItemStack installedStack, CyberwareSlot slot) {
        if (slot == CyberwareSlot.LLEG) {
            return ModTags.Items.LEFTLEG_ITEMS;
        }
        if (slot == CyberwareSlot.RLEG) {
            return ModTags.Items.RIGHTLEG_ITEMS;
        }
        return null;
    }

    @Override
    public int maxStacksPerSlotType(ItemStack stack, CyberwareSlot slotType) {
        return 1;
    }

    @Override
    public int getHumanityCost() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.HEAVY_LEGS.humanityCost.get()
                : DEFAULT_HUMANITY_COST;
    }

    @Override
    public int getEnergyUsedPerTick(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.HEAVY_LEGS.energyPerTick.get()
                : DEFAULT_ENERGY_PER_TICK;
    }

    @Override
    public boolean requiresEnergyToFunction(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }

    @Override
    public void onRemoved(LivingEntity entity) {
        if (!entity.level().isClientSide) {
            HeavyChromeEvents.clearHeavyLegsModifiers(entity);
        }
    }

    @Override
    public void onPowerLost(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        if (!entity.level().isClientSide) {
            HeavyChromeEvents.clearHeavyLegsModifiers(entity);
        }
    }
}

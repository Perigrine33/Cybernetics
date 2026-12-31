package com.perigrine3.createcybernetics.expansion.item.heavychrome;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionTooltips;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeEvents;
import com.perigrine3.createcybernetics.item.ModItems;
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
 * Heavy Chrome full-borg muscle replacement granting massive scale, strength, speed,
 * armor, and knockback resistance when supplied with powered hydraulic pressure and
 * unconstrained by synthetic skin.
 */
public class HydraulicMusculatureItem extends Item implements ICyberwareItem {

    private static final int DEFAULT_HUMANITY_COST = 14;
    private static final int DEFAULT_ENERGY_PER_TICK = 6;

    public HydraulicMusculatureItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ExpansionTooltips.appendImplantTooltip(tooltip, "muscleupgrades_hydraulic_musculature", getHumanityCost());
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.MUSCLE);
    }

    @Override
    public Set<Item> incompatibleCyberware(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(
                ModItems.MUSCLEUPGRADES_SYNTHMUSCLE.get(),
                ModItems.SCAVENGED_SYNTHMUSCLE.get(),
                ModItems.WETWARE_RAVAGERTENDONS.get(),
                ModItems.WETWARE_GOOEYMUSCLE.get(),
                ModItems.WETWARE_ELECTROCYTEMUSCLE.get(),
                ModItems.BODYPART_MUSCLE.get(),
                ModItems.BODYPART_SCULKMUSCLE.get()
        );
    }

    @Override
    public boolean replacesOrgan() {
        return true;
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans() {
        return Set.of(CyberwareSlot.MUSCLE);
    }

    @Override
    public TagKey<Item> getReplacedOrganItemTag(ItemStack installedStack, CyberwareSlot slot) {
        return ModTags.Items.MUSCLE_ITEMS;
    }

    @Override
    public int getHumanityCost() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.HYDRAULIC_MUSCULATURE.humanityCost.get()
                : DEFAULT_HUMANITY_COST;
    }

    @Override
    public int getEnergyUsedPerTick(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.HYDRAULIC_MUSCULATURE.energyPerTick.get()
                : DEFAULT_ENERGY_PER_TICK;
    }

    @Override
    public boolean requiresEnergyToFunction(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }

    @Override
    public void onInstalled(LivingEntity entity) {
        if (!entity.level().isClientSide) {
            HeavyChromeEvents.clearHydraulicMusculatureModifiers(entity);
        }
    }

    @Override
    public void onRemoved(LivingEntity entity) {
        HeavyChromeEvents.clearHydraulicMusculatureModifiers(entity);
    }

    @Override
    public void onPowerLost(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        HeavyChromeEvents.clearHydraulicMusculatureModifiers(entity);
    }
}

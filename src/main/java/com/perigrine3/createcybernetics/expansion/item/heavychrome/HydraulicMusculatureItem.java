package com.perigrine3.createcybernetics.expansion.item.heavychrome;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.ExpansionTooltips;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeEvents;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeHelper;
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
 * Heavy Chrome muscle replacement granting hidden-particle Strength and Haste effects
 * when powered, supported by a Hydraulic Module in the LUNGS slot, plated with
 * Isothermal Plating or Metal Plating in the SKIN slot, and free of SynthSkin.
 * Does not modify {@code Attributes.SCALE}.
 */
public class HydraulicMusculatureItem extends Item implements ICyberwareItem {

    private static final int DEFAULT_HUMANITY_COST = 14;
    private static final int DEFAULT_ENERGY_PER_TICK = 6;
    private static final int DEFAULT_EXTRA_ENERGY_PER_TICK = 4;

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
    public Set<Item> requiresCyberware(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(ExpansionItems.LUNGSUPGRADES_HYDRAULIC_MODULE.get());
    }

    @Override
    public Set<TagKey<Item>> requiresCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(HeavyChromeHelper.HYDRAULIC_SKIN_PLATING_TAG);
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
                ModItems.BODYPART_SCULKMUSCLE.get(),
                ModItems.SKINUPGRADES_SYNTHSKIN.get(),
                ModItems.SCAVENGED_SYNTHSKIN.get()
        );
    }

    @Override
    public boolean meetsCyberwareRequirements(PlayerCyberwareData data, ItemStack installedStack, CyberwareSlot slot) {
        if (data == null) {
            return false;
        }
        if (!data.hasSpecificItem(ExpansionItems.LUNGSUPGRADES_HYDRAULIC_MODULE.get(), CyberwareSlot.LUNGS)) {
            return false;
        }
        boolean hasRequiredPlating =
                data.hasSpecificItem(ModItems.SKINUPGRADES_NETHERITEPLATING.get(), CyberwareSlot.SKIN)
                        || data.hasSpecificItem(ModItems.SKINUPGRADES_METALPLATING.get(), CyberwareSlot.SKIN);
        if (!hasRequiredPlating) {
            return false;
        }
        return !data.hasSpecificItem(ModItems.SKINUPGRADES_SYNTHSKIN.get(), CyberwareSlot.SKIN)
                && !data.hasSpecificItem(ModItems.SCAVENGED_SYNTHSKIN.get(), CyberwareSlot.SKIN);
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
        if (ExpansionConfig.SPEC.isLoaded()) {
            return ExpansionConfig.HYDRAULIC_MUSCULATURE.energyPerTick.get()
                    + ExpansionConfig.HYDRAULIC_MUSCULATURE.extraEnergyPerTick.get();
        }
        return DEFAULT_ENERGY_PER_TICK + DEFAULT_EXTRA_ENERGY_PER_TICK;
    }

    @Override
    public boolean requiresEnergyToFunction(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }

    @Override
    public void onInstalled(LivingEntity entity) {
        if (!entity.level().isClientSide) {
            HeavyChromeEvents.clearHydraulicMusculatureState(entity);
        }
    }

    @Override
    public void onRemoved(LivingEntity entity) {
        HeavyChromeEvents.clearHydraulicMusculatureState(entity);
    }

    @Override
    public void onPowerLost(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        HeavyChromeEvents.clearHydraulicMusculatureState(entity);
    }
}

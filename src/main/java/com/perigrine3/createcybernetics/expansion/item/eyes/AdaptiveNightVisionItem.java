package com.perigrine3.createcybernetics.expansion.item.eyes;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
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
 * Eye implant that automatically grants night vision in low light.
 * Conditional energy drain is handled by {@code EyesExpansionEvents} only while below the light threshold.
 */
public class AdaptiveNightVisionItem extends Item implements ICyberwareItem {

    private static final int DEFAULT_HUMANITY_COST = 4;
    private static final int DEFAULT_ENERGY_PER_TICK = 3;
    private static final int DEFAULT_LIGHT_THRESHOLD = 7;

    public AdaptiveNightVisionItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        com.perigrine3.createcybernetics.expansion.ExpansionTooltips.appendImplantTooltip(tooltip, "eyeupgrades_adaptivenightvision", getHumanityCost());
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.EYES);
    }

    @Override
    public Set<TagKey<Item>> requiresCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(ModTags.Items.EYE_REPLACEMENTS);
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
                ? ExpansionConfig.ADAPTIVE_NIGHT_VISION.humanityCost.get()
                : DEFAULT_HUMANITY_COST;
    }

    @Override
    public int getEnergyUsedPerTick(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        if (entity == null) {
            return 0;
        }
        int lightThreshold = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.ADAPTIVE_NIGHT_VISION.lightThreshold.get()
                : DEFAULT_LIGHT_THRESHOLD;
        if (entity.level().getMaxLocalRawBrightness(entity.blockPosition()) >= lightThreshold) {
            return 0;
        }
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.ADAPTIVE_NIGHT_VISION.energyPerTick.get()
                : DEFAULT_ENERGY_PER_TICK;
    }

    @Override
    public boolean requiresEnergyToFunction(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }
}

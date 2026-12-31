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
 * Eye implant that unlocks toggleable thermal vision.
 * Energy drain and heat buildup are managed by {@code ExpansionOverheatHandler} while active.
 */
public class ThermalScannerItem extends Item implements ICyberwareItem {

    private static final int DEFAULT_HUMANITY_COST = 8;
    private static final int DEFAULT_ENERGY_PER_TICK = 10;

    public ThermalScannerItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        com.perigrine3.createcybernetics.expansion.ExpansionTooltips.appendImplantTooltip(tooltip, "eyeupgrades_thermalscanner", getHumanityCost());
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
                ? ExpansionConfig.THERMAL_OPTICS.humanityCost.get()
                : DEFAULT_HUMANITY_COST;
    }

    @Override
    public int getEnergyUsedPerTick(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        if (entity instanceof net.minecraft.world.entity.player.Player player
                && player.hasData(com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments.EXPANSION_STATE)
                && com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments.get(player).isThermalVisionActive()) {
            return ExpansionConfig.SPEC.isLoaded()
                    ? ExpansionConfig.THERMAL_OPTICS.energyPerTick.get()
                    : DEFAULT_ENERGY_PER_TICK;
        }
        return 0;
    }

    @Override
    public boolean requiresEnergyToFunction(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }
}

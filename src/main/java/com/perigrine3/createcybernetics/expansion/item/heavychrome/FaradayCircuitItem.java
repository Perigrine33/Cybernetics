package com.perigrine3.createcybernetics.expansion.item.heavychrome;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionTooltips;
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
 * Heavy Chrome brain implant providing hardware-level immunity to quickhacks and EMP
 * at the cost of strict mutual incompatibility with cyberdecks and programs.
 */
public class FaradayCircuitItem extends Item implements ICyberwareItem {

    private static final int DEFAULT_HUMANITY_COST = 8;
    private static final int DEFAULT_ENERGY_PER_TICK = 2;

    public FaradayCircuitItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ExpansionTooltips.appendImplantTooltip(tooltip, "brainupgrades_faraday_circuit", getHumanityCost());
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
    public Set<Item> incompatibleCyberware(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(
                ModItems.BRAINUPGRADES_CYBERDECK.get(),
                ModItems.SCAVENGED_CYBERDECK.get(),
                ModItems.BRAINUPGRADES_RAMDECK.get(),
                ModItems.SCAVENGED_RAMDECK.get()
        );
    }

    @Override
    public Set<TagKey<Item>> incompatibleCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(
                ModTags.Items.QUICKHACK_SHARDS,
                ModTags.Items.MACROPROGRAMS,
                ModTags.Items.MICROPROGRAM_SHARDS
        );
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
                ? ExpansionConfig.FARADAY_CIRCUIT.humanityCost.get()
                : DEFAULT_HUMANITY_COST;
    }

    @Override
    public int getEnergyUsedPerTick(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.FARADAY_CIRCUIT.energyPerTick.get()
                : DEFAULT_ENERGY_PER_TICK;
    }

    @Override
    public boolean requiresEnergyToFunction(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }
}

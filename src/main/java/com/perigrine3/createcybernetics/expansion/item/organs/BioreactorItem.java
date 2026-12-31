package com.perigrine3.createcybernetics.expansion.item.organs;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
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
 * Bio-Reactor: full intestines replacement that safely digests organic matter
 * into hunger, saturation, and cyberware energy with no penalty to regular food.
 */
public class BioreactorItem extends Item implements ICyberwareItem {

    public static final int DEFAULT_HUMANITY_COST = 12;

    public BioreactorItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        com.perigrine3.createcybernetics.expansion.ExpansionTooltips.appendImplantTooltip(tooltip, "organsupgrades_bioreactor", getHumanityCost());
    }

    @Override
    public int getHumanityCost() {
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.BIO_REACTOR.humanityCost.get()
                : DEFAULT_HUMANITY_COST;
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.ORGANS);
    }

    @Override
    public boolean replacesOrgan() {
        return true;
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans() {
        return Set.of(CyberwareSlot.ORGANS);
    }

    @Override
    public TagKey<Item> getReplacedOrganItemTag(ItemStack installedStack, CyberwareSlot slot) {
        return ModTags.Items.INTESTINES_ITEMS;
    }

    @Override
    public Set<Item> incompatibleCyberware(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(
                ModItems.BODYPART_INTESTINES.get(),
                ModItems.ORGANSUPGRADES_OREGRINDER.get(),
                ExpansionItems.ORGANSUPGRADES_STEAMBOILER.get()
        );
    }

    @Override
    public Set<TagKey<Item>> sameSlotIncompatibleCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(ModTags.Items.INTESTINES_ITEMS);
    }

    @Override
    public int getEnergyGeneratedPerTick(net.minecraft.world.entity.LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return 0;
    }

    @Override
    public int getEnergyUsedPerTick(net.minecraft.world.entity.LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return 0;
    }

    @Override
    public boolean requiresEnergyToFunction(net.minecraft.world.entity.LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return false;
    }
}

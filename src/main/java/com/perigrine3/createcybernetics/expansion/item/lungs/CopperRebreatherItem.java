package com.perigrine3.createcybernetics.expansion.item.lungs;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Set;

/**
 * Passive lung implant that replenishes air supply while submerged underwater at an energy cost.
 */
public class CopperRebreatherItem extends Item implements ICyberwareItem {

    private static final int DEFAULT_HUMANITY_COST = 4;
    private static final int DEFAULT_ENERGY_PER_TICK_UNDERWATER = 3;

    public CopperRebreatherItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (Screen.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.createcybernetics.humanity", getHumanityCost())
                    .withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("tooltip.createcybernetics.lungsupgrades_copperrebreather.desc")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.LUNGS);
    }

    @Override
    public Set<TagKey<Item>> requiresCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(ModTags.Items.LUNGS_ITEMS);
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
                ? ExpansionConfig.COPPER_REBREATHER.humanityCost.get()
                : DEFAULT_HUMANITY_COST;
    }

    @Override
    public int getEnergyUsedPerTick(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        if (entity == null || !entity.isEyeInFluid(FluidTags.WATER)) {
            return 0;
        }
        return ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.COPPER_REBREATHER.energyPerTickUnderwater.get()
                : DEFAULT_ENERGY_PER_TICK_UNDERWATER;
    }

    @Override
    public boolean requiresEnergyToFunction(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }
}

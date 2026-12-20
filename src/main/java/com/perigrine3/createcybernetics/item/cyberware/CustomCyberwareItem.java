package com.perigrine3.createcybernetics.item.cyberware;

import com.perigrine3.createcybernetics.common.enchantment.CyberwareEnchantments;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.cyberware.CustomCyberwareDefinition;
import com.perigrine3.createcybernetics.component.ModDataComponents;
import com.perigrine3.createcybernetics.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;

import java.util.List;
import java.util.Set;

public final class CustomCyberwareItem extends Item implements ICyberwareItem {
    public CustomCyberwareItem(Properties properties) {
        super(properties);
    }

    public static ItemStack createStack(ResourceLocation id, CustomCyberwareDefinition definition) {
        ItemStack stack = new ItemStack(ModItems.CUSTOM_CYBERWARE.get());
        stack.set(ModDataComponents.CUSTOM_CYBERWARE, new CustomCyberwareDefinition.Entry(id, definition));
        if (definition.customModelData() > 0) {
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(definition.customModelData()));
        }
        return stack;
    }

    public static CustomCyberwareDefinition.Entry getEntry(ItemStack stack) {
        return stack.getItem() instanceof CustomCyberwareItem ? stack.get(ModDataComponents.CUSTOM_CYBERWARE) : null;
    }

    public static boolean isSameImplant(ItemStack first, ItemStack second) {
        if (!ItemStack.isSameItem(first, second)) return false;
        if (!(first.getItem() instanceof CustomCyberwareItem)) return true;

        var firstEntry = getEntry(first);
        var secondEntry = getEntry(second);
        return firstEntry != null && secondEntry != null && firstEntry.id().equals(secondEntry.id());
    }

    @Override
    public Component getName(ItemStack stack) {
        var entry = getEntry(stack);
        return entry == null ? super.getName(stack) : Component.literal(entry.definition().name());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        var entry = getEntry(stack);
        if (entry == null) return;

        var definition = entry.definition();
        definition.description().filter(description -> !description.isBlank()).ifPresent(description ->
                description.lines().forEach(line -> tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY))));
        tooltip.add(Component.translatable("tooltip.createcybernetics.humanity", getHumanityCost(stack))
                .withStyle(ChatFormatting.GOLD));
        if (definition.energyCapacity() > 0) {
            tooltip.add(Component.translatable("tooltip.createcybernetics.custom_cyberware.energy_capacity",
                    definition.energyCapacity()).withStyle(ChatFormatting.DARK_RED));
        }
        if (definition.energyGeneratedPerTick() > 0) {
            tooltip.add(Component.translatable("tooltip.createcybernetics.custom_cyberware.energy_generated_per_tick",
                    definition.energyGeneratedPerTick()).withStyle(ChatFormatting.DARK_RED));
        }
        if (definition.energyPerTick() > 0) {
            tooltip.add(Component.translatable("tooltip.createcybernetics.custom_cyberware.energy_per_tick",
                    definition.energyPerTick()).withStyle(ChatFormatting.DARK_RED));
        }
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of();
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots(ItemStack stack) {
        var entry = getEntry(stack);
        return entry == null ? Set.of() : entry.definition().slots();
    }

    @Override
    public boolean supportsSlot(ItemStack stack, CyberwareSlot slot) {
        var entry = getEntry(stack);
        return entry != null && entry.definition().slots().contains(slot);
    }

    @Override
    public boolean surgeryInstallable(ItemStack stack) {
        return getEntry(stack) != null;
    }

    @Override
    public boolean surgeryInstallable() {
        return false;
    }

    @Override
    public boolean replacesOrgan() {
        return false;
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans() {
        return Set.of();
    }

    public static CustomCyberwareDefinition.Organ getReplacement(ItemStack stack, CyberwareSlot slot) {
        var entry = getEntry(stack);
        return entry == null ? null : entry.definition().replacementFor(slot).orElse(null);
    }

    @Override
    public boolean replacesOrgan(ItemStack stack, CyberwareSlot slot) {
        return getReplacement(stack, slot) != null;
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans(ItemStack stack, CyberwareSlot slot) {
        return replacesOrgan(stack, slot) ? Set.of(slot) : Set.of();
    }

    @Override
    public TagKey<Item> getReplacedOrganItemTag(ItemStack stack, CyberwareSlot slot) {
        var organ = getReplacement(stack, slot);
        return organ == null ? null : organ.tag();
    }

    public boolean canInstallAt(ItemStack stack, ItemStack existing, CyberwareSlot slot, int index) {
        if (!supportsSlot(stack, slot)) return false;
        var organ = getReplacement(stack, slot);
        return organ == null || (existing.isEmpty() ? index == organ.index()
                : matchesCyberwareTagAsInstalled(existing, slot, organ.tag()));
    }

    public int findReplacementPosition(ItemStack incoming, InstalledCyberware[] installed, CustomCyberwareDefinition.Organ organ) {
        int replacement = -1;
        for (int index = 0; index < installed.length; index++) {
            var candidate = installed[index];
            if (candidate == null) continue;
            if (isSameImplant(candidate.getItem(), incoming)) return -1;
            if (!matchesCyberwareTagAsInstalled(candidate.getItem(), organ.slot(), organ.tag())) continue;
            if (replacement >= 0) return -1;
            replacement = index;
        }

        if (replacement >= 0) return replacement;
        var defaultPosition = installed[organ.index()];
        return defaultPosition == null || defaultPosition.getItem().isEmpty() ? organ.index() : -1;
    }

    @Override
    public int getEnergyUsedPerTick(LivingEntity entity, ItemStack stack, CyberwareSlot slot) {
        var entry = getEntry(stack);
        return entry == null || !entry.definition().slots().contains(slot) ? 0 : entry.definition().energyPerTick();
    }

    @Override
    public int getEnergyCapacity(LivingEntity entity, ItemStack stack, CyberwareSlot slot) {
        var entry = getEntry(stack);
        return entry == null || !entry.definition().slots().contains(slot) ? 0 : entry.definition().energyCapacity();
    }

    @Override
    public int getEnergyGeneratedPerTick(LivingEntity entity, ItemStack stack, CyberwareSlot slot) {
        var entry = getEntry(stack);
        return entry == null || !entry.definition().slots().contains(slot) ? 0 : entry.definition().energyGeneratedPerTick();
    }

    @Override
    public int getHumanityCost() {
        return 0;
    }

    @Override
    public int getHumanityCost(ItemStack stack) {
        var entry = getEntry(stack);
        return entry == null ? 0 : CyberwareEnchantments.humanityCost(stack, entry.definition().humanityCost());
    }
}

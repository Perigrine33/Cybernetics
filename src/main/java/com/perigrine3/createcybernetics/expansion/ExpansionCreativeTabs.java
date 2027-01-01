package com.perigrine3.createcybernetics.expansion;

import com.perigrine3.createcybernetics.expansion.clone.CloneBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * Adds all expansion implants to the base mod's upgrades creative tab
 * without modifying base creative-tab classes.
 */
public final class ExpansionCreativeTabs {

    private static final ResourceKey<CreativeModeTab> BASE_UPGRADES_TAB = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath("createcybernetics", "create_cybernetics_upgrades_tab")
    );

    private static final List<Supplier<? extends net.minecraft.world.item.Item>> ALL_EXPANSION_ITEMS = List.of(
            // Cyber-intestines (ORGANS)
            ExpansionItems.ORGANSUPGRADES_BIOREACTOR,
            ExpansionItems.ORGANSUPGRADES_STEAMBOILER,
            ExpansionItems.ORGANSUPGRADES_CARBONFILTER,
            ExpansionItems.ORGANSUPGRADES_ALCHEMICALDISTILLER,
            // Cyber-lungs (LUNGS)
            ExpansionItems.LUNGSUPGRADES_PNEUMATICBOOST,
            ExpansionItems.LUNGSUPGRADES_AIRSCRUBBER,
            ExpansionItems.LUNGSUPGRADES_CRYOCONDENSER,
            // Cyber-heart (HEART)
            ExpansionItems.HEARTUPGRADES_EMERGENCY_DEFIBRILLATOR,
            ExpansionItems.HEARTUPGRADES_BLOODCOAGULATOR,
            // Eye modules (EYES)
            ExpansionItems.EYEUPGRADES_ENGINEERLENS,
            ExpansionItems.EYEUPGRADES_THERMALSCANNER,
            ExpansionItems.EYEUPGRADES_MINERALSONAR,
            ExpansionItems.EYEUPGRADES_ADAPTIVENIGHTVISION,
            // Heavy Chrome (Full-Borg) pack (Heavy Legs hidden from creative menu, kept registered for old worlds)
            ExpansionItems.BRAINUPGRADES_FARADAY_CIRCUIT,
            ExpansionItems.LUNGSUPGRADES_HYDRAULIC_MODULE,
            ExpansionItems.MUSCLEUPGRADES_HYDRAULIC_MUSCULATURE,
            ExpansionItems.BRAINUPGRADES_BRAIN_FILTER,
            // Cloning Capsule block
            CloneBlocks.CLONE_CAPSULE_ITEM
    );

    private ExpansionCreativeTabs() {
    }

    public static void onBuildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (!BASE_UPGRADES_TAB.equals(event.getTabKey())) {
            return;
        }
        for (Supplier<? extends net.minecraft.world.item.Item> itemRef : ALL_EXPANSION_ITEMS) {
            ItemStack stack = itemRef.get().getDefaultInstance();
            if (!event.getParentEntries().contains(stack) && !event.getSearchEntries().contains(stack)) {
                event.accept(stack);
            }
        }
    }
}

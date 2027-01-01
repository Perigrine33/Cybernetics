package com.perigrine3.createcybernetics.expansion;

import com.perigrine3.createcybernetics.expansion.clone.CloneBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * Adds expansion items to the appropriate base mod creative tabs
 * without modifying base creative-tab classes:
 * - Implants/organs -> create_cybernetics_upgrades_tab
 * - Cloning Capsule block -> create_cybernetics_tab (alongside Robosurgeon, Surgery Chamber, etc.)
 * - Cloning Data Chip -> create_cybernetics_datashards_tab (alongside tutorial/infolog shards)
 */
public final class ExpansionCreativeTabs {

    private static final ResourceKey<CreativeModeTab> BASE_MAIN_TAB = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB,
            ExpansionIds.of("create_cybernetics_tab")
    );

    private static final ResourceKey<CreativeModeTab> BASE_UPGRADES_TAB = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB,
            ExpansionIds.of("create_cybernetics_upgrades_tab")
    );

    private static final ResourceKey<CreativeModeTab> BASE_DATASHARDS_TAB = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB,
            ExpansionIds.of("create_cybernetics_datashards_tab")
    );

    private static final List<Supplier<? extends Item>> BLOCKS_AND_MACHINES_ITEMS = List.of(
            CloneBlocks.CLONE_CAPSULE_ITEM
    );

    private static final List<Supplier<? extends Item>> DATASHARD_ITEMS = List.of(
            ExpansionItems.CLONE_DATA_CHIP
    );

    private static final List<Supplier<? extends Item>> IMPLANT_ITEMS = List.of(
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
            ExpansionItems.BRAINUPGRADES_BRAIN_FILTER
    );

    private ExpansionCreativeTabs() {
    }

    public static void onBuildCreativeModeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (BASE_MAIN_TAB.equals(event.getTabKey())) {
            addItemsIfMissing(event, BLOCKS_AND_MACHINES_ITEMS);
        } else if (BASE_UPGRADES_TAB.equals(event.getTabKey())) {
            addItemsIfMissing(event, IMPLANT_ITEMS);
        } else if (BASE_DATASHARDS_TAB.equals(event.getTabKey())) {
            addItemsIfMissing(event, DATASHARD_ITEMS);
        }
    }

    private static void addItemsIfMissing(BuildCreativeModeTabContentsEvent event, List<Supplier<? extends Item>> items) {
        for (Supplier<? extends Item> itemRef : items) {
            ItemStack stack = itemRef.get().getDefaultInstance();
            if (!event.getParentEntries().contains(stack) && !event.getSearchEntries().contains(stack)) {
                event.accept(stack);
            }
        }
    }
}

package com.perigrine3.createcybernetics.expansion;

import com.perigrine3.createcybernetics.expansion.item.lungs.AirScrubberItem;
import com.perigrine3.createcybernetics.expansion.item.lungs.CopperRebreatherItem;
import com.perigrine3.createcybernetics.expansion.item.lungs.CryoCondenserItem;
import com.perigrine3.createcybernetics.expansion.item.lungs.PneumaticBoostItem;
import com.perigrine3.createcybernetics.expansion.item.organs.AlchemicalDistillerItem;
import com.perigrine3.createcybernetics.expansion.item.organs.BioreactorItem;
import com.perigrine3.createcybernetics.expansion.item.organs.CarbonFilterItem;
import com.perigrine3.createcybernetics.expansion.item.organs.SteamBoilerItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Deferred item registry for expansion implants and components.
 */
public final class ExpansionItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExpansionIds.MOD_ID);

    // Stage 3B — Cyber-intestines (ORGANS slot)
    public static final DeferredItem<Item> ORGANSUPGRADES_BIOREACTOR = ITEMS.register(
            "organsupgrades_bioreactor",
            () -> new BioreactorItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> ORGANSUPGRADES_STEAMBOILER = ITEMS.register(
            "organsupgrades_steamboiler",
            () -> new SteamBoilerItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> ORGANSUPGRADES_CARBONFILTER = ITEMS.register(
            "organsupgrades_carbonfilter",
            () -> new CarbonFilterItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> ORGANSUPGRADES_ALCHEMICALDISTILLER = ITEMS.register(
            "organsupgrades_alchemicaldistiller",
            () -> new AlchemicalDistillerItem(new Item.Properties().stacksTo(1))
    );

    // Stage 3B — Cyber-lungs (LUNGS slot)
    public static final DeferredItem<Item> LUNGSUPGRADES_COPPERREBREATHER = ITEMS.register(
            "lungsupgrades_copperrebreather",
            () -> new CopperRebreatherItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> LUNGSUPGRADES_PNEUMATICBOOST = ITEMS.register(
            "lungsupgrades_pneumaticboost",
            () -> new PneumaticBoostItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> LUNGSUPGRADES_AIRSCRUBBER = ITEMS.register(
            "lungsupgrades_airscrubber",
            () -> new AirScrubberItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> LUNGSUPGRADES_CRYOCONDENSER = ITEMS.register(
            "lungsupgrades_cryocondenser",
            () -> new CryoCondenserItem(new Item.Properties().stacksTo(1))
    );

    private ExpansionItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}

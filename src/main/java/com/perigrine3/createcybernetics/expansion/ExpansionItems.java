package com.perigrine3.createcybernetics.expansion;

import com.perigrine3.createcybernetics.expansion.item.eyes.AdaptiveNightVisionItem;
import com.perigrine3.createcybernetics.expansion.item.eyes.EngineerLensItem;
import com.perigrine3.createcybernetics.expansion.item.eyes.MineralSonarItem;
import com.perigrine3.createcybernetics.expansion.item.eyes.OpticalTelescopeItem;
import com.perigrine3.createcybernetics.expansion.item.eyes.ThermalScannerItem;
import com.perigrine3.createcybernetics.expansion.item.heart.AdrenalinePumpItem;
import com.perigrine3.createcybernetics.expansion.item.heart.BloodCoagulatorItem;
import com.perigrine3.createcybernetics.expansion.item.heart.EmergencyDefibrillatorItem;
import com.perigrine3.createcybernetics.expansion.item.heart.KineticGeneratorItem;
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

    // Stage 3C — Cyber-heart (HEART slot)
    // Note: base mod already registers "heartupgrades_defibrillator" (single-use),
    // so the rechargeable expansion defibrillator uses a distinct ID.
    public static final DeferredItem<Item> HEARTUPGRADES_EMERGENCY_DEFIBRILLATOR = ITEMS.register(
            "heartupgrades_emergency_defibrillator",
            () -> new EmergencyDefibrillatorItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> HEARTUPGRADES_ADRENALINEPUMP = ITEMS.register(
            "heartupgrades_adrenalinepump",
            () -> new AdrenalinePumpItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> HEARTUPGRADES_KINETICGENERATOR = ITEMS.register(
            "heartupgrades_kineticgenerator",
            () -> new KineticGeneratorItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> HEARTUPGRADES_BLOODCOAGULATOR = ITEMS.register(
            "heartupgrades_bloodcoagulator",
            () -> new BloodCoagulatorItem(new Item.Properties().stacksTo(1))
    );

    // Stage 3C — Eye modules (EYES slot)
    public static final DeferredItem<Item> EYEUPGRADES_ENGINEERLENS = ITEMS.register(
            "eyeupgrades_engineerlens",
            () -> new EngineerLensItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> EYEUPGRADES_THERMALSCANNER = ITEMS.register(
            "eyeupgrades_thermalscanner",
            () -> new ThermalScannerItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> EYEUPGRADES_MINERALSONAR = ITEMS.register(
            "eyeupgrades_mineralsonar",
            () -> new MineralSonarItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> EYEUPGRADES_OPTICALTELESCOPE = ITEMS.register(
            "eyeupgrades_opticaltelescope",
            () -> new OpticalTelescopeItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> EYEUPGRADES_ADAPTIVENIGHTVISION = ITEMS.register(
            "eyeupgrades_adaptivenightvision",
            () -> new AdaptiveNightVisionItem(new Item.Properties().stacksTo(1))
    );

    private ExpansionItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}

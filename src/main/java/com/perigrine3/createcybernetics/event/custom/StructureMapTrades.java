package com.perigrine3.createcybernetics.event.custom;

import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public final class StructureMapTrades {
    private static final int APPRENTICE = 2;
    private static final int JOURNEYMAN = 3;
    private static final int EXPERT = 4;
    private static final int EMERALD_COST = 13;
    private static final int MAX_USES = 12;

    private StructureMapTrades() {}

    @SubscribeEvent
    public static void addCartographerTrade(VillagerTradesEvent event) {
        if (event.getType() != VillagerProfession.CARTOGRAPHER) return;

        var trades = event.getTrades();
        trades.get(APPRENTICE).add(explorerMap("laboratory", "abandoned_laboratory", 10));
        trades.get(JOURNEYMAN).add(explorerMap("data_center", "data_center", 15));
        trades.get(EXPERT).add(explorerMap("surface_netrunner_hideout", "surface_netrunner_hideout", 15));
        trades.get(EXPERT).add(explorerMap("underground_netrunner_hideout", "underground_netrunner_hideout", 15));
    }

    private static VillagerTrades.ItemListing explorerMap(String destination, String mapName, int villagerXp) {
        TagKey<Structure> targets = TagKey.create(Registries.STRUCTURE,
                ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "on_" + destination + "_explorer_maps"));
        return new VillagerTrades.TreasureMapForEmeralds(EMERALD_COST, targets,
                "filled_map.createcybernetics." + mapName, MapDecorationTypes.RED_X, MAX_USES, villagerXp);
    }
}

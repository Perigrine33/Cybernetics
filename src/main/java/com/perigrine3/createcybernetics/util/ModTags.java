package com.perigrine3.createcybernetics.util;

import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

public class ModTags {
    public static class Blocks {

        public static final TagKey<Block> METAL_DETECTABLE = createTag("metal_detectable");
        public static final TagKey<Block> C_TITANIUM = BlockTags.create(ResourceLocation.fromNamespaceAndPath("c", "ores/titanium"));
        public static final TagKey<Block> C_ORES_IN_GROUND_STONE = BlockTags.create(ResourceLocation.fromNamespaceAndPath("c", "ores_in_ground/stone"));
        public static final TagKey<Block> C_ORES_IN_GROUND_DEEPSLATE = BlockTags.create(ResourceLocation.fromNamespaceAndPath("c", "ores_in_ground/deepslate"));


        private static TagKey<Block> createTag(String name) {
            return BlockTags.create(ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, name));
        }
    }






    public static class Items {

        public static final TagKey<Item> C_FOODS_RAW_MEATS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "foods/raw_meats"));
        public static final TagKey<Item> C_FOODS_COOKED_MEATS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "foods/cooked_meats"));
        public static final TagKey<Item> ORIGINS_MEAT = ItemTags.create(ResourceLocation.fromNamespaceAndPath("origins", "meat"));
        public static final TagKey<Item> FD_KNIVES = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "tools/knife"));
        public static final TagKey<Item> C_TITANIUM = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "ingots/titanium"));
        public static final TagKey<Item> C_PLATES = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "plates"));
        public static final TagKey<Item> C_TITANIUM_PLATES = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "plates/titanium"));
        public static final TagKey<Item> C_SHEETS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "sheets"));
        public static final TagKey<Item> C_TITANIUM_SHEETS = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "sheets/titanium"));
        public static final TagKey<Item> CRUSHED_RAW_MATERIALS = createTag("crushed_raw_materials");

        public static final TagKey<Item> TOGGLEABLE_CYBERWARE = createTag("toggleable_cyberware");
        public static final TagKey<Item> ENERGY_GENERATING_CYBERWARE = createTag("energy_generating_cyberware");
        public static final TagKey<Item> ARM_CANNON_AMMO = createTag("arm_cannon_ammo");
        public static final TagKey<Item> MANTIS_BLADES = createTag("mantis_blades");

        public static final TagKey<Item> DATA_SHARDS = createTag("data_shards");
        public static final TagKey<Item> SKILL_SHARDS = createTag("skill_shards");
        public static final TagKey<Item> TUTORIAL_SHARDS = createTag("tutorial_shards");
        public static final TagKey<Item> LORE_SHARDS = createTag("lore_shards");
        public static final TagKey<Item> GAME_SHARDS = createTag("game_shards");
        public static final TagKey<Item> QUICKHACK_SHARDS = createTag("quickhack_shards");
        public static final TagKey<Item> MICROPROGRAM_SHARDS = createTag("microprogram_shards");
        public static final TagKey<Item> MACROPROGRAMS = createTag("macroprograms");

        public static final TagKey<Item> GRAPHENE = createTag("graphene");

        public static final TagKey<Item> COMPONENT_ITEM = createTag("component_item");
        public static final TagKey<Item> CYBERWARE_ITEM = createTag("cyberware_item");
        public static final TagKey<Item> WETWARE_ITEM = createTag("wetware_item");
        public static final TagKey<Item> BODYPART_DROPS = createTag("bodypart_drops");
        public static final TagKey<Item> HUMANOID_BODYPART_DROPS = createTag("humanoid_bodypart_drops");
        public static final TagKey<Item> GRASSFED_BODYPART_DROPS = createTag("grassfed_bodypart_drops");
        public static final TagKey<Item> FISH_BODYPART_DROPS = createTag("fish_bodypart_drops");
        public static final TagKey<Item> OFFAL = createTag("offal");

        public static final TagKey<Item> BODY_PARTS = createTag("body_parts");
        public static final TagKey<Item> BASE_CYBERWARE = createTag("base_cyberware");
        public static final TagKey<Item> EYE_UPGRADES = createTag("eye_upgrades");
        public static final TagKey<Item> ARM_UPGRADES = createTag("arm_upgrades");
        public static final TagKey<Item> LEG_UPGRADES = createTag("leg_upgrades");
        public static final TagKey<Item> BONE_UPGRADES = createTag("bone_upgrades");
        public static final TagKey<Item> BRAIN_UPGRADES = createTag("brain_upgrades");
        public static final TagKey<Item> HEART_UPGRADES = createTag("heart_upgrades");
        public static final TagKey<Item> LUNG_UPGRADES = createTag("lung_upgrades");
        public static final TagKey<Item> ORGAN_UPGRADES = createTag("organ_upgrades");
        public static final TagKey<Item> SKIN_UPGRADES = createTag("skin_upgrades");
        public static final TagKey<Item> MUSCLE_UPGRADES = createTag("muscle_upgrades");
        public static final TagKey<Item> SCAVENGED_CYBERWARE = createTag("scavenged_cyberware");

        public static final TagKey<Item> BRAIN_ITEMS = createTag("brain_items");
        public static final TagKey<Item> EYE_ITEMS = createTag("eye_items");
        public static final TagKey<Item> SKIN_ITEMS = createTag("skin_items");
        public static final TagKey<Item> MUSCLE_ITEMS = createTag("muscle_items");
        public static final TagKey<Item> BONE_ITEMS = createTag("bone_items");
        public static final TagKey<Item> HEART_ITEMS = createTag("heart_items");
        public static final TagKey<Item> LUNGS_ITEMS = createTag("lungs_items");
        public static final TagKey<Item> LIVER_ITEMS = createTag("liver_items");
        public static final TagKey<Item> INTESTINES_ITEMS = createTag("intestines_items");
        public static final TagKey<Item> LEFTARM_ITEMS = createTag("leftarm_items");
        public static final TagKey<Item> RIGHTARM_ITEMS = createTag("rightarm_items");
        public static final TagKey<Item> LEFTLEG_ITEMS = createTag("leftleg_items");
        public static final TagKey<Item> RIGHTLEG_ITEMS = createTag("rightleg_items");

        public static final TagKey<Item> BRAIN_REPLACEMENTS = createTag("brain_replacements");
        public static final TagKey<Item> EYE_REPLACEMENTS = createTag("eye_replacements");
        public static final TagKey<Item> SKIN_REPLACEMENTS = createTag("skin_replacements");
        public static final TagKey<Item> MUSCLE_REPLACEMENTS = createTag("muscle_replacements");
        public static final TagKey<Item> BONE_REPLACEMENTS = createTag("bone_replacements");
        public static final TagKey<Item> HEART_REPLACEMENTS = createTag("heart_replacements");
        public static final TagKey<Item> LUNGS_REPLACEMENTS = createTag("lungs_replacements");
        public static final TagKey<Item> LIVER_REPLACEMENTS = createTag("liver_replacements");
        public static final TagKey<Item> LEFTARM_REPLACEMENTS = createTag("leftarm_replacements");
        public static final TagKey<Item> LEFT_CYBERARM = createTag("left_cyberarm");
        public static final TagKey<Item> RIGHTARM_REPLACEMENTS = createTag("rightarm_replacements");
        public static final TagKey<Item> RIGHT_CYBERARM = createTag("right_cyberarm");
        public static final TagKey<Item> LEFTLEG_REPLACEMENTS = createTag("leftleg_replacements");
        public static final TagKey<Item> LEFT_CYBERLEG = createTag("left_cyberleg");
        public static final TagKey<Item> RIGHTLEG_REPLACEMENTS = createTag("rightleg_replacements");
        public static final TagKey<Item> RIGHT_CYBERLEG = createTag("right_cyberleg");

        public static final TagKey<Item> CYBEREYE_VARIANTS = createTag("cybereye_variants");

        public static final TagKey<Item> MEAT_LIMBS = createTag("meat_limbs");
        public static final TagKey<Item> MEAT_ARMS = createTag("meat_arms");
        public static final TagKey<Item> MEAT_LEGS = createTag("meat_legs");

        public static final TagKey<Item> DEFAULTS_FAIL_AS_MISSING_WHEN_UNPOWERED = createTag("defaults_fail_as_missing_when_unpowered");

        public static final TagKey<Item> BATTERY_REPAIR_MATERIALS = createTag("battery_repair_materials");

        private static TagKey<Item> createTag(String name) {
            return ItemTags.create(ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, name));
        }
    }






    public static class Enchantments {

        public static final TagKey<Enchantment> HARVESTER_EXCLUSIVE = createTag("harvester_exclusive");

        private static TagKey<Enchantment> createTag(String name) {
            return TagKey.create(Registries.ENCHANTMENT, ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, name));
        }
    }






    public static final class Biomes {

        public static final TagKey<Biome> CYBERMONSTER_SPAWNS = create("cybermonster_spawns");

        private static TagKey<Biome> create(String name) {
            return TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, name));
        }
    }





    public static final class Entities {

        public static final TagKey<EntityType<?>> CYBERENTITIES = createTag("cyberentities");

        private static TagKey<EntityType<?>> createTag(String name) {
            return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, name));
        }
    }






    public static final class DamageTypes {

        public static final TagKey<DamageType> IMPLANT_CAUSED = createTag("implant_caused");

        private static TagKey<DamageType> createTag(String name) {
            return TagKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, name));
        }
    }
}

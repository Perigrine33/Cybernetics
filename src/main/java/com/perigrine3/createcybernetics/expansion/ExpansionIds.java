package com.perigrine3.createcybernetics.expansion;

import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.resources.ResourceLocation;

/**
 * Central identity and naming constants for the Create Cybernetics expansion module.
 * Swap {@link #MOD_ID} when extracting the expansion into a standalone addon mod.
 */
public final class ExpansionIds {

    public static final String MOD_ID = CreateCybernetics.MODID;
    public static final String NETWORK_NAMESPACE = MOD_ID + "_expansion";
    public static final String PROTOCOL_VERSION = "1";
    public static final String CONFIG_FILE = "createcybernetics-expansion.toml";
    public static final String KEY_CATEGORY = "key.categories." + MOD_ID + ".expansion";

    private ExpansionIds() {
    }

    public static ResourceLocation of(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static String idString(String path) {
        return MOD_ID + ":" + path;
    }

    public static String key(String type, String name) {
        return type + "." + MOD_ID + "." + name;
    }
}

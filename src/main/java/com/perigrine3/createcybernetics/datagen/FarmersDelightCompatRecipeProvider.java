package com.perigrine3.createcybernetics.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class FarmersDelightCompatRecipeProvider implements DataProvider {
    private final PackOutput.PathProvider recipePath;

    public FarmersDelightCompatRecipeProvider(PackOutput output) {
        this.recipePath = output.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        Map<ResourceLocation, JsonObject> toWrite = new LinkedHashMap<>();
        build(toWrite);

        return CompletableFuture.allOf(toWrite.entrySet().stream().map(e ->
                save(cache, e.getKey(), e.getValue())).toArray(CompletableFuture[]::new));
    }

    @Override
    public String getName() {
        return "Cybernetic's Farmer's Delight Compat Recipes";
    }

    private CompletableFuture<?> save(CachedOutput cache, ResourceLocation id, JsonObject json) {
        Path path = recipePath.json(id);
        return DataProvider.saveStable(cache, json, path);
    }

    private void build(Map<ResourceLocation, JsonObject> out) {



// COOKING POT
        {// BRAIN STEW
            ResourceLocation id = cc("compat/farmersdelight/brain_stew");

            JsonArray ingredients = new JsonArray();
            ingredients.add(item("createcybernetics:cooked_brain"));
            ingredients.add(item("minecraft:potato"));
            ingredients.add(item("farmersdelight:onion"));

            JsonObject recipe = cookingPot("meals",
                    ingredients,
                    stack("createcybernetics:brain_stew", 1),
                    stack("minecraft:bowl", 1),
                    200, 0.35);
            out.put(id, withModLoaded(recipe, "farmersdelight"));
        }



// CUTTING BOARD
        JsonObject knives = tag(ModTags.Items.FD_KNIVES.location().toString());
        cuttingBoard(out, "ground_offal_cuttingboard", ModTags.Items.OFFAL, knives,
                result("createcybernetics:ground_offal", 1, 1.0));

        JsonObject saw = item("createcybernetics:bone_saw");
        cuttingBoard(out, "raw_bone_marrow", item("minecraft:bone"), saw,
                result("createcybernetics:raw_bone_marrow", 1, 1.0));

        // The Bone Saw is also a knife. Keep the two limb recipes mutually exclusive.
        JsonObject otherKnives = new JsonObject();
        otherKnives.addProperty("type", "neoforge:difference");
        otherKnives.add("base", knives);
        otherKnives.add("subtracted", saw);
        cuttingBoard(out, "human_flesh_from_arms", ModTags.Items.MEAT_ARMS, otherKnives,
                result("createcybernetics:human_flesh", 1, 1.0));
        cuttingBoard(out, "human_flesh_from_legs", ModTags.Items.MEAT_LEGS, otherKnives,
                result("createcybernetics:human_flesh", 2, 1.0));
        cuttingBoard(out, "human_flesh_from_arms_with_bone_saw", ModTags.Items.MEAT_ARMS, saw,
                result("createcybernetics:human_flesh", 1, 1.0), result("minecraft:bone", 1, 1.0));
        cuttingBoard(out, "human_flesh_from_legs_with_bone_saw", ModTags.Items.MEAT_LEGS, saw,
                result("createcybernetics:human_flesh", 2, 1.0), result("minecraft:bone", 1, 1.0));
    }




    // ---------------- JSON builders ----------------

    private static JsonObject withModLoaded(JsonObject root, String modid) {
        JsonArray conds = new JsonArray();
        conds.add(modLoaded(modid));
        root.add("neoforge:conditions", conds);
        return root;
    }

    private static JsonObject modLoaded(String modid) {
        JsonObject c = new JsonObject();
        c.addProperty("type", "neoforge:mod_loaded");
        c.addProperty("modid", modid);
        return c;
    }

    private static JsonObject registered(String registry, String value) {
        JsonObject c = new JsonObject();
        c.addProperty("type", "neoforge:registered");
        c.addProperty("registry", registry);
        c.addProperty("value", value);
        return c;
    }

    private static JsonObject cookingPot(String recipeBookTab, JsonArray ingredients, JsonObject result, JsonObject container, int cookingTime, double experience) {
        JsonObject root = new JsonObject();
        root.addProperty("type", "farmersdelight:cooking");
        root.addProperty("recipe_book_tab", recipeBookTab);
        root.add("ingredients", ingredients);
        root.add("result", result);
        root.add("container", container);
        root.addProperty("cookingtime", cookingTime);
        root.addProperty("experience", experience);
        return root;
    }

    private static void cuttingBoard(Map<ResourceLocation, JsonObject> out, String name, TagKey<Item> ingredient,
                                     JsonObject tool, JsonObject... outputs) {
        cuttingBoard(out, name, tag(ingredient.location().toString()), tool, outputs);
    }

    private static void cuttingBoard(Map<ResourceLocation, JsonObject> out, String name, JsonObject ingredient,
                                     JsonObject tool, JsonObject... outputs) {
        JsonArray ingredients = new JsonArray();
        ingredients.add(ingredient);
        JsonArray results = new JsonArray();
        for (JsonObject output : outputs) results.add(output);

        JsonObject root = new JsonObject();
        root.addProperty("type", "farmersdelight:cutting");
        root.add("ingredients", ingredients);
        root.add("tool", tool);
        root.add("result", results);
        out.put(cc("compat/farmersdelight/" + name), withModLoaded(root, "farmersdelight"));
    }

    private static JsonObject item(String id) {
        JsonObject o = new JsonObject();
        o.addProperty("item", id);
        return o;
    }

    private static JsonObject tag(String tagId) {
        JsonObject o = new JsonObject();
        o.addProperty("tag", tagId);
        return o;
    }

    private static JsonObject stack(String id, int count) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("count", count);
        return o;
    }

    private static JsonObject result(String id, int count, double chance) {
        JsonObject o = new JsonObject();
        o.add("item", stack(id, count));
        if (chance < 1.0) o.addProperty("chance", chance);
        return o;
    }

    private static ResourceLocation cc(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, path);
    }
}

package com.perigrine3.createcybernetics.datagen;

import com.perigrine3.createcybernetics.block.ModBlocks;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.conditions.IConditionBuilder;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public class ModRecipeProvider extends RecipeProvider implements IConditionBuilder {
    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput recipeOutput) {
        List<ItemLike> TITANIUM_SMELTABLES = List.of(ModItems.RAWTITANIUM, ModItems.CRUSHEDTITANIUM,
                ModBlocks.TITANIUMORE_BLOCK, ModBlocks.DEEPSLATE_TITANIUMORE_BLOCK);

//BONE SAW
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.BONE_SAW.get())
                .pattern("T")
                .pattern("S")
                .define('T', ModTags.Items.C_TITANIUM)
                .define('S', Items.STICK)
                .unlockedBy("has_titaniumingot", has(ModTags.Items.C_TITANIUM))
                .save(recipeOutput);

//TITANIUM SMELTING
        oreSmelting(recipeOutput, TITANIUM_SMELTABLES, RecipeCategory.MISC,
                ModItems.TITANIUMINGOT.get(), 0.25f, 200, "titanium");
//TITANIUM BLASTING
        oreBlasting(recipeOutput, TITANIUM_SMELTABLES, RecipeCategory.MISC,
                ModItems.TITANIUMINGOT.get(), 0.25f, 100, "titanium");
//PLASTIC
        oreSmelting(recipeOutput, List.of(Items.COAL, Items.CHARCOAL), RecipeCategory.MISC,
                ModItems.TAR, 0.25f, 200, "tar_from_coal");
        oreSmelting(recipeOutput, List.of(ModItems.UNREFINED_POLYMER), RecipeCategory.MISC,
                ModItems.PLASTIC_SHEET.get(), 0.25f, 200, "plastic_sheet");

//FOOD COOKING
        RecipeOutput farmersDelight = recipeOutput.withConditions(modLoaded("farmersdelight"));
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(ModItems.HUMAN_FLESH.get()),
                        RecipeCategory.FOOD, ModItems.COOKED_HUMAN_FLESH.get(), 0.35f, 200)
                .unlockedBy("has_human_flesh", has(ModItems.HUMAN_FLESH.get()))
                .save(farmersDelight, "createcybernetics:cooked_human_flesh_from_smelting");
        SimpleCookingRecipeBuilder.smoking(Ingredient.of(ModItems.HUMAN_FLESH.get()),
                        RecipeCategory.FOOD, ModItems.COOKED_HUMAN_FLESH.get(), 0.35f, 100)
                .unlockedBy("has_human_flesh", has(ModItems.HUMAN_FLESH.get()))
                .save(farmersDelight, "createcybernetics:cooked_human_flesh_from_smoking");
        SimpleCookingRecipeBuilder.campfireCooking(Ingredient.of(ModItems.HUMAN_FLESH.get()),
                        RecipeCategory.FOOD, ModItems.COOKED_HUMAN_FLESH.get(), 0.35f, 600)
                .unlockedBy("has_human_flesh", has(ModItems.HUMAN_FLESH.get()))
                .save(farmersDelight, "createcybernetics:cooked_human_flesh_from_campfire_cooking");
    }
}

package com.perigrine3.createcybernetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.stream.Stream;

@Mixin(Ingredient.class)
public abstract class GroundOffalIngredientMixin {
    @Unique
    private static final ResourceLocation createcybernetics$mincedBeef =
            ResourceLocation.fromNamespaceAndPath("farmersdelight", "minced_beef");
    @Unique
    private static final ResourceLocation createcybernetics$groundOffal =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "ground_offal");

    // Expand ordinary item and tag inputs before NeoForge deduplicates and caches them.
    // Matching, recipe-book stacking IDs and recipe displays then share the same alternatives.
    @ModifyExpressionValue(method = "getItems", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;flatMap(Ljava/util/function/Function;)Ljava/util/stream/Stream;"))
    private Stream<ItemStack> createcybernetics$allowGroundOffal(Stream<ItemStack> stacks) {
        Item mincedBeef = BuiltInRegistries.ITEM.get(createcybernetics$mincedBeef);
        if (mincedBeef == Items.AIR) return stacks;
        Item groundOffal = BuiltInRegistries.ITEM.get(createcybernetics$groundOffal);
        if (groundOffal == Items.AIR) return stacks;

        return stacks.mapMulti((stack, output) -> {
            output.accept(stack);
            if (stack.is(mincedBeef)) output.accept(groundOffal.getDefaultInstance());
        });
    }
}

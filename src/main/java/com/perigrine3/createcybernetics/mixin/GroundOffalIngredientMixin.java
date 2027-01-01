package com.perigrine3.createcybernetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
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

import java.util.ArrayList;
import java.util.Collection;

@Mixin({Ingredient.ItemValue.class, Ingredient.TagValue.class})
public abstract class GroundOffalIngredientMixin {
    @Unique
    private static final ResourceLocation createcybernetics$mincedBeef =
            ResourceLocation.fromNamespaceAndPath("farmersdelight", "minced_beef");
    @Unique
    private static final ResourceLocation createcybernetics$groundOffal =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "ground_offal");

    // Expand ordinary values before Ingredient deduplicates and caches them, independent
    // of how other mods (ModernFix, Lithium, FerriteCore) optimize Ingredient.getItems().
    @ModifyReturnValue(method = "getItems()Ljava/util/Collection;", at = @At("RETURN"))
    private Collection<ItemStack> createcybernetics$allowGroundOffal(Collection<ItemStack> stacks) {
        if (stacks == null || stacks.isEmpty()) return stacks;
        Item mincedBeef = BuiltInRegistries.ITEM.get(createcybernetics$mincedBeef);
        if (mincedBeef == Items.AIR) return stacks;
        Item groundOffal = BuiltInRegistries.ITEM.get(createcybernetics$groundOffal);
        if (groundOffal == Items.AIR) return stacks;

        boolean hasMincedBeef = false;
        for (ItemStack stack : stacks) {
            if (stack.is(groundOffal)) return stacks;
            if (stack.is(mincedBeef)) hasMincedBeef = true;
        }
        if (!hasMincedBeef) return stacks;

        // ItemValue returns an immutable singleton.
        var expanded = new ArrayList<>(stacks);
        expanded.add(groundOffal.getDefaultInstance());
        return expanded;
    }
}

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
import java.util.List;

@Mixin(Ingredient.class)
public abstract class GroundOffalIngredientMixin {
    @Unique
    private static final ResourceLocation createcybernetics$mincedBeef =
            ResourceLocation.fromNamespaceAndPath("farmersdelight", "minced_beef");
    @Unique
    private static final ResourceLocation createcybernetics$groundOffal =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "ground_offal");

    @Unique
    private transient ItemStack[] createcybernetics$lastBaseStacks;
    @Unique
    private transient ItemStack[] createcybernetics$expandedStacks;

    // Modify the returned array instead of an internal Stream.flatMap call so optimization mods
    // (ModernFix, Lithium, etc.) that rewrite Ingredient#getItems() do not break injection.
    // Matching, recipe-book stacking IDs and recipe displays still share the same alternatives.
    @ModifyReturnValue(method = "getItems()[Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
    private ItemStack[] createcybernetics$allowGroundOffal(ItemStack[] stacks) {
        if (stacks == null || stacks.length == 0 || ((Ingredient) (Object) this).isCustom()) {
            return stacks;
        }

        ItemStack[] lastBase = this.createcybernetics$lastBaseStacks;
        ItemStack[] cachedExpanded = this.createcybernetics$expandedStacks;
        if (stacks == lastBase && cachedExpanded != null) {
            return cachedExpanded;
        }

        Item mincedBeef = BuiltInRegistries.ITEM.get(createcybernetics$mincedBeef);
        if (mincedBeef == Items.AIR) return stacks;
        Item groundOffal = BuiltInRegistries.ITEM.get(createcybernetics$groundOffal);
        if (groundOffal == Items.AIR) return stacks;

        boolean hasMincedBeef = false;
        boolean hasGroundOffal = false;
        for (ItemStack stack : stacks) {
            if (stack.is(mincedBeef)) {
                hasMincedBeef = true;
            } else if (stack.is(groundOffal)) {
                hasGroundOffal = true;
                break;
            }
        }
        if (!hasMincedBeef || hasGroundOffal) {
            return stacks;
        }

        List<ItemStack> expanded = new ArrayList<>(stacks.length + 1);
        boolean added = false;
        for (ItemStack stack : stacks) {
            expanded.add(stack);
            if (!added && stack.is(mincedBeef)) {
                expanded.add(groundOffal.getDefaultInstance());
                added = true;
            }
        }

        ItemStack[] result = expanded.toArray(ItemStack[]::new);
        this.createcybernetics$lastBaseStacks = stacks;
        this.createcybernetics$expandedStacks = result;
        return result;
    }
}

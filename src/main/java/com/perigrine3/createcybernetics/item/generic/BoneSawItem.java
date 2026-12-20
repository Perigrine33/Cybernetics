package com.perigrine3.createcybernetics.item.generic;

import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.SimpleTier;

import java.util.List;

public final class BoneSawItem {
    private BoneSawItem() {}

    public static Item create() {
        Tier titanium = new SimpleTier(BlockTags.INCORRECT_FOR_IRON_TOOL, 750, 7.0F, 2.5F, 14,
                () -> Ingredient.of(ModTags.Items.C_TITANIUM));
        Item.Properties properties = new Item.Properties().attributes(DiggerItem.createAttributes(titanium, 0.5F, -2.0F));
        if (ModList.get().isLoaded("farmersdelight")) {
            return FarmersDelight.createKnife(titanium, properties);
        }
        return new SwordItem(titanium, properties);
    }

    // Keep the optional KnifeItem class out of the registration path without Farmer's Delight.
    private static final class FarmersDelight {
        static Item createKnife(Tier tier, Item.Properties properties) {
            return new vectorwing.farmersdelight.common.item.KnifeItem(tier, properties) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    tooltip.add(Component.translatable("item.createcybernetics.bone_saw.desc").withStyle(ChatFormatting.GRAY));
                }
            };
        }
    }
}

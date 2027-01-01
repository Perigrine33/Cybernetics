package com.perigrine3.createcybernetics.expansion.clone;

import com.perigrine3.createcybernetics.expansion.client.clone.CloneDataChipClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

import java.util.List;

/**
 * Technical manual data chip for the Cloning Capsule system.
 * Right-click opens a read-only guide using the base mod's Infolog reader screen on the client.
 * Kept strictly free of client-only imports so dedicated servers load cleanly.
 */
public class CloneDataChipItem extends Item {

    public CloneDataChipItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide && FMLEnvironment.dist == Dist.CLIENT) {
            CloneDataChipClient.openGuide(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.createcybernetics.clone_data_chip.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.createcybernetics.clone_data_chip.usage")
                .withStyle(ChatFormatting.AQUA));

        if (FMLEnvironment.dist == Dist.CLIENT && CloneDataChipClient.isShiftDown()) {
            String raw = Component.translatable("tooltip.createcybernetics.clone_data_chip.shift").getString();
            for (String line : raw.split("\n")) {
                tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            }
        } else {
            tooltip.add(Component.translatable("tooltip.createcybernetics.hold_shift_down"));
        }
    }
}

package com.perigrine3.createcybernetics.item.cyberware.arm;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Set;

public final class InternalLinkCableItem extends Item implements ICyberwareItem {
    private static final Set<CyberwareSlot> SLOTS = Set.of(CyberwareSlot.RARM, CyberwareSlot.LARM, CyberwareSlot.BRAIN);
    private final int humanityCost;

    public InternalLinkCableItem(Properties props, int humanityCost) {
        super(props);
        this.humanityCost = humanityCost;
    }

    public static boolean hasLinkCableAccess(Player player) {
        if (player.isHolding(ModItems.LINK_CABLE.get())) return true;
        if (!player.hasData(ModAttachments.CYBERWARE)) return false;

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        for (CyberwareSlot slot : SLOTS) {
            for (int i = 0; i < slot.size; i++) {
                if (data.isInstalled(ModItems.ARMUPGRADES_INTERNALLINK.get(), slot, i)
                        && data.isEnabled(slot, i) && data.isFunctional(player, slot, i)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.createcybernetics.armupgrades_brainupgrades_tooltip"));
        if (Screen.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.createcybernetics.armupgrades_internallink.tooltip1"));
            tooltip.add(Component.translatable("tooltip.createcybernetics.armupgrades_internallink.tooltip2"));
            tooltip.add(Component.translatable("tooltip.createcybernetics.humanity", getHumanityCost(stack)).withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("tooltip.createcybernetics.hold_shift_down"));
        }
    }

    @Override
    public int getHumanityCost() {
        return humanityCost;
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return SLOTS;
    }

    @Override
    public Set<TagKey<Item>> requiresCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return switch (slot) {
            case RARM -> Set.of(ModTags.Items.RIGHTARM_ITEMS);
            case LARM -> Set.of(ModTags.Items.LEFTARM_ITEMS);
            case BRAIN -> Set.of(ModTags.Items.BRAIN_ITEMS);
            default -> Set.of();
        };
    }

    @Override
    public boolean replacesOrgan() {
        return false;
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans() {
        return Set.of();
    }
}

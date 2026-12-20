package com.perigrine3.createcybernetics.item.cyberware.bone;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.util.CyberwareAttributeHelper;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class TelescopicSpineItem extends Item implements ICyberwareItem {
    private static final int ENERGY_PER_TICK = 10;
    private static final AttributeModifier SHRUNK_SCALE = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "telescopic_spine_scale"),
            -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private final int humanityCost;

    public TelescopicSpineItem(Properties props, int humanityCost) {
        super(props);
        this.humanityCost = humanityCost;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (Screen.hasShiftDown()) {
            tooltip.add(Component.translatable("tooltip.createcybernetics.humanity", humanityCost).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("tooltip.createcybernetics.boneupgrades_telescopicspine.energy").withStyle(ChatFormatting.RED));
        }
    }

    @Override
    public Map<Item, Integer> getAdditionalAnvilRepairMaterials(ItemStack cyberwareStack) {
        return Map.of(
                Items.REDSTONE, 150,
                Items.BLAZE_POWDER, 150
        );
    }

    @Override
    public int getHumanityCost() {
        return humanityCost;
    }

    @Override
    public int getEnergyUsedPerTick(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        if (!(entity instanceof Player player)) return 0;

        var data = player.getData(ModAttachments.CYBERWARE);
        for (int index = 0; index < slot.size; index++) {
            var installed = data.get(slot, index);
            if (installed != null && installed.getItem().is(this) && data.isEnabled(slot, index)
                    && data.isFunctional(player, slot, index)) {
                return ENERGY_PER_TICK;
            }
        }
        return 0;
    }

    @Override
    public boolean requiresEnergyToFunction(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot) {
        return true;
    }

    @Override
    public Set<CyberwareSlot> getSupportedSlots() {
        return Set.of(CyberwareSlot.BONE);
    }

    @Override
    public boolean replacesOrgan() {
        return true;
    }

    @Override
    public Set<CyberwareSlot> getReplacedOrgans() {
        return Set.of(CyberwareSlot.BONE);
    }

    @Override
    public Set<TagKey<Item>> incompatibleCyberwareTags(ItemStack installedStack, CyberwareSlot slot) {
        return Set.of(ModTags.Items.BONE_ITEMS);
    }

    @Override
    public void onInstalled(LivingEntity entity) {
        CyberwareAttributeHelper.applyModifier(entity, "linear_frame_health");
        CyberwareAttributeHelper.applyModifier(entity, "linear_frame_knockback_resist");
        CyberwareAttributeHelper.applyModifier(entity, "linear_frame_blockbreak");
        CyberwareAttributeHelper.applyModifier(entity, "linear_frame_speed");

        if (entity instanceof Player player && !player.level().isClientSide()) {
            var data = player.getData(ModAttachments.CYBERWARE);
            CyberwareSlot slot = CyberwareSlot.BONE;
            for (int index = 0; index < slot.size; index++) {
                var installed = data.get(slot, index);
                if (installed != null && installed.getItem().is(this)) {
                    data.setEnabled(slot, index, false);
                }
            }
        }
    }

    @Override
    public void onRemoved(LivingEntity entity) {
        updateScale(entity, false);
        CyberwareAttributeHelper.removeModifier(entity, "linear_frame_health");
        CyberwareAttributeHelper.removeModifier(entity, "linear_frame_knockback_resist");
        CyberwareAttributeHelper.removeModifier(entity, "linear_frame_blockbreak");
        CyberwareAttributeHelper.removeModifier(entity, "linear_frame_speed");
    }

    @Override
    public void onTick(LivingEntity entity, ItemStack installedStack, CyberwareSlot slot, int index) {
        if (!(entity instanceof Player player) || player.level().isClientSide()) return;

        var data = player.getData(ModAttachments.CYBERWARE);
        var installed = data.get(slot, index);
        updateScale(player, player.isAlive() && installed != null && installed.isPowered()
                && data.isEnabled(slot, index) && data.isFunctional(player, slot, index));
    }

    private static void updateScale(LivingEntity entity, boolean shrunk) {
        var scale = entity.getAttribute(Attributes.SCALE);
        if (scale == null) return;

        if (shrunk) {
            if (!scale.hasModifier(SHRUNK_SCALE.id())) scale.addTransientModifier(SHRUNK_SCALE);
        } else {
            scale.removeModifier(SHRUNK_SCALE.id());
        }
    }
}

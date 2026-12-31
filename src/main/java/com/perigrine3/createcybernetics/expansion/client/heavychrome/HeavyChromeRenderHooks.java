package com.perigrine3.createcybernetics.expansion.client.heavychrome;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile.FullBorgModel;
import com.perigrine3.createcybernetics.event.custom.FullBorgHandler;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side visual hooks for Heavy Chrome / Full-Borg chassis rendering.
 * Keeps expansion-specific skin modifier conditions isolated from core
 * {@code SkinModifierManager}.
 */
public final class HeavyChromeRenderHooks {

    private HeavyChromeRenderHooks() {
    }

    /**
     * Returns {@code true} when an empty {@code SKIN} slot should display the metallic chassis
     * ({@code metal_plating_wide/slim}) instead of bare organic muscles ({@code playermuscles_wide}).
     * Plain organic players (or players with only minor implants) still return {@code false}.
     */
    public static boolean shouldUseMetallicMissingSkin(@Nullable PlayerCyberwareData data) {
        if (data == null) {
            return false;
        }
        if (data.hasSpecificItem(ExpansionItems.MUSCLEUPGRADES_HYDRAULIC_MUSCULATURE.get(), CyberwareSlot.MUSCLE)) {
            return true;
        }
        if (hasHeavyLeg(data, CyberwareSlot.LLEG) || hasHeavyLeg(data, CyberwareSlot.RLEG)) {
            return true;
        }
        if (FullBorgHandler.detectModel(data) != FullBorgModel.NONE) {
            return true;
        }
        boolean hasAllCyberLimbs =
                data.hasAnyTagged(ModTags.Items.LEFT_CYBERARM, CyberwareSlot.LARM)
                        && data.hasAnyTagged(ModTags.Items.RIGHT_CYBERARM, CyberwareSlot.RARM)
                        && data.hasAnyTagged(ModTags.Items.LEFT_CYBERLEG, CyberwareSlot.LLEG)
                        && data.hasAnyTagged(ModTags.Items.RIGHT_CYBERLEG, CyberwareSlot.RLEG);
        if (hasAllCyberLimbs) {
            return true;
        }
        return data.hasSpecificItem(ModItems.BASECYBERWARE_LINEARFRAME.get(), CyberwareSlot.BONE)
                && data.hasSpecificItem(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE.get(), CyberwareSlot.MUSCLE);
    }

    /**
     * Returns {@code true} if {@code legupgrades_heavy_legs} is installed in the given leg slot
     * ({@link CyberwareSlot#LLEG} or {@link CyberwareSlot#RLEG}).
     */
    public static boolean hasHeavyLeg(@Nullable PlayerCyberwareData data, @Nullable CyberwareSlot legSlot) {
        if (data == null || (legSlot != CyberwareSlot.LLEG && legSlot != CyberwareSlot.RLEG)) {
            return false;
        }
        return data.hasSpecificItem(heavyLegsItem(), legSlot);
    }

    /**
     * Returns the Heavy Legs item instance for glint/implant modifier lookup.
     */
    public static Item heavyLegsItem() {
        return ExpansionItems.LEGUPGRADES_HEAVY_LEGS.get();
    }
}

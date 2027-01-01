package com.perigrine3.createcybernetics.expansion.heavychrome;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareData;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.CyberwareAccess;
import com.perigrine3.createcybernetics.common.capabilities.EntityCyberwareData;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.surgery.RobosurgeonSlotMap;
import com.perigrine3.createcybernetics.effect.ModEffects;
import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import com.perigrine3.createcybernetics.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Stateless query helpers for Heavy Chrome (Full-Borg) implant synergy checks.
 * Dedicated-server safe: never references {@code net.minecraft.client.*}.
 */
public final class HeavyChromeHelper {

    public static final TagKey<Item> HYDRAULIC_SKIN_PLATING_TAG =
            ItemTags.create(ExpansionIds.of("hydraulic_compatible_skin_plating"));

    private static final CyberwareSlot[] ALL_SLOTS = CyberwareSlot.values();

    private HeavyChromeHelper() {
    }

    public static int getEnergyStored(@Nullable LivingEntity entity) {
        if (entity == null) {
            return 0;
        }
        ICyberwareData data = CyberwareAccess.getData(entity);
        if (data instanceof PlayerCyberwareData pd) {
            return pd.getEnergyStored();
        }
        if (data instanceof EntityCyberwareData ed) {
            return ed.getEnergyStored();
        }
        return 0;
    }

    public static boolean isEmpActive(@Nullable LivingEntity entity) {
        return entity != null && entity.hasEffect(ModEffects.EMP);
    }

    public static boolean isOverheatLockedOut(@Nullable LivingEntity entity) {
        if (entity instanceof Player player && player.hasData(ExpansionAttachments.EXPANSION_STATE)) {
            return ExpansionAttachments.get(player).isOverheatLockedOut();
        }
        return false;
    }

    public static boolean hasInstalledInSlot(@Nullable LivingEntity entity, CyberwareSlot slot, Item item) {
        if (entity == null || slot == null || item == null) {
            return false;
        }
        InstalledCyberware[] arr = CyberwareAccess.getAll(entity).get(slot);
        if (arr == null) {
            return false;
        }
        for (int i = 0; i < arr.length; i++) {
            InstalledCyberware cw = arr[i];
            if (cw == null || cw.isBroken()) {
                continue;
            }
            ItemStack st = cw.getItem();
            if (st == null || st.isEmpty() || st.getItem() != item) {
                continue;
            }
            if (!CyberwareAccess.isEnabled(entity, slot, i)) {
                continue;
            }
            return true;
        }
        return false;
    }

    public static boolean hasPoweredInSlot(@Nullable LivingEntity entity, CyberwareSlot slot, Item item) {
        if (entity == null || slot == null || item == null) {
            return false;
        }
        InstalledCyberware[] arr = CyberwareAccess.getAll(entity).get(slot);
        if (arr == null) {
            return false;
        }
        int energy = getEnergyStored(entity);
        for (int i = 0; i < arr.length; i++) {
            InstalledCyberware cw = arr[i];
            if (cw == null || cw.isBroken()) {
                continue;
            }
            ItemStack st = cw.getItem();
            if (st == null || st.isEmpty() || st.getItem() != item) {
                continue;
            }
            if (!CyberwareAccess.isEnabled(entity, slot, i)) {
                continue;
            }
            if (energy <= 0) {
                continue;
            }
            return true;
        }
        return false;
    }

    public static boolean hasSynthSkin(@Nullable LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        ICyberwareData data = CyberwareAccess.getData(entity);
        if (data instanceof PlayerCyberwareData pd) {
            return pd.hasSpecificItem(ModItems.SKINUPGRADES_SYNTHSKIN.get(), CyberwareSlot.SKIN)
                    || pd.hasSpecificItem(ModItems.SCAVENGED_SYNTHSKIN.get(), CyberwareSlot.SKIN);
        }
        return hasInstalledInSlot(entity, CyberwareSlot.SKIN, ModItems.SKINUPGRADES_SYNTHSKIN.get())
                || hasInstalledInSlot(entity, CyberwareSlot.SKIN, ModItems.SCAVENGED_SYNTHSKIN.get());
    }

    public static boolean hasHydraulicSkinPlating(@Nullable LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        InstalledCyberware[] arr = CyberwareAccess.getAll(entity).get(CyberwareSlot.SKIN);
        if (arr == null) {
            return false;
        }
        for (int i = 0; i < arr.length; i++) {
            InstalledCyberware cw = arr[i];
            if (cw == null || cw.isBroken()) {
                continue;
            }
            ItemStack st = cw.getItem();
            if (st == null || st.isEmpty()) {
                continue;
            }
            if (!CyberwareAccess.isEnabled(entity, CyberwareSlot.SKIN, i)) {
                continue;
            }
            if (st.is(HYDRAULIC_SKIN_PLATING_TAG)
                    || st.is(ModItems.SKINUPGRADES_NETHERITEPLATING.get())
                    || st.is(ModItems.SKINUPGRADES_METALPLATING.get())) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasFaradayCircuit(@Nullable LivingEntity entity) {
        return hasInstalledInSlot(entity, CyberwareSlot.BRAIN, ExpansionItems.BRAINUPGRADES_FARADAY_CIRCUIT.get());
    }

    public static boolean isFaradayActive(@Nullable LivingEntity entity) {
        if (entity == null || isOverheatLockedOut(entity)) {
            return false;
        }
        return hasPoweredInSlot(entity, CyberwareSlot.BRAIN, ExpansionItems.BRAINUPGRADES_FARADAY_CIRCUIT.get());
    }

    public static boolean hasHydraulicModule(@Nullable LivingEntity entity) {
        return hasInstalledInSlot(entity, CyberwareSlot.LUNGS, ExpansionItems.LUNGSUPGRADES_HYDRAULIC_MODULE.get());
    }

    public static boolean isHydraulicPressureActive(Player player) {
        return isHydraulicPressureActive((LivingEntity) player);
    }

    public static boolean isHydraulicPressureActive(@Nullable LivingEntity entity) {
        if (entity == null || isEmpActive(entity)) {
            return false;
        }
        return hasPoweredInSlot(entity, CyberwareSlot.LUNGS, ExpansionItems.LUNGSUPGRADES_HYDRAULIC_MODULE.get());
    }

    public static boolean hasHydraulicMusculature(@Nullable LivingEntity entity) {
        return hasInstalledInSlot(entity, CyberwareSlot.MUSCLE, ExpansionItems.MUSCLEUPGRADES_HYDRAULIC_MUSCULATURE.get());
    }

    public static boolean isHydraulicMusculatureActive(@Nullable LivingEntity entity) {
        if (entity == null
                || !isHydraulicPressureActive(entity)
                || !hasHydraulicSkinPlating(entity)
                || hasSynthSkin(entity)) {
            return false;
        }
        return hasPoweredInSlot(entity, CyberwareSlot.MUSCLE, ExpansionItems.MUSCLEUPGRADES_HYDRAULIC_MUSCULATURE.get());
    }

    /**
     * Validates Hydraulic Musculature installation against the effective post-surgery configuration
     * (combining currently installed cyberware with staged installs and marked removals in the same surgery).
     * Returns {@code null} if valid, or a localized error message explaining why installation was rejected.
     */
    @Nullable
    public static Component validateHydraulicMusculatureSurgery(
            @Nullable PlayerCyberwareData data,
            @Nullable IItemHandler surgeonInventory,
            @Nullable boolean[] staged,
            @Nullable boolean[] markedForRemoval,
            @Nullable ItemStack installingStack
    ) {
        if (installingStack == null || !installingStack.is(ExpansionItems.MUSCLEUPGRADES_HYDRAULIC_MUSCULATURE.get())) {
            return null;
        }
        boolean hasModule = hasEffectiveInSlot(
                data, surgeonInventory, staged, markedForRemoval, CyberwareSlot.LUNGS,
                stack -> stack.is(ExpansionItems.LUNGSUPGRADES_HYDRAULIC_MODULE.get())
        );
        if (!hasModule) {
            return Component.translatable("message.createcybernetics.hydraulic_muscle.reject.missing_module")
                    .withStyle(ChatFormatting.RED);
        }
        boolean hasSynthSkin = hasEffectiveInSlot(
                data, surgeonInventory, staged, markedForRemoval, CyberwareSlot.SKIN,
                stack -> stack.is(ModItems.SKINUPGRADES_SYNTHSKIN.get())
                        || stack.is(ModItems.SCAVENGED_SYNTHSKIN.get())
        );
        if (hasSynthSkin) {
            return Component.translatable("message.createcybernetics.hydraulic_muscle.reject.synthskin")
                    .withStyle(ChatFormatting.RED);
        }
        boolean hasPlating = hasEffectiveInSlot(
                data, surgeonInventory, staged, markedForRemoval, CyberwareSlot.SKIN,
                stack -> stack.is(HYDRAULIC_SKIN_PLATING_TAG)
                        || stack.is(ModItems.SKINUPGRADES_NETHERITEPLATING.get())
                        || stack.is(ModItems.SKINUPGRADES_METALPLATING.get())
        );
        if (!hasPlating) {
            return Component.translatable("message.createcybernetics.hydraulic_muscle.reject.missing_plating")
                    .withStyle(ChatFormatting.RED);
        }
        return null;
    }

    private static boolean hasEffectiveInSlot(
            @Nullable PlayerCyberwareData data,
            @Nullable IItemHandler surgeonInventory,
            @Nullable boolean[] staged,
            @Nullable boolean[] markedForRemoval,
            CyberwareSlot slot,
            java.util.function.Predicate<ItemStack> matcher
    ) {
        int size = RobosurgeonSlotMap.mappedSize(slot);
        for (int i = 0; i < size; i++) {
            int invIndex = RobosurgeonSlotMap.toInventoryIndex(slot, i);
            ItemStack effective = ItemStack.EMPTY;
            if (surgeonInventory != null
                    && staged != null
                    && invIndex >= 0
                    && invIndex < surgeonInventory.getSlots()
                    && invIndex < staged.length
                    && staged[invIndex]) {
                effective = surgeonInventory.getStackInSlot(invIndex);
            } else if (markedForRemoval != null
                    && invIndex >= 0
                    && invIndex < markedForRemoval.length
                    && markedForRemoval[invIndex]) {
                effective = ItemStack.EMPTY;
            } else if (data != null) {
                InstalledCyberware inst = data.get(slot, i);
                if (inst != null && !inst.isBroken() && inst.getItem() != null) {
                    effective = inst.getItem();
                }
            }
            if (!effective.isEmpty() && matcher.test(effective)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasHeavyLegs(@Nullable LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        Item heavyLegs = ExpansionItems.LEGUPGRADES_HEAVY_LEGS.get();
        return hasInstalledInSlot(entity, CyberwareSlot.LLEG, heavyLegs)
                || hasInstalledInSlot(entity, CyberwareSlot.RLEG, heavyLegs);
    }

    public static int countActiveHeavyLegs(@Nullable LivingEntity entity) {
        if (entity == null || !isHydraulicPressureActive(entity) || hasSynthSkin(entity)) {
            return 0;
        }
        Item heavyLegs = ExpansionItems.LEGUPGRADES_HEAVY_LEGS.get();
        int count = 0;
        if (hasPoweredInSlot(entity, CyberwareSlot.LLEG, heavyLegs)) {
            count++;
        }
        if (hasPoweredInSlot(entity, CyberwareSlot.RLEG, heavyLegs)) {
            count++;
        }
        return count;
    }

    public static boolean hasBrainFilter(@Nullable Player player) {
        return player != null
                && hasInstalledInSlot(player, CyberwareSlot.BRAIN, ExpansionItems.BRAINUPGRADES_BRAIN_FILTER.get());
    }

    public static boolean isBrainFilterActive(@Nullable Player player) {
        if (player == null || isEmpActive(player)) {
            return false;
        }
        return hasPoweredInSlot(player, CyberwareSlot.BRAIN, ExpansionItems.BRAINUPGRADES_BRAIN_FILTER.get());
    }

    public static int computeTotalHumanityCost(@Nullable PlayerCyberwareData data) {
        if (data == null) {
            return 0;
        }
        int total = 0;
        for (CyberwareSlot slot : ALL_SLOTS) {
            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null) {
                continue;
            }
            for (InstalledCyberware cw : arr) {
                if (cw == null) {
                    continue;
                }
                ItemStack stack = cw.getItem();
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                if (stack.getItem() instanceof ICyberwareItem item) {
                    int cost = item.getHumanityCost(stack);
                    if (cost > 0) {
                        total += cost;
                    }
                }
            }
        }
        return total;
    }

    public static boolean isCyberdeckOrProgram(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.is(ModItems.BRAINUPGRADES_CYBERDECK.get())
                || stack.is(ModItems.SCAVENGED_CYBERDECK.get())
                || stack.is(ModItems.BRAINUPGRADES_RAMDECK.get())
                || stack.is(ModItems.SCAVENGED_RAMDECK.get())
                || stack.is(com.perigrine3.createcybernetics.util.ModTags.Items.QUICKHACK_SHARDS)
                || stack.is(com.perigrine3.createcybernetics.util.ModTags.Items.MACROPROGRAMS)
                || stack.is(com.perigrine3.createcybernetics.util.ModTags.Items.MICROPROGRAM_SHARDS);
    }

    public static int computeHeavyChromeFlags(Player player) {
        int flags = 0;
        if (hasBrainFilter(player) && !isBrainFilterActive(player)) {
            flags |= ExpansionPlayerState.FLAG_BRAIN_FILTER_OFFLINE;
        }
        boolean hasHeavyLegs = hasHeavyLegs(player);
        if (hasHeavyLegs) {
            flags |= ExpansionPlayerState.FLAG_HAS_HEAVY_LEGS;
        }
        if (hasHydraulicMusculature(player) || hasHeavyLegs) {
            if (hasSynthSkin(player)) {
                flags |= ExpansionPlayerState.FLAG_HYDRAULIC_BLOCKED_BY_SKIN;
            } else if (!isHydraulicPressureActive(player)) {
                flags |= ExpansionPlayerState.FLAG_HYDRAULIC_OFFLINE;
            }
        }
        return flags;
    }
}

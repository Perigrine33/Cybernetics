package com.perigrine3.createcybernetics.expansion.heavychrome;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.humanity.HumanityAttributeModifiers;
import com.perigrine3.createcybernetics.common.organs.CyberwareDeathReset;
import com.perigrine3.createcybernetics.common.quickhack.QuickhackExecutionContext;
import com.perigrine3.createcybernetics.common.quickhack.QuickhackExecutionResult;
import com.perigrine3.createcybernetics.effect.ModEffects;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.util.CyberwareAttributeHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side event handler for the Stage 6 Heavy Chrome (Full-Borg) pack:
 * Faraday Circuit (anti-quickhack & anti-EMP), Hydraulic Module + Hydraulic Musculature
 * (hidden-particle Strength & Haste with zero scale modification), Heavy Legs (legacy support),
 * and Brain Filter (-40% humanity cost).
 * Explicitly registered via {@link #register()} (no {@code @EventBusSubscriber}).
 */
public final class HeavyChromeEvents {

    public static final String BRAIN_FILTER_BONUS_KEY = "brain_filter_discount";

    // Legacy Hydraulic Musculature modifier IDs kept solely for cleanup of pre-rebuild worlds/saves.
    private static final ResourceLocation LEGACY_MOD_HM_SCALE = ExpansionIds.of("hydraulic_muscle_scale");
    private static final ResourceLocation LEGACY_MOD_HM_ATTACK_DAMAGE = ExpansionIds.of("hydraulic_muscle_attack_damage");
    private static final ResourceLocation LEGACY_MOD_HM_JUMP_STRENGTH = ExpansionIds.of("hydraulic_muscle_jump_strength");
    private static final ResourceLocation LEGACY_MOD_HM_MOVEMENT_SPEED = ExpansionIds.of("hydraulic_muscle_movement_speed");
    private static final ResourceLocation LEGACY_MOD_HM_SNEAKING_SPEED = ExpansionIds.of("hydraulic_muscle_sneaking_speed");
    private static final ResourceLocation LEGACY_MOD_HM_ARMOR = ExpansionIds.of("hydraulic_muscle_armor");
    private static final ResourceLocation LEGACY_MOD_HM_KNOCKBACK_RESIST = ExpansionIds.of("hydraulic_muscle_knockback_resistance");

    // Heavy Legs modifier IDs (kept for legacy worlds).
    private static final ResourceLocation MOD_HL_ARMOR = ExpansionIds.of("heavy_legs_armor");
    private static final ResourceLocation MOD_HL_KNOCKBACK_RESIST = ExpansionIds.of("heavy_legs_knockback_resistance");

    // Cache of last applied Brain Filter discount per player to avoid unnecessary attribute churn.
    private static final Map<UUID, Integer> LAST_BRAIN_FILTER_DISCOUNT = new ConcurrentHashMap<>();

    // Tracks entities currently receiving Hydraulic Musculature Strength/Haste effects so deactivation clears cleanly.
    private static final Set<UUID> HYDRAULIC_EFFECTS_ACTIVE = ConcurrentHashMap.newKeySet();

    // Tracks players whose legacy pre-rebuild Hydraulic Musculature modifiers have already been scrubbed this session.
    private static final Set<UUID> LEGACY_SCRUBBED_PLAYERS = ConcurrentHashMap.newKeySet();

    // Per-player snapshot of the last evaluated tick state to avoid redundant slot scans and humanity recomputes.
    private static final Map<UUID, CachedTickState> LAST_TICK_STATE = new ConcurrentHashMap<>();

    private static final class CachedTickState {
        int loadoutVersion = Integer.MIN_VALUE;
        int brainFilterCostLoadoutVersion = Integer.MIN_VALUE;
        boolean hasEnergy = false;
        boolean empActive = false;
        boolean overheatLockedOut = false;
        boolean hasAnyHeavyChrome = false;
    }

    private HeavyChromeEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.register(HeavyChromeEvents.class);
    }

    /**
     * Called from {@code QuickhackExecutorFaradayMixin} at HEAD of {@code QuickhackExecutor#execute}.
     * Returns a failure result if the target's powered Faraday Circuit blocks the quickhack, else {@code null}.
     */
    @Nullable
    public static QuickhackExecutionResult tryBlockQuickhack(@Nullable QuickhackExecutionContext context) {
        if (context == null || context.target() == null) {
            return null;
        }
        LivingEntity target = context.target();
        if (!HeavyChromeHelper.isFaradayActive(target)) {
            return null;
        }
        Component blockedMsg = Component.translatable("message.createcybernetics.faraday.blocked");
        if (target instanceof ServerPlayer sp) {
            sp.displayClientMessage(blockedMsg.copy().withStyle(ChatFormatting.AQUA), true);
        }
        return QuickhackExecutionResult.failure(blockedMsg);
    }

    /**
     * Opens the shared 9-slot Heavy Legs cargo menu if the player has Heavy Legs installed.
     */
    public static void openCargoMenu(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        if (!HeavyChromeHelper.hasHeavyLegs(player)) {
            player.displayClientMessage(
                    Component.translatable("message.createcybernetics.heavy_legs_cargo.missing")
                            .withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }
        player.openMenu(new SimpleMenuProvider(
                (containerId, inv, p) -> new HeavyLegsCargoMenu(containerId, inv, p),
                Component.translatable("container.createcybernetics.heavy_legs_cargo")
        ));
    }

    /**
     * Immediately clears all Heavy Chrome modifiers, effects, and Brain Filter humanity bonus
     * (used during consciousness transfer between clone bodies).
     */
    public static void resetAndRecomputeForBodySwitch(ServerPlayer player) {
        if (player == null) {
            return;
        }
        UUID uuid = player.getUUID();
        LEGACY_SCRUBBED_PLAYERS.remove(uuid);
        LAST_TICK_STATE.remove(uuid);
        clearHydraulicMusculatureState(player);
        clearHeavyLegsModifiers(player);
        clearBrainFilterState(player);
        updateHeavyChromeForPlayer(player, true);
    }

    public static void clearBrainFilterState(@Nullable Player player) {
        if (player == null) {
            return;
        }
        LAST_BRAIN_FILTER_DISCOUNT.remove(player.getUUID());
        if (!player.level().isClientSide()) {
            HumanityAttributeModifiers.clearBonus(player, BRAIN_FILTER_BONUS_KEY);
        }
    }

    public static void clearHydraulicMusculatureState(@Nullable LivingEntity entity) {
        if (entity == null) {
            return;
        }
        clearLegacyHydraulicMusculatureModifiers(entity);
        if (HYDRAULIC_EFFECTS_ACTIVE.remove(entity.getUUID()) && !entity.level().isClientSide()) {
            entity.removeEffect(MobEffects.DAMAGE_BOOST);
            entity.removeEffect(MobEffects.DIG_SPEED);
        }
    }

    public static void clearLegacyHydraulicMusculatureModifiers(@Nullable LivingEntity entity) {
        if (entity == null) {
            return;
        }
        CyberwareAttributeHelper.removePermanentModifier(entity, Attributes.SCALE, LEGACY_MOD_HM_SCALE);
        CyberwareAttributeHelper.removePermanentModifier(entity, Attributes.ATTACK_DAMAGE, LEGACY_MOD_HM_ATTACK_DAMAGE);
        CyberwareAttributeHelper.removePermanentModifier(entity, Attributes.JUMP_STRENGTH, LEGACY_MOD_HM_JUMP_STRENGTH);
        CyberwareAttributeHelper.removePermanentModifier(entity, Attributes.MOVEMENT_SPEED, LEGACY_MOD_HM_MOVEMENT_SPEED);
        CyberwareAttributeHelper.removePermanentModifier(entity, Attributes.SNEAKING_SPEED, LEGACY_MOD_HM_SNEAKING_SPEED);
        CyberwareAttributeHelper.removePermanentModifier(entity, Attributes.ARMOR, LEGACY_MOD_HM_ARMOR);
        CyberwareAttributeHelper.removePermanentModifier(entity, Attributes.KNOCKBACK_RESISTANCE, LEGACY_MOD_HM_KNOCKBACK_RESIST);
    }

    public static void clearHeavyLegsModifiers(@Nullable LivingEntity entity) {
        if (entity == null) {
            return;
        }
        CyberwareAttributeHelper.removePermanentModifier(entity, Attributes.ARMOR, MOD_HL_ARMOR);
        CyberwareAttributeHelper.removePermanentModifier(entity, Attributes.KNOCKBACK_RESISTANCE, MOD_HL_KNOCKBACK_RESIST);
    }

    @SubscribeEvent
    public static void onMobEffectApplicable(MobEffectEvent.Applicable event) {
        LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        MobEffectInstance effect = event.getEffectInstance();
        if (effect == null || !effect.getEffect().equals(ModEffects.EMP)) {
            return;
        }
        if (HeavyChromeHelper.isFaradayActive(entity)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UUID uuid = player.getUUID();
            LEGACY_SCRUBBED_PLAYERS.remove(uuid);
            LAST_TICK_STATE.remove(uuid);
            clearLegacyHydraulicMusculatureModifiers(player);
            LEGACY_SCRUBBED_PLAYERS.add(uuid);
            updateHeavyChromeForPlayer(player, true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        updateHeavyChromeForPlayer(player, false);
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        clearHydraulicMusculatureState(player);
        clearBrainFilterState(player);
        boolean implantCaused = CyberwareDeathReset.isImplantCaused(event.getSource());
        if (CyberwareDeathReset.shouldKeepCyberware(player, implantCaused)) {
            return;
        }
        ExpansionPlayerState state = ExpansionAttachments.get(player);
        if (state.hasAnyCargo()) {
            List<ItemStack> drops = state.drainCargo();
            for (ItemStack drop : drops) {
                if (!drop.isEmpty()) {
                    player.spawnAtLocation(drop);
                }
            }
            ExpansionAttachments.syncNow(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        LAST_BRAIN_FILTER_DISCOUNT.remove(uuid);
        HYDRAULIC_EFFECTS_ACTIVE.remove(uuid);
        LEGACY_SCRUBBED_PLAYERS.remove(uuid);
        LAST_TICK_STATE.remove(uuid);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_BRAIN_FILTER_DISCOUNT.clear();
        HYDRAULIC_EFFECTS_ACTIVE.clear();
        LEGACY_SCRUBBED_PLAYERS.clear();
        LAST_TICK_STATE.clear();
    }

    private static void updateHeavyChromeForPlayer(ServerPlayer player, boolean force) {
        if (!player.hasData(ModAttachments.CYBERWARE)) {
            return;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return;
        }

        UUID uuid = player.getUUID();

        // Scrub legacy Attributes.SCALE / attribute modifiers once per session instead of 7 attribute lookups every tick.
        if (LEGACY_SCRUBBED_PLAYERS.add(uuid)) {
            clearLegacyHydraulicMusculatureModifiers(player);
        }

        boolean empActive = player.hasEffect(ModEffects.EMP);
        boolean hasEnergy = data.getEnergyStored() > 0;
        boolean overheatLockedOut = player.hasData(ExpansionAttachments.EXPANSION_STATE)
                && ExpansionAttachments.get(player).isOverheatLockedOut();
        int loadoutVersion = data.getLoadoutVersion();

        CachedTickState cached = LAST_TICK_STATE.computeIfAbsent(uuid, ignored -> new CachedTickState());
        boolean stateChanged = force
                || cached.loadoutVersion != loadoutVersion
                || cached.hasEnergy != hasEnergy
                || cached.empActive != empActive
                || cached.overheatLockedOut != overheatLockedOut;

        // Always scrub EMP immediately if present; otherwise skip full slot evaluation unless state changed
        // or the periodic refresh interval elapsed (10 ticks when active chrome is present, 20 ticks when idle).
        if (!stateChanged && !empActive) {
            int interval = cached.hasAnyHeavyChrome ? 10 : 20;
            if ((player.tickCount % interval) != 0) {
                return;
            }
        }

        cached.loadoutVersion = loadoutVersion;
        cached.hasEnergy = hasEnergy;
        cached.empActive = empActive;
        cached.overheatLockedOut = overheatLockedOut;

        // Single-pass scan directly over PlayerCyberwareData (eliminates repeated CyberwareAccess lookups per tick).
        Map<CyberwareSlot, InstalledCyberware[]> allSlots = data.getAll();
        boolean hasSynthSkin = data.hasSpecificItem(ModItems.SKINUPGRADES_SYNTHSKIN.get(), CyberwareSlot.SKIN)
                || data.hasSpecificItem(ModItems.SCAVENGED_SYNTHSKIN.get(), CyberwareSlot.SKIN);
        boolean hasPlating = hasHydraulicSkinPlating(data, allSlots);
        boolean hasHydraulicModule = hasItemInSlot(data, allSlots, CyberwareSlot.LUNGS, ExpansionItems.LUNGSUPGRADES_HYDRAULIC_MODULE.get());
        boolean hydraulicPressureActive = !empActive && hasEnergy && hasHydraulicModule;
        boolean hasHydraulicMuscle = hasItemInSlot(data, allSlots, CyberwareSlot.MUSCLE, ExpansionItems.MUSCLEUPGRADES_HYDRAULIC_MUSCULATURE.get());
        boolean hydraulicMuscleActive = hydraulicPressureActive && hasPlating && !hasSynthSkin && hasHydraulicMuscle;

        Item heavyLegsItem = ExpansionItems.LEGUPGRADES_HEAVY_LEGS.get();
        boolean hasLeftLeg = hasItemInSlot(data, allSlots, CyberwareSlot.LLEG, heavyLegsItem);
        boolean hasRightLeg = hasItemInSlot(data, allSlots, CyberwareSlot.RLEG, heavyLegsItem);
        boolean hasHeavyLegs = hasLeftLeg || hasRightLeg;
        int activeLegs = 0;
        if (hydraulicPressureActive && !hasSynthSkin) {
            if (hasLeftLeg) {
                activeLegs++;
            }
            if (hasRightLeg) {
                activeLegs++;
            }
        }

        Item brainFilterItem = ExpansionItems.BRAINUPGRADES_BRAIN_FILTER.get();
        boolean hasBrainFilter = hasItemInSlot(data, allSlots, CyberwareSlot.BRAIN, brainFilterItem);
        boolean brainFilterActive = !empActive && hasEnergy && hasBrainFilter;

        boolean faradayActive = empActive && !overheatLockedOut && hasEnergy
                && hasItemInSlot(data, allSlots, CyberwareSlot.BRAIN, ExpansionItems.BRAINUPGRADES_FARADAY_CIRCUIT.get());

        cached.hasAnyHeavyChrome = hasHydraulicModule || hasHydraulicMuscle || hasHeavyLegs || hasBrainFilter;

        // 1. Faraday Circuit: scrub pre-existing / command-applied EMP effect while active.
        if (faradayActive) {
            player.removeEffect(ModEffects.EMP);
            cached.empActive = false;
        }

        // 2. Hydraulic Musculature: hidden-particle Strength & Haste (no Attributes.SCALE).
        if (hydraulicMuscleActive) {
            applyHydraulicMusculatureEffects(player);
        } else if (HYDRAULIC_EFFECTS_ACTIVE.remove(uuid)) {
            player.removeEffect(MobEffects.DAMAGE_BOOST);
            player.removeEffect(MobEffects.DIG_SPEED);
        }

        // 3. Heavy Legs attribute modifiers (per active leg, legacy support).
        if (activeLegs > 0) {
            applyHeavyLegsModifiers(player, activeLegs);
        } else {
            clearHeavyLegsModifiers(player);
        }

        // 4. Heavy Legs cargo safety ejection when legs are removed.
        ExpansionPlayerState state = ExpansionAttachments.get(player);
        boolean ejected = false;
        if (!hasHeavyLegs && state.hasAnyCargo()) {
            List<ItemStack> items = state.drainCargo();
            for (ItemStack stack : items) {
                if (!stack.isEmpty()) {
                    if (!player.getInventory().add(stack)) {
                        player.drop(stack, false);
                    }
                }
            }
            player.inventoryMenu.broadcastChanges();
            ejected = true;
        }

        // 5. Brain Filter dynamic -40% humanity discount (only recomputed when loadout changes or toggled).
        updateBrainFilterDiscount(player, data, cached, loadoutVersion, brainFilterActive);

        // 6. Sync HUD status warning bitmask.
        int newFlags = 0;
        if (hasBrainFilter && !brainFilterActive) {
            newFlags |= ExpansionPlayerState.FLAG_BRAIN_FILTER_OFFLINE;
        }
        if (hasHeavyLegs) {
            newFlags |= ExpansionPlayerState.FLAG_HAS_HEAVY_LEGS;
        }
        if (hasHydraulicMuscle || hasHeavyLegs) {
            if (hasSynthSkin) {
                newFlags |= ExpansionPlayerState.FLAG_HYDRAULIC_BLOCKED_BY_SKIN;
            } else if (!hydraulicPressureActive) {
                newFlags |= ExpansionPlayerState.FLAG_HYDRAULIC_OFFLINE;
            }
        }
        if (state.getHeavyChromeFlags() != newFlags || ejected) {
            state.setHeavyChromeFlags(newFlags);
            ExpansionAttachments.syncNow(player);
        }
    }

    private static boolean hasItemInSlot(
            PlayerCyberwareData data,
            Map<CyberwareSlot, InstalledCyberware[]> allSlots,
            CyberwareSlot slot,
            Item item
    ) {
        InstalledCyberware[] arr = allSlots.get(slot);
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
            if (!data.isEnabled(slot, i)) {
                continue;
            }
            return true;
        }
        return false;
    }

    private static boolean hasHydraulicSkinPlating(
            PlayerCyberwareData data,
            Map<CyberwareSlot, InstalledCyberware[]> allSlots
    ) {
        InstalledCyberware[] arr = allSlots.get(CyberwareSlot.SKIN);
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
            if (!data.isEnabled(CyberwareSlot.SKIN, i)) {
                continue;
            }
            if (st.is(HeavyChromeHelper.HYDRAULIC_SKIN_PLATING_TAG)
                    || st.is(ModItems.SKINUPGRADES_NETHERITEPLATING.get())
                    || st.is(ModItems.SKINUPGRADES_METALPLATING.get())) {
                return true;
            }
        }
        return false;
    }

    private static void applyHydraulicMusculatureEffects(LivingEntity entity) {
        boolean loaded = ExpansionConfig.SPEC.isLoaded();
        int strengthLevel = loaded ? ExpansionConfig.HYDRAULIC_MUSCULATURE.strengthLevel.get() : 2;
        int hasteLevel = loaded ? ExpansionConfig.HYDRAULIC_MUSCULATURE.hasteLevel.get() : 2;
        int duration = loaded ? ExpansionConfig.HYDRAULIC_MUSCULATURE.effectDurationTicks.get() : 60;
        int strengthAmp = Math.max(0, strengthLevel - 1);
        int hasteAmp = Math.max(0, hasteLevel - 1);

        boolean firstActivation = HYDRAULIC_EFFECTS_ACTIVE.add(entity.getUUID());
        MobEffectInstance currentStrength = entity.getEffect(MobEffects.DAMAGE_BOOST);
        if (firstActivation
                || currentStrength == null
                || currentStrength.getAmplifier() != strengthAmp
                || currentStrength.getDuration() <= 20
                || currentStrength.isVisible()
                || currentStrength.isAmbient()) {
            entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, duration, strengthAmp, false, false, true));
        }

        MobEffectInstance currentHaste = entity.getEffect(MobEffects.DIG_SPEED);
        if (firstActivation
                || currentHaste == null
                || currentHaste.getAmplifier() != hasteAmp
                || currentHaste.getDuration() <= 20
                || currentHaste.isVisible()
                || currentHaste.isAmbient()) {
            entity.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, duration, hasteAmp, false, false, true));
        }
    }

    private static void applyHeavyLegsModifiers(LivingEntity entity, int activeLegs) {
        boolean loaded = ExpansionConfig.SPEC.isLoaded();
        double armorPerLeg = loaded ? ExpansionConfig.HEAVY_LEGS.armorBonus.get() : 2.0D;
        double kbPerLeg = loaded ? ExpansionConfig.HEAVY_LEGS.knockbackResistanceBonus.get() : 0.25D;

        CyberwareAttributeHelper.setPermanentModifier(entity, Attributes.ARMOR, MOD_HL_ARMOR, armorPerLeg * activeLegs, AttributeModifier.Operation.ADD_VALUE);
        CyberwareAttributeHelper.setPermanentModifier(entity, Attributes.KNOCKBACK_RESISTANCE, MOD_HL_KNOCKBACK_RESIST, kbPerLeg * activeLegs, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void updateBrainFilterDiscount(
            ServerPlayer player,
            PlayerCyberwareData data,
            CachedTickState cached,
            int loadoutVersion,
            boolean brainFilterActive
    ) {
        UUID uuid = player.getUUID();
        if (!brainFilterActive) {
            Integer prev = LAST_BRAIN_FILTER_DISCOUNT.put(uuid, 0);
            cached.brainFilterCostLoadoutVersion = Integer.MIN_VALUE;
            if (prev == null || prev != 0) {
                HumanityAttributeModifiers.clearBonus(player, BRAIN_FILTER_BONUS_KEY);
            }
            return;
        }

        Integer prev = LAST_BRAIN_FILTER_DISCOUNT.get(uuid);
        if (prev != null && prev > 0 && cached.brainFilterCostLoadoutVersion == loadoutVersion) {
            return;
        }

        cached.brainFilterCostLoadoutVersion = loadoutVersion;
        double fraction = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.BRAIN_FILTER.humanityDiscountFraction.get()
                : 0.40D;
        int totalCost = HeavyChromeHelper.computeTotalHumanityCost(data);
        int discount = (int) Math.round(totalCost * fraction);
        if (prev == null || prev != discount) {
            LAST_BRAIN_FILTER_DISCOUNT.put(uuid, discount);
            if (discount > 0) {
                HumanityAttributeModifiers.setBonus(player, BRAIN_FILTER_BONUS_KEY, discount);
            } else {
                HumanityAttributeModifiers.clearBonus(player, BRAIN_FILTER_BONUS_KEY);
            }
        }
    }
}

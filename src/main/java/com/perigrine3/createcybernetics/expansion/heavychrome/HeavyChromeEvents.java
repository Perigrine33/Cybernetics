package com.perigrine3.createcybernetics.expansion.heavychrome;

import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.humanity.HumanityAttributeModifiers;
import com.perigrine3.createcybernetics.common.organs.CyberwareDeathReset;
import com.perigrine3.createcybernetics.common.quickhack.QuickhackExecutionContext;
import com.perigrine3.createcybernetics.common.quickhack.QuickhackExecutionResult;
import com.perigrine3.createcybernetics.effect.ModEffects;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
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
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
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
        clearHydraulicMusculatureState(player);
        clearHeavyLegsModifiers(player);
        clearBrainFilterState(player);
        updateHeavyChromeForPlayer(player);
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
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        updateHeavyChromeForPlayer(player);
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
    }

    private static void updateHeavyChromeForPlayer(ServerPlayer player) {
        if (!player.hasData(ModAttachments.CYBERWARE)) {
            return;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return;
        }

        // Always scrub any legacy Attributes.SCALE / attribute modifiers from pre-rebuild versions.
        clearLegacyHydraulicMusculatureModifiers(player);

        // 1. Faraday Circuit: scrub pre-existing / command-applied EMP effect while active.
        if (player.hasEffect(ModEffects.EMP) && HeavyChromeHelper.isFaradayActive(player)) {
            player.removeEffect(ModEffects.EMP);
        }

        // 2. Hydraulic Musculature: hidden-particle Strength & Haste (no Attributes.SCALE).
        if (HeavyChromeHelper.isHydraulicMusculatureActive(player)) {
            applyHydraulicMusculatureEffects(player);
        } else if (HYDRAULIC_EFFECTS_ACTIVE.remove(player.getUUID())) {
            player.removeEffect(MobEffects.DAMAGE_BOOST);
            player.removeEffect(MobEffects.DIG_SPEED);
        }

        // 3. Heavy Legs attribute modifiers (per active leg, legacy support).
        int activeLegs = HeavyChromeHelper.countActiveHeavyLegs(player);
        if (activeLegs > 0) {
            applyHeavyLegsModifiers(player, activeLegs);
        } else {
            clearHeavyLegsModifiers(player);
        }

        // 4. Heavy Legs cargo safety ejection when legs are removed.
        ExpansionPlayerState state = ExpansionAttachments.get(player);
        boolean hasLegs = HeavyChromeHelper.hasHeavyLegs(player);
        boolean ejected = false;
        if (!hasLegs && state.hasAnyCargo()) {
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

        // 5. Brain Filter dynamic -40% humanity discount.
        updateBrainFilterDiscount(player, data);

        // 6. Sync HUD status warning bitmask.
        int newFlags = HeavyChromeHelper.computeHeavyChromeFlags(player);
        if (state.getHeavyChromeFlags() != newFlags || ejected) {
            state.setHeavyChromeFlags(newFlags);
            ExpansionAttachments.syncNow(player);
        }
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

    private static void updateBrainFilterDiscount(ServerPlayer player, PlayerCyberwareData data) {
        UUID uuid = player.getUUID();
        if (!HeavyChromeHelper.isBrainFilterActive(player)) {
            Integer prev = LAST_BRAIN_FILTER_DISCOUNT.put(uuid, 0);
            if (prev == null || prev != 0) {
                HumanityAttributeModifiers.clearBonus(player, BRAIN_FILTER_BONUS_KEY);
            }
            return;
        }

        // Recompute discount immediately when offline->online, and every 5 ticks thereafter to catch implant swaps cleanly.
        Integer prev = LAST_BRAIN_FILTER_DISCOUNT.get(uuid);
        if (prev != null && prev > 0 && (player.tickCount % 5) != 0) {
            return;
        }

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

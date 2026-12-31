package com.perigrine3.createcybernetics.expansion.event;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.UUID;

/**
 * Server-side event handler for the cyber-heart implants:
 * Emergency Defibrillator and Blood Coagulator.
 * Explicitly registered via {@link #register()} (no {@code @EventBusSubscriber}).
 */
public final class HeartExpansionEvents {

    // Emergency Defibrillator defaults
    private static final int DEFAULT_DEFIB_MIN_ENERGY = 5000;
    private static final int DEFAULT_DEFIB_COOLDOWN_TICKS = 18000;
    private static final double DEFAULT_DEFIB_HEAT_GAIN = 75.0D;
    private static final double DEFAULT_DEFIB_REVIVE_HEALTH = 8.0D;
    private static final double DEFAULT_DEFIB_BURN_FRACTION = 0.85D;
    private static final double DEFAULT_DEFIB_REVIVE_FRACTION = 0.35D;
    private static final double DEFAULT_DEFIB_KNOCKBACK_RADIUS = 6.0D;
    private static final double DEFAULT_DEFIB_KNOCKBACK_STRENGTH = 1.6D;

    // Blood Coagulator defaults
    private static final int DEFAULT_COAG_ENERGY_PER_HALF_HEART = 100;
    private static final int DEFAULT_COAG_HEAL_INTERVAL_TICKS = 50;

    private HeartExpansionEvents() {
    }

    /**
     * Retained as a no-op hook for consciousness transfers between bodies.
     */
    public static void clearTransientState(UUID playerId) {
        // No transient heart caches remain after removing Adrenaline Pump & Kinetic Generator.
    }

    public static void register() {
        NeoForge.EVENT_BUS.register(HeartExpansionEvents.class);
    }

    public static boolean hasInstalled(Player player, Item item) {
        if (player == null || item == null || !player.hasData(ModAttachments.CYBERWARE)) {
            return false;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return false;
        }
        for (int i = 0; i < CyberwareSlot.HEART.size; i++) {
            InstalledCyberware cw = data.get(CyberwareSlot.HEART, i);
            if (cw == null || cw.isBroken()) {
                continue;
            }
            ItemStack stack = cw.getItem();
            if (stack == null || stack.isEmpty() || stack.getItem() != item) {
                continue;
            }
            if (!data.isEnabled(CyberwareSlot.HEART, i)) {
                continue;
            }
            return true;
        }
        return false;
    }

    public static boolean hasPowered(Player player, Item item) {
        if (player == null || item == null || !player.hasData(ModAttachments.CYBERWARE)) {
            return false;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return false;
        }
        for (int i = 0; i < CyberwareSlot.HEART.size; i++) {
            InstalledCyberware cw = data.get(CyberwareSlot.HEART, i);
            if (cw == null || cw.isBroken() || !cw.isPowered()) {
                continue;
            }
            ItemStack stack = cw.getItem();
            if (stack == null || stack.isEmpty() || stack.getItem() != item) {
                continue;
            }
            if (!data.isEnabled(CyberwareSlot.HEART, i)) {
                continue;
            }
            if (item instanceof com.perigrine3.createcybernetics.api.ICyberwareItem cwItem
                    && cwItem.requiresEnergyToFunction(player, stack, CyberwareSlot.HEART)
                    && data.getEnergyStored() <= 0) {
                continue;
            }
            return true;
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!hasInstalled(player, ExpansionItems.HEARTUPGRADES_EMERGENCY_DEFIBRILLATOR.get())) {
            return;
        }
        if (!player.hasData(ModAttachments.CYBERWARE)) {
            return;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return;
        }

        ExpansionPlayerState state = ExpansionAttachments.get(player);
        if (state.getDefibCooldownTicks() > 0) {
            return;
        }

        int minEnergyCost = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.energyCost.get()
                : DEFAULT_DEFIB_MIN_ENERGY;
        double burnFraction = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.batteryBurnFraction.get()
                : DEFAULT_DEFIB_BURN_FRACTION;
        int cooldownTicks = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.cooldownTicks.get()
                : DEFAULT_DEFIB_COOLDOWN_TICKS;
        double heatGain = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.heatGain.get()
                : DEFAULT_DEFIB_HEAT_GAIN;
        double reviveHealthFallback = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.reviveHealth.get()
                : DEFAULT_DEFIB_REVIVE_HEALTH;
        double reviveFraction = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.reviveHealthFraction.get()
                : DEFAULT_DEFIB_REVIVE_FRACTION;
        double knockbackRadius = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.knockbackRadius.get()
                : DEFAULT_DEFIB_KNOCKBACK_RADIUS;
        double knockbackStrength = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.knockbackStrength.get()
                : DEFAULT_DEFIB_KNOCKBACK_STRENGTH;

        int totalCap = data.getTotalEnergyCapacity(player);
        int burnCost = Math.max(minEnergyCost, (int) Math.ceil(totalCap * burnFraction));
        if (totalCap <= 0 || data.getEnergyStored() < burnCost) {
            return;
        }
        if (!data.tryConsumeEnergy(player, burnCost)) {
            return;
        }

        event.setCanceled(true);

        float maxHealth = player.getMaxHealth();
        float restoredHealth = reviveFraction > 0.0D
                ? (float) (maxHealth * reviveFraction)
                : (float) reviveHealthFallback;
        player.setHealth(Math.max(1.0F, Math.min(maxHealth, restoredHealth)));

        player.removeEffect(MobEffects.WITHER);
        player.removeEffect(MobEffects.POISON);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1));

        applyDefibKnockback(player, knockbackRadius, knockbackStrength);

        state.addOverheat((float) heatGain);
        state.setDefibCooldownTicks(cooldownTicks);

        data.setDirty();
        ModAttachments.syncCyberware(player);
        ExpansionAttachments.syncNow(player);

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.35F, 1.25F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                player.getX(), player.getY() + 1.0D, player.getZ(),
                48, 0.6D, 0.8D, 0.6D, 0.25D);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!player.hasData(ModAttachments.CYBERWARE)) {
            return;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return;
        }

        handleBloodCoagulatorTick(player, data);
    }

    @SubscribeEvent
    public static void onMobEffectApplicable(MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        MobEffectInstance effect = event.getEffectInstance();
        if (effect == null || !effect.getEffect().is(MobEffects.WITHER)) {
            return;
        }
        if (!player.hasData(ModAttachments.CYBERWARE)) {
            return;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data != null
                && data.getEnergyStored() > 0
                && hasPowered(player, ExpansionItems.HEARTUPGRADES_BLOODCOAGULATOR.get())) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    private static void applyDefibKnockback(ServerPlayer player, double radius, double strength) {
        if (radius <= 0.0D || strength <= 0.0D) {
            return;
        }
        double radiusSqr = radius * radius;
        AABB box = player.getBoundingBox().inflate(radius);
        List<LivingEntity> nearby = player.level().getEntitiesOfClass(LivingEntity.class, box, entity -> {
            if (entity == player || !entity.isAlive() || entity.isSpectator()) {
                return false;
            }
            if (entity instanceof Player other && other.isCreative()) {
                return false;
            }
            if (entity instanceof OwnableEntity ownable && player.getUUID().equals(ownable.getOwnerUUID())) {
                return false;
            }
            return true;
        });

        UUID playerUuid = player.getUUID();
        for (LivingEntity entity : nearby) {
            double dx = entity.getX() - player.getX();
            double dz = entity.getZ() - player.getZ();
            double dy = entity.getY() - player.getY();
            if (dx * dx + dy * dy + dz * dz > radiusSqr) {
                continue;
            }
            if (entity instanceof OwnableEntity ownable && playerUuid.equals(ownable.getOwnerUUID())) {
                continue;
            }
            double horizLenSqr = dx * dx + dz * dz;
            double dirX;
            double dirZ;
            if (horizLenSqr < 1.0E-6D) {
                dirX = 1.0D;
                dirZ = 0.0D;
            } else {
                double invLen = 1.0D / Math.sqrt(horizLenSqr);
                dirX = dx * invLen;
                dirZ = dz * invLen;
            }
            double lift = Math.max(0.25D, Math.min(0.6D, strength * 0.28D));
            Vec3 push = new Vec3(dirX * strength, lift, dirZ * strength);
            entity.setDeltaMovement(entity.getDeltaMovement().add(push));
            entity.hasImpulse = true;
            entity.hurtMarked = true;
        }
    }

    private static void handleBloodCoagulatorTick(ServerPlayer player, PlayerCyberwareData data) {
        if (!player.isAlive() || player.getHealth() >= player.getMaxHealth()) {
            return;
        }
        int healInterval = Math.max(1, ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.BLOOD_COAGULATOR.healIntervalTicks.get()
                : DEFAULT_COAG_HEAL_INTERVAL_TICKS);
        if ((player.tickCount % healInterval) != 0) {
            return;
        }
        if (!hasInstalled(player, ExpansionItems.HEARTUPGRADES_BLOODCOAGULATOR.get())) {
            return;
        }
        int energyCost = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.BLOOD_COAGULATOR.energyPerHalfHeart.get()
                : DEFAULT_COAG_ENERGY_PER_HALF_HEART;
        if (data.tryConsumeEnergy(player, energyCost)) {
            player.heal(1.0F);
            player.removeEffect(MobEffects.WITHER);
        }
    }
}

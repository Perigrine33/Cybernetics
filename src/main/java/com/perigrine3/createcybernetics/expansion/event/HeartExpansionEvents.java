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
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side event handler for the 4 Stage 3C cyber-heart implants:
 * Emergency Defibrillator, Adrenaline Pump, Kinetic Generator, and Blood Coagulator.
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

    // Adrenaline Pump defaults
    private static final double DEFAULT_ADRENALINE_HP_THRESHOLD = 0.3D;
    private static final int DEFAULT_ADRENALINE_BUFF_TICKS = 200;
    private static final int DEFAULT_ADRENALINE_CRASH_TICKS = 100;
    private static final int DEFAULT_ADRENALINE_COOLDOWN_TICKS = 1200;

    // Kinetic Generator defaults
    private static final int DEFAULT_KINETIC_ENERGY_PER_PULSE = 4;
    private static final double DEFAULT_KINETIC_SPRINT_MULT = 1.5D;
    private static final int DEFAULT_KINETIC_COOLDOWN_TICKS = 10;
    private static final double DEFAULT_KINETIC_HEAT_PER_PULSE = 0.2D;
    private static final double DEFAULT_KINETIC_EXHAUSTION_MULT = 1.15D;
    private static final double DEFAULT_KINETIC_ELYTRA_MULT = 1.75D;
    private static final int DEFAULT_KINETIC_JUMP_ENERGY = 6;
    private static final double KINETIC_MIN_HORIZ_SPEED_SQR = 2.0E-4D;
    private static final double KINETIC_TELEPORT_DIST_SQR = 100.0D * 100.0D;

    // Blood Coagulator defaults
    private static final int DEFAULT_COAG_ENERGY_PER_HALF_HEART = 100;
    private static final int DEFAULT_COAG_HEAL_INTERVAL_TICKS = 50;

    private static final Map<UUID, Boolean> ADRENALINE_WAS_ACTIVE = new ConcurrentHashMap<>();
    private static final Map<UUID, Vec3> LAST_KINETIC_POS = new ConcurrentHashMap<>();

    private HeartExpansionEvents() {
    }

    /**
     * Clears transient per-player heart-implant caches (e.g. after consciousness transfer between bodies).
     */
    public static void clearTransientState(UUID playerId) {
        if (playerId == null) {
            return;
        }
        ADRENALINE_WAS_ACTIVE.remove(playerId);
        LAST_KINETIC_POS.remove(playerId);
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

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeathCleanup(LivingDeathEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer player) {
            ADRENALINE_WAS_ACTIVE.remove(player.getUUID());
            LAST_KINETIC_POS.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        tryTriggerAdrenaline(player);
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

        handleAdrenalineTick(player);
        handleKineticTick(player, data);
        handleBloodCoagulatorTick(player, data);
    }

    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!hasInstalled(player, ExpansionItems.HEARTUPGRADES_KINETICGENERATOR.get())) {
            return;
        }
        if (!player.hasData(ModAttachments.CYBERWARE)) {
            return;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return;
        }

        int jumpBonus = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.KINETIC_GENERATOR.jumpBonusEnergy.get()
                : DEFAULT_KINETIC_JUMP_ENERGY;
        double heatPerPulse = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.KINETIC_GENERATOR.heatGainPerPulse.get()
                : DEFAULT_KINETIC_HEAT_PER_PULSE;

        if (jumpBonus > 0) {
            data.receiveEnergy(player, jumpBonus);
        }
        player.causeFoodExhaustion(0.03F);
        if (heatPerPulse > 0.0D) {
            ExpansionAttachments.get(player).addOverheat((float) heatPerPulse);
        }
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

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        ADRENALINE_WAS_ACTIVE.remove(uuid);
        LAST_KINETIC_POS.remove(uuid);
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

    private static void handleAdrenalineTick(ServerPlayer player) {
        UUID uuid = player.getUUID();
        ExpansionPlayerState state = ExpansionAttachments.get(player);
        boolean isActive = state.getAdrenalineActiveTicks() > 0;
        Boolean wasActive = ADRENALINE_WAS_ACTIVE.get(uuid);

        if (Boolean.TRUE.equals(wasActive) && !isActive) {
            ADRENALINE_WAS_ACTIVE.remove(uuid);
            if (player.isAlive()) {
                int crashDuration = ExpansionConfig.SPEC.isLoaded()
                        ? ExpansionConfig.ADRENALINE_PUMP.crashDurationTicks.get()
                        : DEFAULT_ADRENALINE_CRASH_TICKS;
                if (crashDuration > 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, crashDuration, 0));
                    player.addEffect(new MobEffectInstance(MobEffects.HUNGER, crashDuration, 0));
                }
            }
        } else if (isActive && !Boolean.TRUE.equals(wasActive)) {
            ADRENALINE_WAS_ACTIVE.put(uuid, Boolean.TRUE);
        }

        tryTriggerAdrenaline(player);
    }

    private static void tryTriggerAdrenaline(ServerPlayer player) {
        if (!player.isAlive()) {
            return;
        }
        float maxHealth = player.getMaxHealth();
        if (maxHealth <= 0.0F) {
            return;
        }
        if (!hasInstalled(player, ExpansionItems.HEARTUPGRADES_ADRENALINEPUMP.get())) {
            return;
        }

        ExpansionPlayerState state = ExpansionAttachments.get(player);
        if (state.getAdrenalineActiveTicks() > 0 || state.getAdrenalineCooldownTicks() > 0) {
            return;
        }

        double hpThreshold = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.ADRENALINE_PUMP.hpThreshold.get()
                : DEFAULT_ADRENALINE_HP_THRESHOLD;
        double healthFraction = player.getHealth() / maxHealth;
        if (healthFraction > hpThreshold) {
            return;
        }

        int buffDuration = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.ADRENALINE_PUMP.buffDurationTicks.get()
                : DEFAULT_ADRENALINE_BUFF_TICKS;
        int cooldownTicks = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.ADRENALINE_PUMP.cooldownTicks.get()
                : DEFAULT_ADRENALINE_COOLDOWN_TICKS;

        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, buffDuration, 1));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, buffDuration, 0));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, buffDuration, 0));

        state.setAdrenalineActiveTicks(buffDuration);
        state.setAdrenalineCooldownTicks(cooldownTicks);
        ADRENALINE_WAS_ACTIVE.put(player.getUUID(), Boolean.TRUE);
        ExpansionAttachments.syncNow(player);
    }

    private static void handleKineticTick(ServerPlayer player, PlayerCyberwareData data) {
        UUID uuid = player.getUUID();
        if (!hasInstalled(player, ExpansionItems.HEARTUPGRADES_KINETICGENERATOR.get())) {
            LAST_KINETIC_POS.remove(uuid);
            return;
        }

        int cooldownTicks = Math.max(1, ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.KINETIC_GENERATOR.cooldownTicks.get()
                : DEFAULT_KINETIC_COOLDOWN_TICKS);
        if ((player.tickCount % cooldownTicks) != 0) {
            return;
        }

        Vec3 currentPos = player.position();
        Vec3 prevPos = LAST_KINETIC_POS.put(uuid, currentPos);

        double posHorizSpeedSqr = 0.0D;
        if (prevPos != null) {
            double dx = currentPos.x - prevPos.x;
            double dz = currentPos.z - prevPos.z;
            double distSqr = dx * dx + dz * dz;
            if (distSqr <= KINETIC_TELEPORT_DIST_SQR) {
                posHorizSpeedSqr = distSqr / (double) (cooldownTicks * cooldownTicks);
            }
        }

        Vec3 vel = player.getDeltaMovement();
        double velHorizSpeedSqr = vel.x * vel.x + vel.z * vel.z;
        double horizontalSpeedSqr = Math.max(posHorizSpeedSqr, velHorizSpeedSqr);

        boolean moving = (player.onGround() && horizontalSpeedSqr > KINETIC_MIN_HORIZ_SPEED_SQR)
                || player.isSprinting()
                || player.isFallFlying();
        if (!moving) {
            return;
        }

        int baseEnergy = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.KINETIC_GENERATOR.energyPerPulse.get()
                : DEFAULT_KINETIC_ENERGY_PER_PULSE;
        double sprintMult = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.KINETIC_GENERATOR.sprintBonusMultiplier.get()
                : DEFAULT_KINETIC_SPRINT_MULT;
        double elytraMult = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.KINETIC_GENERATOR.elytraBonusMultiplier.get()
                : DEFAULT_KINETIC_ELYTRA_MULT;
        double heatPerPulse = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.KINETIC_GENERATOR.heatGainPerPulse.get()
                : DEFAULT_KINETIC_HEAT_PER_PULSE;
        double exhaustionMult = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.KINETIC_GENERATOR.exhaustionMultiplier.get()
                : DEFAULT_KINETIC_EXHAUSTION_MULT;

        double multiplier = player.isFallFlying()
                ? elytraMult
                : (player.isSprinting() ? sprintMult : 1.0D);
        int gained = (int) Math.round(baseEnergy * multiplier);
        if (gained > 0) {
            data.receiveEnergy(player, gained);
        }
        if (heatPerPulse > 0.0D) {
            ExpansionAttachments.get(player).addOverheat((float) heatPerPulse);
        }
        double extraExhaustion = exhaustionMult - 1.0D;
        if (extraExhaustion > 0.0D) {
            player.causeFoodExhaustion(0.015F * (float) extraExhaustion);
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

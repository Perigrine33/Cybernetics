package com.perigrine3.createcybernetics.expansion.event;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAbility;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side event handler and ability bindings for the cyber-lung implants
 * (Pneumatic Boost, Air Scrubber, Cryo Condenser).
 * Explicitly registered via {@link #register()} (no {@code @EventBusSubscriber}).
 */
public final class LungsExpansionEvents {

    private static final double DEFAULT_BOOST_STRENGTH = 1.15D;
    private static final int DEFAULT_BOOST_DURATION_TICKS = 100;
    private static final int DEFAULT_SCRUBBER_FOOD_COST = 1;
    private static final int DEFAULT_SCRUBBER_COOLDOWN_TICKS = 20;
    private static final int DEFAULT_CRYO_ENERGY_PER_TICK = 6;
    private static final double DEFAULT_CRYO_COOLING_PER_TICK = 0.30D;
    private static final double DEFAULT_CRYO_FIRE_REDUCTION = 0.4D;
    private static final double DEFAULT_CRYO_COLD_TEMP_THRESHOLD = 0.15D;

    private static final ConcurrentHashMap<UUID, Long> LAST_FOOD_SPEND_TICK = new ConcurrentHashMap<>();

    private LungsExpansionEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.register(LungsExpansionEvents.class);
        ExpansionPayloads.bindRequirement(
                ExpansionAbility.PNEUMATIC_BOOST,
                player -> hasInstalled(player, ExpansionItems.LUNGSUPGRADES_PNEUMATICBOOST.get())
        );
        ExpansionPayloads.bindExecutor(
                ExpansionAbility.PNEUMATIC_BOOST,
                LungsExpansionEvents::executePneumaticBoost
        );
    }

    public static boolean hasInstalled(Player player, Item item) {
        if (player == null || item == null || !player.hasData(ModAttachments.CYBERWARE)) {
            return false;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return false;
        }
        for (int i = 0; i < CyberwareSlot.LUNGS.size; i++) {
            InstalledCyberware cw = data.get(CyberwareSlot.LUNGS, i);
            if (cw == null || cw.isBroken()) {
                continue;
            }
            ItemStack stack = cw.getItem();
            if (stack == null || stack.isEmpty() || stack.getItem() != item) {
                continue;
            }
            if (!data.isEnabled(CyberwareSlot.LUNGS, i)) {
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
        for (int i = 0; i < CyberwareSlot.LUNGS.size; i++) {
            InstalledCyberware cw = data.get(CyberwareSlot.LUNGS, i);
            if (cw == null || cw.isBroken() || !cw.isPowered()) {
                continue;
            }
            ItemStack stack = cw.getItem();
            if (stack == null || stack.isEmpty() || stack.getItem() != item) {
                continue;
            }
            if (!data.isEnabled(CyberwareSlot.LUNGS, i)) {
                continue;
            }
            if (item instanceof com.perigrine3.createcybernetics.api.ICyberwareItem cwItem
                    && cwItem.requiresEnergyToFunction(player, stack, CyberwareSlot.LUNGS)
                    && data.getEnergyStored() <= 0) {
                continue;
            }
            return true;
        }
        return false;
    }

    /**
     * Returns {@code true} when the player has a powered Cryo Condenser installed with stored energy.
     * Shared with organ implants (e.g. Steam Boiler overheat ignition check).
     */
    public static boolean isCryoCoolingActive(Player player) {
        if (player == null || !player.hasData(ModAttachments.CYBERWARE)) {
            return false;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        return data != null
                && data.getEnergyStored() > 0
                && hasPowered(player, ExpansionItems.LUNGSUPGRADES_CRYOCONDENSER.get());
    }

    public static void executePneumaticBoost(ServerPlayer player, ExpansionPlayerState state) {
        double boostStrength = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.PNEUMATIC_BOOSTER.boostStrength.get()
                : DEFAULT_BOOST_STRENGTH;
        int durationTicks = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.PNEUMATIC_BOOSTER.effectDurationTicks.get()
                : DEFAULT_BOOST_DURATION_TICKS;

        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, durationTicks, 1));
        player.addEffect(new MobEffectInstance(MobEffects.JUMP, durationTicks, 1));
        state.setPneumaticActiveTicks(durationTicks);

        Vec3 look = player.getLookAngle();
        Vec3 horizontal = new Vec3(look.x, 0.0D, look.z);
        if (horizontal.lengthSqr() < 1.0E-6D) {
            horizontal = Vec3.directionFromRotation(0.0F, player.getYRot());
        } else {
            horizontal = horizontal.normalize();
        }
        double vertical = Math.max(0.25D, look.y * 0.45D * boostStrength + 0.15D);
        Vec3 impulse = new Vec3(horizontal.x * boostStrength, vertical, horizontal.z * boostStrength);
        player.setDeltaMovement(player.getDeltaMovement().add(impulse));
        player.hasImpulse = true;
        player.hurtMarked = true;

        ServerLevel level = player.serverLevel();
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.PISTON_EXTEND,
                SoundSource.PLAYERS,
                0.85F,
                1.15F
        );

        Vec3 burstPos = player.position().add(horizontal.scale(-0.7D)).add(0.0D, 0.9D, 0.0D);
        level.sendParticles(ParticleTypes.CLOUD, burstPos.x, burstPos.y, burstPos.z, 10, 0.2D, 0.15D, 0.2D, 0.04D);
        level.sendParticles(ParticleTypes.POOF, burstPos.x, burstPos.y, burstPos.z, 4, 0.15D, 0.1D, 0.15D, 0.02D);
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

        // Cryo Condenser: single-pass scan over LUNGS for active overheat cooling or throttled cold-biome slowness.
        Item cryoItem = ExpansionItems.LUNGSUPGRADES_CRYOCONDENSER.get();
        boolean cryoInstalled = false;
        boolean cryoPowered = false;
        int energyStored = data.getEnergyStored();
        for (int i = 0; i < CyberwareSlot.LUNGS.size; i++) {
            InstalledCyberware cw = data.get(CyberwareSlot.LUNGS, i);
            if (cw == null || cw.isBroken()) {
                continue;
            }
            ItemStack stack = cw.getItem();
            if (stack == null || stack.isEmpty() || stack.getItem() != cryoItem) {
                continue;
            }
            if (!data.isEnabled(CyberwareSlot.LUNGS, i)) {
                continue;
            }
            cryoInstalled = true;
            if (cw.isPowered() && energyStored > 0) {
                boolean energyOk = !(cryoItem instanceof com.perigrine3.createcybernetics.api.ICyberwareItem cwItem
                        && cwItem.requiresEnergyToFunction(player, stack, CyberwareSlot.LUNGS))
                        || energyStored > 0;
                if (energyOk) {
                    cryoPowered = true;
                    break;
                }
            }
        }
        if (!cryoInstalled) {
            return;
        }

        if (cryoPowered) {
            ExpansionPlayerState state = ExpansionAttachments.get(player);
            if (state.getOverheat() > ExpansionPlayerState.MIN_OVERHEAT) {
                float cooling = (float) (ExpansionConfig.SPEC.isLoaded()
                        ? ExpansionConfig.CRYO_CONDENSER.coolingPerTick.get()
                        : DEFAULT_CRYO_COOLING_PER_TICK);
                if (cooling > 0.0F) {
                    state.coolOverheat(cooling);
                }
            }
        } else if ((player.tickCount % 20) == 0) {
            int cryoEnergyPerTick = ExpansionConfig.SPEC.isLoaded()
                    ? ExpansionConfig.CRYO_CONDENSER.energyPerTick.get()
                    : DEFAULT_CRYO_ENERGY_PER_TICK;
            if (energyStored < cryoEnergyPerTick * 20) {
                double coldThreshold = ExpansionConfig.SPEC.isLoaded()
                        ? ExpansionConfig.CRYO_CONDENSER.coldBiomeSlowThreshold.get()
                        : DEFAULT_CRYO_COLD_TEMP_THRESHOLD;
                float biomeTemp = player.level().getBiome(player.blockPosition()).value().getBaseTemperature();
                if (biomeTemp < coldThreshold) {
                    MobEffectInstance existing = player.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    if (existing == null || (existing.getAmplifier() == 0 && existing.getDuration() <= 20)) {
                        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, true, false, true));
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onMobEffectApplicable(MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        MobEffectInstance effect = event.getEffectInstance();
        if (effect == null || !effect.getEffect().is(MobEffects.POISON)) {
            return;
        }
        if (hasInstalled(player, ExpansionItems.LUNGSUPGRADES_AIRSCRUBBER.get()) && tryConsumeScrubberFood(player)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        DamageSource source = event.getSource();

        // Air Scrubber: block suffocation, dragon breath, and AreaEffectCloud damage at a debounced food cost.
        if (hasInstalled(player, ExpansionItems.LUNGSUPGRADES_AIRSCRUBBER.get())) {
            boolean fromCloud = source.getDirectEntity() instanceof AreaEffectCloud;
            boolean blockable = source.is(DamageTypes.IN_WALL)
                    || source.is(DamageTypes.DRAGON_BREATH)
                    || fromCloud;
            if (blockable && tryConsumeScrubberFood(player)) {
                event.setCanceled(true);
                return;
            }
        }

        // Cryo Condenser: reduce incoming fire damage while powered.
        if (source.is(DamageTypeTags.IS_FIRE) && isCryoCoolingActive(player)) {
            float reduction = (float) Mth.clamp(
                    ExpansionConfig.SPEC.isLoaded()
                            ? ExpansionConfig.CRYO_CONDENSER.fireDamageReduction.get()
                            : DEFAULT_CRYO_FIRE_REDUCTION,
                    0.0D,
                    1.0D
            );
            event.setAmount(event.getAmount() * (1.0F - reduction));
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_FOOD_SPEND_TICK.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_FOOD_SPEND_TICK.clear();
    }

    private static boolean tryConsumeScrubberFood(Player player) {
        FoodData food = player.getFoodData();
        if (food.getFoodLevel() <= 0) {
            return false;
        }

        int foodCost = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.AIR_SCRUBBER.foodCostPerBlock.get()
                : DEFAULT_SCRUBBER_FOOD_COST;
        int cooldownTicks = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.AIR_SCRUBBER.cooldownTicks.get()
                : DEFAULT_SCRUBBER_COOLDOWN_TICKS;

        long gameTime = player.level().getGameTime();
        UUID uuid = player.getUUID();
        Long lastTick = LAST_FOOD_SPEND_TICK.get(uuid);
        if (lastTick != null && gameTime >= lastTick && (gameTime - lastTick) < cooldownTicks) {
            return true;
        }

        int nextFood = Math.max(0, food.getFoodLevel() - Math.max(0, foodCost));
        food.setFoodLevel(nextFood);
        LAST_FOOD_SPEND_TICK.put(uuid, gameTime);
        return true;
    }
}

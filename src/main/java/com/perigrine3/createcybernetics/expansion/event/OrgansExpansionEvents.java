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
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Event handlers for Stage 3B cyber-intestine implants:
 * Bio-Reactor, Steam Boiler, Carbon Filter, and Alchemical Distiller.
 *
 * <p>Edible items (including tainted/raw organic food) always use vanilla eating animations
 * and durations; Bio-Reactor bonuses apply on {@link LivingEntityUseItemEvent.Finish}.
 * Inedible items (plant matter and boiler fuels) use a timed hold-to-consume session
 * with sounds, particles, progress display, and clean cancellation on release or slot switch.
 */
public final class OrgansExpansionEvents {

    private static final int DEFAULT_BIO_ENERGY = 80;
    private static final int DEFAULT_BIO_CONSUME_TICKS = 28;
    private static final int DEFAULT_BIO_PLANT_NUTRITION = 4;
    private static final double DEFAULT_BIO_PLANT_SATURATION = 3.6D;
    private static final int DEFAULT_BIO_TAINTED_TARGET_NUTRITION = 7;
    private static final double DEFAULT_BIO_TAINTED_TARGET_SATURATION = 7.0D;

    private static final int DEFAULT_STEAM_CONSUME_TICKS = 28;
    private static final int DEFAULT_STEAM_COAL_ENERGY = 250;
    private static final int DEFAULT_STEAM_LAVA_ENERGY = 1000;
    private static final double DEFAULT_STEAM_COAL_HEAT = 22.0D;
    private static final double DEFAULT_STEAM_LAVA_HEAT = 55.0D;
    private static final double DEFAULT_STEAM_FIRE_THRESHOLD = 80.0D;
    private static final int DEFAULT_STEAM_FIRE_SECONDS = 2;

    private static final double DEFAULT_CARBON_SAT_MULT = 1.4D;
    private static final long FOOD_POISON_SHIELD_TICKS = 40L;
    private static final long HOLD_HEARTBEAT_TIMEOUT_TICKS = 10L;

    private static final double DEFAULT_ALCH_BASE_MULT = 1.0D;
    private static final double DEFAULT_ALCH_POS_MULT = 1.5D;
    private static final double DEFAULT_ALCH_NEG_MULT = 1.15D;

    private static final Map<UUID, Integer> PRE_EAT_FOOD = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> PRE_EAT_SATURATION = new ConcurrentHashMap<>();
    private static final Map<UUID, ItemStack> START_POTION_SNAPSHOT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> FOOD_POISON_SHIELD_UNTIL = new ConcurrentHashMap<>();
    private static final Set<UUID> EATING_PROTECTED_FOOD = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, ConsumeSession> ACTIVE_CONSUMES = new ConcurrentHashMap<>();

    private enum ConsumeKind {
        BIOREACTOR_PLANT,
        STEAM_BOILER_FUEL
    }

    private static final class ConsumeSession {
        final ConsumeKind kind;
        final InteractionHand hand;
        final int hotbarSlot;
        final ItemStack snapshot;
        final int durationTicks;
        int elapsedTicks;
        long lastSeenGameTime;

        ConsumeSession(ConsumeKind kind, InteractionHand hand, int hotbarSlot, ItemStack snapshot, int durationTicks, long gameTime) {
            this.kind = kind;
            this.hand = hand;
            this.hotbarSlot = hotbarSlot;
            this.snapshot = snapshot;
            this.durationTicks = Math.max(1, durationTicks);
            this.elapsedTicks = 0;
            this.lastSeenGameTime = gameTime;
        }
    }

    private OrgansExpansionEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.register(OrgansExpansionEvents.class);
        ExpansionPayloads.bindRequirement(
                ExpansionAbility.ALCHEMICAL_TRIGGER,
                player -> hasInstalled(player, ExpansionItems.ORGANSUPGRADES_ALCHEMICALDISTILLER.get())
        );
        ExpansionPayloads.bindExecutor(
                ExpansionAbility.ALCHEMICAL_TRIGGER,
                OrgansExpansionEvents::executeAlchemicalTrigger
        );
    }

    public static boolean hasInstalled(Player player, Item item) {
        return findOrgan(player, item, false);
    }

    public static boolean hasPowered(Player player, Item item) {
        return findOrgan(player, item, true);
    }

    public static void onConsumeHoldPacket(ServerPlayer player, boolean held) {
        if (player == null) {
            return;
        }
        UUID uuid = player.getUUID();
        if (!held) {
            cancelConsumeSession(player, true);
        } else {
            ConsumeSession session = ACTIVE_CONSUMES.get(uuid);
            if (session != null) {
                session.lastSeenGameTime = player.level().getGameTime();
            }
        }
    }

    private static boolean findOrgan(Player player, Item item, boolean requirePowered) {
        if (player == null || item == null || !player.hasData(ModAttachments.CYBERWARE)) {
            return false;
        }
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            return false;
        }
        for (int i = 0; i < CyberwareSlot.ORGANS.size; i++) {
            InstalledCyberware cw = data.get(CyberwareSlot.ORGANS, i);
            if (cw == null) {
                continue;
            }
            ItemStack stack = cw.getItem();
            if (stack == null || stack.isEmpty() || !stack.is(item)) {
                continue;
            }
            if (!requirePowered || cw.isPowered()) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }

        // Priority 1: Alchemical Distiller shift-load potion
        if (player.isShiftKeyDown()
                && stack.is(Items.POTION)
                && hasInstalled(player, ExpansionItems.ORGANSUPGRADES_ALCHEMICALDISTILLER.get())) {
            PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
            if (contents != null && hasAnyEffect(contents)) {
                if (!player.level().isClientSide && player instanceof ServerPlayer sp) {
                    ExpansionPlayerState state = ExpansionAttachments.get(sp);
                    state.setStoredPotion(stack.copyWithCount(1));
                    if (!sp.getAbilities().instabuild) {
                        stack.shrink(1);
                        giveBackOrDrop(sp, event.getHand(), stack, new ItemStack(Items.GLASS_BOTTLE));
                    }
                    sp.level().playSound(
                            null,
                            sp.blockPosition(),
                            SoundEvents.BOTTLE_FILL,
                            SoundSource.PLAYERS,
                            0.8F,
                            1.0F
                    );
                    ExpansionAttachments.syncNow(sp);
                }
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
                return;
            }
        }

        // Never intercept edible items! Rotten flesh, spider eyes, poisonous potatoes, raw meat/fish,
        // sweet berries, dried kelp, and normal foods all use vanilla eating duration & animation.
        if (stack.getFoodProperties(player) != null) {
            return;
        }

        // Priority 2: Steam Boiler timed consumption of inedible fuels
        if (isBoilerFuel(stack)
                && hasInstalled(player, ExpansionItems.ORGANSUPGRADES_STEAMBOILER.get())) {
            if (requiresShiftForConsume(stack) && !player.isShiftKeyDown()) {
                return;
            }
            if (!player.level().isClientSide && player instanceof ServerPlayer sp) {
                int duration = ExpansionConfig.SPEC.isLoaded()
                        ? ExpansionConfig.STEAM_BOILER.consumeDurationTicks.get()
                        : DEFAULT_STEAM_CONSUME_TICKS;
                beginOrHeartbeatSession(sp, ConsumeKind.STEAM_BOILER_FUEL, event.getHand(), stack, duration);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
            return;
        }

        // Priority 3: Bio-Reactor timed consumption of inedible plant organics
        if (isInediblePlantOrganic(stack)
                && hasInstalled(player, ExpansionItems.ORGANSUPGRADES_BIOREACTOR.get())) {
            if (requiresShiftForConsume(stack) && !player.isShiftKeyDown()) {
                return;
            }
            if (!player.level().isClientSide && player instanceof ServerPlayer sp) {
                int duration = ExpansionConfig.SPEC.isLoaded()
                        ? ExpansionConfig.BIO_REACTOR.consumeDurationTicks.get()
                        : DEFAULT_BIO_CONSUME_TICKS;
                beginOrHeartbeatSession(sp, ConsumeKind.BIOREACTOR_PLANT, event.getHand(), stack, duration);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }

    private static void beginOrHeartbeatSession(
            ServerPlayer player,
            ConsumeKind kind,
            InteractionHand hand,
            ItemStack stack,
            int durationTicks
    ) {
        UUID uuid = player.getUUID();
        long now = player.level().getGameTime();
        int hotbarSlot = player.getInventory().selected;

        ConsumeSession existing = ACTIVE_CONSUMES.get(uuid);
        if (existing != null
                && existing.kind == kind
                && existing.hand == hand
                && existing.hotbarSlot == hotbarSlot
                && ItemStack.isSameItemSameComponents(existing.snapshot, stack)) {
            existing.lastSeenGameTime = now;
            return;
        }

        ConsumeSession session = new ConsumeSession(kind, hand, hotbarSlot, stack.copyWithCount(1), durationTicks, now);
        ACTIVE_CONSUMES.put(uuid, session);
        playConsumeFeedback(player, session);
    }

    private static void cancelConsumeSession(ServerPlayer player, boolean clearActionBar) {
        if (ACTIVE_CONSUMES.remove(player.getUUID()) != null && clearActionBar) {
            player.displayClientMessage(Component.empty(), true);
        }
    }

    private static void playConsumeFeedback(ServerPlayer player, ConsumeSession session) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        Vec3 front = player.getEyePosition().add(look.scale(0.55D)).add(0.0D, -0.15D, 0.0D);

        if (session.kind == ConsumeKind.BIOREACTOR_PLANT) {
            player.level().playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.GENERIC_EAT,
                    SoundSource.PLAYERS,
                    0.55F,
                    0.85F + player.getRandom().nextFloat() * 0.3F
            );
            level.sendParticles(
                    new ItemParticleOption(ParticleTypes.ITEM, session.snapshot),
                    front.x, front.y, front.z,
                    4, 0.12D, 0.08D, 0.12D, 0.04D
            );
        } else {
            player.level().playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.FURNACE_FIRE_CRACKLE,
                    SoundSource.PLAYERS,
                    0.65F,
                    0.9F + player.getRandom().nextFloat() * 0.25F
            );
            level.sendParticles(
                    ParticleTypes.SMOKE,
                    front.x, front.y, front.z,
                    3, 0.10D, 0.08D, 0.10D, 0.02D
            );
            level.sendParticles(
                    ParticleTypes.FLAME,
                    front.x, front.y, front.z,
                    2, 0.08D, 0.06D, 0.08D, 0.01D
            );
        }
    }

    private static Component buildProgressBar(ConsumeSession session) {
        int totalBars = 10;
        float ratio = Mth.clamp((float) session.elapsedTicks / (float) session.durationTicks, 0.0F, 1.0F);
        int filled = Mth.clamp(Math.round(ratio * totalBars), 0, totalBars);
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < totalBars; i++) {
            sb.append(i < filled ? '█' : '░');
        }
        sb.append("] ").append(Math.round(ratio * 100.0F)).append('%');
        return Component.literal(sb.toString());
    }

    private static void completeSteamBoilerFuel(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        boolean isLava = stack.is(Items.LAVA_BUCKET);
        boolean isCoal = stack.is(Items.COAL) || stack.is(Items.CHARCOAL);
        boolean loaded = ExpansionConfig.SPEC.isLoaded();

        int energy;
        double heatGain;
        int nutrition;
        float saturation;
        if (isLava) {
            energy = loaded ? ExpansionConfig.STEAM_BOILER.lavaEnergy.get() : DEFAULT_STEAM_LAVA_ENERGY;
            heatGain = loaded ? ExpansionConfig.STEAM_BOILER.lavaHeatGain.get() : DEFAULT_STEAM_LAVA_HEAT;
            nutrition = 6;
            saturation = 6.0F;
        } else if (isCoal) {
            energy = loaded ? ExpansionConfig.STEAM_BOILER.coalEnergy.get() : DEFAULT_STEAM_COAL_ENERGY;
            heatGain = loaded ? ExpansionConfig.STEAM_BOILER.coalHeatGain.get() : DEFAULT_STEAM_COAL_HEAT;
            nutrition = 3;
            saturation = 3.0F;
        } else {
            energy = (loaded ? ExpansionConfig.STEAM_BOILER.coalEnergy.get() : DEFAULT_STEAM_COAL_ENERGY) / 4;
            heatGain = (loaded ? ExpansionConfig.STEAM_BOILER.coalHeatGain.get() : DEFAULT_STEAM_COAL_HEAT) * 0.3D;
            nutrition = 1;
            saturation = 1.0F;
        }
        double fireThreshold = loaded
                ? ExpansionConfig.STEAM_BOILER.overheatFireDamageThreshold.get()
                : DEFAULT_STEAM_FIRE_THRESHOLD;
        int fireSeconds = loaded
                ? ExpansionConfig.STEAM_BOILER.fireSeconds.get()
                : DEFAULT_STEAM_FIRE_SECONDS;

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
            if (isLava) {
                giveBackOrDrop(player, hand, stack, new ItemStack(Items.BUCKET));
            }
        }

        addExactFoodAndSaturation(player.getFoodData(), nutrition, saturation);

        if (player.hasData(ModAttachments.CYBERWARE)) {
            PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
            if (data != null) {
                data.receiveEnergy(player, energy);
                data.setDirty();
                ModAttachments.syncCyberware(player);
            }
        }

        ExpansionPlayerState state = ExpansionAttachments.get(player);
        state.addOverheat((float) heatGain);
        ExpansionAttachments.syncNow(player);

        SoundEvent hiss = isLava ? SoundEvents.LAVA_EXTINGUISH : SoundEvents.FIRE_EXTINGUISH;
        player.level().playSound(
                null,
                player.blockPosition(),
                hiss,
                SoundSource.PLAYERS,
                0.7F,
                0.9F + player.getRandom().nextFloat() * 0.2F
        );

        if (state.getOverheat() >= fireThreshold && !LungsExpansionEvents.isCryoCoolingActive(player)) {
            player.igniteForSeconds(fireSeconds);
        }
    }

    private static void completeBioreactorPlant(ServerPlayer player, ItemStack stack) {
        boolean loaded = ExpansionConfig.SPEC.isLoaded();
        int energy = loaded ? ExpansionConfig.BIO_REACTOR.energyPerOrganic.get() : DEFAULT_BIO_ENERGY;
        int nutrition = loaded ? ExpansionConfig.BIO_REACTOR.plantNutrition.get() : DEFAULT_BIO_PLANT_NUTRITION;
        float saturation = (float) (loaded ? ExpansionConfig.BIO_REACTOR.plantSaturation.get() : DEFAULT_BIO_PLANT_SATURATION);

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        addExactFoodAndSaturation(player.getFoodData(), nutrition, saturation);

        if (player.hasData(ModAttachments.CYBERWARE)) {
            PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
            if (data != null) {
                data.receiveEnergy(player, energy);
                data.setDirty();
                ModAttachments.syncCyberware(player);
            }
        }

        player.level().playSound(
                null,
                player.blockPosition(),
                SoundEvents.PLAYER_BURP,
                SoundSource.PLAYERS,
                0.6F,
                0.9F + player.getRandom().nextFloat() * 0.2F
        );
    }

    /**
     * Adds exact hunger and saturation points without applying Minecraft's {@code nutrition * mod * 2} multiplier.
     */
    private static void addExactFoodAndSaturation(FoodData foodData, int addFood, float addSaturation) {
        int newFood = Mth.clamp(foodData.getFoodLevel() + Math.max(0, addFood), 0, 20);
        foodData.setFoodLevel(newFood);
        float newSat = Mth.clamp(foodData.getSaturationLevel() + Math.max(0.0F, addSaturation), 0.0F, newFood);
        foodData.setSaturation(newSat);
    }

    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) {
            return;
        }
        UUID uuid = player.getUUID();
        ItemStack item = event.getItem();

        if (item.getFoodProperties(player) != null) {
            boolean hasBio = hasInstalled(player, ExpansionItems.ORGANSUPGRADES_BIOREACTOR.get());
            boolean hasCarbon = hasPowered(player, ExpansionItems.ORGANSUPGRADES_CARBONFILTER.get());
            if (hasBio || hasCarbon) {
                PRE_EAT_FOOD.put(uuid, player.getFoodData().getFoodLevel());
                PRE_EAT_SATURATION.put(uuid, player.getFoodData().getSaturationLevel());
            } else {
                PRE_EAT_FOOD.remove(uuid);
                PRE_EAT_SATURATION.remove(uuid);
            }

            boolean protectFromFoodToxins = (hasCarbon && isFoodPoisonItem(item))
                    || (hasBio && isEdibleTaintedOrganic(item));
            if (protectFromFoodToxins) {
                EATING_PROTECTED_FOOD.add(uuid);
            } else {
                EATING_PROTECTED_FOOD.remove(uuid);
            }
        }

        if (item.is(Items.POTION)
                && item.has(DataComponents.POTION_CONTENTS)
                && hasInstalled(player, ExpansionItems.ORGANSUPGRADES_ALCHEMICALDISTILLER.get())) {
            START_POTION_SNAPSHOT.put(uuid, item.copyWithCount(1));
        } else {
            START_POTION_SNAPSHOT.remove(uuid);
        }
    }

    @SubscribeEvent
    public static void onUseItemStop(LivingEntityUseItemEvent.Stop event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) {
            return;
        }
        UUID uuid = player.getUUID();
        PRE_EAT_FOOD.remove(uuid);
        PRE_EAT_SATURATION.remove(uuid);
        START_POTION_SNAPSHOT.remove(uuid);
        EATING_PROTECTED_FOOD.remove(uuid);
    }

    @SubscribeEvent
    public static void onUseItemFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) {
            return;
        }
        UUID uuid = player.getUUID();
        ItemStack finishedItem = event.getItem();
        Integer preFood = PRE_EAT_FOOD.remove(uuid);
        Float preSat = PRE_EAT_SATURATION.remove(uuid);
        ItemStack potionSnap = START_POTION_SNAPSHOT.remove(uuid);
        EATING_PROTECTED_FOOD.remove(uuid);

        boolean hasBio = hasInstalled(player, ExpansionItems.ORGANSUPGRADES_BIOREACTOR.get());
        boolean hasCarbonPowered = hasPowered(player, ExpansionItems.ORGANSUPGRADES_CARBONFILTER.get());
        boolean isTaintedOrganic = isEdibleTaintedOrganic(finishedItem);

        // Shield against poison/hunger/nausea during post-eat tick window
        if ((hasCarbonPowered && isFoodPoisonItem(finishedItem)) || (hasBio && isTaintedOrganic)) {
            FOOD_POISON_SHIELD_UNTIL.put(uuid, player.level().getGameTime() + FOOD_POISON_SHIELD_TICKS);
            if (hasBio && isTaintedOrganic) {
                player.removeEffect(MobEffects.POISON);
                player.removeEffect(MobEffects.HUNGER);
                player.removeEffect(MobEffects.CONFUSION);
            }
        }

        // Bio-Reactor on edible tainted/raw organic food: raise total food/sat to target & grant FE
        if (hasBio && isTaintedOrganic && finishedItem.getFoodProperties(player) != null) {
            boolean loaded = ExpansionConfig.SPEC.isLoaded();
            int targetNutrition = loaded
                    ? ExpansionConfig.BIO_REACTOR.taintedTargetNutrition.get()
                    : DEFAULT_BIO_TAINTED_TARGET_NUTRITION;
            float targetSaturation = (float) (loaded
                    ? ExpansionConfig.BIO_REACTOR.taintedTargetSaturation.get()
                    : DEFAULT_BIO_TAINTED_TARGET_SATURATION);
            int energy = loaded
                    ? ExpansionConfig.BIO_REACTOR.energyPerOrganic.get()
                    : DEFAULT_BIO_ENERGY;

            FoodData foodData = player.getFoodData();
            int foodGained = (preFood != null) ? Math.max(0, foodData.getFoodLevel() - preFood) : finishedItem.getFoodProperties(player).nutrition();
            float satGained = (preSat != null) ? Math.max(0.0F, foodData.getSaturationLevel() - preSat) : 0.0F;
            int bonusFood = Math.max(0, targetNutrition - foodGained);
            float bonusSat = Math.max(0.0F, targetSaturation - satGained);
            addExactFoodAndSaturation(foodData, bonusFood, bonusSat);

            if (player instanceof ServerPlayer sp && sp.hasData(ModAttachments.CYBERWARE)) {
                PlayerCyberwareData data = sp.getData(ModAttachments.CYBERWARE);
                if (data != null) {
                    data.receiveEnergy(sp, energy);
                    data.setDirty();
                    ModAttachments.syncCyberware(sp);
                }
            }
        } else if (preSat != null && finishedItem.getFoodProperties(player) != null && hasCarbonPowered) {
            // Carbon Filter +40% saturation bonus on regular food (no Bio-Reactor penalty!)
            FoodData foodData = player.getFoodData();
            float currentSat = foodData.getSaturationLevel();
            float delta = currentSat - preSat;
            if (delta > 0.0F) {
                boolean loaded = ExpansionConfig.SPEC.isLoaded();
                float mult = (float) (loaded
                        ? ExpansionConfig.CARBON_FILTER.saturationBonusMultiplier.get()
                        : DEFAULT_CARBON_SAT_MULT);
                if (Math.abs(mult - 1.0F) > 1.0E-4F) {
                    float adjusted = Mth.clamp(preSat + delta * mult, 0.0F, foodData.getFoodLevel());
                    foodData.setSaturation(adjusted);
                }
            }
        }

        // Alchemical Distiller: auto-load first potion drunk and extend active non-instant effect durations
        // from potions AND buffing food (golden apples, enchanted golden apples, suspicious stew).
        if (hasInstalled(player, ExpansionItems.ORGANSUPGRADES_ALCHEMICALDISTILLER.get())) {
            ItemStack potionStack = (finishedItem.is(Items.POTION) && finishedItem.has(DataComponents.POTION_CONTENTS))
                    ? finishedItem
                    : potionSnap;
            if (potionStack != null && !potionStack.isEmpty() && potionStack.is(Items.POTION)) {
                handleAlchemicalPotionDrunk(player, potionStack);
            } else {
                handleAlchemicalBuffFood(player, finishedItem);
            }
        }
    }

    private static void handleAlchemicalPotionDrunk(Player player, ItemStack potionStack) {
        PotionContents contents = potionStack.get(DataComponents.POTION_CONTENTS);
        if (contents == null || !hasAnyEffect(contents)) {
            return;
        }

        ExpansionPlayerState state = ExpansionAttachments.get(player);
        if (!state.hasStoredPotion()) {
            state.setStoredPotion(potionStack.copyWithCount(1));
            if (player instanceof ServerPlayer sp) {
                ExpansionAttachments.syncNow(sp);
            }
        }

        for (MobEffectInstance inst : contents.getAllEffects()) {
            extendActiveEffect(player, inst);
        }
    }

    private static void handleAlchemicalBuffFood(Player player, ItemStack foodStack) {
        if (foodStack == null || foodStack.isEmpty()) {
            return;
        }
        FoodProperties props = foodStack.getFoodProperties(player);
        if (props != null) {
            for (FoodProperties.PossibleEffect possible : props.effects()) {
                if (possible != null) {
                    extendActiveEffect(player, possible.effect());
                }
            }
        }
        SuspiciousStewEffects stew = foodStack.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
        if (stew != null) {
            for (SuspiciousStewEffects.Entry entry : stew.effects()) {
                if (entry != null) {
                    extendActiveEffect(player, entry.createEffectInstance());
                }
            }
        }
    }

    private static void extendActiveEffect(Player player, MobEffectInstance inst) {
        if (inst == null) {
            return;
        }
        Holder<MobEffect> holder = inst.getEffect();
        MobEffect effect = holder.value();
        if (effect.isInstantenous()) {
            return;
        }
        int baseDuration = inst.getDuration();
        if (baseDuration <= 0) {
            return;
        }
        boolean loaded = ExpansionConfig.SPEC.isLoaded();
        double posMult = loaded
                ? ExpansionConfig.ALCHEMICAL_DISTILLER.positiveDurationMultiplier.get()
                : DEFAULT_ALCH_POS_MULT;
        double negMult = loaded
                ? ExpansionConfig.ALCHEMICAL_DISTILLER.negativeDurationMultiplier.get()
                : DEFAULT_ALCH_NEG_MULT;
        double mult = effect.isBeneficial() ? posMult : negMult;
        int extendedDuration = Math.max(1, Mth.floor(baseDuration * mult));
        MobEffectInstance active = player.getEffect(holder);
        if (active == null || active.isInfiniteDuration()) {
            return;
        }
        if (active.getAmplifier() > inst.getAmplifier()
                || (active.getAmplifier() == inst.getAmplifier() && active.getDuration() >= extendedDuration)) {
            return;
        }
        player.addEffect(new MobEffectInstance(
                holder,
                extendedDuration,
                inst.getAmplifier(),
                inst.isAmbient(),
                inst.isVisible(),
                inst.showIcon()
        ));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide) {
            return;
        }

        // Carbon Filter passive cleanup: clears residual nausea/poison (e.g. from Oregrinder synergy)
        if ((player.tickCount % 20) == 0 && hasPowered(player, ExpansionItems.ORGANSUPGRADES_CARBONFILTER.get())) {
            if (player.hasEffect(MobEffects.CONFUSION)) {
                player.removeEffect(MobEffects.CONFUSION);
            }
            if (player.hasEffect(MobEffects.POISON)) {
                player.removeEffect(MobEffects.POISON);
            }
        }

        // Advance active timed consumption session for inedible organics / boiler fuels
        ConsumeSession session = ACTIVE_CONSUMES.get(player.getUUID());
        if (session == null) {
            return;
        }
        if (!player.isAlive() || player.isSpectator()) {
            cancelConsumeSession(player, false);
            return;
        }
        long now = player.level().getGameTime();
        if (now - session.lastSeenGameTime > HOLD_HEARTBEAT_TIMEOUT_TICKS) {
            cancelConsumeSession(player, true);
            return;
        }
        if (player.getInventory().selected != session.hotbarSlot) {
            cancelConsumeSession(player, true);
            return;
        }
        ItemStack handStack = player.getItemInHand(session.hand);
        if (handStack.isEmpty() || !ItemStack.isSameItemSameComponents(handStack, session.snapshot)) {
            cancelConsumeSession(player, true);
            return;
        }
        boolean stillInstalled = session.kind == ConsumeKind.BIOREACTOR_PLANT
                ? hasInstalled(player, ExpansionItems.ORGANSUPGRADES_BIOREACTOR.get())
                : hasInstalled(player, ExpansionItems.ORGANSUPGRADES_STEAMBOILER.get());
        if (!stillInstalled) {
            cancelConsumeSession(player, true);
            return;
        }

        session.elapsedTicks++;
        if (session.elapsedTicks % 5 == 0) {
            playConsumeFeedback(player, session);
        }
        player.displayClientMessage(buildProgressBar(session), true);

        if (session.elapsedTicks >= session.durationTicks) {
            ACTIVE_CONSUMES.remove(player.getUUID());
            player.displayClientMessage(Component.empty(), true);
            if (session.kind == ConsumeKind.BIOREACTOR_PLANT) {
                completeBioreactorPlant(player, handStack);
            } else {
                completeSteamBoilerFuel(player, session.hand, handStack);
            }
        }
    }

    @SubscribeEvent
    public static void onMobEffectApplicable(MobEffectEvent.Applicable event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) {
            return;
        }
        MobEffectInstance inst = event.getEffectInstance();
        if (inst == null) {
            return;
        }
        if (!inst.is(MobEffects.POISON) && !inst.is(MobEffects.HUNGER) && !inst.is(MobEffects.CONFUSION)) {
            return;
        }
        UUID uuid = player.getUUID();
        boolean eatingProtected = EATING_PROTECTED_FOOD.contains(uuid);
        Long shieldUntil = FOOD_POISON_SHIELD_UNTIL.get(uuid);
        boolean shieldActive = shieldUntil != null && player.level().getGameTime() <= shieldUntil;
        if (!eatingProtected && !shieldActive) {
            return;
        }
        boolean hasProtection = hasPowered(player, ExpansionItems.ORGANSUPGRADES_CARBONFILTER.get())
                || hasInstalled(player, ExpansionItems.ORGANSUPGRADES_BIOREACTOR.get());
        if (hasProtection) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        PRE_EAT_FOOD.remove(uuid);
        PRE_EAT_SATURATION.remove(uuid);
        START_POTION_SNAPSHOT.remove(uuid);
        FOOD_POISON_SHIELD_UNTIL.remove(uuid);
        EATING_PROTECTED_FOOD.remove(uuid);
        ACTIVE_CONSUMES.remove(uuid);
    }

    public static void executeAlchemicalTrigger(ServerPlayer player, ExpansionPlayerState state) {
        ItemStack stored = state.getStoredPotion();
        if (stored.isEmpty()) {
            return;
        }

        PotionContents contents = stored.get(DataComponents.POTION_CONTENTS);
        if (contents != null) {
            boolean loaded = ExpansionConfig.SPEC.isLoaded();
            double baseMult = loaded
                    ? ExpansionConfig.ALCHEMICAL_DISTILLER.durationMultiplier.get()
                    : DEFAULT_ALCH_BASE_MULT;
            double posMult = loaded
                    ? ExpansionConfig.ALCHEMICAL_DISTILLER.positiveDurationMultiplier.get()
                    : DEFAULT_ALCH_POS_MULT;
            double negMult = loaded
                    ? ExpansionConfig.ALCHEMICAL_DISTILLER.negativeDurationMultiplier.get()
                    : DEFAULT_ALCH_NEG_MULT;

            for (MobEffectInstance inst : contents.getAllEffects()) {
                if (inst == null) {
                    continue;
                }
                Holder<MobEffect> holder = inst.getEffect();
                MobEffect effect = holder.value();
                if (effect.isInstantenous()) {
                    effect.applyInstantenousEffect(player, player, player, inst.getAmplifier(), 1.0D);
                    continue;
                }
                int baseDuration = inst.getDuration();
                if (baseDuration == MobEffectInstance.INFINITE_DURATION) {
                    player.addEffect(new MobEffectInstance(
                            holder,
                            MobEffectInstance.INFINITE_DURATION,
                            inst.getAmplifier(),
                            inst.isAmbient(),
                            inst.isVisible(),
                            inst.showIcon()
                    ));
                    continue;
                }
                if (baseDuration <= 0) {
                    continue;
                }
                double mult = baseMult * (effect.isBeneficial() ? posMult : negMult);
                int duration = Math.max(1, Mth.floor(baseDuration * mult));
                player.addEffect(new MobEffectInstance(
                        holder,
                        duration,
                        inst.getAmplifier(),
                        inst.isAmbient(),
                        inst.isVisible(),
                        inst.showIcon()
                ));
            }
        }

        player.level().playSound(
                null,
                player.blockPosition(),
                SoundEvents.GENERIC_DRINK,
                SoundSource.PLAYERS,
                0.8F,
                1.0F
        );
        state.clearStoredPotion();
    }

    private static boolean hasAnyEffect(PotionContents contents) {
        return contents.getAllEffects().iterator().hasNext();
    }

    private static void giveBackOrDrop(ServerPlayer player, InteractionHand hand, ItemStack original, ItemStack returned) {
        if (original.isEmpty()) {
            player.setItemInHand(hand, returned);
        } else if (!player.getInventory().add(returned)) {
            player.drop(returned, false);
        }
    }

    private static boolean requiresShiftForConsume(ItemStack stack) {
        return stack.is(Items.LAVA_BUCKET)
                || stack.is(Tags.Items.SEEDS)
                || stack.is(ItemTags.LEAVES)
                || stack.is(ItemTags.SAPLINGS)
                || stack.is(ItemTags.FLOWERS)
                || stack.is(ItemTags.PLANKS)
                || stack.is(Items.SHORT_GRASS)
                || stack.is(Items.FERN)
                || stack.is(Items.DEAD_BUSH)
                || stack.is(Items.KELP);
    }

    private static boolean isBoilerFuel(ItemStack stack) {
        return stack.is(Items.COAL)
                || stack.is(Items.CHARCOAL)
                || stack.is(Items.LAVA_BUCKET)
                || stack.is(ItemTags.PLANKS)
                || stack.is(Items.STICK);
    }

    private static boolean isInediblePlantOrganic(ItemStack stack) {
        return stack.is(Tags.Items.SEEDS)
                || stack.is(ItemTags.LEAVES)
                || stack.is(ItemTags.SAPLINGS)
                || stack.is(ItemTags.FLOWERS)
                || stack.is(Items.SHORT_GRASS)
                || stack.is(Items.FERN)
                || stack.is(Items.DEAD_BUSH)
                || stack.is(Items.KELP);
    }

    private static boolean isEdibleTaintedOrganic(ItemStack stack) {
        return stack.is(Items.ROTTEN_FLESH)
                || stack.is(Items.SPIDER_EYE)
                || stack.is(Items.POISONOUS_POTATO)
                || stack.is(Items.BEEF)
                || stack.is(Items.PORKCHOP)
                || stack.is(Items.CHICKEN)
                || stack.is(Items.MUTTON)
                || stack.is(Items.RABBIT)
                || stack.is(Items.COD)
                || stack.is(Items.SALMON)
                || stack.is(Items.TROPICAL_FISH)
                || stack.is(Items.PUFFERFISH);
    }

    private static boolean isFoodPoisonItem(ItemStack stack) {
        return stack.is(Items.CHICKEN)
                || stack.is(Items.PUFFERFISH)
                || stack.is(Items.SPIDER_EYE)
                || stack.is(Items.ROTTEN_FLESH)
                || stack.is(Items.POISONOUS_POTATO);
    }
}

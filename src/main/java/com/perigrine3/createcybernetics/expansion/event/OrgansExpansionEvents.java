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
 * Registered explicitly via {@link #register()} from {@code ExpansionModule}.
 */
public final class OrgansExpansionEvents {

    private static final int DEFAULT_BIO_ENERGY = 80;
    private static final int DEFAULT_BIO_NUTRITION = 3;
    private static final double DEFAULT_BIO_SATURATION = 0.3D;
    private static final double DEFAULT_BIO_NORMAL_SAT_MULT = 0.8D;

    private static final int DEFAULT_STEAM_COAL_ENERGY = 250;
    private static final int DEFAULT_STEAM_LAVA_ENERGY = 1000;
    private static final double DEFAULT_STEAM_COAL_HEAT = 22.0D;
    private static final double DEFAULT_STEAM_LAVA_HEAT = 55.0D;
    private static final double DEFAULT_STEAM_FIRE_THRESHOLD = 80.0D;
    private static final int DEFAULT_STEAM_FIRE_SECONDS = 2;

    private static final double DEFAULT_CARBON_SAT_MULT = 1.4D;
    private static final long FOOD_POISON_SHIELD_TICKS = 40L;

    private static final double DEFAULT_ALCH_BASE_MULT = 1.0D;
    private static final double DEFAULT_ALCH_POS_MULT = 1.5D;
    private static final double DEFAULT_ALCH_NEG_MULT = 1.15D;

    private static final Map<UUID, Float> PRE_EAT_SATURATION = new ConcurrentHashMap<>();
    private static final Map<UUID, ItemStack> START_POTION_SNAPSHOT = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> FOOD_POISON_SHIELD_UNTIL = new ConcurrentHashMap<>();
    private static final Set<UUID> EATING_POISON_FOOD = ConcurrentHashMap.newKeySet();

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

        // Priority 2: Steam Boiler fuel consumption
        if (isBoilerFuel(stack)
                && hasInstalled(player, ExpansionItems.ORGANSUPGRADES_STEAMBOILER.get())) {
            if (!player.level().isClientSide && player instanceof ServerPlayer sp) {
                handleSteamBoilerFuel(sp, event.getHand(), stack);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
            return;
        }

        // Priority 3: Bioreactor raw organic matter digestion (prevents vanilla rotten flesh hunger)
        if (isOrganicMatter(stack)
                && hasInstalled(player, ExpansionItems.ORGANSUPGRADES_BIOREACTOR.get())) {
            if (!player.level().isClientSide && player instanceof ServerPlayer sp) {
                handleBioreactorOrganic(sp, stack);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
        }
    }

    private static void handleSteamBoilerFuel(ServerPlayer player, InteractionHand hand, ItemStack stack) {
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
            saturation = 0.8F;
        } else if (isCoal) {
            energy = loaded ? ExpansionConfig.STEAM_BOILER.coalEnergy.get() : DEFAULT_STEAM_COAL_ENERGY;
            heatGain = loaded ? ExpansionConfig.STEAM_BOILER.coalHeatGain.get() : DEFAULT_STEAM_COAL_HEAT;
            nutrition = 3;
            saturation = 0.4F;
        } else {
            // Planks / sticks minor fuel
            energy = (loaded ? ExpansionConfig.STEAM_BOILER.coalEnergy.get() : DEFAULT_STEAM_COAL_ENERGY) / 4;
            heatGain = (loaded ? ExpansionConfig.STEAM_BOILER.coalHeatGain.get() : DEFAULT_STEAM_COAL_HEAT) * 0.3D;
            nutrition = 1;
            saturation = 0.15F;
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

        player.getFoodData().eat(nutrition, saturation);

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

        // Synergy with Cryo Condenser: active cryo cooling suppresses boiler overheat ignition
        if (state.getOverheat() >= fireThreshold && !LungsExpansionEvents.isCryoCoolingActive(player)) {
            player.igniteForSeconds(fireSeconds);
        }
    }

    private static void handleBioreactorOrganic(ServerPlayer player, ItemStack stack) {
        boolean loaded = ExpansionConfig.SPEC.isLoaded();
        int energy = loaded ? ExpansionConfig.BIO_REACTOR.energyPerOrganic.get() : DEFAULT_BIO_ENERGY;
        int nutrition = loaded ? ExpansionConfig.BIO_REACTOR.nutritionBonus.get() : DEFAULT_BIO_NUTRITION;
        double saturation = loaded ? ExpansionConfig.BIO_REACTOR.saturationBonus.get() : DEFAULT_BIO_SATURATION;

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        player.getFoodData().eat(nutrition, (float) saturation);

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
                SoundEvents.GENERIC_EAT,
                SoundSource.PLAYERS,
                0.7F,
                0.9F + player.getRandom().nextFloat() * 0.2F
        );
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
                PRE_EAT_SATURATION.put(uuid, player.getFoodData().getSaturationLevel());
            } else {
                PRE_EAT_SATURATION.remove(uuid);
            }

            // Also flag active poison-food eating so MobEffectEvent.Applicable fired inside finishUsingItem is blocked.
            if (hasCarbon && isFoodPoisonItem(item)) {
                EATING_POISON_FOOD.add(uuid);
            } else {
                EATING_POISON_FOOD.remove(uuid);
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
        PRE_EAT_SATURATION.remove(uuid);
        START_POTION_SNAPSHOT.remove(uuid);
        EATING_POISON_FOOD.remove(uuid);
    }

    @SubscribeEvent
    public static void onUseItemFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) {
            return;
        }
        UUID uuid = player.getUUID();
        ItemStack finishedItem = event.getItem();
        Float preSat = PRE_EAT_SATURATION.remove(uuid);
        ItemStack potionSnap = START_POTION_SNAPSHOT.remove(uuid);
        EATING_POISON_FOOD.remove(uuid);

        boolean hasCarbonPowered = hasPowered(player, ExpansionItems.ORGANSUPGRADES_CARBONFILTER.get());

        // Carbon Filter: maintain poison/hunger/nausea shield after eating toxic food
        if (hasCarbonPowered && isFoodPoisonItem(finishedItem)) {
            FOOD_POISON_SHIELD_UNTIL.put(uuid, player.level().getGameTime() + FOOD_POISON_SHIELD_TICKS);
        }

        // Saturation delta scaling: Carbon Filter +40% bonus (Bio-Reactor normal-food penalty removed per rebalance)
        if (preSat != null && finishedItem.getFoodProperties(player) != null && hasCarbonPowered) {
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

        boolean loaded = ExpansionConfig.SPEC.isLoaded();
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
                continue;
            }
            int baseDuration = inst.getDuration();
            if (baseDuration <= 0) {
                // Skip zero and infinite (-1) durations
                continue;
            }
            double mult = effect.isBeneficial() ? posMult : negMult;
            int extendedDuration = Math.max(1, Mth.floor(baseDuration * mult));
            MobEffectInstance active = player.getEffect(holder);
            if (active != null) {
                if (active.isInfiniteDuration()) {
                    continue;
                }
                if (active.getAmplifier() > inst.getAmplifier()
                        || (active.getAmplifier() == inst.getAmplifier() && active.getDuration() >= extendedDuration)) {
                    continue;
                }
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
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) {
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
        if (!hasPowered(player, ExpansionItems.ORGANSUPGRADES_CARBONFILTER.get())) {
            return;
        }
        UUID uuid = player.getUUID();
        boolean eatingPoisonFood = EATING_POISON_FOOD.contains(uuid);
        Long shieldUntil = FOOD_POISON_SHIELD_UNTIL.get(uuid);
        boolean shieldActive = shieldUntil != null && player.level().getGameTime() <= shieldUntil;
        if (eatingPoisonFood || shieldActive) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        PRE_EAT_SATURATION.remove(uuid);
        START_POTION_SNAPSHOT.remove(uuid);
        FOOD_POISON_SHIELD_UNTIL.remove(uuid);
        EATING_POISON_FOOD.remove(uuid);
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

    private static boolean isBoilerFuel(ItemStack stack) {
        return stack.is(Items.COAL)
                || stack.is(Items.CHARCOAL)
                || stack.is(Items.LAVA_BUCKET)
                || stack.is(ItemTags.PLANKS)
                || stack.is(Items.STICK);
    }

    private static boolean isOrganicMatter(ItemStack stack) {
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
                || stack.is(Items.PUFFERFISH)
                || stack.is(Tags.Items.SEEDS)
                || stack.is(ItemTags.LEAVES)
                || stack.is(ItemTags.SAPLINGS)
                || stack.is(ItemTags.FLOWERS)
                || stack.is(Items.SHORT_GRASS)
                || stack.is(Items.FERN)
                || stack.is(Items.DEAD_BUSH)
                || stack.is(Items.SWEET_BERRIES)
                || stack.is(Items.KELP)
                || stack.is(Items.DRIED_KELP);
    }

    private static boolean isFoodPoisonItem(ItemStack stack) {
        return stack.is(Items.CHICKEN)
                || stack.is(Items.PUFFERFISH)
                || stack.is(Items.SPIDER_EYE)
                || stack.is(Items.ROTTEN_FLESH)
                || stack.is(Items.POISONOUS_POTATO);
    }
}

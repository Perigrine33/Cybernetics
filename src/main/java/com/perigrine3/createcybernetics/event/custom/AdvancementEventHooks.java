package com.perigrine3.createcybernetics.event.custom;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.advancement.ModCriteria;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile.FullBorgModel;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.damage.ModDamageTypes;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceTravelManager;
import com.perigrine3.createcybernetics.effect.ModEffects;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.util.ModTags;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class AdvancementEventHooks {
    private AdvancementEventHooks() {}

    @SubscribeEvent
    public static void onItemPickup(ItemEntityPickupEvent.Post event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;

        ItemStack pickedUp = event.getOriginalStack();
        if (pickedUp.isEmpty()) return;

        if (pickedUp.is(ModTags.Items.SCAVENGED_CYBERWARE)) {
            ModCriteria.FIRST_SCAVENGED_CYBERWARE.get().trigger(player);
        }
        if (pickedUp.is(ModTags.Items.CYBERWARE_ITEM)) {
            ModCriteria.FIRST_CYBERWARE.get().trigger(player);
        }
    }

    @SubscribeEvent
    public static void onMobEffectAdded(MobEffectEvent.Added event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        var inst = event.getEffectInstance();
        if (inst == null) return;

        if (inst.getEffect() == ModEffects.CYBERWARE_REJECTION) {
            ModCriteria.CYBERPSYCHOSIS.get().trigger(player);
        }

        if (inst.getEffect() == ModEffects.NEUROPOZYNE) {
            PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
            if (data == null) return;

            int count = data.incrementNeuropozyneApplyCount();
            player.syncData(ModAttachments.CYBERWARE);

            if (count >= 100) {
                ModCriteria.CHROME_JUNKIE.get().trigger(player);
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        if (event.getSource().is(ModDamageTypes.SURGERY)) {
            ModCriteria.TOO_MUCH_TOO_FAST.get().trigger(player);
        }
        if (event.getSource().is(ModDamageTypes.CYBERWARE_REJECTION)) {
            ModCriteria.OVER_THE_EDGE.get().trigger(player);
        }
        if (event.getSource().is(ModDamageTypes.DAVIDS_DEMISE)) {
            ModCriteria.DAVID_SPECIAL.get().trigger(player);
        }

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) return;
        if (ModItems.BRAINUPGRADES_CORTICALSTACK != null) {
            if (data.hasSpecificItem(ModItems.BRAINUPGRADES_CORTICALSTACK.get(), CyberwareSlot.BRAIN)) {
                ModCriteria.CORTICAL_STACK.get().trigger(player);
            }
        }

        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer)) return;
        if (killer == victim) return;
        PlayerCyberwareData killerData = killer.getData(ModAttachments.CYBERWARE);
        PlayerCyberwareData victimData = victim.getData(ModAttachments.CYBERWARE);
        boolean killerFullyOrganic = !killerData.hasAnyTagged(ModTags.Items.CYBERWARE_ITEM, CyberwareSlot.values());
        boolean victimFullBorgActive = FullBorgHandler.isFullBorg(victimData);

        if (killerFullyOrganic && victimFullBorgActive) {
            ModCriteria.LETS_DANCE.get().trigger(killer);
        }
    }

    @SubscribeEvent
    public static void onSurgery(CyberwareSurgeryEvent event) {
        ServerPlayer player = event.getPlayer();

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) return;

        if (data.hasAnyTagged(ModTags.Items.CYBERWARE_ITEM, CyberwareSlot.values())) {
            ModCriteria.FIRST_RIPPERDOC_VISIT.get().trigger(player);
        }
        if (data.hasSpecificItem(ModItems.WETWARE_WEBSHOOTING_RIGHTARM.get(), CyberwareSlot.RARM) || data.hasSpecificItem(ModItems.WETWARE_WEBSHOOTING_LEFTARM.get(), CyberwareSlot.LARM) ||
                data.hasSpecificItem(ModItems.WETWARE_WEBSHOOTINGINTESTINES.get(), CyberwareSlot.LARM)
                && data.hasSpecificItem(ModItems.SKINUPGRADES_SYNTHETICSETULES.get(), CyberwareSlot.SKIN)) {
            ModCriteria.SPIDER_MAN.get().trigger(player);
        }

        if (!data.hasAnyTagged(ModTags.Items.BRAIN_ITEMS, CyberwareSlot.BRAIN)) {
            ModCriteria.THOUGHTLESS.get().trigger(player);
        }
        if (!data.hasAnyTagged(ModTags.Items.HEART_ITEMS, CyberwareSlot.HEART)) {
            ModCriteria.CHEST_PAINS.get().trigger(player);
        }
        if (!data.hasAnyTagged(ModTags.Items.LIVER_ITEMS, CyberwareSlot.ORGANS)) {
            ModCriteria.LIVER_REMOVED.get().trigger(player);
        }
        if (!data.hasAnyTagged(ModTags.Items.SKIN_ITEMS, CyberwareSlot.SKIN)) {
            ModCriteria.SKIN_REMOVED.get().trigger(player);
        }
        if (!data.hasAnyTagged(ModTags.Items.LUNGS_ITEMS, CyberwareSlot.LUNGS)) {
            ModCriteria.LUNGS_REMOVED.get().trigger(player);
        }
        if (!data.hasAnyTagged(ModTags.Items.BONE_ITEMS, CyberwareSlot.BONE)) {
            ModCriteria.BONELESS.get().trigger(player);
        }
        if (!data.hasAnyTagged(ModTags.Items.MUSCLE_ITEMS, CyberwareSlot.MUSCLE)) {
            ModCriteria.MISSING_MUSCLE.get().trigger(player);
        }
        if (!data.hasAnyTagged(ModTags.Items.LEFTARM_ITEMS, CyberwareSlot.LARM) && !data.hasAnyTagged(ModTags.Items.RIGHTARM_ITEMS, CyberwareSlot.RARM) &&
                !data.hasAnyTagged(ModTags.Items.LEFTLEG_ITEMS, CyberwareSlot.LLEG) && !data.hasAnyTagged(ModTags.Items.RIGHTLEG_ITEMS, CyberwareSlot.RLEG)) {
            ModCriteria.FLESH_WOUND.get().trigger(player);
        }
        if (data.hasSpecificItem(ModItems.SKINUPGRADES_METALPLATING.get(), CyberwareSlot.SKIN) &&
                data.isDyed(ModItems.SKINUPGRADES_METALPLATING.get(), CyberwareSlot.SKIN)) {
                int tint = data.dyeColor(ModItems.SKINUPGRADES_METALPLATING.get(), CyberwareSlot.SKIN);

                if (tint == 0xFFF38BAA) {
                    ModCriteria.PRETTY_IN_PINK.get().trigger(player);
                }
        }
    }

    @SubscribeEvent
    public static void onCyberwareStateChange(CyberwareStateChangeEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        PlayerCyberwareData data = event.getData();
        com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile profile = event.getCurrentProfile();
        if (data == null || profile == null) return;

        if (profile.fullBorgModel() != FullBorgModel.NONE) {
            ModCriteria.WEAK_FLESH.get().trigger(player);
        }

        if (data.hasSpecificItem(ModItems.BRAINUPGRADES_CYBERDECK.get(), CyberwareSlot.BRAIN)
                && data.hasSpecificItem(ModItems.BRAINUPGRADES_COAXIALPORT.get(), CyberwareSlot.BRAIN)) {
            ModCriteria.ONO_SENDAI_CYBERSPACE_7.get().trigger(player);
        }

        if (data.hasChipwareShardExact(ModItems.DATA_SHARD_RED.get())) {
            ModCriteria.KUNG_FU.get().trigger(player);
        }

        if (profile.hasCapability(com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile.CapabilityFlag.ARM_CANNON)) {
            ModCriteria.UPGRADED.get().trigger(player);
        }

        if (profile.hasCapability(com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile.CapabilityFlag.RETRACTABLE_CLAWS)) {
            ModCriteria.SNIKT.get().trigger(player);
        }

        if (profile.hasCapability(com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile.CapabilityFlag.CYBERBRAIN)) {
            ModCriteria.COGITO_ERGO_SUM.get().trigger(player);
        }

        if (profile.hasCapability(com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile.CapabilityFlag.INTERCHANGEABLE_FACEPLATE)) {
            ModCriteria.BODYSNATCHER.get().trigger(player);
            if (profile.hasCapability(com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile.CapabilityFlag.CHROMATOPHORES)) {
                ModCriteria.RIGHT_BEHIND_YOU.get().trigger(player);
            }
        }
    }

    @SubscribeEvent
    public static void onChipwareShardChange(CyberwareChipwareShardChangeEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        PlayerCyberwareData data = event.getData();
        if (data != null && data.hasChipwareShardExact(ModItems.DATA_SHARD_RED.get())) {
            ModCriteria.KUNG_FU.get().trigger(player);
        }
    }

    @SubscribeEvent
    public static void onFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack eaten = event.getItem();
        if (eaten.isEmpty()) return;

        if (eaten.getFoodProperties(player) != null) checkMeatspaceCare(player);

        if (ModItems.BONE_MARROW != null && eaten.is(ModItems.BONE_MARROW.get())) {
            ModCriteria.BONES_AND_ALL.get().trigger(player);
        }
    }


    @SubscribeEvent
    public static void onWakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isSleepingLongEnough()) return;
        // Surgery also uses the sleeping pose.
        if (player.getSleepingPos().filter(pos -> player.level().getBlockState(pos).is(BlockTags.BEDS)).isPresent()) {
            checkMeatspaceCare(player);
        }
    }

    private static void checkMeatspaceCare(ServerPlayer player) {
        if (player.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL)
                || CyberspaceTravelManager.hasReturnPoint(player)) return;
        var jackIn = player.server.getAdvancements().get(ModCriteria.THE_BODY_WAS_MEAT.getId().withPrefix("cyberware/"));
        if (jackIn != null && player.getAdvancements().getOrStartProgress(jackIn).isDone()) {
            ModCriteria.ALL_THE_MEAT_AND_ALL_IT_WANTS.get().trigger(player);
        }
    }
}

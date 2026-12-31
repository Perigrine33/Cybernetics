package com.perigrine3.createcybernetics.event.custom;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile;
import com.perigrine3.createcybernetics.common.scheduling.CyberwareLoadoutProfile.FullBorgModel;
import com.perigrine3.createcybernetics.common.scheduling.CyberwareProfileManager;
import com.perigrine3.createcybernetics.compat.ModCompats;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.util.CyberwareAttributeHelper;
import com.perigrine3.createcybernetics.util.ModTags;
import com.perigrine3.createcybernetics.util.SculkedConversionHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class FullBorgHandler {
    private FullBorgHandler() {}

    @SubscribeEvent
    public static void onCyberwareStateChange(CyberwareStateChangeEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        CyberwareLoadoutProfile profile = event.getCurrentProfile();
        if (profile == null) return;

        applyModelModifiers(player, profile.fullBorgModel(), profile.sculkedBody());
    }

    @SubscribeEvent
    public static void onMovementStateChange(CyberwarePlayerMovementStateEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        CyberwareLoadoutProfile profile = CyberwareProfileManager.getProfile(player, event.getData());
        if (profile == null) return;

        FullBorgModel model = profile.fullBorgModel();
        if (model == FullBorgModel.ECLIPSE) {
            if (event.getCurrentState().sprinting()) {
                CyberwareAttributeHelper.applyModifier(player, "eclipse_sprintspeed");
            } else {
                CyberwareAttributeHelper.removeModifier(player, "eclipse_sprintspeed");
            }
        } else if (model == FullBorgModel.GENOS) {
            if (event.getCurrentState().sprinting()) {
                CyberwareAttributeHelper.applyModifier(player, "genos_speed");
            } else {
                CyberwareAttributeHelper.removeModifier(player, "genos_speed");
            }
        } else if (model == FullBorgModel.WINGMAN && ModCompats.isInstalled("caelus")) {
            if (event.getCurrentState().crouching()) {
                CyberwareAttributeHelper.removeModifier(player, "wingman_elytraspeed");
            } else {
                CyberwareAttributeHelper.applyModifier(player, "wingman_elytraspeed");
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerXpLevelChange(PlayerXpEvent.LevelChange event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CyberwareLoadoutProfile profile = CyberwareProfileManager.getProfile(player);
        if (profile == null || !profile.sculkedBody()) return;

        applySculkedLevelModifiers(player, player.experienceLevel + event.getLevels());
    }

    // The choice survives a missing implant, but its effects require the complete set.
    public static FullBorgModel detectModel(PlayerCyberwareData data) {
        if (data == null) return FullBorgModel.NONE;
        FullBorgModel selected = data.getSelectedFbc();
        return hasSet(data, selected) ? selected : FullBorgModel.NONE;
    }

    private static final FullBorgModel[] MODELS = FullBorgModel.values();

    private static List<Requirement> requirementsFor(FullBorgModel model) {
        return switch (model) {
            case NONE -> List.of();
            case GEMINI -> GEMINI;
            case SAMSON -> SAMSON;
            case ECLIPSE -> ECLIPSE;
            case SPYDER -> SPYDER;
            case WINGMAN -> ModCompats.isInstalled("caelus") ? WINGMAN : List.of();
            case AQUARIUS -> AQUARIUS;
            case DYMOND -> DYMOND;
            case DRAGOON -> DRAGOON;
            case COPERNICUS -> COPERNICUS;
            case GENOS -> GENOS;
            case KILDARE -> KILDARE;
            case WISEMAN -> WISEMAN;
            case HEXBORG -> ModCompats.isInstalled("irons_spellbooks") ? HEXBORG : List.of();
        };
    }

    public static boolean hasSet(PlayerCyberwareData data, FullBorgModel model) {
        List<Requirement> requirements = requirementsFor(model);
        if (data == null || requirements.isEmpty()) return false;
        for (Requirement requirement : requirements) {
            if (requirement.missing(data) > 0) return false;
        }
        return true;
    }

    public static List<MissingImplant> missingImplants(PlayerCyberwareData data, FullBorgModel model) {
        List<MissingImplant> missing = new ArrayList<>();
        for (Requirement requirement : requirementsFor(model)) {
            int count = requirement.missing(data);
            if (count > 0) missing.add(new MissingImplant(requirement.item().get(), count));
        }
        return missing;
    }

    public static boolean selectModel(Player patient, int id) {
        if (!(patient instanceof ServerPlayer) || id <= 0 || id >= MODELS.length) return false;
        PlayerCyberwareData data = patient.getData(ModAttachments.CYBERWARE);
        FullBorgModel model = MODELS[id];
        if (!hasSet(data, model)) return false;
        data.setSelectedFbc(model);
        CyberwareProfileManager.synchronizeAndPublish(patient, data, CyberwareStateChangeEvent.ChangeReason.LOADOUT_MUTATED);
        return true;
    }

    private static void applyModelModifiers(Player player, FullBorgModel model, boolean sculkedBody) {
        if (model == FullBorgModel.GEMINI) {
            CyberwareAttributeHelper.applyModifier(player, "gemini_attackstrength");
            CyberwareAttributeHelper.applyModifier(player, "gemini_attackspeed");
            CyberwareAttributeHelper.applyModifier(player, "gemini_miningstrength");
            CyberwareAttributeHelper.applyModifier(player, "gemini_speed");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "gemini_attackstrength");
            CyberwareAttributeHelper.removeModifier(player, "gemini_attackspeed");
            CyberwareAttributeHelper.removeModifier(player, "gemini_miningstrength");
            CyberwareAttributeHelper.removeModifier(player, "gemini_speed");
        }

        if (model == FullBorgModel.SAMSON) {
            CyberwareAttributeHelper.applyModifier(player, "samson_attackstrength");
            CyberwareAttributeHelper.applyModifier(player, "samson_miningstrength");
            CyberwareAttributeHelper.applyModifier(player, "samson_durability");
            CyberwareAttributeHelper.applyModifier(player, "samson_watermove");
            CyberwareAttributeHelper.applyModifier(player, "samson_weight");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "samson_attackstrength");
            CyberwareAttributeHelper.removeModifier(player, "samson_miningstrength");
            CyberwareAttributeHelper.removeModifier(player, "samson_durability");
            CyberwareAttributeHelper.removeModifier(player, "samson_watermove");
            CyberwareAttributeHelper.removeModifier(player, "samson_weight");
        }

        if (model == FullBorgModel.ECLIPSE) {
            CyberwareAttributeHelper.applyModifier(player, "eclipse_crouchspeed");
            CyberwareAttributeHelper.applyModifier(player, "eclipse_speed");
            if (player.isSprinting()) {
                CyberwareAttributeHelper.applyModifier(player, "eclipse_sprintspeed");
            } else {
                CyberwareAttributeHelper.removeModifier(player, "eclipse_sprintspeed");
            }
        } else {
            CyberwareAttributeHelper.removeModifier(player, "eclipse_crouchspeed");
            CyberwareAttributeHelper.removeModifier(player, "eclipse_speed");
            CyberwareAttributeHelper.removeModifier(player, "eclipse_sprintspeed");
        }

        if (model == FullBorgModel.SPYDER) {
            CyberwareAttributeHelper.applyModifier(player, "spyder_crouchspeed");
            CyberwareAttributeHelper.applyModifier(player, "spyder_jumpheight");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "spyder_crouchspeed");
            CyberwareAttributeHelper.removeModifier(player, "spyder_jumpheight");
        }

        if (ModCompats.isInstalled("caelus")) {
            if (model == FullBorgModel.WINGMAN) {
                CyberwareAttributeHelper.applyModifier(player, "wingman_elytraspeed");
                CyberwareAttributeHelper.applyModifier(player, "wingman_elytrahandling");
                if (player.isShiftKeyDown()) {
                    CyberwareAttributeHelper.removeModifier(player, "wingman_elytraspeed");
                }
            } else {
                CyberwareAttributeHelper.removeModifier(player, "wingman_elytraspeed");
                CyberwareAttributeHelper.removeModifier(player, "wingman_elytrahandling");
            }
        }

        if (model == FullBorgModel.AQUARIUS) {
            CyberwareAttributeHelper.applyModifier(player, "aquarius_movement");
            CyberwareAttributeHelper.applyModifier(player, "aquarius_mining");
            CyberwareAttributeHelper.applyModifier(player, "aquarius_swim");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "aquarius_movement");
            CyberwareAttributeHelper.removeModifier(player, "aquarius_mining");
            CyberwareAttributeHelper.removeModifier(player, "aquarius_swim");
        }

        if (model == FullBorgModel.DYMOND) {
            CyberwareAttributeHelper.applyModifier(player, "dymond_miningspeed");
            CyberwareAttributeHelper.applyModifier(player, "dymond_weight");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "dymond_miningspeed");
            CyberwareAttributeHelper.removeModifier(player, "dymond_weight");
        }

        if (model == FullBorgModel.DRAGOON) {
            CyberwareAttributeHelper.applyModifier(player, "dragoon_weight");
            CyberwareAttributeHelper.applyModifier(player, "dragoon_size");
            CyberwareAttributeHelper.applyModifier(player, "dragoon_attack");
            CyberwareAttributeHelper.applyModifier(player, "dragoon_resist");
            CyberwareAttributeHelper.applyModifier(player, "dragoon_knockback");
            CyberwareAttributeHelper.applyModifier(player, "dragoon_jump");
            CyberwareAttributeHelper.applyModifier(player, "dragoon_step");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "dragoon_weight");
            CyberwareAttributeHelper.removeModifier(player, "dragoon_size");
            CyberwareAttributeHelper.removeModifier(player, "dragoon_attack");
            CyberwareAttributeHelper.removeModifier(player, "dragoon_resist");
            CyberwareAttributeHelper.removeModifier(player, "dragoon_knockback");
            CyberwareAttributeHelper.removeModifier(player, "dragoon_jump");
            CyberwareAttributeHelper.removeModifier(player, "dragoon_step");
        }

        if (model == FullBorgModel.COPERNICUS
                && (ModCompats.isInstalled("creatingspace") || ModCompats.isInstalled("northstar"))) {
            CyberwareAttributeHelper.applyModifier(player, "copernicus_oxygen");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "copernicus_oxygen");
        }

        if (model == FullBorgModel.GENOS) {
            CyberwareAttributeHelper.applyModifier(player, "genos_strength");
            if (player.isSprinting()) {
                CyberwareAttributeHelper.applyModifier(player, "genos_speed");
            } else {
                CyberwareAttributeHelper.removeModifier(player, "genos_speed");
            }
        } else {
            CyberwareAttributeHelper.removeModifier(player, "genos_strength");
            CyberwareAttributeHelper.removeModifier(player, "genos_speed");
        }

        if (model == FullBorgModel.KILDARE) {
            CyberwareAttributeHelper.applyModifier(player, "kildare_strength");
            CyberwareAttributeHelper.applyModifier(player, "kildare_speed");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "kildare_strength");
            CyberwareAttributeHelper.removeModifier(player, "kildare_speed");
        }

        if (model == FullBorgModel.WISEMAN) {
            CyberwareAttributeHelper.applyModifier(player, "wiseman_ram");
            CyberwareAttributeHelper.applyModifier(player, "wiseman_ram_regen");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "wiseman_ram");
            CyberwareAttributeHelper.removeModifier(player, "wiseman_ram_regen");
        }

        CyberwareAttributeHelper.removeModifier(player, "sculked_strength");
        CyberwareAttributeHelper.removeModifier(player, "sculked_speed");

        if (sculkedBody) {
            if (ModCompats.isInstalled("irons_spellbooks")) {
                CyberwareAttributeHelper.applyModifier(player, "sculked_eldritch_power");
                CyberwareAttributeHelper.applyModifier(player, "sculked_eldritch_resist");
            }
            applySculkedLevelModifiers(player, player.experienceLevel);
        } else {
            CyberwareAttributeHelper.removeModifier(player, "sculked_size1");
            CyberwareAttributeHelper.removeModifier(player, "sculked_size2");
            CyberwareAttributeHelper.removeModifier(player, "sculked_size3");

            if (ModCompats.isInstalled("irons_spellbooks")) {
                CyberwareAttributeHelper.removeModifier(player, "sculked_eldritch_power");
                CyberwareAttributeHelper.removeModifier(player, "sculked_eldritch_resist");
            }
        }
    }

    private static void applySculkedLevelModifiers(Player player, int xpLevel) {
        if (xpLevel >= 10) {
            CyberwareAttributeHelper.applyModifier(player, "sculked_size1");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "sculked_size1");
        }

        if (xpLevel >= 20) {
            CyberwareAttributeHelper.applyModifier(player, "sculked_size2");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "sculked_size2");
        }

        if (xpLevel >= 30) {
            CyberwareAttributeHelper.applyModifier(player, "sculked_size3");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "sculked_size3");
        }
    }

    /* -------------------- Model predicates (reused by other systems) -------------------- */

    public record MissingImplant(Item item, int count) {}

    private record Requirement(Supplier<? extends Item> item, TagKey<Item> tag, int count, CyberwareSlot... slots) {
        int missing(PlayerCyberwareData data) {
            if (tag != null) return data.hasAnyTagged(tag, slots) ? 0 : 1;
            Item implant = item.get();
            if (count == 1) return data.hasSpecificItem(implant, slots) ? 0 : 1;
            for (int installed = count; installed > 0; installed--) {
                if (data.hasMultipleSpecificItem(implant, installed, slots)) return count - installed;
            }
            return count;
        }
    }

    private static Requirement implant(Supplier<? extends Item> item, int count, CyberwareSlot... slots) {
        return new Requirement(item, null, count, slots);
    }

    private static List<Requirement> withCyberlimbs(Requirement... implants) {
        // Optional integrations leave their items unregistered when the mod is absent.
        for (Requirement implant : implants) {
            if (implant.item() == null) return List.of();
        }
        List<Requirement> requirements = new ArrayList<>();
        requirements.add(new Requirement(ModItems.BASECYBERWARE_RIGHTARM, ModTags.Items.RIGHT_CYBERARM, 1, CyberwareSlot.RARM));
        requirements.add(new Requirement(ModItems.BASECYBERWARE_LEFTARM, ModTags.Items.LEFT_CYBERARM, 1, CyberwareSlot.LARM));
        requirements.add(new Requirement(ModItems.BASECYBERWARE_RIGHTLEG, ModTags.Items.RIGHT_CYBERLEG, 1, CyberwareSlot.RLEG));
        requirements.add(new Requirement(ModItems.BASECYBERWARE_LEFTLEG, ModTags.Items.LEFT_CYBERLEG, 1, CyberwareSlot.LLEG));
        requirements.addAll(List.of(implants));
        return List.copyOf(requirements);
    }

    private static final List<Requirement> GEMINI = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_SYNTHSKIN, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.LUNGSUPGRADES_SYNTHLUNGS, 1, CyberwareSlot.LUNGS),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 1, CyberwareSlot.EYES),
            implant(ModItems.BONEUPGRADES_BONELACING, 1, CyberwareSlot.BONE));

    private static final List<Requirement> SAMSON = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.MUSCLEUPGRADES_BALLISTICGEL, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 1, CyberwareSlot.EYES),
            implant(ModItems.BONEUPGRADES_BONELACING, 3, CyberwareSlot.BONE),
            implant(ModItems.SKINUPGRADES_SUBDERMALARMOR, 3, CyberwareSlot.SKIN),
            implant(ModItems.ARMUPGRADES_PNEUMATICWRIST, 2, CyberwareSlot.RARM, CyberwareSlot.LARM));

    private static final List<Requirement> ECLIPSE = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.LUNGSUPGRADES_SYNTHLUNGS, 1, CyberwareSlot.LUNGS),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.EYEUPGRADES_MONOVISION, 1, CyberwareSlot.EYES),
            implant(ModItems.BONEUPGRADES_BONELACING, 1, CyberwareSlot.BONE),
            implant(ModItems.LUNGSUPGRADES_HYPEROXYGENATION, 3, CyberwareSlot.LUNGS),
            implant(ModItems.LEGUPGRADES_OCELOTPAWS, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.SKINUPGRADES_CHROMATOPHORES, 1, CyberwareSlot.SKIN),
            implant(ModItems.BONEUPGRADES_SANDEVISTAN, 1, CyberwareSlot.BONE));

    private static final List<Requirement> SPYDER = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.EYEUPGRADES_MONOVISION, 1, CyberwareSlot.EYES),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 2, CyberwareSlot.EYES),
            implant(ModItems.BONEUPGRADES_BONELACING, 1, CyberwareSlot.BONE),
            implant(ModItems.LEGUPGRADES_JUMPBOOST, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.LEGUPGRADES_ANKLEBRACERS, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.LEGUPGRADES_OCELOTPAWS, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.SKINUPGRADES_CHROMATOPHORES, 1, CyberwareSlot.SKIN),
            implant(ModItems.SKINUPGRADES_SYNTHETICSETULES, 1, CyberwareSlot.SKIN));

    private static final List<Requirement> WINGMAN = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 1, CyberwareSlot.EYES),
            implant(ModItems.BONEUPGRADES_BONELACING, 1, CyberwareSlot.BONE),
            implant(ModItems.BONEUPGRADES_CYBERSKULL, 1, CyberwareSlot.BONE),
            implant(ModItems.BONEUPGRADES_ELYTRA, 1, CyberwareSlot.BONE),
            implant(ModItems.LEGUPGRADES_JUMPBOOST, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG));

    private static final List<Requirement> AQUARIUS = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 1, CyberwareSlot.EYES),
            implant(ModItems.BONEUPGRADES_BONELACING, 1, CyberwareSlot.BONE),
            implant(ModItems.LEGUPGRADES_PROPELLERS, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.EYEUPGRADES_UNDERWATERVISION, 1, CyberwareSlot.EYES),
            implant(ModItems.LUNGSUPGRADES_OXYGEN, 3, CyberwareSlot.LUNGS),
            implant(ModItems.LUNGSUPGRADES_SYNTHLUNGS, 1, CyberwareSlot.LUNGS));

    private static final List<Requirement> DYMOND = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 1, CyberwareSlot.EYES),
            implant(ModItems.BONEUPGRADES_BONELACING, 1, CyberwareSlot.BONE),
            implant(ModItems.ARMUPGRADES_PNEUMATICWRIST, 2, CyberwareSlot.RARM, CyberwareSlot.LARM),
            implant(ModItems.LEGUPGRADES_ANKLEBRACERS, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.LEGUPGRADES_METALDETECTOR, 1, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.BRAINUPGRADES_MATRIX, 1, CyberwareSlot.BRAIN),
            implant(ModItems.ARMUPGRADES_DRILLFIST, 1, CyberwareSlot.RARM, CyberwareSlot.LARM),
            implant(ModItems.ARMUPGRADES_REINFORCEDKNUCKLES, 2, CyberwareSlot.RARM, CyberwareSlot.LARM));

    private static final List<Requirement> DRAGOON = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 1, CyberwareSlot.EYES),
            implant(ModItems.BONEUPGRADES_BONELACING, 3, CyberwareSlot.BONE),
            implant(ModItems.SKINUPGRADES_SUBDERMALARMOR, 3, CyberwareSlot.SKIN),
            implant(ModItems.ARMUPGRADES_PNEUMATICWRIST, 2, CyberwareSlot.RARM, CyberwareSlot.LARM),
            implant(ModItems.LEGUPGRADES_ANKLEBRACERS, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.LEGUPGRADES_JUMPBOOST, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.ARMUPGRADES_ARMCANNON, 1, CyberwareSlot.RARM, CyberwareSlot.LARM),
            implant(ModItems.EYEUPGRADES_TARGETING, 1, CyberwareSlot.EYES),
            implant(ModItems.BRAINUPGRADES_MATRIX, 1, CyberwareSlot.BRAIN),
            implant(ModItems.BONEUPGRADES_SANDEVISTAN, 1, CyberwareSlot.BONE));

    private static final List<Requirement> COPERNICUS = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.EYEUPGRADES_MONOVISION, 1, CyberwareSlot.EYES),
            implant(ModItems.LUNGSUPGRADES_SYNTHLUNGS, 1, CyberwareSlot.LUNGS),
            implant(ModItems.LUNGSUPGRADES_OXYGEN, 3, CyberwareSlot.LUNGS),
            implant(ModItems.SKINUPGRADES_SOLARSKIN, 1, CyberwareSlot.SKIN),
            implant(ModItems.SKINUPGRADES_NETHERITEPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.EYEUPGRADES_ZOOM, 1, CyberwareSlot.EYES),
            implant(ModItems.ARMUPGRADES_CRAFTHANDS, 1, CyberwareSlot.LARM, CyberwareSlot.RARM));

    private static final List<Requirement> GENOS = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 1, CyberwareSlot.EYES),
            implant(ModItems.BONEUPGRADES_BONELACING, 2, CyberwareSlot.BONE),
            implant(ModItems.SKINUPGRADES_SUBDERMALARMOR, 3, CyberwareSlot.SKIN),
            implant(ModItems.ARMUPGRADES_PNEUMATICWRIST, 2, CyberwareSlot.RARM, CyberwareSlot.LARM),
            implant(ModItems.LUNGSUPGRADES_HYPEROXYGENATION, 3, CyberwareSlot.LUNGS),
            implant(ModItems.LEGUPGRADES_ANKLEBRACERS, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.LEGUPGRADES_JUMPBOOST, 2, CyberwareSlot.RLEG, CyberwareSlot.LLEG),
            implant(ModItems.ARMUPGRADES_ARMCANNON, 1, CyberwareSlot.RARM, CyberwareSlot.LARM),
            implant(ModItems.EYEUPGRADES_TARGETING, 1, CyberwareSlot.EYES),
            implant(ModItems.EYEUPGRADES_HUDJACK, 1, CyberwareSlot.EYES),
            implant(ModItems.MUSCLEUPGRADES_WIREDREFLEXES, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.BRAINUPGRADES_MATRIX, 1, CyberwareSlot.BRAIN));

    private static final List<Requirement> KILDARE = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 1, CyberwareSlot.EYES),
            implant(ModItems.EYEUPGRADES_BIOMONITOR, 1, CyberwareSlot.EYES),
            implant(ModItems.EYEUPGRADES_ZOOM, 1, CyberwareSlot.EYES),
            implant(ModItems.EYEUPGRADES_HUDJACK, 1, CyberwareSlot.EYES),
            implant(ModItems.ARMUPGRADES_CRAFTHANDS, 1, CyberwareSlot.LARM, CyberwareSlot.RARM),
            implant(ModItems.ARMUPGRADES_RIPPERCLAW, 1, CyberwareSlot.LARM, CyberwareSlot.RARM));

    private static final List<Requirement> WISEMAN = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_METALPLATING, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_CYBERHEART, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 1, CyberwareSlot.EYES),
            implant(ModItems.EYEUPGRADES_HUDJACK, 1, CyberwareSlot.EYES),
            implant(ModItems.BRAINUPGRADES_COAXIALPORT, 1, CyberwareSlot.BRAIN),
            implant(ModItems.BRAINUPGRADES_CYBERDECK, 1, CyberwareSlot.BRAIN),
            implant(ModItems.BRAINUPGRADES_ICEPROTOCOL, 1, CyberwareSlot.BRAIN),
            implant(ModItems.BRAINUPGRADES_CHIPWARESLOTS, 1, CyberwareSlot.BRAIN),
            implant(ModItems.BRAINUPGRADES_CYBERBRAIN, 1, CyberwareSlot.BRAIN),
            implant(ModItems.ARMUPGRADES_INTERNALLINK, 1, CyberwareSlot.LARM, CyberwareSlot.RARM, CyberwareSlot.BRAIN));

    private static final List<Requirement> HEXBORG = withCyberlimbs(
            implant(ModItems.SKINUPGRADES_MANASKIN, 1, CyberwareSlot.SKIN),
            implant(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE, 1, CyberwareSlot.MUSCLE),
            implant(ModItems.HEARTUPGRADES_ANOMALY, 1, CyberwareSlot.HEART),
            implant(ModItems.BASECYBERWARE_LINEARFRAME, 1, CyberwareSlot.BONE),
            implant(ModItems.BASECYBERWARE_CYBEREYES, 1, CyberwareSlot.EYES),
            implant(ModItems.ORGANSUPGRADES_MANABATTERY, 3, CyberwareSlot.ORGANS),
            implant(ModItems.EYEUPGRADES_HUDJACK, 1, CyberwareSlot.EYES),
            implant(ModItems.ARMUPGRADES_CRAFTHANDS, 1, CyberwareSlot.LARM, CyberwareSlot.RARM));

    public static boolean isGemini(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.GEMINI);
    }

    public static boolean isSamson(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.SAMSON);
    }

    public static boolean isEclipse(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.ECLIPSE);
    }

    public static boolean isSpyder(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.SPYDER);
    }

    public static boolean isWingman(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.WINGMAN);
    }

    public static boolean isAquarius(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.AQUARIUS);
    }

    public static boolean isDymond(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.DYMOND);
    }

    public static boolean isDragoon(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.DRAGOON);
    }

    public static boolean isCopernicus(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.COPERNICUS);
    }

    public static boolean isGenos(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.GENOS);
    }

    public static boolean isKildare(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.KILDARE);
    }

    public static boolean isWiseman(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.WISEMAN);
    }

    public static boolean isHexborg(PlayerCyberwareData data) {
        return hasSet(data, FullBorgModel.HEXBORG);
    }

    public static boolean isSculked(PlayerCyberwareData data) {
        return SculkedConversionHelper.hasFullDefaultSculkConversion(data);
    }








    public static boolean isFullBorg(PlayerCyberwareData data) {
        return detectModel(data) != FullBorgModel.NONE;
    }

    public static boolean isFullBorg(ServerPlayer player) {
        if (player == null) return false;
        if (!player.hasData(ModAttachments.CYBERWARE)) return false;

        return isFullBorg(player.getData(ModAttachments.CYBERWARE));
    }

    public static boolean hasAnyImplantsAtAll(ServerPlayer player) {
        if (player == null) return false;
        if (!player.hasData(ModAttachments.CYBERWARE)) return false;

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data.getAll() == null || data.getAll().isEmpty()) {
            CyberwareAttributeHelper.removeModifier(player, "irons_lightning_weakness");
            return false;
        }

        boolean any = false;

        for (var entry : data.getAll().entrySet()) {
            CyberwareSlot slot = entry.getKey();
            var arr = entry.getValue();
            if (arr == null) continue;

            for (int i = 0; i < arr.length; i++) {
                var installed = arr[i];
                if (installed == null) continue;

                ItemStack st = installed.getItem();
                if (st == null || st.isEmpty()) continue;
                if (st.is(ModTags.Items.CYBERWARE_ITEM)) {
                    any = true;
                    break;
                }
            }

            if (any) break;
        }

        if (any) {
            CyberwareAttributeHelper.applyModifier(player, "irons_lightning_weakness");
        } else {
            CyberwareAttributeHelper.removeModifier(player, "irons_lightning_weakness");
        }

        return any;
    }

}

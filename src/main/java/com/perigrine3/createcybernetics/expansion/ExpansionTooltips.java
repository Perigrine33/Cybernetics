package com.perigrine3.createcybernetics.expansion;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Shared tooltip renderer for all 17 expansion implants.
 * Mirrors base mod {@code Robosurgeon}/implant tooltip conventions: slot header, replaces/enhances line,
 * Humanity cost, and energy info are always visible without Shift; detailed descriptions show under Shift.
 */
public final class ExpansionTooltips {

    private ExpansionTooltips() {
    }

    public static void appendImplantTooltip(List<Component> tooltip, String itemId, int humanityCost) {
        String slotKey = resolveSlotHeaderKey(itemId);
        if (slotKey != null) {
            tooltip.add(Component.translatable(slotKey));
        }

        boolean replacesOrgan = "organsupgrades_bioreactor".equals(itemId)
                || "organsupgrades_steamboiler".equals(itemId);
        String roleKey = resolveRoleKey(itemId, replacesOrgan);
        if (roleKey != null) {
            tooltip.add(Component.translatable(roleKey).withStyle(replacesOrgan ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        }

        tooltip.add(Component.translatable("tooltip.createcybernetics.humanity", humanityCost)
                .withStyle(ChatFormatting.GOLD));

        Component energyLine = buildEnergyLine(itemId);
        if (energyLine != null) {
            tooltip.add(energyLine);
        }

        if (Screen.hasShiftDown()) {
            String raw = Component.translatable("tooltip.createcybernetics." + itemId + ".desc").getString();
            for (String line : raw.split("\n")) {
                tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            }
        } else {
            tooltip.add(Component.translatable("tooltip.createcybernetics.hold_shift_down"));
        }
    }

    private static @Nullable String resolveSlotHeaderKey(String itemId) {
        if (itemId.startsWith("eyeupgrades_")) {
            return "tooltip.createcybernetics.eyeupgrades_tooltip";
        }
        if (itemId.startsWith("heartupgrades_")) {
            return "tooltip.createcybernetics.heartupgrades_tooltip";
        }
        if (itemId.startsWith("lungsupgrades_")) {
            return "tooltip.createcybernetics.lungsupgrades_tooltip";
        }
        if (itemId.startsWith("organsupgrades_")) {
            return "tooltip.createcybernetics.organsupgrades_tooltip";
        }
        return null;
    }

    private static @Nullable String resolveRoleKey(String itemId, boolean replacesOrgan) {
        if (replacesOrgan) {
            return "tooltip.createcybernetics.expansion.role.replaces_intestines";
        }
        if (itemId.startsWith("eyeupgrades_")) {
            return "tooltip.createcybernetics.expansion.role.enhances_eyes";
        }
        if (itemId.startsWith("heartupgrades_")) {
            return "tooltip.createcybernetics.expansion.role.enhances_heart";
        }
        if (itemId.startsWith("lungsupgrades_")) {
            return "tooltip.createcybernetics.expansion.role.enhances_lungs";
        }
        if (itemId.startsWith("organsupgrades_")) {
            return "tooltip.createcybernetics.expansion.role.enhances_intestines";
        }
        return null;
    }

    private static @Nullable Component buildEnergyLine(String itemId) {
        boolean loaded = ExpansionConfig.SPEC.isLoaded();
        return switch (itemId) {
            case "eyeupgrades_adaptivenightvision" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_darkness",
                    loaded ? ExpansionConfig.ADAPTIVE_NIGHT_VISION.energyPerTick.get() : 3
            ).withStyle(ChatFormatting.RED);
            case "eyeupgrades_engineerlens" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_tick",
                    loaded ? ExpansionConfig.ENGINEER_LENS.energyPerTick.get() : 1
            ).withStyle(ChatFormatting.RED);
            case "eyeupgrades_mineralsonar" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_pulse",
                    loaded ? ExpansionConfig.MINERAL_SONAR.energyCost.get() : 60
            ).withStyle(ChatFormatting.RED);
            case "eyeupgrades_opticaltelescope" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_tick",
                    loaded ? ExpansionConfig.OPTICAL_TELESCOPE.energyPerTick.get() : 1
            ).withStyle(ChatFormatting.RED);
            case "eyeupgrades_thermalscanner" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_active",
                    loaded ? ExpansionConfig.THERMAL_OPTICS.energyPerTick.get() : 6
            ).withStyle(ChatFormatting.RED);
            case "heartupgrades_adrenalinepump" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.none"
            ).withStyle(ChatFormatting.DARK_GRAY);
            case "heartupgrades_bloodcoagulator" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_heal",
                    loaded ? ExpansionConfig.BLOOD_COAGULATOR.energyPerHalfHeart.get() : 25
            ).withStyle(ChatFormatting.RED);
            case "heartupgrades_emergency_defibrillator" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_defib",
                    loaded ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.energyCost.get() : 200,
                    loaded ? (int) Math.round(ExpansionConfig.EMERGENCY_DEFIBRILLATOR.batteryBurnFraction.get() * 100.0D) : 85
            ).withStyle(ChatFormatting.RED);
            case "heartupgrades_kineticgenerator" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.gen_pulse",
                    loaded ? ExpansionConfig.KINETIC_GENERATOR.energyPerPulse.get() : 4
            ).withStyle(ChatFormatting.AQUA);
            case "lungsupgrades_airscrubber" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.food_cost",
                    loaded ? ExpansionConfig.AIR_SCRUBBER.foodCostPerBlock.get() : 1
            ).withStyle(ChatFormatting.YELLOW);
            case "lungsupgrades_copperrebreather" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_underwater",
                    loaded ? ExpansionConfig.COPPER_REBREATHER.energyPerTickUnderwater.get() : 3
            ).withStyle(ChatFormatting.RED);
            case "lungsupgrades_cryocondenser" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_tick",
                    loaded ? ExpansionConfig.CRYO_CONDENSER.energyPerTick.get() : 4
            ).withStyle(ChatFormatting.RED);
            case "lungsupgrades_pneumaticboost" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_activation",
                    loaded ? ExpansionConfig.PNEUMATIC_BOOSTER.energyCost.get() : 40
            ).withStyle(ChatFormatting.RED);
            case "organsupgrades_alchemicaldistiller" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_activation",
                    loaded ? ExpansionConfig.ALCHEMICAL_DISTILLER.energyCost.get() : 50
            ).withStyle(ChatFormatting.RED);
            case "organsupgrades_bioreactor" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.gen_organic",
                    loaded ? ExpansionConfig.BIO_REACTOR.energyPerOrganic.get() : 80
            ).withStyle(ChatFormatting.AQUA);
            case "organsupgrades_carbonfilter" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_tick",
                    loaded ? ExpansionConfig.CARBON_FILTER.energyPerTick.get() : 2
            ).withStyle(ChatFormatting.RED);
            case "organsupgrades_steamboiler" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.gen_fuel",
                    loaded ? ExpansionConfig.STEAM_BOILER.coalEnergy.get() : 250,
                    loaded ? ExpansionConfig.STEAM_BOILER.lavaEnergy.get() : 1000
            ).withStyle(ChatFormatting.AQUA);
            default -> null;
        };
    }
}

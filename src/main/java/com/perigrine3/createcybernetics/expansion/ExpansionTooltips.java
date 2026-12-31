package com.perigrine3.createcybernetics.expansion;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Shared tooltip renderer for all 17 expansion implants.
 * Mirrors base mod {@code Robosurgeon}/implant tooltip conventions: slot header, replaces/enhances line,
 * Humanity cost, and energy info are always visible without Shift; detailed descriptions show under Shift
 * and pull live values directly from {@link ExpansionConfig}.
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
            String raw = buildDescription(itemId).getString();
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
                    loaded ? ExpansionConfig.ADAPTIVE_NIGHT_VISION.energyPerTick.get() : 4
            ).withStyle(ChatFormatting.RED);
            case "eyeupgrades_engineerlens" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_tick",
                    loaded ? ExpansionConfig.ENGINEER_LENS.energyPerTick.get() : 2
            ).withStyle(ChatFormatting.RED);
            case "eyeupgrades_mineralsonar" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_pulse",
                    loaded ? ExpansionConfig.MINERAL_SONAR.energyCost.get() : 400
            ).withStyle(ChatFormatting.RED);
            case "eyeupgrades_opticaltelescope" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_tick",
                    loaded ? ExpansionConfig.OPTICAL_TELESCOPE.energyPerTick.get() : 1
            ).withStyle(ChatFormatting.RED);
            case "eyeupgrades_thermalscanner" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_active",
                    loaded ? ExpansionConfig.THERMAL_OPTICS.energyPerTick.get() : 10
            ).withStyle(ChatFormatting.RED);
            case "heartupgrades_adrenalinepump" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.none"
            ).withStyle(ChatFormatting.DARK_GRAY);
            case "heartupgrades_bloodcoagulator" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_heal",
                    loaded ? ExpansionConfig.BLOOD_COAGULATOR.energyPerHalfHeart.get() : 100
            ).withStyle(ChatFormatting.RED);
            case "heartupgrades_emergency_defibrillator" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_defib",
                    loaded ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.energyCost.get() : 5000,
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
                    loaded ? ExpansionConfig.CRYO_CONDENSER.energyPerTick.get() : 6
            ).withStyle(ChatFormatting.RED);
            case "lungsupgrades_pneumaticboost" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_activation",
                    loaded ? ExpansionConfig.PNEUMATIC_BOOSTER.energyCost.get() : 180
            ).withStyle(ChatFormatting.RED);
            case "organsupgrades_alchemicaldistiller" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_activation",
                    loaded ? ExpansionConfig.ALCHEMICAL_DISTILLER.energyCost.get() : 250
            ).withStyle(ChatFormatting.RED);
            case "organsupgrades_bioreactor" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.gen_organic",
                    loaded ? ExpansionConfig.BIO_REACTOR.energyPerOrganic.get() : 80
            ).withStyle(ChatFormatting.AQUA);
            case "organsupgrades_carbonfilter" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.use_tick",
                    loaded ? ExpansionConfig.CARBON_FILTER.energyPerTick.get() : 3
            ).withStyle(ChatFormatting.RED);
            case "organsupgrades_steamboiler" -> Component.translatable(
                    "tooltip.createcybernetics.expansion.energy.gen_fuel",
                    loaded ? ExpansionConfig.STEAM_BOILER.coalEnergy.get() : 400,
                    loaded ? ExpansionConfig.STEAM_BOILER.lavaEnergy.get() : 1600
            ).withStyle(ChatFormatting.AQUA);
            default -> null;
        };
    }

    private static Component buildDescription(String itemId) {
        String key = "tooltip.createcybernetics." + itemId + ".desc";
        boolean loaded = ExpansionConfig.SPEC.isLoaded();
        return switch (itemId) {
            case "organsupgrades_bioreactor" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.BIO_REACTOR.taintedTargetNutrition.get() : 7,
                    fmtOneDec(loaded ? ExpansionConfig.BIO_REACTOR.taintedTargetSaturation.get() : 7.0D),
                    loaded ? ExpansionConfig.BIO_REACTOR.energyPerOrganic.get() : 80,
                    fmtSec(loaded ? ExpansionConfig.BIO_REACTOR.consumeDurationTicks.get() : 32),
                    loaded ? ExpansionConfig.BIO_REACTOR.plantNutrition.get() : 4,
                    fmtOneDec(loaded ? ExpansionConfig.BIO_REACTOR.plantSaturation.get() : 3.6D)
            );
            case "organsupgrades_steamboiler" -> {
                int coalEnergy = loaded ? ExpansionConfig.STEAM_BOILER.coalEnergy.get() : 400;
                double coalHeat = loaded ? ExpansionConfig.STEAM_BOILER.coalHeatGain.get() : 25.0D;
                int lavaEnergy = loaded ? ExpansionConfig.STEAM_BOILER.lavaEnergy.get() : 1600;
                double lavaHeat = loaded ? ExpansionConfig.STEAM_BOILER.lavaHeatGain.get() : 60.0D;
                yield Component.translatable(
                        key,
                        fmtSec(loaded ? ExpansionConfig.STEAM_BOILER.consumeDurationTicks.get() : 32),
                        coalEnergy,
                        fmtOneDec(coalHeat),
                        lavaEnergy,
                        fmtOneDec(lavaHeat),
                        coalEnergy / 4,
                        fmtOneDec(coalHeat * 0.3D),
                        fmtCompact(loaded ? ExpansionConfig.STEAM_BOILER.overheatFireDamageThreshold.get() : 80.0D),
                        loaded ? ExpansionConfig.STEAM_BOILER.fireSeconds.get() : 3
                );
            }
            case "organsupgrades_carbonfilter" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.CARBON_FILTER.energyPerTick.get() : 3,
                    pctDelta(loaded ? ExpansionConfig.CARBON_FILTER.saturationBonusMultiplier.get() : 1.25D)
            );
            case "organsupgrades_alchemicaldistiller" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.ALCHEMICAL_DISTILLER.energyCost.get() : 250,
                    fmtSec(loaded ? ExpansionConfig.ALCHEMICAL_DISTILLER.cooldownTicks.get() : 400),
                    fmtOneDec(loaded ? ExpansionConfig.ALCHEMICAL_DISTILLER.heatGain.get() : 16.0D),
                    pctDelta(loaded ? ExpansionConfig.ALCHEMICAL_DISTILLER.positiveDurationMultiplier.get() : 1.35D),
                    pctDelta(loaded ? ExpansionConfig.ALCHEMICAL_DISTILLER.negativeDurationMultiplier.get() : 1.25D)
            );
            case "lungsupgrades_copperrebreather" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.COPPER_REBREATHER.energyPerTickUnderwater.get() : 3
            );
            case "lungsupgrades_pneumaticboost" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.PNEUMATIC_BOOSTER.energyCost.get() : 180,
                    fmtSec(loaded ? ExpansionConfig.PNEUMATIC_BOOSTER.effectDurationTicks.get() : 100),
                    fmtSec(loaded ? ExpansionConfig.PNEUMATIC_BOOSTER.cooldownTicks.get() : 300),
                    fmtOneDec(loaded ? ExpansionConfig.PNEUMATIC_BOOSTER.heatGain.get() : 20.0D)
            );
            case "lungsupgrades_airscrubber" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.AIR_SCRUBBER.foodCostPerBlock.get() : 1,
                    fmtSec(loaded ? ExpansionConfig.AIR_SCRUBBER.cooldownTicks.get() : 20)
            );
            case "lungsupgrades_cryocondenser" -> {
                double coolingPerTick = loaded ? ExpansionConfig.CRYO_CONDENSER.coolingPerTick.get() : 0.30D;
                yield Component.translatable(
                        key,
                        loaded ? ExpansionConfig.CRYO_CONDENSER.energyPerTick.get() : 6,
                        fmtTwoDec(coolingPerTick),
                        fmtOneDec(coolingPerTick * 20.0D),
                        pct(loaded ? ExpansionConfig.CRYO_CONDENSER.fireDamageReduction.get() : 0.4D),
                        fmtTwoDec(loaded ? ExpansionConfig.CRYO_CONDENSER.coldBiomeSlowThreshold.get() : 0.15D)
                );
            }
            case "heartupgrades_emergency_defibrillator" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.energyCost.get() : 5000,
                    pct(loaded ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.batteryBurnFraction.get() : 0.85D),
                    pct(loaded ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.reviveHealthFraction.get() : 0.35D),
                    fmtCompact(loaded ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.knockbackRadius.get() : 6.0D),
                    fmtOneDec(loaded ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.heatGain.get() : 75.0D),
                    fmtMin(loaded ? ExpansionConfig.EMERGENCY_DEFIBRILLATOR.cooldownTicks.get() : 18000)
            );
            case "heartupgrades_adrenalinepump" -> Component.translatable(
                    key,
                    pct(loaded ? ExpansionConfig.ADRENALINE_PUMP.hpThreshold.get() : 0.3D),
                    fmtSec(loaded ? ExpansionConfig.ADRENALINE_PUMP.buffDurationTicks.get() : 200),
                    fmtSec(loaded ? ExpansionConfig.ADRENALINE_PUMP.crashDurationTicks.get() : 100),
                    fmtSec(loaded ? ExpansionConfig.ADRENALINE_PUMP.cooldownTicks.get() : 1200)
            );
            case "heartupgrades_kineticgenerator" -> Component.translatable(
                    key,
                    fmtCompact(loaded ? ExpansionConfig.KINETIC_GENERATOR.sprintBonusMultiplier.get() : 1.5D),
                    fmtCompact(loaded ? ExpansionConfig.KINETIC_GENERATOR.elytraBonusMultiplier.get() : 1.75D),
                    pctDelta(loaded ? ExpansionConfig.KINETIC_GENERATOR.exhaustionMultiplier.get() : 1.15D)
            );
            case "heartupgrades_bloodcoagulator" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.BLOOD_COAGULATOR.energyPerHalfHeart.get() : 100,
                    fmtSec(loaded ? ExpansionConfig.BLOOD_COAGULATOR.healIntervalTicks.get() : 50)
            );
            case "eyeupgrades_engineerlens" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.ENGINEER_LENS.energyPerTick.get() : 2
            );
            case "eyeupgrades_thermalscanner" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.THERMAL_OPTICS.energyPerTick.get() : 10,
                    fmtCompact(loaded ? ExpansionConfig.THERMAL_OPTICS.range.get() : 24.0D),
                    fmtOneDec(loaded ? ExpansionConfig.THERMAL_OPTICS.heatGainPerSecond.get() : 5.0D)
            );
            case "eyeupgrades_mineralsonar" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.MINERAL_SONAR.energyCost.get() : 400,
                    loaded ? ExpansionConfig.MINERAL_SONAR.radius.get() : 12,
                    loaded ? ExpansionConfig.MINERAL_SONAR.maxResults.get() : 64,
                    fmtSec(loaded ? ExpansionConfig.MINERAL_SONAR.durationTicks.get() : 100),
                    fmtSec(loaded ? ExpansionConfig.MINERAL_SONAR.cooldownTicks.get() : 500),
                    fmtOneDec(loaded ? ExpansionConfig.MINERAL_SONAR.heatGain.get() : 28.0D)
            );
            case "eyeupgrades_opticaltelescope" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.OPTICAL_TELESCOPE.energyPerTick.get() : 1
            );
            case "eyeupgrades_adaptivenightvision" -> Component.translatable(
                    key,
                    loaded ? ExpansionConfig.ADAPTIVE_NIGHT_VISION.energyPerTick.get() : 4,
                    loaded ? ExpansionConfig.ADAPTIVE_NIGHT_VISION.lightThreshold.get() : 7
            );
            default -> Component.translatable(key);
        };
    }

    private static String fmtOneDec(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String fmtTwoDec(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String fmtCompact(double value) {
        if (Math.abs(value - Math.rint(value)) < 1.0E-6D) {
            return String.valueOf((long) Math.rint(value));
        }
        String formatted = String.format(Locale.ROOT, "%.2f", value);
        while (formatted.contains(".") && formatted.endsWith("0")) {
            formatted = formatted.substring(0, formatted.length() - 1);
        }
        return formatted.endsWith(".") ? formatted.substring(0, formatted.length() - 1) : formatted;
    }

    private static String fmtSec(int ticks) {
        return fmtCompact(ticks / 20.0D);
    }

    private static String fmtMin(int ticks) {
        return fmtCompact(ticks / 1200.0D);
    }

    private static int pct(double fraction) {
        return (int) Math.round(fraction * 100.0D);
    }

    private static int pctDelta(double multiplier) {
        return (int) Math.round((multiplier - 1.0D) * 100.0D);
    }
}

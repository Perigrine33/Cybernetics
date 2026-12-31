package com.perigrine3.createcybernetics.expansion;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common configuration specification for the expansion overheat system and all 17 expansion implants.
 */
public final class ExpansionConfig {

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final OverheatConfig OVERHEAT;
    public static final EmergencyDefibrillatorConfig EMERGENCY_DEFIBRILLATOR;
    public static final PneumaticBoosterConfig PNEUMATIC_BOOSTER;
    public static final ThermalOpticsConfig THERMAL_OPTICS;
    public static final MineralSonarConfig MINERAL_SONAR;
    public static final AlchemicalDistillerConfig ALCHEMICAL_DISTILLER;
    public static final CryoHeatsinkConfig CRYO_HEATSINK;
    public static final ShockAbsorberLegsConfig SHOCK_ABSORBER_LEGS;
    public static final HydraulicGripConfig HYDRAULIC_GRIP;
    public static final PlasmaCutterHandConfig PLASMA_CUTTER_HAND;
    public static final BioRecyclerStomachConfig BIO_RECYCLER_STOMACH;
    public static final OpticRangefinderConfig OPTIC_RANGEFINDER;
    public static final NeuralOverclockerConfig NEURAL_OVERCLOCKER;
    public static final EmpCapacitorConfig EMP_CAPACITOR;
    public static final OxygenScrubberConfig OXYGEN_SCRUBBER;
    public static final SubdermalReflectorConfig SUBDERMAL_REFLECTOR;
    public static final MyomerSpringMusclesConfig MYOMER_SPRING_MUSCLES;
    public static final BioReactorConfig BIO_REACTOR;
    public static final SteamBoilerConfig STEAM_BOILER;
    public static final CarbonFilterConfig CARBON_FILTER;
    public static final AirScrubberConfig AIR_SCRUBBER;
    public static final CryoCondenserConfig CRYO_CONDENSER;
    public static final BloodCoagulatorConfig BLOOD_COAGULATOR;
    public static final EngineerLensConfig ENGINEER_LENS;
    public static final AdaptiveNightVisionConfig ADAPTIVE_NIGHT_VISION;
    public static final FaradayCircuitConfig FARADAY_CIRCUIT;
    public static final HydraulicModuleConfig HYDRAULIC_MODULE;
    public static final HydraulicMusculatureConfig HYDRAULIC_MUSCULATURE;
    public static final HeavyLegsConfig HEAVY_LEGS;
    public static final BrainFilterConfig BRAIN_FILTER;
    public static final CloneConfig CLONE;
    public static final ModConfigSpec.BooleanValue emergencyCloneTransfer;

    public static final ModConfigSpec SPEC;

    static {
        OVERHEAT = new OverheatConfig(BUILDER);
        EMERGENCY_DEFIBRILLATOR = new EmergencyDefibrillatorConfig(BUILDER);
        PNEUMATIC_BOOSTER = new PneumaticBoosterConfig(BUILDER);
        THERMAL_OPTICS = new ThermalOpticsConfig(BUILDER);
        MINERAL_SONAR = new MineralSonarConfig(BUILDER);
        ALCHEMICAL_DISTILLER = new AlchemicalDistillerConfig(BUILDER);
        CRYO_HEATSINK = new CryoHeatsinkConfig(BUILDER);
        SHOCK_ABSORBER_LEGS = new ShockAbsorberLegsConfig(BUILDER);
        HYDRAULIC_GRIP = new HydraulicGripConfig(BUILDER);
        PLASMA_CUTTER_HAND = new PlasmaCutterHandConfig(BUILDER);
        BIO_RECYCLER_STOMACH = new BioRecyclerStomachConfig(BUILDER);
        OPTIC_RANGEFINDER = new OpticRangefinderConfig(BUILDER);
        NEURAL_OVERCLOCKER = new NeuralOverclockerConfig(BUILDER);
        EMP_CAPACITOR = new EmpCapacitorConfig(BUILDER);
        OXYGEN_SCRUBBER = new OxygenScrubberConfig(BUILDER);
        SUBDERMAL_REFLECTOR = new SubdermalReflectorConfig(BUILDER);
        MYOMER_SPRING_MUSCLES = new MyomerSpringMusclesConfig(BUILDER);
        BIO_REACTOR = new BioReactorConfig(BUILDER);
        STEAM_BOILER = new SteamBoilerConfig(BUILDER);
        CARBON_FILTER = new CarbonFilterConfig(BUILDER);
        AIR_SCRUBBER = new AirScrubberConfig(BUILDER);
        CRYO_CONDENSER = new CryoCondenserConfig(BUILDER);
        BLOOD_COAGULATOR = new BloodCoagulatorConfig(BUILDER);
        ENGINEER_LENS = new EngineerLensConfig(BUILDER);
        ADAPTIVE_NIGHT_VISION = new AdaptiveNightVisionConfig(BUILDER);
        FARADAY_CIRCUIT = new FaradayCircuitConfig(BUILDER);
        HYDRAULIC_MODULE = new HydraulicModuleConfig(BUILDER);
        HYDRAULIC_MUSCULATURE = new HydraulicMusculatureConfig(BUILDER);
        HEAVY_LEGS = new HeavyLegsConfig(BUILDER);
        BRAIN_FILTER = new BrainFilterConfig(BUILDER);
        CLONE = new CloneConfig(BUILDER);
        emergencyCloneTransfer = CLONE.emergencyCloneTransfer;
        SPEC = BUILDER.build();
    }

    private ExpansionConfig() {
    }

    public static final class OverheatConfig {
        public final ModConfigSpec.DoubleValue maxOverheat;
        public final ModConfigSpec.DoubleValue passiveCoolPerTick;
        public final ModConfigSpec.DoubleValue overheatLockoutThreshold;
        public final ModConfigSpec.DoubleValue overheatResumeThreshold;
        public final ModConfigSpec.DoubleValue overheatDamageThreshold;
        public final ModConfigSpec.DoubleValue overheatDamagePerSecond;
        public final ModConfigSpec.IntValue syncIntervalTicks;

        OverheatConfig(ModConfigSpec.Builder builder) {
            builder.comment("Global overheat mechanics for expansion implants.").push("overheat");
            maxOverheat = builder
                    .comment("Maximum overheat capacity.")
                    .defineInRange("maxOverheat", 100.0D, 10.0D, 1000.0D);
            passiveCoolPerTick = builder
                    .comment("Passive heat dissipated per server tick.")
                    .defineInRange("passiveCoolPerTick", 0.10D, 0.0D, 50.0D);
            overheatLockoutThreshold = builder
                    .comment("Heat level at which active expansion implants lock out.")
                    .defineInRange("overheatLockoutThreshold", 95.0D, 10.0D, 1000.0D);
            overheatResumeThreshold = builder
                    .comment("Heat level at which locked-out expansion implants resume normal operation.")
                    .defineInRange("overheatResumeThreshold", 60.0D, 0.0D, 1000.0D);
            overheatDamageThreshold = builder
                    .comment("Heat level at which the player begins taking overheat damage.")
                    .defineInRange("overheatDamageThreshold", 85.0D, 0.0D, 1000.0D);
            overheatDamagePerSecond = builder
                    .comment("Damage applied per second while above the overheat damage threshold.")
                    .defineInRange("overheatDamagePerSecond", 1.0D, 0.0D, 100.0D);
            syncIntervalTicks = builder
                    .comment("Minimum ticks between dirty-flag expansion state sync packets.")
                    .defineInRange("syncIntervalTicks", 10, 1, 200);
            builder.pop();
        }
    }

    public static final class EmergencyDefibrillatorConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyCost;
        public final ModConfigSpec.IntValue cooldownTicks;
        public final ModConfigSpec.DoubleValue heatGain;
        public final ModConfigSpec.DoubleValue reviveHealth;
        public final ModConfigSpec.DoubleValue batteryBurnFraction;
        public final ModConfigSpec.DoubleValue reviveHealthFraction;
        public final ModConfigSpec.DoubleValue knockbackRadius;
        public final ModConfigSpec.DoubleValue knockbackStrength;

        EmergencyDefibrillatorConfig(ModConfigSpec.Builder builder) {
            builder.comment("Emergency Defibrillator implant settings.").push("emergency_defibrillator");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 12, 0, 100);
            energyCost = builder
                    .comment("Minimum energy required when triggering resuscitation.")
                    .defineInRange("energyCost", 5000, 0, 100000);
            cooldownTicks = builder
                    .comment("Cooldown in ticks after resuscitation triggers (18000 = 15 minutes).")
                    .defineInRange("cooldownTicks", 18000, 0, 72000);
            heatGain = builder
                    .comment("Heat generated when resuscitation triggers.")
                    .defineInRange("heatGain", 75.0D, 0.0D, 1000.0D);
            reviveHealth = builder
                    .comment("Fallback flat health restored if max health scaling is disabled.")
                    .defineInRange("reviveHealth", 8.0D, 1.0D, 100.0D);
            batteryBurnFraction = builder
                    .comment("Fraction of total battery capacity required and consumed on trigger (0.85 = 85%).")
                    .defineInRange("batteryBurnFraction", 0.85D, 0.1D, 1.0D);
            reviveHealthFraction = builder
                    .comment("Fraction of max health restored on resuscitation (0.35 = 35%).")
                    .defineInRange("reviveHealthFraction", 0.35D, 0.05D, 1.0D);
            knockbackRadius = builder
                    .comment("Radius in blocks to push away nearby hostile/living mobs on trigger.")
                    .defineInRange("knockbackRadius", 6.0D, 1.0D, 24.0D);
            knockbackStrength = builder
                    .comment("Knockback impulse applied to nearby mobs on trigger.")
                    .defineInRange("knockbackStrength", 1.6D, 0.1D, 10.0D);
            builder.pop();
        }
    }

    public static final class PneumaticBoosterConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyCost;
        public final ModConfigSpec.IntValue cooldownTicks;
        public final ModConfigSpec.DoubleValue heatGain;
        public final ModConfigSpec.DoubleValue boostStrength;
        public final ModConfigSpec.IntValue effectDurationTicks;

        PneumaticBoosterConfig(ModConfigSpec.Builder builder) {
            builder.comment("Pneumatic Booster implant settings.").push("pneumatic_booster");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 8, 0, 100);
            energyCost = builder
                    .comment("Energy consumed per boost activation.")
                    .defineInRange("energyCost", 180, 0, 100000);
            cooldownTicks = builder
                    .comment("Cooldown in ticks between boosts.")
                    .defineInRange("cooldownTicks", 300, 0, 6000);
            heatGain = builder
                    .comment("Heat generated per boost activation.")
                    .defineInRange("heatGain", 20.0D, 0.0D, 1000.0D);
            boostStrength = builder
                    .comment("Velocity impulse strength for the boost.")
                    .defineInRange("boostStrength", 1.15D, 0.1D, 10.0D);
            effectDurationTicks = builder
                    .comment("Duration in ticks for Speed and Jump Boost after activation (100 = 5 seconds).")
                    .defineInRange("effectDurationTicks", 100, 10, 1200);
            builder.pop();
        }
    }

    public static final class ThermalOpticsConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue heatGainPerSecond;
        public final ModConfigSpec.DoubleValue range;

        ThermalOpticsConfig(ModConfigSpec.Builder builder) {
            builder.comment("Thermal Optics implant settings.").push("thermal_optics");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 8, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while thermal optics are active.")
                    .defineInRange("energyPerTick", 10, 0, 10000);
            heatGainPerSecond = builder
                    .comment("Heat generated per second while thermal optics are active.")
                    .defineInRange("heatGainPerSecond", 5.0D, 0.0D, 100.0D);
            range = builder
                    .comment("Maximum thermal detection range in blocks.")
                    .defineInRange("range", 24.0D, 4.0D, 128.0D);
            builder.pop();
        }
    }

    public static final class MineralSonarConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyCost;
        public final ModConfigSpec.IntValue cooldownTicks;
        public final ModConfigSpec.DoubleValue heatGain;
        public final ModConfigSpec.IntValue radius;
        public final ModConfigSpec.IntValue maxResults;
        public final ModConfigSpec.IntValue durationTicks;

        MineralSonarConfig(ModConfigSpec.Builder builder) {
            builder.comment("Mineral Sonar implant settings.").push("mineral_sonar");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 10, 0, 100);
            energyCost = builder
                    .comment("Energy consumed per sonar pulse.")
                    .defineInRange("energyCost", 400, 0, 100000);
            cooldownTicks = builder
                    .comment("Cooldown in ticks between sonar pulses (500 = 25 seconds).")
                    .defineInRange("cooldownTicks", 500, 0, 6000);
            heatGain = builder
                    .comment("Heat generated per sonar pulse.")
                    .defineInRange("heatGain", 28.0D, 0.0D, 1000.0D);
            radius = builder
                    .comment("Block scan radius for each sonar pulse.")
                    .defineInRange("radius", 12, 4, 48);
            maxResults = builder
                    .comment("Maximum ore positions returned per sonar pulse.")
                    .defineInRange("maxResults", 64, 1, 512);
            durationTicks = builder
                    .comment("Duration in ticks that sonar markers remain visible.")
                    .defineInRange("durationTicks", 100, 10, 1200);
            builder.pop();
        }
    }

    public static final class AlchemicalDistillerConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyCost;
        public final ModConfigSpec.IntValue cooldownTicks;
        public final ModConfigSpec.DoubleValue heatGain;
        public final ModConfigSpec.DoubleValue durationMultiplier;
        public final ModConfigSpec.DoubleValue positiveDurationMultiplier;
        public final ModConfigSpec.DoubleValue negativeDurationMultiplier;

        AlchemicalDistillerConfig(ModConfigSpec.Builder builder) {
            builder.comment("Alchemical Distiller implant settings.").push("alchemical_distiller");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 9, 0, 100);
            energyCost = builder
                    .comment("Energy consumed when administering the stored potion.")
                    .defineInRange("energyCost", 250, 0, 100000);
            cooldownTicks = builder
                    .comment("Cooldown in ticks between distiller activations (400 = 20 seconds).")
                    .defineInRange("cooldownTicks", 400, 0, 12000);
            heatGain = builder
                    .comment("Heat generated per distiller activation.")
                    .defineInRange("heatGain", 16.0D, 0.0D, 1000.0D);
            durationMultiplier = builder
                    .comment("Base duration multiplier applied to distilled potion effects.")
                    .defineInRange("durationMultiplier", 1.0D, 0.1D, 10.0D);
            positiveDurationMultiplier = builder
                    .comment("Duration multiplier applied to beneficial potion effects.")
                    .defineInRange("positiveDurationMultiplier", 1.35D, 0.5D, 10.0D);
            negativeDurationMultiplier = builder
                    .comment("Duration multiplier applied to harmful potion effects.")
                    .defineInRange("negativeDurationMultiplier", 1.25D, 0.5D, 10.0D);
            builder.pop();
        }
    }

    public static final class CryoHeatsinkConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue extraCoolingPerTick;
        public final ModConfigSpec.IntValue ventCooldownTicks;
        public final ModConfigSpec.DoubleValue ventHeatRemoved;

        CryoHeatsinkConfig(ModConfigSpec.Builder builder) {
            builder.comment("Cryo Heatsink implant settings.").push("cryo_heatsink");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 6, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while active cooling is running.")
                    .defineInRange("energyPerTick", 4, 0, 10000);
            extraCoolingPerTick = builder
                    .comment("Additional heat removed per tick.")
                    .defineInRange("extraCoolingPerTick", 0.25D, 0.0D, 50.0D);
            ventCooldownTicks = builder
                    .comment("Cooldown in ticks between emergency cryo vents.")
                    .defineInRange("ventCooldownTicks", 300, 0, 12000);
            ventHeatRemoved = builder
                    .comment("Heat immediately removed by a cryo vent.")
                    .defineInRange("ventHeatRemoved", 45.0D, 0.0D, 1000.0D);
            builder.pop();
        }
    }

    public static final class ShockAbsorberLegsConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyCost;
        public final ModConfigSpec.DoubleValue fallDamageReduction;
        public final ModConfigSpec.IntValue kineticEnergyPerBlock;

        ShockAbsorberLegsConfig(ModConfigSpec.Builder builder) {
            builder.comment("Shock Absorber Legs implant settings.").push("shock_absorber_legs");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 5, 0, 100);
            energyCost = builder
                    .comment("Energy consumed when absorbing a fall impact.")
                    .defineInRange("energyCost", 10, 0, 100000);
            fallDamageReduction = builder
                    .comment("Fraction of fall damage absorbed (0.0 to 1.0).")
                    .defineInRange("fallDamageReduction", 0.5D, 0.0D, 1.0D);
            kineticEnergyPerBlock = builder
                    .comment("Energy recovered per block fallen during absorption.")
                    .defineInRange("kineticEnergyPerBlock", 2, 0, 1000);
            builder.pop();
        }
    }

    public static final class HydraulicGripConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue miningSpeedBonus;
        public final ModConfigSpec.DoubleValue knockbackResistance;

        HydraulicGripConfig(ModConfigSpec.Builder builder) {
            builder.comment("Hydraulic Grip implant settings.").push("hydraulic_grip");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 6, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while active.")
                    .defineInRange("energyPerTick", 3, 0, 10000);
            miningSpeedBonus = builder
                    .comment("Bonus fraction applied to block mining speed.")
                    .defineInRange("miningSpeedBonus", 0.25D, 0.0D, 5.0D);
            knockbackResistance = builder
                    .comment("Knockback resistance bonus while powered.")
                    .defineInRange("knockbackResistance", 0.3D, 0.0D, 1.0D);
            builder.pop();
        }
    }

    public static final class PlasmaCutterHandConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyCost;
        public final ModConfigSpec.DoubleValue heatGain;
        public final ModConfigSpec.IntValue cooldownTicks;
        public final ModConfigSpec.DoubleValue reachBonus;

        PlasmaCutterHandConfig(ModConfigSpec.Builder builder) {
            builder.comment("Plasma Cutter Hand implant settings.").push("plasma_cutter_hand");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 9, 0, 100);
            energyCost = builder
                    .comment("Energy consumed per plasma cutter strike or cut.")
                    .defineInRange("energyCost", 15, 0, 100000);
            heatGain = builder
                    .comment("Heat generated per plasma cutter use.")
                    .defineInRange("heatGain", 6.0D, 0.0D, 1000.0D);
            cooldownTicks = builder
                    .comment("Cooldown in ticks between plasma cutter uses.")
                    .defineInRange("cooldownTicks", 20, 0, 6000);
            reachBonus = builder
                    .comment("Additional interaction reach in blocks.")
                    .defineInRange("reachBonus", 0.5D, 0.0D, 8.0D);
            builder.pop();
        }
    }

    public static final class BioRecyclerStomachConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyGenerated;
        public final ModConfigSpec.DoubleValue coolingBonus;
        public final ModConfigSpec.IntValue cooldownTicks;

        BioRecyclerStomachConfig(ModConfigSpec.Builder builder) {
            builder.comment("Bio-Recycler Stomach implant settings.").push("bio_recycler_stomach");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 7, 0, 100);
            energyGenerated = builder
                    .comment("Energy generated per digestion cycle.")
                    .defineInRange("energyGenerated", 12, 0, 100000);
            coolingBonus = builder
                    .comment("Passive cooling bonus while digestion is active.")
                    .defineInRange("coolingBonus", 0.05D, 0.0D, 10.0D);
            cooldownTicks = builder
                    .comment("Cooldown in ticks between recycling cycles.")
                    .defineInRange("cooldownTicks", 40, 1, 6000);
            builder.pop();
        }
    }

    public static final class OpticRangefinderConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue maxDistance;

        OpticRangefinderConfig(ModConfigSpec.Builder builder) {
            builder.comment("Optic Rangefinder implant settings.").push("optic_rangefinder");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 4, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while measuring targets.")
                    .defineInRange("energyPerTick", 2, 0, 10000);
            maxDistance = builder
                    .comment("Maximum rangefinding distance in blocks.")
                    .defineInRange("maxDistance", 64.0D, 4.0D, 256.0D);
            builder.pop();
        }
    }

    public static final class NeuralOverclockerConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue heatGainPerSecond;
        public final ModConfigSpec.IntValue cooldownTicks;
        public final ModConfigSpec.DoubleValue speedMultiplier;

        NeuralOverclockerConfig(ModConfigSpec.Builder builder) {
            builder.comment("Neural Overclocker implant settings.").push("neural_overclocker");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 12, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while overclocked.")
                    .defineInRange("energyPerTick", 10, 0, 10000);
            heatGainPerSecond = builder
                    .comment("Heat generated per second while overclocked.")
                    .defineInRange("heatGainPerSecond", 5.0D, 0.0D, 100.0D);
            cooldownTicks = builder
                    .comment("Cooldown in ticks after overclock ends.")
                    .defineInRange("cooldownTicks", 240, 0, 12000);
            speedMultiplier = builder
                    .comment("Action/movement speed multiplier while overclocked.")
                    .defineInRange("speedMultiplier", 1.25D, 1.0D, 5.0D);
            builder.pop();
        }
    }

    public static final class EmpCapacitorConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyCapacity;
        public final ModConfigSpec.DoubleValue empReduction;
        public final ModConfigSpec.IntValue cooldownTicks;

        EmpCapacitorConfig(ModConfigSpec.Builder builder) {
            builder.comment("EMP Capacitor implant settings.").push("emp_capacitor");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 6, 0, 100);
            energyCapacity = builder
                    .comment("Bonus energy capacity granted by the capacitor.")
                    .defineInRange("energyCapacity", 500, 0, 1000000);
            empReduction = builder
                    .comment("Fraction of EMP duration or impact mitigated (0.0 to 1.0).")
                    .defineInRange("empReduction", 0.5D, 0.0D, 1.0D);
            cooldownTicks = builder
                    .comment("Cooldown in ticks after discharging EMP protection.")
                    .defineInRange("cooldownTicks", 400, 0, 12000);
            builder.pop();
        }
    }

    public static final class OxygenScrubberConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.IntValue airRestoreIntervalTicks;
        public final ModConfigSpec.DoubleValue radius;

        OxygenScrubberConfig(ModConfigSpec.Builder builder) {
            builder.comment("Oxygen Scrubber implant settings.").push("oxygen_scrubber");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 5, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while scrubbing air.")
                    .defineInRange("energyPerTick", 3, 0, 10000);
            airRestoreIntervalTicks = builder
                    .comment("Ticks between air supply restorations.")
                    .defineInRange("airRestoreIntervalTicks", 40, 1, 1200);
            radius = builder
                    .comment("Optional radius for sharing scrubbed air (0.0 for self only).")
                    .defineInRange("radius", 0.0D, 0.0D, 16.0D);
            builder.pop();
        }
    }

    public static final class SubdermalReflectorConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerHit;
        public final ModConfigSpec.IntValue cooldownTicks;
        public final ModConfigSpec.DoubleValue heatGain;
        public final ModConfigSpec.DoubleValue damageReduction;

        SubdermalReflectorConfig(ModConfigSpec.Builder builder) {
            builder.comment("Subdermal Reflector implant settings.").push("subdermal_reflector");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 10, 0, 100);
            energyPerHit = builder
                    .comment("Energy consumed per deflected hit.")
                    .defineInRange("energyPerHit", 25, 0, 100000);
            cooldownTicks = builder
                    .comment("Cooldown in ticks between deflections.")
                    .defineInRange("cooldownTicks", 40, 0, 6000);
            heatGain = builder
                    .comment("Heat generated per deflected hit.")
                    .defineInRange("heatGain", 8.0D, 0.0D, 1000.0D);
            damageReduction = builder
                    .comment("Fraction of incoming damage reduced on deflection (0.0 to 1.0).")
                    .defineInRange("damageReduction", 0.3D, 0.0D, 1.0D);
            builder.pop();
        }
    }

    public static final class MyomerSpringMusclesConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue stepHeightBonus;
        public final ModConfigSpec.DoubleValue sprintSpeedBonus;

        MyomerSpringMusclesConfig(ModConfigSpec.Builder builder) {
            builder.comment("Myomer Spring Muscles implant settings.").push("myomer_spring_muscles");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 8, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while active.")
                    .defineInRange("energyPerTick", 4, 0, 10000);
            stepHeightBonus = builder
                    .comment("Bonus step height in blocks.")
                    .defineInRange("stepHeightBonus", 0.5D, 0.0D, 4.0D);
            sprintSpeedBonus = builder
                    .comment("Bonus sprint speed multiplier.")
                    .defineInRange("sprintSpeedBonus", 0.12D, 0.0D, 2.0D);
            builder.pop();
        }
    }

    public static final class BioReactorConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerOrganic;
        public final ModConfigSpec.IntValue consumeDurationTicks;
        public final ModConfigSpec.IntValue plantNutrition;
        public final ModConfigSpec.DoubleValue plantSaturation;
        public final ModConfigSpec.IntValue taintedTargetNutrition;
        public final ModConfigSpec.DoubleValue taintedTargetSaturation;
        public final ModConfigSpec.IntValue nutritionBonus;
        public final ModConfigSpec.DoubleValue saturationBonus;
        public final ModConfigSpec.DoubleValue normalFoodSaturationMultiplier;

        BioReactorConfig(ModConfigSpec.Builder builder) {
            builder.comment("Bio-Reactor gut implant settings.").push("organsupgrades_bioreactor");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 12, 0, 100);
            energyPerOrganic = builder
                    .comment("Energy granted when digesting raw organic matter.")
                    .defineInRange("energyPerOrganic", 80, 0, 100000);
            consumeDurationTicks = builder
                    .comment("Eat duration in ticks to consume inedible organic matter (32 = 1.6s, matches vanilla food).")
                    .defineInRange("consumeDurationTicks", 32, 5, 100);
            plantNutrition = builder
                    .comment("Hunger points restored per inedible plant organic item (4 = 2 drumsticks).")
                    .defineInRange("plantNutrition", 4, 1, 20);
            plantSaturation = builder
                    .comment("Exact saturation points restored per inedible plant organic item.")
                    .defineInRange("plantSaturation", 3.6D, 0.0D, 20.0D);
            taintedTargetNutrition = builder
                    .comment("Target total hunger points when eating heavy/tainted organic food (7 = 3.5 drumsticks).")
                    .defineInRange("taintedTargetNutrition", 7, 1, 20);
            taintedTargetSaturation = builder
                    .comment("Target total saturation points when eating heavy/tainted organic food.")
                    .defineInRange("taintedTargetSaturation", 7.0D, 0.0D, 20.0D);
            nutritionBonus = builder
                    .comment("Legacy alias for plant nutrition (kept for config compatibility).")
                    .defineInRange("nutritionBonus", 4, 0, 20);
            saturationBonus = builder
                    .comment("Legacy alias for plant saturation (kept for config compatibility).")
                    .defineInRange("saturationBonus", 3.6D, 0.0D, 20.0D);
            normalFoodSaturationMultiplier = builder
                    .comment("Saturation multiplier applied to normal food (1.0 = no penalty).")
                    .defineInRange("normalFoodSaturationMultiplier", 1.0D, 0.1D, 5.0D);
            builder.pop();
        }
    }

    public static final class SteamBoilerConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue consumeDurationTicks;
        public final ModConfigSpec.IntValue coalEnergy;
        public final ModConfigSpec.IntValue lavaEnergy;
        public final ModConfigSpec.DoubleValue coalHeatGain;
        public final ModConfigSpec.DoubleValue lavaHeatGain;
        public final ModConfigSpec.DoubleValue overheatFireDamageThreshold;
        public final ModConfigSpec.IntValue fireSeconds;

        SteamBoilerConfig(ModConfigSpec.Builder builder) {
            builder.comment("Steam Boiler gut implant settings.").push("organsupgrades_steamboiler");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 10, 0, 100);
            consumeDurationTicks = builder
                    .comment("Eat duration in ticks to consume boiler fuel (32 = 1.6s, matches vanilla food).")
                    .defineInRange("consumeDurationTicks", 32, 5, 100);
            coalEnergy = builder
                    .comment("Instant energy granted when burning coal or charcoal.")
                    .defineInRange("coalEnergy", 400, 0, 100000);
            lavaEnergy = builder
                    .comment("Instant energy granted when burning a lava bucket.")
                    .defineInRange("lavaEnergy", 1600, 0, 500000);
            coalHeatGain = builder
                    .comment("Overheat gained when burning coal or charcoal.")
                    .defineInRange("coalHeatGain", 25.0D, 0.0D, 100.0D);
            lavaHeatGain = builder
                    .comment("Overheat gained when burning a lava bucket.")
                    .defineInRange("lavaHeatGain", 60.0D, 0.0D, 100.0D);
            overheatFireDamageThreshold = builder
                    .comment("Overheat level above which uncooled boiler triggers brief fire ignition.")
                    .defineInRange("overheatFireDamageThreshold", 80.0D, 0.0D, 100.0D);
            fireSeconds = builder
                    .comment("Seconds the player is ignited when boiler overheats without cryo cooling.")
                    .defineInRange("fireSeconds", 3, 1, 20);
            builder.pop();
        }
    }

    public static final class CarbonFilterConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue saturationBonusMultiplier;

        CarbonFilterConfig(ModConfigSpec.Builder builder) {
            builder.comment("Carbon Filter gut implant settings.").push("organsupgrades_carbonfilter");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 6, 0, 100);
            energyPerTick = builder
                    .comment("Passive energy consumed per tick while filtering food toxins.")
                    .defineInRange("energyPerTick", 3, 0, 10000);
            saturationBonusMultiplier = builder
                    .comment("Saturation multiplier applied to food eaten (1.25 = +25%).")
                    .defineInRange("saturationBonusMultiplier", 1.25D, 0.5D, 5.0D);
            builder.pop();
        }
    }

    public static final class AirScrubberConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue foodCostPerBlock;
        public final ModConfigSpec.IntValue cooldownTicks;

        AirScrubberConfig(ModConfigSpec.Builder builder) {
            builder.comment("Air Scrubber lung implant settings.").push("lungsupgrades_airscrubber");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 7, 0, 100);
            foodCostPerBlock = builder
                    .comment("Hunger points consumed when blocking toxin, suffocation, or breath damage.")
                    .defineInRange("foodCostPerBlock", 1, 0, 20);
            cooldownTicks = builder
                    .comment("Minimum ticks between hunger deductions while continuously blocking damage.")
                    .defineInRange("cooldownTicks", 20, 1, 200);
            builder.pop();
        }
    }

    public static final class CryoCondenserConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue coolingPerTick;
        public final ModConfigSpec.DoubleValue fireDamageReduction;
        public final ModConfigSpec.DoubleValue coldBiomeSlowThreshold;

        CryoCondenserConfig(ModConfigSpec.Builder builder) {
            builder.comment("Cryo Condenser lung implant settings.").push("lungsupgrades_cryocondenser");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 8, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while actively cooling.")
                    .defineInRange("energyPerTick", 6, 0, 10000);
            coolingPerTick = builder
                    .comment("Additional overheat removed per tick while powered.")
                    .defineInRange("coolingPerTick", 0.30D, 0.0D, 50.0D);
            fireDamageReduction = builder
                    .comment("Fraction of incoming fire/lava damage reduced while powered (0.4 = 40%).")
                    .defineInRange("fireDamageReduction", 0.4D, 0.0D, 1.0D);
            coldBiomeSlowThreshold = builder
                    .comment("Biome base temperature below which low energy applies mild slowness.")
                    .defineInRange("coldBiomeSlowThreshold", 0.15D, -1.0D, 2.0D);
            builder.pop();
        }
    }

    public static final class BloodCoagulatorConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerHalfHeart;
        public final ModConfigSpec.IntValue healIntervalTicks;

        BloodCoagulatorConfig(ModConfigSpec.Builder builder) {
            builder.comment("Blood Coagulator heart implant settings.").push("heartupgrades_bloodcoagulator");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 8, 0, 100);
            energyPerHalfHeart = builder
                    .comment("Energy consumed per 1 HP (half heart) regenerated.")
                    .defineInRange("energyPerHalfHeart", 100, 0, 10000);
            healIntervalTicks = builder
                    .comment("Ticks between regeneration pulses while injured (50 = 2.5 seconds, matches Regeneration I).")
                    .defineInRange("healIntervalTicks", 50, 10, 1200);
            builder.pop();
        }
    }

    public static final class EngineerLensConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;

        EngineerLensConfig(ModConfigSpec.Builder builder) {
            builder.comment("Engineer Lens eye implant settings (Create Goggles soft-compat).").push("eyeupgrades_engineerlens");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 3, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while powered.")
                    .defineInRange("energyPerTick", 2, 0, 1000);
            builder.pop();
        }
    }

    public static final class AdaptiveNightVisionConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.IntValue lightThreshold;

        AdaptiveNightVisionConfig(ModConfigSpec.Builder builder) {
            builder.comment("Adaptive Night Vision eye implant settings.").push("eyeupgrades_adaptivenightvision");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 4, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while darkness triggers night vision.")
                    .defineInRange("energyPerTick", 4, 0, 1000);
            lightThreshold = builder
                    .comment("Light level below which adaptive night vision activates.")
                    .defineInRange("lightThreshold", 7, 1, 15);
            builder.pop();
        }
    }

    public static final class FaradayCircuitConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;

        FaradayCircuitConfig(ModConfigSpec.Builder builder) {
            builder.comment("Faraday Circuit brain implant settings (Heavy Chrome pack).").push("brainupgrades_faraday_circuit");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 8, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while powered.")
                    .defineInRange("energyPerTick", 2, 0, 10000);
            builder.pop();
        }
    }

    public static final class HydraulicModuleConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;

        HydraulicModuleConfig(ModConfigSpec.Builder builder) {
            builder.comment("Hydraulic Module lung implant settings (Heavy Chrome pack).").push("lungsupgrades_hydraulic_module");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 6, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while maintaining hydraulic pressure.")
                    .defineInRange("energyPerTick", 4, 0, 10000);
            builder.pop();
        }
    }

    public static final class HydraulicMusculatureConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue scaleBonus;
        public final ModConfigSpec.DoubleValue attackDamageBonus;
        public final ModConfigSpec.DoubleValue jumpStrengthBonus;
        public final ModConfigSpec.DoubleValue movementSpeedBonus;
        public final ModConfigSpec.DoubleValue sneakingSpeedBonus;
        public final ModConfigSpec.DoubleValue armorBonus;
        public final ModConfigSpec.DoubleValue knockbackResistanceBonus;

        HydraulicMusculatureConfig(ModConfigSpec.Builder builder) {
            builder.comment("Hydraulic Musculature implant settings (Heavy Chrome pack).").push("muscleupgrades_hydraulic_musculature");
            humanityCost = builder
                    .comment("Humanity cost while installed.")
                    .defineInRange("humanityCost", 14, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick while powered.")
                    .defineInRange("energyPerTick", 6, 0, 10000);
            scaleBonus = builder
                    .comment("Additive Attributes.SCALE bonus while hydraulic pressure is active and no synthskin is installed (0.055 -> +0.1 block height, ~1.9 total).")
                    .defineInRange("scaleBonus", 0.055D, 0.0D, 4.0D);
            attackDamageBonus = builder
                    .comment("Additive Attributes.ATTACK_DAMAGE bonus.")
                    .defineInRange("attackDamageBonus", 4.0D, 0.0D, 64.0D);
            jumpStrengthBonus = builder
                    .comment("Additive Attributes.JUMP_STRENGTH bonus.")
                    .defineInRange("jumpStrengthBonus", 0.20D, 0.0D, 2.0D);
            movementSpeedBonus = builder
                    .comment("Additive Attributes.MOVEMENT_SPEED bonus.")
                    .defineInRange("movementSpeedBonus", 0.06D, 0.0D, 1.0D);
            sneakingSpeedBonus = builder
                    .comment("Additive Attributes.SNEAKING_SPEED bonus.")
                    .defineInRange("sneakingSpeedBonus", 0.70D, 0.0D, 2.0D);
            armorBonus = builder
                    .comment("Additive Attributes.ARMOR bonus.")
                    .defineInRange("armorBonus", 2.0D, 0.0D, 40.0D);
            knockbackResistanceBonus = builder
                    .comment("Additive Attributes.KNOCKBACK_RESISTANCE bonus.")
                    .defineInRange("knockbackResistanceBonus", 0.5D, 0.0D, 1.0D);
            builder.pop();
        }
    }

    public static final class HeavyLegsConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue armorBonus;
        public final ModConfigSpec.DoubleValue knockbackResistanceBonus;

        HeavyLegsConfig(ModConfigSpec.Builder builder) {
            builder.comment("Heavy Legs implant settings (Heavy Chrome pack).").push("legupgrades_heavy_legs");
            humanityCost = builder
                    .comment("Humanity cost per installed leg.")
                    .defineInRange("humanityCost", 8, 0, 100);
            energyPerTick = builder
                    .comment("Energy consumed per tick per installed leg.")
                    .defineInRange("energyPerTick", 3, 0, 10000);
            armorBonus = builder
                    .comment("Additive Attributes.ARMOR bonus per active heavy leg.")
                    .defineInRange("armorBonus", 2.0D, 0.0D, 40.0D);
            knockbackResistanceBonus = builder
                    .comment("Additive Attributes.KNOCKBACK_RESISTANCE bonus per active heavy leg.")
                    .defineInRange("knockbackResistanceBonus", 0.25D, 0.0D, 1.0D);
            builder.pop();
        }
    }

    public static final class BrainFilterConfig {
        public final ModConfigSpec.IntValue humanityCost;
        public final ModConfigSpec.IntValue energyPerTick;
        public final ModConfigSpec.DoubleValue humanityDiscountFraction;

        BrainFilterConfig(ModConfigSpec.Builder builder) {
            builder.comment("Brain Filter implant settings (Heavy Chrome pack).").push("brainupgrades_brain_filter");
            humanityCost = builder
                    .comment("Base humanity cost while installed (main cost is continuous FE drain).")
                    .defineInRange("humanityCost", 0, 0, 100);
            energyPerTick = builder
                    .comment("Continuous FE consumed per tick to sustain the humanity discount.")
                    .defineInRange("energyPerTick", 12, 0, 10000);
            humanityDiscountFraction = builder
                    .comment("Fraction of total installed implant humanity cost refunded while active (0.40 = -40%).")
                    .defineInRange("humanityDiscountFraction", 0.40D, 0.0D, 0.90D);
            builder.pop();
        }
    }

    public static final class CloneConfig {
        public final ModConfigSpec.BooleanValue emergencyCloneTransfer;
        public final ModConfigSpec.IntValue energyCapacity;
        public final ModConfigSpec.IntValue energyMaxReceive;
        public final ModConfigSpec.IntValue energyPerGrowthTick;
        public final ModConfigSpec.IntValue growthTicksBase;
        public final ModConfigSpec.DoubleValue kineticGrowthSpeedMultiplier;
        public final ModConfigSpec.DoubleValue kineticStressImpact;
        public final ModConfigSpec.DoubleValue kineticEnergyEfficiency;
        public final ModConfigSpec.IntValue biomassCostPerGrowth;
        public final ModConfigSpec.IntValue redstoneDustEnergy;
        public final ModConfigSpec.IntValue redstoneBlockEnergy;
        public final ModConfigSpec.IntValue redstoneSignalEnergyPerTick;

        CloneConfig(ModConfigSpec.Builder builder) {
            builder.comment("Clone body registry, capsule, and consciousness transfer settings.").push("clone");
            emergencyCloneTransfer = builder
                    .comment("When true, fatal damage intercepts the death screen and transfers consciousness to a READY backup clone in a working capsule (only when implants would NOT be kept on death).")
                    .define("emergencyCloneTransfer", true);
            energyCapacity = builder
                    .comment("Maximum FE energy buffer inside each Cloning Capsule.")
                    .defineInRange("energyCapacity", 500000, 1000, 10000000);
            energyMaxReceive = builder
                    .comment("Maximum FE/tick a Cloning Capsule can accept.")
                    .defineInRange("energyMaxReceive", 2000, 1, 1000000);
            energyPerGrowthTick = builder
                    .comment("Base FE consumed per server tick while growing a clone body.")
                    .defineInRange("energyPerGrowthTick", 50, 0, 10000);
            growthTicksBase = builder
                    .comment("Total base growth ticks required to reach 100% progress (6000 = 5 minutes).")
                    .defineInRange("growthTicksBase", 6000, 20, 72000);
            kineticGrowthSpeedMultiplier = builder
                    .comment("Growth speed multiplier when an adjacent Create kinetic shaft is rotating.")
                    .defineInRange("kineticGrowthSpeedMultiplier", 2.0D, 1.0D, 10.0D);
            kineticStressImpact = builder
                    .comment("Stress Units (SU) impact reference when integrating with Create kinetics.")
                    .defineInRange("kineticStressImpact", 64.0D, 0.0D, 1024.0D);
            kineticEnergyEfficiency = builder
                    .comment("FE cost multiplier while adjacent Create kinetic rotation is active (0.65 = -35% FE/tick, ~67% total FE saved with 2x speed).")
                    .defineInRange("kineticEnergyEfficiency", 0.65D, 0.0D, 1.0D);
            biomassCostPerGrowth = builder
                    .comment("Number of organic/biomass items consumed from the player when starting clone growth.")
                    .defineInRange("biomassCostPerGrowth", 16, 0, 64);
            redstoneDustEnergy = builder
                    .comment("FE energy added when consuming 1 redstone dust in the capsule power slot.")
                    .defineInRange("redstoneDustEnergy", 2500, 1, 1000000);
            redstoneBlockEnergy = builder
                    .comment("FE energy added when consuming 1 redstone block in the capsule power slot.")
                    .defineInRange("redstoneBlockEnergy", 22500, 1, 10000000);
            redstoneSignalEnergyPerTick = builder
                    .comment("FE/tick trickle charge while the capsule base receives a redstone signal.")
                    .defineInRange("redstoneSignalEnergyPerTick", 5, 0, 10000);
            builder.pop();
        }
    }
}

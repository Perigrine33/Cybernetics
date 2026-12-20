package com.perigrine3.createcybernetics.common.cyberware;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public record CustomCyberwareDefinition(
        String name,
        Optional<String> description,
        Set<CyberwareSlot> slots,
        int humanityCost,
        List<Modifier> modifiers,
        Optional<Overlay> overlay,
        int energyPerTick,
        int energyCapacity,
        int energyGeneratedPerTick,
        int customModelData,
        List<Organ> organReplacements
) {
    private static final Codec<CyberwareSlot> SLOT_CODEC = Codec.STRING.comapFlatMap(
            name -> {
                for (CyberwareSlot slot : CyberwareSlot.values()) {
                    if (slot.name().toLowerCase(Locale.ROOT).equals(name)) {
                        return DataResult.success(slot);
                    }
                }
                return DataResult.error(() -> "Unknown cyberware slot " + name);
            },
            slot -> slot.name().toLowerCase(Locale.ROOT)
    );

    public static final Codec<CustomCyberwareDefinition> CODEC = Serialized.CODEC.comapFlatMap(
            Serialized::decode, Serialized::encode
    );

    public CustomCyberwareDefinition {
        slots = Collections.unmodifiableSet(EnumSet.copyOf(slots));
        modifiers = List.copyOf(modifiers);
        organReplacements = List.copyOf(organReplacements);
    }

    public Optional<Organ> replacementFor(CyberwareSlot slot) {
        for (Organ organ : organReplacements) {
            if (organ.slot() == slot) return Optional.of(organ);
        }
        return Optional.empty();
    }

    private record Serialized(String name, Optional<String> description,
                              Optional<CyberwareSlot> slot, Optional<List<CyberwareSlot>> slots,
                              int humanityCost, List<Modifier> modifiers, Optional<Overlay> overlay,
                              int energyPerTick, int energyCapacity, int energyGeneratedPerTick,
                              int customModelData, List<Organ> organReplacements) {
        private static final Codec<Serialized> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.string(1, 128).fieldOf("name").forGetter(Serialized::name),
                Codec.STRING.optionalFieldOf("description").forGetter(Serialized::description),
                SLOT_CODEC.optionalFieldOf("slot").forGetter(Serialized::slot),
                SLOT_CODEC.listOf(1, CyberwareSlot.values().length).optionalFieldOf("slots").forGetter(Serialized::slots),
                Codec.intRange(0, 1000).optionalFieldOf("humanity_cost", 0).forGetter(Serialized::humanityCost),
                Modifier.CODEC.listOf(0, 32).optionalFieldOf("attribute_modifiers", List.of()).forGetter(Serialized::modifiers),
                Overlay.CODEC.optionalFieldOf("skin_overlay").forGetter(Serialized::overlay),
                Codec.intRange(0, 1000000).optionalFieldOf("energy_per_tick", 0).forGetter(Serialized::energyPerTick),
                Codec.intRange(0, 1000000).optionalFieldOf("energy_capacity", 0).forGetter(Serialized::energyCapacity),
                Codec.intRange(0, 1000000).optionalFieldOf("energy_generated_per_tick", 0).forGetter(Serialized::energyGeneratedPerTick),
                Codec.intRange(0, 16777216).optionalFieldOf("custom_model_data", 0).forGetter(Serialized::customModelData),
                Organ.CODEC.listOf(0, CyberwareSlot.values().length).optionalFieldOf("organ_replacements", List.of()).forGetter(Serialized::organReplacements)
        ).apply(instance, Serialized::new));

        private static Serialized encode(CustomCyberwareDefinition definition) {
            boolean singleSlot = definition.slots().size() == 1;
            Optional<CyberwareSlot> slot = singleSlot ? Optional.of(definition.slots().iterator().next()) : Optional.empty();
            Optional<List<CyberwareSlot>> slots = singleSlot ? Optional.empty() : Optional.of(List.copyOf(definition.slots()));
            return new Serialized(definition.name(), definition.description(), slot, slots, definition.humanityCost(), definition.modifiers(),
                    definition.overlay(), definition.energyPerTick(), definition.energyCapacity(),
                    definition.energyGeneratedPerTick(), definition.customModelData(), definition.organReplacements());
        }

        private DataResult<CustomCyberwareDefinition> decode() {
            if (slot.isPresent() == slots.isPresent()) {
                return DataResult.error(() -> "Specify exactly one of slot or slots");
            }

            List<CyberwareSlot> supported = slots.orElseGet(() -> List.of(slot.orElseThrow()));
            if (supported.isEmpty()) {
                return DataResult.error(() -> "Specify at least one cyberware slot");
            }
            Set<CyberwareSlot> supportedSet = EnumSet.copyOf(supported);
            if (supportedSet.size() != supported.size()) {
                return DataResult.error(() -> "Duplicate cyberware slot");
            }

            int energyRoles = (energyPerTick > 0 ? 1 : 0) + (energyCapacity > 0 ? 1 : 0)
                    + (energyGeneratedPerTick > 0 ? 1 : 0);
            if (energyRoles > 1) {
                return DataResult.error(() -> "Specify at most one active energy role: energy_capacity, energy_generated_per_tick, or energy_per_tick");
            }

            Set<CyberwareSlot> replacementSlots = EnumSet.noneOf(CyberwareSlot.class);
            for (Organ organ : organReplacements) {
                if (!supportedSet.contains(organ.slot()) || !replacementSlots.add(organ.slot())) {
                    return DataResult.error(() -> "Organ replacements must use distinct supported slots: " + organ.getSerializedName());
                }
            }

            return DataResult.success(new CustomCyberwareDefinition(name, description, supportedSet, humanityCost, modifiers,
                    overlay, energyPerTick, energyCapacity, energyGeneratedPerTick, customModelData, organReplacements));
        }
    }

    public enum Organ implements StringRepresentable {
        BRAIN(CyberwareSlot.BRAIN, 0, ModTags.Items.BRAIN_ITEMS),
        EYES(CyberwareSlot.EYES, 0, ModTags.Items.EYE_ITEMS),
        HEART(CyberwareSlot.HEART, 0, ModTags.Items.HEART_ITEMS),
        LUNGS(CyberwareSlot.LUNGS, 0, ModTags.Items.LUNGS_ITEMS),
        LIVER(CyberwareSlot.ORGANS, 0, ModTags.Items.LIVER_ITEMS),
        INTESTINES(CyberwareSlot.ORGANS, 1, ModTags.Items.INTESTINES_ITEMS),
        RARM(CyberwareSlot.RARM, 0, ModTags.Items.RIGHTARM_ITEMS),
        LARM(CyberwareSlot.LARM, 0, ModTags.Items.LEFTARM_ITEMS),
        RLEG(CyberwareSlot.RLEG, 0, ModTags.Items.RIGHTLEG_ITEMS),
        LLEG(CyberwareSlot.LLEG, 0, ModTags.Items.LEFTLEG_ITEMS),
        MUSCLE(CyberwareSlot.MUSCLE, 0, ModTags.Items.MUSCLE_ITEMS),
        BONE(CyberwareSlot.BONE, 0, ModTags.Items.BONE_ITEMS),
        SKIN(CyberwareSlot.SKIN, 0, ModTags.Items.SKIN_ITEMS);

        private static final Codec<Organ> CODEC = StringRepresentable.fromEnum(Organ::values);
        private final CyberwareSlot slot;
        private final int index;
        private final TagKey<Item> tag;

        Organ(CyberwareSlot slot, int index, TagKey<Item> tag) {
            this.slot = slot;
            this.index = index;
            this.tag = tag;
        }

        public CyberwareSlot slot() { return slot; }
        public int index() { return index; }
        public TagKey<Item> tag() { return tag; }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public record Modifier(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        private static final Codec<Modifier> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Attribute.CODEC.fieldOf("attribute").forGetter(Modifier::attribute),
                Codec.doubleRange(-1000000, 1000000).fieldOf("amount").forGetter(Modifier::amount),
                StringRepresentable.fromEnum(AttributeModifier.Operation::values).fieldOf("operation").forGetter(Modifier::operation)
        ).apply(instance, Modifier::new));
    }

    public record Overlay(ResourceLocation texture, Optional<ResourceLocation> slimTexture) {
        private static final Codec<Overlay> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("texture").forGetter(Overlay::texture),
                ResourceLocation.CODEC.optionalFieldOf("slim_texture").forGetter(Overlay::slimTexture)
        ).apply(instance, Overlay::new));
    }

    public record Entry(ResourceLocation id, CustomCyberwareDefinition definition) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("id").forGetter(Entry::id),
                CustomCyberwareDefinition.CODEC.fieldOf("definition").forGetter(Entry::definition)
        ).apply(instance, Entry::new));
    }
}

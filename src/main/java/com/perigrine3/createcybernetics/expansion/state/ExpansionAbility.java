package com.perigrine3.createcybernetics.expansion.state;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Active abilities exposed by the expansion module.
 */
public enum ExpansionAbility {
    PNEUMATIC_BOOST("pneumatic_boost"),
    THERMAL_TOGGLE("thermal_toggle"),
    MINERAL_SONAR("mineral_sonar"),
    ALCHEMICAL_TRIGGER("alchemical_trigger");

    private static final ExpansionAbility[] VALUES = values();

    public static final StreamCodec<ByteBuf, ExpansionAbility> STREAM_CODEC = ByteBufCodecs.idMapper(
            ordinal -> VALUES[Mth.clamp(ordinal, 0, VALUES.length - 1)],
            Enum::ordinal
    );

    private final String id;

    ExpansionAbility(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public static @Nullable ExpansionAbility byOrdinal(int ordinal) {
        if (ordinal < 0 || ordinal >= VALUES.length) {
            return null;
        }
        return VALUES[ordinal];
    }
}

package com.perigrine3.createcybernetics;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class RobosurgeonClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue AUTO_ROTATE = BUILDER.define("robosurgeon.autoRotate", true);
    public static final ModConfigSpec.BooleanValue SHOW_MARKERS = BUILDER.define("robosurgeon.showMarkers", true);
    public static final ModConfigSpec.BooleanValue HIDE_UNDER_ARMOR = BUILDER.define("robosurgeon.hideUnderArmor", false);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private RobosurgeonClientConfig() {}
}

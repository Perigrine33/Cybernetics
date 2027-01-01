package com.perigrine3.createcybernetics.client;

import com.perigrine3.createcybernetics.network.payload.IceDetectionSyncPayload;
import net.minecraft.util.Mth;

public final class IceDetectionClientState {

    private static int detection;
    private static boolean active;
    private static boolean yellowIce;

    private IceDetectionClientState() {
    }

    public static void handle(IceDetectionSyncPayload payload) {
        active = payload.active();
        detection = active ? Mth.clamp(payload.detection(), 0, 100) : 0;
        yellowIce = payload.yellowIce();
    }

    public static int getDetection() {
        return detection;
    }

    public static boolean isActive() {
        return active;
    }

    public static boolean showYellowIceShader() {
        return yellowIce && detection == 100;
    }

    public static void clear() {
        detection = 0;
        active = false;
        yellowIce = false;
    }
}
